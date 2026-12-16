package mindpalaces.mindpalace;

import com.mojang.authlib.GameProfile;
import mindpalaces.MindPalaces;
import mindpalaces.Tags;
import mindpalaces.handler.ConfigHandler;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber
public class MindPalaceEventHandler {
    @SubscribeEvent
    public static void noMobs(EntityJoinWorldEvent event){
        if(!ConfigHandler.restrictions.noMobsAllowed) return;
        if(event.getWorld().provider.getDimension() != MindPalaces.DIMENSION_ID) return;
        if(!(event.getEntity() instanceof EntityLivingBase)) return;
        if(event.getEntity() instanceof EntityPlayer) return;
        event.setResult(Event.Result.DENY);
        event.setCanceled(true);
    }

    public static List<ItemStack> blockedItems = null;
    public static Set<IBlockState> blockedBlocks = null;

    private static List<ItemStack> parseBlockedItems(){
        List<ItemStack> list = new ArrayList<>();
        for(String entry : ConfigHandler.restrictions.blockedItems){
            String[] parts = entry.split(":");
            Item item = Item.getByNameOrId(parts[0] + (parts.length >= 2 ? ":" + parts[1] : ""));
            if(item == null){
                Tags.LOGGER.warn("Unknown item in Mind Palace blocked items: {}", entry);
                continue;
            }
            int meta = OreDictionary.WILDCARD_VALUE;
            if(parts.length >= 3) {
                try {
                    meta = Integer.parseInt(parts[2]);
                } catch (NumberFormatException e) {
                    Tags.LOGGER.warn("Invalid metadata in Mind Palace blocked items: {}", entry);
                    continue;
                }
            }
            list.add(new ItemStack(item, 1, meta));
        }
        return list;
    }

    @SuppressWarnings("deprecation")
    private static Set<IBlockState> parseBlockedBlocks(){
        Set<IBlockState> set = new HashSet<>();
        for(String entry : ConfigHandler.restrictions.blockedBlocks){
            String[] parts = entry.split(":");
            Block block = Block.getBlockFromName(parts[0] + (parts.length >= 2 ? ":" + parts[1] : ""));
            if(block == null){
                Tags.LOGGER.warn("Unknown block in Mind Palace blocked blocks: {}", entry);
                continue;
            }
            if(parts.length < 3) {
                set.addAll(block.getBlockState().getValidStates());
                continue;
            }
            try {
                set.add(block.getStateFromMeta(Integer.parseInt(parts[2])));
            } catch (NumberFormatException e) {
                Tags.LOGGER.warn("Invalid metadata in Mind Palace blocked blocks: {}", entry);
            }
        }
        return set;
    }

    private static boolean isBlockedItem(EntityPlayer player, ItemStack stack){
        if(stack.isEmpty()) return false;
        if(player.world.provider.getDimension() != MindPalaces.DIMENSION_ID) return false;
        if(blockedItems == null) blockedItems = parseBlockedItems();
        if(blockedItems.stream().noneMatch(blocked -> OreDictionary.itemMatches(blocked, stack, false))) return false;

        if(!player.world.isRemote)
            player.sendStatusMessage(new TextComponentTranslation("mindpalaces.item.blocked"), true);
        return true;
    }

    private static boolean isBlockedBlock(EntityPlayer player, IBlockState state){
        if(player.world.provider.getDimension() != MindPalaces.DIMENSION_ID) return false;
        if(blockedBlocks == null) blockedBlocks = parseBlockedBlocks();
        if(!blockedBlocks.contains(state)) return false;

        if(!player.world.isRemote)
            player.sendStatusMessage(new TextComponentTranslation("mindpalaces.block.blocked"), true);
        return true;
    }

    @SubscribeEvent
    public static void blockItemUseOnBlock(PlayerInteractEvent.RightClickBlock event){
        if(isBlockedItem(event.getEntityPlayer(), event.getItemStack()))
            event.setUseItem(Event.Result.DENY);
        if(isBlockedBlock(event.getEntityPlayer(), event.getWorld().getBlockState(event.getPos())))
            event.setUseBlock(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void blockItemUse(PlayerInteractEvent.RightClickItem event){
        if(isBlockedItem(event.getEntityPlayer(), event.getItemStack()))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void noExplosions(ExplosionEvent.Start event){
        if(!ConfigHandler.restrictions.noExplosionsAllowed) return;
        if(event.getWorld().provider.getDimension() == MindPalaces.DIMENSION_ID)
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void preventWallBreak(BlockEvent.BreakEvent event){
        World world = event.getWorld();
        if(world.isRemote) return;
        if(world.provider.getDimension() != MindPalaces.DIMENSION_ID) return;

        EntityPlayer player = event.getPlayer();
        MindPalace mp = MindPalaceData.get().getForPlayer(player, false);

        if(mp.isWallBlock(event.getPos()))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void preventWallDrops(BlockEvent.HarvestDropsEvent event){
        World world = event.getWorld();
        if(world.isRemote) return;
        if(world.provider.getDimension() != MindPalaces.DIMENSION_ID) return;

        EntityPlayer player = event.getHarvester();
        if(player == null) return;

        MindPalace mp = MindPalaceData.get().getForPlayer(player, false);

        if(mp.isWallBlock(event.getPos()))
            event.getDrops().clear();
    }

    @SubscribeEvent
    public static void regenerateWalls(TickEvent.WorldTickEvent event){
        World world = event.world;
        if(event.phase != TickEvent.Phase.END) return;
        if(world.provider.getDimension() != MindPalaces.DIMENSION_ID) return;
        if(world.isRemote) return;
        if(world.getTotalWorldTime() % ConfigHandler.layout.repairSpeed != 0) return;

        world.playerEntities.forEach(player -> MindPalaceData.get().getForPlayer(player, false).generateMindPalace());
    }

    @SubscribeEvent
    public static void tickMindPalace(TickEvent.PlayerTickEvent event){
        if(event.phase != TickEvent.Phase.END) return;
        if(ConfigHandler.travel.maxStayTicks < 0) return;
        EntityPlayer player = event.player;
        World world = player.world;

        if(world.isRemote) return;

        if(world.getWorldTime() % 10 != 0) return; //enough to do it every 10 ticks

        MindPalace mp = MindPalaceData.get().getForPlayer(player, true);
        if(mp.hasTimeLimit())
            mp.incrementTick();
    }

    @SubscribeEvent
    public static void mpInvitation_onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!ConfigHandler.sharing.allowSharing) return;

        EntityPlayer player = event.player;
        if (player.world.isRemote) return;

        // Delay execution by 1 tick
        final UUID playerUUID = player.getUniqueID();
        final MinecraftServer server = player.getServer();
        player.getServer().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                MindPalaceData data = MindPalaceData.get();
                UUID pendingHost = MindPalaceSharingManager.getPendingHost(data, playerUUID);

                if (pendingHost != null) {
                    EntityPlayerMP serverPlayer = server.getPlayerList().getPlayerByUUID(playerUUID);
                    if (serverPlayer == null) return;

                    // Get host name and send invitation
                    String hostName = getPlayerName(server, pendingHost);
                    MindPalaceSharingManager.sendInvitationMessage(serverPlayer, hostName, pendingHost);
                }
            }
        });
    }

    private static String getPlayerName(MinecraftServer server, UUID playerUUID) {
        // Try online players first
        EntityPlayerMP onlinePlayer = server.getPlayerList().getPlayerByUUID(playerUUID);
        if (onlinePlayer != null) {
            return onlinePlayer.getName();
        }

        // Try player profile cache
        GameProfile profile = server.getPlayerProfileCache().getProfileByUUID(playerUUID);
        if (profile != null) {
            return profile.getName();
        }

        return playerUUID.toString(); // Fallback
    }
}
