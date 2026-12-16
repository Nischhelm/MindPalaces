package mindpalaces.compat.crafttweaker;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.player.IPlayer;
import mindpalaces.MindPalaces;
import mindpalaces.Tags;
import mindpalaces.content.PotionSleepParalysis;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.handler.MPTeleporter;
import mindpalaces.mindpalace.MindPalace;
import mindpalaces.mindpalace.MindPalaceData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;
import stanhebben.zenscript.annotations.Optional;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods."+ Tags.MODID+".TeleportUtil")
@SuppressWarnings("unused")
public class TeleportUtil {
    @ZenMethod
    @ZenDoc("Teleports an IPlayer to mind palace (true) or from mind palace to original dimension (false). Second boolean decides if there is a time limit for the stay. Only works if not already in that dimension and on server side.")
    public static void teleportPlayer(IPlayer iplayer, boolean toMp, @Optional(valueBoolean = true) boolean hasTimeLimit){
        EntityPlayer player = (EntityPlayer) iplayer.getInternal();
        World world = player.world;
        if(world.isRemote) return;
        if(toMp == (world.provider.getDimension() == MindPalaces.DIMENSION_ID)) return;

        int destDim = toMp ? MindPalaces.DIMENSION_ID : MindPalaceData.get().getForPlayer(player, true).getOriginalDimension();
        MPTeleporter.TeleportHandler.teleportToDimension(player, destDim);

        // Set hasTimeLimit after teleportation completes
        if(toMp && player.getServer() != null) {
            player.getServer().addScheduledTask(() -> {
                MindPalace mp = MindPalaceData.get().getForPlayer(player, true);
                mp.setHasTimeLimit(hasTimeLimit);
                if(mp.hasTimeLimit())
                    player.addPotionEffect(new PotionEffect(PotionSleepParalysis.INSTANCE, ConfigHandler.travel.maxStayTicks));
            });
        }
    }
}
