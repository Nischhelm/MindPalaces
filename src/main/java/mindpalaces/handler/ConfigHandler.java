package mindpalaces.handler;

import fermiumbooter.FermiumRegistryAPI;
import fermiumbooter.annotations.MixinConfig;
import mindpalaces.Tags;
import mindpalaces.mindpalace.MindPalace;
import mindpalaces.mindpalace.MindPalaceEventHandler;
import mindpalaces.mindpalace.MindPalaceLayout;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Config(modid = Tags.MODID)
@MixinConfig(name = Tags.MODID, classloadEarly = true)
public class ConfigHandler {
    static {
        FermiumRegistryAPI.enqueueMixin("mixins.mindpalaces.vanilla.json");
    }

    @Config.Comment("Each new mind palace starts as a cube of [sizeX x sizeY x sizeZ] air blocks surrounded by bedrock. New rooms also have this size.")
    @Config.Name("Size X")
    @Config.RangeInt(min = 1)
    public static int sizeX = 5;

    @Config.Name("Size Y")
    @Config.RangeInt(min = 2, max = 254)
    public static int sizeY = 5;

    @Config.Name("Size Z")
    @Config.RangeInt(min = 1)
    public static int sizeZ = 5;

    @Config.Comment({
            "How new mind palaces are placed. Existing mind palaces keep the mode they were created with.",
            "NEIGHBOUR: Mind palaces are lined up next to each other and can only grow up, down and sideways (away from their neighbours).",
            "FREE: Each mind palace gets its own plot and can grow in all directions until the plot border."
    })
    @Config.Name("Placement Mode")
    public static MindPalaceLayout.Mode placementMode = MindPalaceLayout.Mode.NEIGHBOUR;

    @Config.Comment("In FREE placement mode, the plot of each new mind palace is this many blocks wide in X direction. Existing plots keep their size.")
    @Config.Name("Free Mode Plot Size X")
    @Config.RangeInt(min = 3)
    public static int plotSizeX = 64;

    @Config.Comment("In FREE placement mode, the plot of each new mind palace is this many blocks wide in Z direction. Existing plots keep their size.")
    @Config.Name("Free Mode Plot Size Z")
    @Config.RangeInt(min = 3)
    public static int plotSizeZ = 64;

    @Config.Comment("In NEIGHBOUR placement mode, new mind palaces can grow this many blocks beyond their starting room to each side. Set to -1 for no limit.")
    @Config.Name("Neighbour Mode Max Sideways Growth")
    @Config.RangeInt(min = -1)
    public static int neighbourMaxGrowthX = 32;

    @Config.Comment("Max amount of rooms a mind palace can have, including the first one. Set to -1 for no limit.")
    @Config.Name("Max Rooms")
    @Config.RangeInt(min = -1)
    public static int maxRooms = 4;

    @Config.Comment("How often the walls of a mind palace can be pushed out in total. Set to -1 for no limit.")
    @Config.Name("Max Wall Pushes")
    @Config.RangeInt(min = -1)
    public static int maxWallPushes = -1;

    @Config.Comment("Walls of a room can be pushed out until the room is this many times as large as the base size on that axis. Set to -1 for no limit.")
    @Config.Name("Max Room Size Multiplier")
    @Config.RangeInt(min = -1)
    public static int maxRoomSizeMultiplier = 3;

    public enum WallPushMode { WHOLE_WALL, SECTION }

    @Config.Comment({
            "What part of a wall moves out by one block when expanding a room.",
            "WHOLE_WALL: the whole wall of the room.",
            "SECTION: walls are split into sections of the base size, only the targeted section moves."
    })
    @Config.Name("Wall Push Mode")
    public static WallPushMode wallPushMode = WallPushMode.WHOLE_WALL;

    @Config.Comment("Width of the tunnels between rooms. Vertical tunnels are this wide in both directions.")
    @Config.Name("Tunnel Width")
    @Config.RangeInt(min = 1)
    public static int tunnelWidth = 1;

    @Config.Comment("Height of horizontal tunnels between rooms.")
    @Config.Name("Tunnel Height")
    @Config.RangeInt(min = 1)
    public static int tunnelHeight = 2;

    @Config.Comment("Length of the tunnels between rooms, including the walls they go through. At 1, two rooms only have a single wall between them. At 0, new rooms are added directly onto the room without any wall in between.")
    @Config.Name("Tunnel Length")
    @Config.RangeInt(min = 0)
    public static int tunnelLength = 3;

    @Config.Comment({
            "MP walls started as cubes without the outer edges.",
            "This allows various ways to escape the MP, at least for one block.",
            "Set this to true to make the MP walls fill the entire cube to make this impossible."
    })
    @Config.Name("Full Cube Walls")
    public static boolean fullCubes = false;

    @Config.Comment("If set to true, will stop any Living Entity spawn inside Mind Palace")
    @Config.Name("Disallow Mobs")
    public static boolean noMobsAllowed = true;

    @Config.Comment({
            "These items can't be used inside the Mind Palace, for example because they would place an entity which gets removed immediately.",
            "Format: modid:itemname or modid:itemname:meta"
    })
    @Config.Name("Blocked Items")
    public static String[] blockedItems = {
            "minecraft:spawn_egg",
            "quark:diamond_heart",
            "iceandfire:dragon_skull",
            "iceandfire:hippogryph_skull",
            "iceandfire:cyclops_skull",
            "iceandfire:cockatrice_skull",
            "iceandfire:stymphalian_skull",
            "iceandfire:troll_skull",
            "iceandfire:amphithere_skull",
            "iceandfire:seaserpent_skull",
            "iceandfire:hydra_skull",
            "lycanitesmobs:halloweentreat",
            "lycanitesmobs:wintergift",
            "lycanitesmobs:wintergiftlarge"
    };

    @Config.Comment({
            "These blocks can't be right-clicked inside the Mind Palace.",
            "Format: modid:blockname or modid:blockname:meta"
    })
    @Config.Name("Blocked Blocks")
    public static String[] blockedBlocks = {};

    @Config.Comment("If set to true, will stop any Explosions inside Mind Palace")
    @Config.Name("Disallow Explosions")
    public static boolean noExplosionsAllowed = true;

    @Config.Comment("If set to true, will force players to dismouunt (from Boats etc) inside Mind Palace when being kicked or relocated.")
    @Config.Name("Disallow Mounted State")
    public static boolean noMountAllowed = true;

    @Config.Comment("The Mind Palace dimension will try to repair all mind palace bedrock walls every this many ticks. Increase if there's performance issues.")
    @Config.Name("Wall Repair Speed")
    @Config.RangeInt(min = 1)
    public static int repairSpeed = 10;

    @Config.Comment("How many ticks the player has to be sleeping in a bed until they get teleported.")
    @Config.Name("Min Sleep Time")
    @Config.RangeInt(min = 0, max = 99)
    public static int minSleepTime = 90;

    @Config.Comment("How many ticks the player cannot travel to the Mind Palace again after having traveled there last (default: one whole night, 10 minutes). Set to -1 to disable and always allow entering.")
    @Config.Name("Travel Delay")
    @Config.RangeInt(min = -1)
    public static int travelDelay = 10000;

    @Config.Comment("How many ticks the player is allowed to stay inside the Mind Palace. This is meant mainly as a safety switch to prevent softlocks. Set to -1 to disable fully (use crafttweaker compat to add your own safety exit).")
    @Config.Name("Max Stay Ticks")
    @Config.RangeInt(min = -1)
    public static int maxStayTicks = 12000;

    @Config.Comment("For small multiplayer groups, this can be used so all players share the same mind palace. Suggested to increase size of MP to 7 or 9.")
    @Config.Name("Mind Palace is shared")
    public static boolean mpIsShared = false;

    @Config.Comment("Add Dimension ids from which players are not allowed to travel to their mind palace.")
    @Config.Name("Dimension Blacklist")
    public static int[] blacklistedDimensions = {};

    @Config.Comment("Players will only teleport to their Mind Palace when going to sleep if they hold this item in main- or offhand. To disable teleporting via sleep entirely, clear this value.")
    @Config.Name("Held Item")
    public static String heldItem = "minecraft:clock";

    @Config.Comment({
            "The mind palaces walls, floor and ceiling will be made from this block.",
            "Breaking this block isn't allowed in the mind palace dimension, so rather don't use a block a player could manually place and want to remove again.",
            "Format: modid:blockname or modid:blockname:meta"
    })
    @Config.Name("Wall Block")
    public static String wallBlock = "minecraft:bedrock";

    @Config.Comment("This will prevent Recurrent Complex from generating structures in the Mind Palace Dimension.")
    @Config.Name("Compat - Disable Recurrent Complex")
    @Config.RequiresMcRestart
    public static boolean disableReccomplex = true;

    @Config.Comment("Will save the original position of the player when traveling to the mind palace using waystones/warp scrolls, so players can return using their bed and will be kicked normally after 10 minutes.")
    @Config.Name("Compat - Waystones Travel")
    @MixinConfig.MixinToggle(mixinJson = "mixins.mindpalaces.waystones.json", defaultValue = true)
    @MixinConfig.CompatHandling(modid = "waystones", desired = true, warnIngame = false, reason = "Waystones compat handling needs Waystones to work")
    @Config.RequiresMcRestart
    @SuppressWarnings("unused")
    public static boolean waystonesCompat = true;

    @Config.Comment("Traveling to MP using waystones will not give a timelimit if this setting is enabled.")
    @Config.Name("Compat - Waystones Travel - No Time Limit")
    public static boolean waystonesCompatEndless = false;

    @Config.Comment("Traveling to/from MP will not increase evolution points if this is enabled")
    @Config.Name("Compat - SRP no sleep points")
    @MixinConfig.MixinToggle(mixinJson = "mixins.mindpalaces.srp.json", defaultValue = true)
    @MixinConfig.CompatHandling(modid = "srparasites", desired = true, warnIngame = false, reason = "SRP compat handling needs SRP to work")
    @Config.RequiresMcRestart
    @SuppressWarnings("unused")
    public static boolean srpCompat = true;

    @Config.Comment("Comforts' Well-Rested setting will not stop players from sleeping in their mind palace bed to leave")
    @Config.Name("Compat - Comforts ignore Well-Rested")
    @MixinConfig.MixinToggle(mixinJson = "mixins.mindpalaces.comforts.json", defaultValue = true)
    @MixinConfig.CompatHandling(modid = "comforts", desired = true, warnIngame = false, reason = "Comforts compat handling needs Comforts to work")
    @Config.RequiresMcRestart
    @SuppressWarnings("unused")
    public static boolean comfortsCompat = true;

    @Config.Comment("Bloodmoons will not stop players from sleeping in their mind palace bed to leave")
    @Config.Name("Compat - Bloodmoon allow leaving")
    @MixinConfig.MixinToggle(mixinJson = "mixins.mindpalaces.bloodmoon.json", defaultValue = true)
    @MixinConfig.CompatHandling(modid = "bloodmoon", desired = true, warnIngame = false, reason = "Bloodmoon compat handling needs Bloodmoon to work")
    @Config.RequiresMcRestart
    @SuppressWarnings("unused")
    public static boolean bloodmoonCompat = true;

    @Config.Comment("Allow players to share their Mind Palace with other players using /mindpalaces dream with/alone")
    @Config.Name("Allow Mind Palace Sharing")
    public static boolean allowSharing = true;

    @Mod.EventBusSubscriber(modid = Tags.MODID)
    @SuppressWarnings("unused")
    private static class EventHandler {
        @SubscribeEvent
        @SideOnly(Side.CLIENT)
        public static void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
            if(event.getModID().equals(Tags.MODID)) {
                ConfigManager.sync(Tags.MODID, Config.Type.INSTANCE);
                MindPalace.resetWallBlock();
                MPTeleporter.TeleportHandler.travelItem = null;
                MindPalaceEventHandler.blockedItems = null;
                MindPalaceEventHandler.blockedBlocks = null;
            }
        }
    }
}
