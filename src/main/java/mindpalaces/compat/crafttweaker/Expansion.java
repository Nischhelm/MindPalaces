package mindpalaces.compat.crafttweaker;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.player.IPlayer;
import mindpalaces.Tags;
import mindpalaces.mindpalace.MindPalaceData;
import mindpalaces.mindpalace.MindPalaceLayout;
import net.minecraft.entity.player.EntityPlayer;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

import java.util.Locale;

@ZenRegister
@ZenClass("mods."+ Tags.MODID+".Expansion")
@SuppressWarnings("unused")
public class Expansion {
    private static final String RESULTS = "Returns \"success\" or why it failed: \"not_in_mp\", \"not_owner\", \"not_a_wall\", \"no_space\", \"blocked\", \"too_many_rooms\", \"too_many_wall_pushes\" or \"room_too_large\". Only works on server side.";

    @ZenMethod
    @ZenDoc("Pushes out the wall the player is looking at in the mind palace they are in, like the wall upgrade item. " + RESULTS)
    public static String pushWall(IPlayer player){
        return expand(player, MindPalaceLayout.Expansion.WALL);
    }

    @ZenMethod
    @ZenDoc("Adds a room behind the wall the player is looking at in the mind palace they are in, like the room upgrade item. " + RESULTS)
    public static String addRoom(IPlayer player){
        return expand(player, MindPalaceLayout.Expansion.ROOM);
    }

    @ZenMethod
    @ZenDoc("How many rooms the player's own mind palace has, including the first one")
    public static int getRoomCount(IPlayer player){
        EntityPlayer p = toServerPlayer(player);
        return p == null ? 0 : getOwnLayout(p).getRoomCount();
    }

    @ZenMethod
    @ZenDoc("How often the walls of the player's own mind palace have been pushed out")
    public static int getWallPushes(IPlayer player){
        EntityPlayer p = toServerPlayer(player);
        return p == null ? 0 : getOwnLayout(p).getWallPushes();
    }

    @ZenMethod
    @ZenDoc("Sets how often the walls of the player's own mind palace count as pushed out, for example to allow more pushes than the config limit")
    public static void setWallPushes(IPlayer player, int wallPushes){
        EntityPlayer p = toServerPlayer(player);
        if(p != null) getOwnLayout(p).setWallPushes(wallPushes);
    }

    private static String expand(IPlayer player, MindPalaceLayout.Expansion expansion){
        EntityPlayer p = toServerPlayer(player);
        if(p == null) return MindPalaceLayout.ExpandResult.NOT_IN_MP.name().toLowerCase(Locale.ROOT);
        return MindPalaceData.get().expandAtLook(p, expansion).name().toLowerCase(Locale.ROOT);
    }

    private static MindPalaceLayout getOwnLayout(EntityPlayer player){
        return MindPalaceData.get().getForPlayer(player, true).getLayout();
    }

    private static EntityPlayer toServerPlayer(IPlayer player){
        EntityPlayer p = (EntityPlayer) player.getInternal();
        return p.world.isRemote ? null : p;
    }
}
