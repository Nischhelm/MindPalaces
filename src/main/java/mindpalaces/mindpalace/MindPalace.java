package mindpalaces.mindpalace;

import mindpalaces.MindPalaces;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.util.SpawnFinder;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

public class MindPalace {

	public static Block wallBlock = null;

	private final BlockPos mindPalacePos;
	private final int sizeX, sizeY, sizeZ;

	private Vec3d spawnPos;
	private BlockPos originPos = null;
	private int originDimension = 0;
	private int tick = 0;
	private long lastTravelWorldTick = 0;

	public MindPalace(BlockPos mindPalacePos, int size) {
		this(mindPalacePos, size, size, size);
	}

	public MindPalace(BlockPos mindPalacePos, int sizeX, int sizeY, int sizeZ) {
		this.mindPalacePos = mindPalacePos;
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.spawnPos = new Vec3d(this.mindPalacePos.add(this.sizeX / 2, 0 , this.sizeZ / 2)).add(0.7, 0, 0.7);
	}

	public static MindPalace createFromNBT(NBTTagCompound tags) {
		MindPalace newMP;
		if(tags.hasKey("size")) newMP = new MindPalace(readBlockPosFromNBT(tags.getCompoundTag("mpPos")), tags.getInteger("size")); //compat with MP 1.1.1 and before
		else newMP = new MindPalace(readBlockPosFromNBT(tags.getCompoundTag("mpPos")), tags.getInteger("sizeX"), tags.getInteger("sizeY"), tags.getInteger("sizeZ"));

		if(tags.hasKey("originPos") && tags.hasKey("origDim"))
			newMP.setOriginalPosition(tags.getInteger("origDim"), readBlockPosFromNBT(tags.getCompoundTag("origPos")));
		if(tags.hasKey("spawnPos"))
			newMP.setSpawnPosition(readVec3dFromNBT(tags.getCompoundTag("spawnPos")));
		return newMP.setTick(tags);
	}

	public NBTTagCompound writeToNBT() {
		NBTTagCompound nbt = new NBTTagCompound();

		try {
			nbt.setInteger("sizeX", this.sizeX);
			nbt.setInteger("sizeY", this.sizeY);
			nbt.setInteger("sizeZ", this.sizeZ);
			if(this.mindPalacePos != null)
				nbt.setTag("mpPos", writeBlockPosToNBT(this.mindPalacePos));
			else {
				MindPalaces.LOGGER.error("Error while writing MP to NBT! MP didn't have a position, this should really not happen.");

			}
			if(this.spawnPos != null)
				nbt.setTag("spawnPos", writeVec3dToNBT(this.spawnPos));
			if (this.originPos != null) { //if player never visited MP, this is still null
				nbt.setTag("origPos", writeBlockPosToNBT(this.originPos));
				nbt.setInteger("origDim", this.originDimension);
				nbt.setLong("lastTravelWorldTick", this.lastTravelWorldTick);
				nbt.setInteger("tick", this.tick);
			}
		} catch (Exception e) {
			MindPalaces.LOGGER.error("Error while writing MP to NBT!", e);
		}

		return nbt;
	}

	public static NBTTagCompound writeBlockPosToNBT(BlockPos pos){
		NBTTagCompound nbt = new NBTTagCompound();
		nbt.setInteger("x", pos.getX());
		nbt.setInteger("y", pos.getY());
		nbt.setInteger("z", pos.getZ());
		return nbt;
	}

	public static BlockPos readBlockPosFromNBT(NBTTagCompound nbt){
		return new BlockPos(nbt.getInteger("x"), nbt.getInteger("y"), nbt.getInteger("z"));
	}

	public static NBTTagCompound writeVec3dToNBT(Vec3d pos){
		NBTTagCompound nbt = new NBTTagCompound();
		nbt.setDouble("x", pos.x);
		nbt.setDouble("y", pos.y);
		nbt.setDouble("z", pos.z);
		return nbt;
	}

	public static Vec3d readVec3dFromNBT(NBTTagCompound nbt){
		return new Vec3d(nbt.getDouble("x"), nbt.getDouble("y"), nbt.getDouble("z"));
	}

	public MindPalace setOriginalPosition(int dimension, BlockPos position) {
		this.originDimension = dimension;
		this.originPos = position;
		if(!MindPalaceData.isLoading)
			MindPalaceData.get().markDirty();
		return this;
	}

	public int getOriginalDimension(){
		return this.originDimension;
	}

	public BlockPos getOriginalPosition() {
		return originPos;
	}

	public MindPalace setTick(NBTTagCompound mp) {
		if(mp.hasKey("lastTravelWorldTick")) this.lastTravelWorldTick = mp.getLong("lastTravelWorldTick");
		if(mp.hasKey("tick")) this.tick = mp.getInteger("tick"); //current

		return this;
	}

	public void incrementTick(){
		this.tick += 10; //Has to match the amount of skipped ticks in MPEventHandler
	}

	public boolean isReadyToKick(){
        return ConfigHandler.maxStayTicks >= 0 && this.tick > ConfigHandler.maxStayTicks;
    }

	public boolean isReadyToEnter(long currentWorldTick){
        return ConfigHandler.travelDelay < 0 || currentWorldTick > this.lastTravelWorldTick + ConfigHandler.travelDelay;
    }

	public void resetTick(long worldTime) {
		this.tick = 0;
		this.lastTravelWorldTick = worldTime;
	}

	private MindPalace setSpawnPosition(Vec3d spawnPos) {
		this.spawnPos = spawnPos;
		return this;
	}

	public void generateMindPalace() {
		World world = MindPalaces.getMPWorld();

		if(wallBlock == null){
			wallBlock = Block.getBlockFromName(ConfigHandler.wallBlock);
			if(wallBlock == null) wallBlock = Blocks.BEDROCK;
		}

		Vec3i sizeV = new Vec3i(this.sizeX, this.sizeY, this.sizeZ);
		int fullCubeShift = ConfigHandler.fullCubes ? 1 : 0;

		for(int side = 0; side <= 1; side++) { //each axis has two faces
			int shift = 2 * side - 1; //shifting the walls one out (+1/-1)
			//diagonal corners of each face (-- and ++)
			for (WallAxis axis : WallAxis.values()) {
				Vec3i sizeC = axis.cycle(axis.cycle(sizeV)); //double cycle = uncycle
				int mainAxisValue = side * (sizeC.getX() - 1) + shift;
				Vec3i corner1 = new Vec3i(mainAxisValue, -fullCubeShift, -fullCubeShift);
				Vec3i corner2 = new Vec3i(mainAxisValue, sizeC.getY() - 1 + fullCubeShift, sizeC.getZ() - 1 + fullCubeShift);

				for (BlockPos.MutableBlockPos blockPosMutable : BlockPos.getAllInBoxMutable(mindPalacePos.add(axis.cycle(corner1)), mindPalacePos.add(axis.cycle(corner2))))
					if (world.getBlockState(blockPosMutable).getBlock() != wallBlock)
						world.setBlockState(blockPosMutable, wallBlock.getDefaultState());
			}
		}
	}

	public boolean positionIsInMindPalace(BlockPos pos){
		boolean xCorrect = pos.getX() >= mindPalacePos.getX() && pos.getX() <= mindPalacePos.getX() + sizeX;
		if(!xCorrect) return false;
		boolean yCorrect = pos.getY() >= mindPalacePos.getY() && pos.getY() <= mindPalacePos.getY() + sizeY;
		if(!yCorrect) return false;
		return pos.getZ() >= mindPalacePos.getZ() && pos.getZ() <= mindPalacePos.getZ() + sizeZ; //adjusted for head
	}

	public Vec3d getSpawnPos() {
		World world = MindPalaces.getMPWorld();

		// If we already have a valid spawn pos, don't worry about it
		if(SpawnFinder.isValidSpawnPos(world, new BlockPos(this.spawnPos))) return this.spawnPos;

		this.spawnPos = new Vec3d(SpawnFinder.findMPSpawn(world, this.mindPalacePos.add(this.sizeX / 2, 0 , this.sizeZ / 2), this)).add(0.5, 0.0, 0.5);
		return this.spawnPos;
	}

	public int getTicks() {
		return tick;
	}

	public int getSizeX() {
		return sizeX;
	}

	public int getSizeY() {
		return sizeY;
	}

	public int getSizeZ() {
		return sizeZ;
	}

	public enum WallAxis{
		X { @Override public Vec3i cycle(Vec3i in) {return in;} },  //XYZ
		Y { @Override public Vec3i cycle(Vec3i in) {return new Vec3i(in.getZ(), in.getX(), in.getY());} }, //ZXY
		Z { @Override public Vec3i cycle(Vec3i in) {return new Vec3i(in.getY(), in.getZ(), in.getX());} }; //YZX
		public abstract Vec3i cycle(Vec3i in);
	}
}