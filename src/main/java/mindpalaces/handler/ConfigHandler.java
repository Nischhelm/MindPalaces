package mindpalaces.handler;

import fermiumbooter.FermiumRegistryAPI;
import fermiumbooter.annotations.MixinConfig;
import mindpalaces.Tags;
import mindpalaces.mindpalace.MindPalace;
import mindpalaces.mindpalace.MindPalaceEventHandler;
import mindpalaces.mindpalace.MindPalaceLayout;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.versioning.ArtifactVersion;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;

@Config(modid = Tags.MODID)
@MixinConfig(name = Tags.MODID, classloadEarly = true)
public class ConfigHandler {
    @Config.Ignore
    public static final String CFG_VERSION = "2";

    static {
        FermiumRegistryAPI.enqueueMixin("mixins.mindpalaces.vanilla.json");
    }

    public enum WallPushMode { WHOLE_WALL, SECTION }

    @Config.Comment("Size, placement, walls and expansion of mind palaces")
    @Config.Name("Layout")
    public static final LayoutConfig layout = new LayoutConfig();

    @Config.Comment("Traveling to and from the mind palace")
    @Config.Name("Travel")
    public static final TravelConfig travel = new TravelConfig();

    @Config.Comment("What is not possible inside mind palaces")
    @Config.Name("Restrictions")
    public static final RestrictionsConfig restrictions = new RestrictionsConfig();

    @Config.Comment("Sharing mind palaces between players")
    @Config.Name("Sharing")
    public static final SharingConfig sharing = new SharingConfig();

    @Config.Comment("Compatibility with other mods")
    @Config.Name("Compat")
    public static final CompatConfig compat = new CompatConfig();

    public static class LayoutConfig {
        @Config.Comment("Where new mind palaces are placed and how far they can grow")
        @Config.Name("Placement")
        public final PlacementConfig placement = new PlacementConfig();

        @Config.Comment("Growing mind palaces by pushing walls out and adding rooms")
        @Config.Name("Expansion")
        public final ExpansionConfig expansion = new ExpansionConfig();

        @Config.Comment("Each new mind palace starts as a cube of [sizeX x sizeY x sizeZ] air blocks surrounded by bedrock. New rooms also have this size.")
        @Config.Name("Size X")
        @Config.RangeInt(min = 1)
        public int sizeX = 5;

        @Config.Name("Size Y")
        @Config.RangeInt(min = 2, max = 254)
        public int sizeY = 5;

        @Config.Name("Size Z")
        @Config.RangeInt(min = 1)
        public int sizeZ = 5;

        @Config.Comment({
                "The mind palaces walls, floor and ceiling will be made from this block.",
                "Breaking this block isn't allowed in the mind palace dimension, so rather don't use a block a player could manually place and want to remove again.",
                "Format: modid:blockname or modid:blockname:meta"
        })
        @Config.Name("Wall Block")
        public String wallBlock = "minecraft:bedrock";

        @Config.Comment({
                "MP walls started as cubes without the outer edges.",
                "This allows various ways to escape the MP, at least for one block.",
                "Set this to true to make the MP walls fill the entire cube to make this impossible."
        })
        @Config.Name("Full Cube Walls")
        public boolean fullCubes = false;

        @Config.Comment("The Mind Palace dimension will try to repair all mind palace bedrock walls every this many ticks. Increase if there's performance issues.")
        @Config.Name("Wall Repair Speed")
        @Config.RangeInt(min = 1)
        public int repairSpeed = 10;
    }

    public static class PlacementConfig {
        @Config.Comment({
                "How new mind palaces are placed. Existing mind palaces keep the mode they were created with.",
                "NEIGHBOUR: Mind palaces are lined up next to each other and can only grow up, down and sideways (away from their neighbours).",
                "FREE: Each mind palace gets its own plot and can grow in all directions until the plot border."
        })
        @Config.Name("Placement Mode")
        public MindPalaceLayout.Mode placementMode = MindPalaceLayout.Mode.NEIGHBOUR;

        @Config.Comment("In FREE placement mode, the plot of each new mind palace is this many blocks wide in X direction. Existing plots keep their size.")
        @Config.Name("Free Mode Plot Size X")
        @Config.RangeInt(min = 3)
        public int plotSizeX = 64;

        @Config.Comment("In FREE placement mode, the plot of each new mind palace is this many blocks wide in Z direction. Existing plots keep their size.")
        @Config.Name("Free Mode Plot Size Z")
        @Config.RangeInt(min = 3)
        public int plotSizeZ = 64;

        @Config.Comment("In NEIGHBOUR placement mode, new mind palaces can grow this many blocks beyond their starting room to each side. Set to -1 for no limit.")
        @Config.Name("Neighbour Mode Max Sideways Growth")
        @Config.RangeInt(min = -1)
        public int neighbourMaxGrowthX = 32;
    }

    public static class ExpansionConfig {
        @Config.Comment("Max amount of rooms a mind palace can have, including the first one. Set to -1 for no limit.")
        @Config.Name("Max Rooms")
        @Config.RangeInt(min = -1)
        public int maxRooms = 4;

        @Config.Comment("How often the walls of a mind palace can be pushed out in total. Set to -1 for no limit.")
        @Config.Name("Max Wall Pushes")
        @Config.RangeInt(min = -1)
        public int maxWallPushes = -1;

        @Config.Comment("Walls of a room can be pushed out until the room is this many times as large as the base size on that axis. Set to -1 for no limit.")
        @Config.Name("Max Room Size Multiplier")
        @Config.RangeInt(min = -1)
        public int maxRoomSizeMultiplier = 3;

        @Config.Comment({
                "What part of a wall moves out by one block when expanding a room.",
                "WHOLE_WALL: the whole wall of the room.",
                "SECTION: walls are split into sections of the base size, only the targeted section moves."
        })
        @Config.Name("Wall Push Mode")
        public WallPushMode wallPushMode = WallPushMode.WHOLE_WALL;

        @Config.Comment("Width of the tunnels between rooms. Vertical tunnels are this wide in both directions.")
        @Config.Name("Tunnel Width")
        @Config.RangeInt(min = 1)
        public int tunnelWidth = 1;

        @Config.Comment("Height of horizontal tunnels between rooms.")
        @Config.Name("Tunnel Height")
        @Config.RangeInt(min = 1)
        public int tunnelHeight = 2;

        @Config.Comment("Length of the tunnels between rooms, including the walls they go through. At 1, two rooms only have a single wall between them. At 0, new rooms are added directly onto the room without any wall in between.")
        @Config.Name("Tunnel Length")
        @Config.RangeInt(min = 0)
        public int tunnelLength = 3;
    }

    public static class TravelConfig {
        @Config.Comment("Players will only teleport to their Mind Palace when going to sleep if they hold this item in main- or offhand. To disable teleporting via sleep entirely, clear this value.")
        @Config.Name("Held Item")
        public String heldItem = "minecraft:clock";

        @Config.Comment("How many ticks the player has to be sleeping in a bed until they get teleported.")
        @Config.Name("Min Sleep Time")
        @Config.RangeInt(min = 0, max = 99)
        public int minSleepTime = 90;

        @Config.Comment("How many ticks the player cannot travel to the Mind Palace again after having traveled there last (default: one whole night, 10 minutes). Set to -1 to disable and always allow entering.")
        @Config.Name("Travel Delay")
        @Config.RangeInt(min = -1)
        public int travelDelay = 10000;

        @Config.Comment("How many ticks the player is allowed to stay inside the Mind Palace. This is meant mainly as a safety switch to prevent softlocks. Set to -1 to disable fully (use crafttweaker compat to add your own safety exit).")
        @Config.Name("Max Stay Ticks")
        @Config.RangeInt(min = -1)
        public int maxStayTicks = 12000;

        @Config.Comment("Add Dimension ids from which players are not allowed to travel to their mind palace.")
        @Config.Name("Dimension Blacklist")
        public int[] blacklistedDimensions = {};
    }

    public static class RestrictionsConfig {
        @Config.Comment("If set to true, will stop any Living Entity spawn inside Mind Palace")
        @Config.Name("Disallow Mobs")
        public boolean noMobsAllowed = true;

        @Config.Comment("If set to true, will stop any Explosions inside Mind Palace")
        @Config.Name("Disallow Explosions")
        public boolean noExplosionsAllowed = true;

        @Config.Comment("If set to true, will force players to dismouunt (from Boats etc) inside Mind Palace when being kicked or relocated.")
        @Config.Name("Disallow Mounted State")
        public boolean noMountAllowed = true;

        @Config.Comment({
                "These items can't be used inside the Mind Palace, for example because they would place an entity which gets removed immediately.",
                "Format: modid:itemname or modid:itemname:meta"
        })
        @Config.Name("Blocked Items")
        public String[] blockedItems = {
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
        public String[] blockedBlocks = {};
    }

    public static class SharingConfig {
        @Config.Comment("Allow players to share their Mind Palace with other players using /mindpalaces dream with/alone")
        @Config.Name("Allow Mind Palace Sharing")
        public boolean allowSharing = true;

        @Config.Comment({
                "Op level needed to use /mindpalaces dream (inviting, accepting, kicking, choosing whose mind palace to dream in).",
                "Dream journals work for everyone regardless. Set to 0 to allow all players to use the commands."
        })
        @Config.Name("Dream Command Op Level")
        @Config.RangeInt(min = 0, max = 4)
        public int dreamCommandOpLevel = 2;

        @Config.Comment("For small multiplayer groups, this can be used so all players share the same mind palace. Suggested to increase size of MP to 7 or 9.")
        @Config.Name("Mind Palace is globally shared")
        public boolean mpIsShared = false;
    }

    @MixinConfig(name = Tags.MODID)
    public static class CompatConfig {
        @Config.Comment("This will prevent Recurrent Complex from generating structures in the Mind Palace Dimension.")
        @Config.Name("Disable Recurrent Complex")
        @Config.RequiresMcRestart
        public boolean disableReccomplex = true;

        @Config.Comment("Will save the original position of the player when traveling to the mind palace using waystones/warp scrolls, so players can return using their bed and will be kicked normally after 10 minutes.")
        @Config.Name("Waystones Travel")
        @MixinConfig.MixinToggle(mixinJson = "mixins.mindpalaces.waystones.json", defaultValue = true)
        @MixinConfig.CompatHandling(modid = "waystones", desired = true, warnIngame = false, reason = "Waystones compat handling needs Waystones to work")
        @Config.RequiresMcRestart
        @SuppressWarnings("unused")
        public boolean waystonesCompat = true;

        @Config.Comment("Traveling to MP using waystones will not give a timelimit if this setting is enabled.")
        @Config.Name("Waystones Travel - No Time Limit")
        public boolean waystonesCompatEndless = false;

        @Config.Comment("Traveling to/from MP will not increase evolution points if this is enabled")
        @Config.Name("SRP no sleep points")
        @MixinConfig.MixinToggle(mixinJson = "mixins.mindpalaces.srp.json", defaultValue = true)
        @MixinConfig.CompatHandling(modid = "srparasites", desired = true, warnIngame = false, reason = "SRP compat handling needs SRP to work")
        @Config.RequiresMcRestart
        @SuppressWarnings("unused")
        public boolean srpCompat = true;

        @Config.Comment("Comforts' Well-Rested setting will not stop players from sleeping in their mind palace bed to leave")
        @Config.Name("Comforts ignore Well-Rested")
        @MixinConfig.MixinToggle(mixinJson = "mixins.mindpalaces.comforts.json", defaultValue = true)
        @MixinConfig.CompatHandling(modid = "comforts", desired = true, warnIngame = false, reason = "Comforts compat handling needs Comforts to work")
        @Config.RequiresMcRestart
        @SuppressWarnings("unused")
        public boolean comfortsCompat = true;

        @Config.Comment("Bloodmoons will not stop players from sleeping in their mind palace bed to leave")
        @Config.Name("Bloodmoon allow leaving")
        @MixinConfig.MixinToggle(mixinJson = "mixins.mindpalaces.bloodmoon.json", defaultValue = true)
        @MixinConfig.CompatHandling(modid = "bloodmoon", desired = true, warnIngame = false, reason = "Bloodmoon compat handling needs Bloodmoon to work")
        @Config.RequiresMcRestart
        @SuppressWarnings("unused")
        public boolean bloodmoonCompat = true;
    }

    public static void migrate(Configuration config, @Nullable ArtifactVersion fileVersion) {
        if (ConfigMigrator.isOlderThan(fileVersion, "2")) {
            ConfigMigrator.moveProperties(config, "general", "general.layout", "Size X", "Size Y", "Size Z", "Wall Block", "Full Cube Walls", "Wall Repair Speed");
            ConfigMigrator.moveProperties(config, "general", "general.travel", "Held Item", "Min Sleep Time", "Travel Delay", "Max Stay Ticks", "Dimension Blacklist");
            ConfigMigrator.moveProperties(config, "general", "general.restrictions", "Disallow Mobs", "Disallow Explosions", "Disallow Mounted State");
            ConfigMigrator.moveProperty(config, "general", "Allow Mind Palace Sharing", "general.sharing");
            ConfigMigrator.moveProperty(config, "general", "Mind Palace is shared", "general.sharing", "Mind Palace is globally shared");
            for (String name : new String[]{"Disable Recurrent Complex", "Waystones Travel", "Waystones Travel - No Time Limit", "SRP no sleep points"})
                ConfigMigrator.moveProperty(config, "general", "Compat - " + name, "general.compat", name);
        }
    }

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
