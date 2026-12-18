package mindpalaces.handler;

import mindpalaces.MindPalaces;
import mindpalaces.content.PotionSleepParalysis;
import mindpalaces.mindpalace.MindPalace;
import mindpalaces.mindpalace.MindPalaceData;
import mindpalaces.mindpalace.MindPalaceSharingManager;
import mindpalaces.mixin.vanilla.EntityPlayerAccessor;
import mindpalaces.util.IMPTeleportState;
import mindpalaces.util.SpawnFinder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.entity.player.SleepingTimeCheckEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Arrays;
import java.util.UUID;

public class MPTeleporter implements ITeleporter {
    public static final MPTeleporter INSTANCE = new MPTeleporter();

    private int currentDim = 0;
    public MPTeleporter setFrom(int dim){
        this.currentDim = dim;
        return this;
    }

    @Override
    public void placeEntity(World targetWorld, Entity entity, float yaw) {
        if(!(entity instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) entity;

        if(this.currentDim != MindPalaces.DIMENSION_ID) {
            //TO MP
            MindPalace mindPalace = MindPalaceData.get().prepareToTravel(player, this.currentDim);
            mindPalace.setHasTimeLimit(true);
            if(mindPalace.hasTimeLimit())
                player.addPotionEffect(new PotionEffect(PotionSleepParalysis.INSTANCE, ConfigHandler.travel.maxStayTicks));
            Vec3d mpPos = mindPalace.getSpawnPos(MindPalaceData.get().getForPlayer(player, false).getLayout());
            player.setLocationAndAngles(mpPos.x, mpPos.y, mpPos.z, yaw, player.rotationPitch);
        } else {
            //FROM MP
            MindPalace mindPalace = MindPalaceData.get().getForPlayer(player, true);

            BlockPos origPos = SpawnFinder.findOriginalSpawn(player, targetWorld, mindPalace.getOriginalPosition(), mindPalace.getOriginalDimension());
            player.setLocationAndAngles(origPos.getX() + 0.5, origPos.getY(), origPos.getZ() + 0.5, yaw, player.rotationPitch);

            // Fix anti-cheat resetting position...
            ((IMPTeleportState) ((EntityPlayerMP)player).connection).mp$setGoodPosition(origPos.getX()+0.5, origPos.getY(), origPos.getZ()+0.5);

            player.removeActivePotionEffect(PotionSleepParalysis.INSTANCE);
        }
    }

    @Mod.EventBusSubscriber
    public static class TeleportHandler {
        public static Item travelItem = null;

        private static boolean canTravelToMP(EntityPlayer player, World world, MindPalace mp) {
            //Only allow each x ticks
            if(!mp.isReadyToEnter(world.getWorldTime())) return false;
            //Blacklisted Dimensions
            if(Arrays.stream(ConfigHandler.travel.blacklistedDimensions).anyMatch(dimId -> dimId == player.dimension)) return false;

            //Has Item in hand
            if(travelItem == null){
                travelItem = Item.getByNameOrId(ConfigHandler.travel.heldItem);
                if(travelItem == null) travelItem = Items.CLOCK;
            }
            if(!player.getHeldItemMainhand().getItem().equals(travelItem) && !player.getHeldItemOffhand().getItem().equals(travelItem)) return false;

            return true;
        }

        @SubscribeEvent
        public static void showMessageOnBedEnter(PlayerSleepInBedEvent event) {
            if(ConfigHandler.travel.heldItem.isEmpty()) return;

            EntityPlayer player = event.getEntityPlayer();
            if(player.world.isRemote) return; // Server-side only

            World world = player.getEntityWorld();
            MindPalace mp = MindPalaceData.get().getForPlayer(player, true);

            //Leaving MP
            if(world.provider.getDimension() == MindPalaces.DIMENSION_ID) {
                player.sendStatusMessage(new TextComponentTranslation("mindpalaces.teleport.leaving"), true);
            }
            //Entering MP
            else {
                if(!canTravelToMP(player, world, mp)) return;
                UUID host = MindPalaceData.get().getDreamDestination(player);
                if(host == null) player.sendStatusMessage(new TextComponentTranslation("mindpalaces.teleport.entering"), true);
                else player.sendStatusMessage(new TextComponentTranslation("mindpalaces.teleport.entering.guest", MindPalaceSharingManager.getPlayerName(player.getServer(), host)), true);
            }
        }

        @SubscribeEvent
        public static void teleportOnPlayerSleep(SleepingTimeCheckEvent event) {
            if(ConfigHandler.travel.heldItem.isEmpty()) return;

            //event is serverside only
            EntityPlayer player = event.getEntityPlayer();
            World world = player.getEntityWorld();

            if (((EntityPlayerAccessor) player).getSleepTimer() < ConfigHandler.travel.minSleepTime) return;

            MindPalace mp = MindPalaceData.get().getForPlayer(player, true);

            //Teleport back
            if(world.provider.getDimension() == MindPalaces.DIMENSION_ID) {
                ((IMPTeleportState) ((EntityPlayerMP)player).connection).mp$setDimensionToTPTo(mp.getOriginalDimension()); //TP after wakeup
            }
            //Teleport to MP
            else {
                if(!canTravelToMP(player, world, mp)) return;
                //TP after wakeup
                ((IMPTeleportState) ((EntityPlayerMP)player).connection).mp$setDimensionToTPTo(MindPalaces.DIMENSION_ID);
            }

            event.setResult(Event.Result.DENY);
        }

        // Main method to teleport players to/from Mind Palace
        public static void teleportToDimension(EntityPlayer player, int targetDimension){
            player.changeDimension(targetDimension, MPTeleporter.INSTANCE.setFrom(player.dimension));
        }

        @SubscribeEvent
        public static void relocateOrKickPlayer(TickEvent.PlayerTickEvent event){
            EntityPlayer player = event.player;
            if(event.phase != TickEvent.Phase.END) return;
            if(player.dimension != MindPalaces.DIMENSION_ID) return;
            if(player.world.isRemote) return;
            if(player.world.getTotalWorldTime() % 10 != 7) return;
            if(player.isCreative() || player.isSpectator()) return;

            MindPalace ownMp = MindPalaceData.get().getForPlayer(player, true);
            MindPalace currentMp = MindPalaceData.get().getForPlayer(player, false);

            if(ownMp.hasTimeLimit() && ConfigHandler.travel.maxStayTicks > 0 && player.world.getTotalWorldTime() % 70 == 7)
                player.addPotionEffect(new PotionEffect(PotionSleepParalysis.INSTANCE, ConfigHandler.travel.maxStayTicks - ownMp.getTicks(), 0));

            //Relocate if outside of MP
            if(!currentMp.positionIsInMindPalace(player.getPosition())) {
                if(ConfigHandler.restrictions.noMountAllowed && player.isRiding()) player.dismountRidingEntity();
                Vec3d spawn = ownMp.getSpawnPos(currentMp.getLayout());
                player.setPositionAndUpdate(spawn.x, spawn.y, spawn.z);
                player.fallDistance = 0;
            }
            else if(ownMp.isReadyToKick() && !player.isPlayerSleeping()) { //Kick if time's up and not already in bed
                if(ConfigHandler.restrictions.noMountAllowed && player.isRiding()) player.dismountRidingEntity();
                ownMp.resetTick(player.world.getWorldTime());
                teleportToDimension(player, ownMp.getOriginalDimension());
            }
            else if(player.onGround && !player.isRiding() && !player.isPlayerSleeping())
                ownMp.setLastPos(player.getPositionVector());
        }
    }
}

