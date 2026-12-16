package mindpalaces;

import mindpalaces.compat.ReccomplexCompat;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.handler.ConfigMigrator;
import mindpalaces.network.CommandMindPalace;
import mindpalaces.world.MPBiomeHandler;
import mindpalaces.world.MPWorldProvider;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;

@Mod(
		modid = Tags.MODID,
		name = Tags.NAME,
		version = Tags.VERSION,
		dependencies = "required-after:fermiumbooter@[1.6.4,)"
)
public class MindPalaces {

	public static final int DIMENSION_ID = 44;

	public MindPalaces() {
		ConfigMigrator.migrateAnnotationConfig(Tags.MODID, ConfigHandler.CFG_VERSION, ConfigHandler::migrate);
	}
	
	@Mod.EventHandler
	public void init(FMLInitializationEvent event) {
		DimensionType.register("MindPalace Dimension", "_mindpalace", DIMENSION_ID, MPWorldProvider.class, false);
		DimensionManager.registerDimension(DIMENSION_ID, DimensionType.getById(DIMENSION_ID));
		
		MPBiomeHandler.init();

		if(ConfigHandler.compat.disableReccomplex && Loader.isModLoaded("reccomplex")) MinecraftForge.EVENT_BUS.register(ReccomplexCompat.class);
	}

	@Mod.EventHandler
	public void serverInit(FMLServerStartingEvent event) {
		event.registerServerCommand(new CommandMindPalace());
	}

	public static World getWorld(int dimension){
		return FMLCommonHandler.instance().getMinecraftServerInstance().getServer().getWorld(dimension);
	}

	public static World getOverworld(){
		return getWorld(0);
	}

	public static World getMPWorld(){
		return getWorld(DIMENSION_ID);
	}
}