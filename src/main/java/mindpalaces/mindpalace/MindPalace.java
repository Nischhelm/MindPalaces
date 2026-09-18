package mindpalaces.mindpalace;

import mindpalaces.MindPalaces;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.util.SpawnFinder;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

public class MindPalace {

	public static IBlockState wallBlock = null;

	private final BlockPos mindPalacePos;
	private final int sizeX, sizeY, sizeZ;

	private Vec3d spawnPos;
	private BlockPos originPos = null;
	private int originDimension = 0;
	private int tick = 0;
	private long lastTravelWorldTick = 0;
	private boolean hasTimeLimit = true;

	public MindPalace(BlockPos mindPalacePos, int size) {
		this(mindPalacePos, size, size, size);
	}

	public MindPalace(BlockPos mindPalacePos, int sizeX, int sizeY, int sizeZ) {
		this.mindPalacePos = mindPalacePos;
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.spawnPos = new Vec3d(this.mindPalacePos.add(this.sizeX / 2, 0 , this.sizeZ / 2)).add(0.5, 0, 0.5);
	}

	public static MindPalace createFromNBT(NBTTagCompound tags) {
		MindPalace newMP;
		if(tags.hasKey(DataKeys.SIZE)) newMP = new MindPalace(readBlockPosFromNBT(tags.getCompoundTag(DataKeys.MPPOS)), tags.getInteger(DataKeys.SIZE)); //compat with MP 1.1.1 and before
		else newMP = new MindPalace(readBlockPosFromNBT(tags.getCompoundTag(DataKeys.MPPOS)), tags.getInteger(DataKeys.SIZEX), tags.getInteger(DataKeys.SIZEY), tags.getInteger(DataKeys.SIZEZ));

		if(tags.hasKey(DataKeys.ORIGPOS) && tags.hasKey(DataKeys.ORIGDIM))
			newMP.setOriginalPosition(tags.getInteger(DataKeys.ORIGDIM), readBlockPosFromNBT(tags.getCompoundTag(DataKeys.ORIGPOS)));
		if(tags.hasKey(DataKeys.SPAWNPOS))
			newMP.setSpawnPosition(readVec3dFromNBT(tags.getCompoundTag(DataKeys.SPAWNPOS)));
		if(tags.hasKey(DataKeys.HASTIMELIMIT))
			newMP.hasTimeLimit = tags.getBoolean(DataKeys.HASTIMELIMIT);
		return newMP.setTick(tags);
	}

	public NBTTagCompound writeToNBT() {
		NBTTagCompound nbt = new NBTTagCompound();

		try {
			nbt.setInteger(DataKeys.SIZEX, this.sizeX);
			nbt.setInteger(DataKeys.SIZEY, this.sizeY);
			nbt.setInteger(DataKeys.SIZEZ, this.sizeZ);
			if(this.mindPalacePos != null)
				nbt.setTag(DataKeys.MPPOS, writeBlockPosToNBT(this.mindPalacePos));
			else {
				MindPalaces.LOGGER.error("Error while writing MP to NBT! MP didn't have a position, this should really not happen.");

			}
			if(this.spawnPos != null)
				nbt.setTag(DataKeys.SPAWNPOS, writeVec3dToNBT(this.spawnPos));
			if (this.originPos != null) { //if player never visited MP, this is still null
				nbt.setTag(DataKeys.ORIGPOS, writeBlockPosToNBT(this.originPos));
				nbt.setInteger(DataKeys.ORIGDIM, this.originDimension);
				nbt.setLong(DataKeys.LASTTICK, this.lastTravelWorldTick);
				nbt.setInteger(DataKeys.TICK, this.tick);
			}
			nbt.setBoolean(DataKeys.HASTIMELIMIT, this.hasTimeLimit);
		} catch (Exception e) {
			MindPalaces.LOGGER.error("Error while writing MP to NBT!", e);
		}

		return nbt;
	}

	public static NBTTagCompound writeBlockPosToNBT(BlockPos pos){
		NBTTagCompound nbt = new NBTTagCompound();
		nbt.setInteger(DataKeys.X, pos.getX());
		nbt.setInteger(DataKeys.Y, pos.getY());
		nbt.setInteger(DataKeys.Z, pos.getZ());
		return nbt;
	}

	public static BlockPos readBlockPosFromNBT(NBTTagCompound nbt){
		return new BlockPos(nbt.getInteger(DataKeys.X), nbt.getInteger(DataKeys.Y), nbt.getInteger(DataKeys.Z));
	}

	public static NBTTagCompound writeVec3dToNBT(Vec3d pos){
		NBTTagCompound nbt = new NBTTagCompound();
		nbt.setDouble(DataKeys.X, pos.x);
		nbt.setDouble(DataKeys.Y, pos.y);
		nbt.setDouble(DataKeys.Z, pos.z);
		return nbt;
	}

	public static Vec3d readVec3dFromNBT(NBTTagCompound nbt){
		return new Vec3d(nbt.getDouble(DataKeys.X), nbt.getDouble(DataKeys.Y), nbt.getDouble(DataKeys.Z));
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
		if(mp.hasKey(DataKeys.LASTTICK)) this.lastTravelWorldTick = mp.getLong(DataKeys.LASTTICK);
		if(mp.hasKey(DataKeys.TICK)) this.tick = mp.getInteger(DataKeys.TICK); //current

		return this;
	}

	public void incrementTick(){
		this.tick += 10; //Has to match the amount of skipped ticks in MPEventHandler
	}

	public boolean isReadyToKick(){
        return this.hasTimeLimit && ConfigHandler.maxStayTicks >= 0 && this.tick > ConfigHandler.maxStayTicks;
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
			String[] parts = ConfigHandler.wallBlock.split(":");
			Block block;
			int meta = 0;

			if(parts.length >= 2) {
				block = Block.getBlockFromName(parts[0] + ":" + parts[1]);
				if(parts.length >= 3) {
					try {
						meta = Integer.parseInt(parts[2]);
					} catch (NumberFormatException e) {
						MindPalaces.LOGGER.warn("Invalid metadata in wallBlock config: {}", parts[2]);
					}
				}
			} else {
				block = Block.getBlockFromName(ConfigHandler.wallBlock);
			}

			if(block == null) block = Blocks.BEDROCK;
			wallBlock = block.getStateFromMeta(meta);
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
					if (world.getBlockState(blockPosMutable) != wallBlock)
						world.setBlockState(blockPosMutable, wallBlock);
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

	public boolean isWallBlock(BlockPos pos){
		// Check if position is on any wall face

		int minX = mindPalacePos.getX() - 1;
		int maxX = mindPalacePos.getX() + sizeX;
		if(pos.getX() == minX || pos.getX() == maxX) return true;

		int minY = mindPalacePos.getY() - 1;
		int maxY = mindPalacePos.getY() + sizeY;
		if(pos.getY() == minY || pos.getY() == maxY) return true;

		int minZ = mindPalacePos.getZ() - 1;
		int maxZ = mindPalacePos.getZ() + sizeZ;
        return pos.getZ() == minZ || pos.getZ() == maxZ;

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

	public boolean hasTimeLimit() {
		return hasTimeLimit;
	}

	public void setHasTimeLimit(boolean hasTimeLimit) {
		this.hasTimeLimit = hasTimeLimit;
		if(!MindPalaceData.isLoading)
			MindPalaceData.get().markDirty();
	}

	public enum WallAxis{
		X { @Override public Vec3i cycle(Vec3i in) {return in;} },  //XYZ
		Y { @Override public Vec3i cycle(Vec3i in) {return new Vec3i(in.getZ(), in.getX(), in.getY());} }, //ZXY
		Z { @Override public Vec3i cycle(Vec3i in) {return new Vec3i(in.getY(), in.getZ(), in.getX());} }; //YZX
		public abstract Vec3i cycle(Vec3i in);
	}
}