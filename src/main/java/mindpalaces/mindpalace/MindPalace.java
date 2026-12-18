package mindpalaces.mindpalace;

import mindpalaces.MindPalaces;
import mindpalaces.Tags;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.util.SpawnFinder;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import javax.annotation.Nullable;

/** A player's mind palace: their own layout (unless mind palaces are shared) and the state of their travels */
public class MindPalace {

	private static IBlockState wallBlock = null;

	@Nullable private MindPalaceLayout layout;

	private Vec3d lastPos = null;
	private BlockPos originPos = null;
	private int originDimension = 0;
	private int tick = 0;
	private long lastTravelWorldTick = 0;
	private boolean hasTimeLimit = true;

	public MindPalace(@Nullable MindPalaceLayout layout) {
		this.layout = layout;
	}

	public static MindPalace createFromNBT(NBTTagCompound tags, boolean legacy) {
		MindPalaceLayout layout = null;
		if(legacy) {
			BlockPos pos = readBlockPosFromNBT(tags.getCompoundTag(DataKeys.MPPOS));
			Vec3d spawnPos = tags.hasKey(DataKeys.SPAWNPOS) ? readVec3dFromNBT(tags.getCompoundTag(DataKeys.SPAWNPOS)) : null;
			if(tags.hasKey(DataKeys.SIZE)) { //compat with MP 1.1.1 and before
				int size = tags.getInteger(DataKeys.SIZE);
				layout = MindPalaceLayout.fromLegacy(pos, size, size, size, spawnPos);
			}
			else layout = MindPalaceLayout.fromLegacy(pos, tags.getInteger(DataKeys.SIZEX), tags.getInteger(DataKeys.SIZEY), tags.getInteger(DataKeys.SIZEZ), spawnPos);
		}
		else if(tags.hasKey(DataKeys.LAYOUT))
			layout = MindPalaceLayout.readFromNBT(tags.getCompoundTag(DataKeys.LAYOUT));

		MindPalace newMP = new MindPalace(layout);
		if(tags.hasKey(DataKeys.ORIGPOS) && tags.hasKey(DataKeys.ORIGDIM))
			newMP.setOriginalPosition(tags.getInteger(DataKeys.ORIGDIM), readBlockPosFromNBT(tags.getCompoundTag(DataKeys.ORIGPOS)));
		if(tags.hasKey(DataKeys.HASTIMELIMIT))
			newMP.hasTimeLimit = tags.getBoolean(DataKeys.HASTIMELIMIT);
		if(tags.hasKey(DataKeys.LASTPOS))
			newMP.lastPos = readVec3dFromNBT(tags.getCompoundTag(DataKeys.LASTPOS));
		return newMP.setTick(tags);
	}

	public NBTTagCompound writeToNBT() {
		NBTTagCompound nbt = new NBTTagCompound();

		try {
			if(this.layout != null)
				nbt.setTag(DataKeys.LAYOUT, this.layout.writeToNBT());
			if(this.lastPos != null)
				nbt.setTag(DataKeys.LASTPOS, writeVec3dToNBT(this.lastPos));
			if (this.originPos != null) { //if player never visited MP, this is still null
				nbt.setTag(DataKeys.ORIGPOS, writeBlockPosToNBT(this.originPos));
				nbt.setInteger(DataKeys.ORIGDIM, this.originDimension);
				nbt.setLong(DataKeys.LASTTICK, this.lastTravelWorldTick);
				nbt.setInteger(DataKeys.TICK, this.tick);
			}
			nbt.setBoolean(DataKeys.HASTIMELIMIT, this.hasTimeLimit);
		} catch (Exception e) {
			Tags.LOGGER.error("Error while writing MP to NBT!", e);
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

	/** The layout this player uses as host, which is the shared one if mind palaces are shared */
	public MindPalaceLayout getLayout() {
		MindPalaceData data = MindPalaceData.get();
		if(ConfigHandler.sharing.mpIsShared) return data.getSharedLayout();
		if(this.layout == null) {
			this.layout = data.createLayout();
			data.markDirty();
		}
		return this.layout;
	}

	@Nullable
	public MindPalaceLayout getPersonalLayout() {
		return this.layout;
	}

	public void setPersonalLayout(MindPalaceLayout layout) {
		this.layout = layout;
	}

	public void removePersonalLayout() {
		this.layout = null;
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
        return this.hasTimeLimit && ConfigHandler.travel.maxStayTicks >= 0 && this.tick > ConfigHandler.travel.maxStayTicks;
    }

	public boolean isReadyToEnter(long currentWorldTick){
        return ConfigHandler.travel.travelDelay < 0 || currentWorldTick > this.lastTravelWorldTick + ConfigHandler.travel.travelDelay;
    }

	/** Lets the player enter again right away, even if the world time went back */
	public void unlockTravel() {
		this.lastTravelWorldTick = Long.MIN_VALUE / 2;
		MindPalaceData.get().markDirty();
	}

	public void resetTick(long worldTime) {
		this.tick = 0;
		this.lastTravelWorldTick = worldTime;
	}

	public static IBlockState getWallBlock() {
		if(wallBlock == null){
			String[] parts = ConfigHandler.layout.wallBlock.split(":");
			Block block;
			int meta = 0;

			if(parts.length >= 2) {
				block = Block.getBlockFromName(parts[0] + ":" + parts[1]);
				if(parts.length >= 3) {
					try {
						meta = Integer.parseInt(parts[2]);
					} catch (NumberFormatException e) {
						Tags.LOGGER.warn("Invalid metadata in wallBlock config: {}", parts[2]);
					}
				}
			} else {
				block = Block.getBlockFromName(ConfigHandler.layout.wallBlock);
			}

			if(block == null) block = Blocks.BEDROCK;
			wallBlock = block.getStateFromMeta(meta);
		}
		return wallBlock;
	}

	public static void resetWallBlock() {
		wallBlock = null;
	}

	public void generateMindPalace() {
		getLayout().generate();
	}

	public boolean positionIsInMindPalace(BlockPos pos){
		return getLayout().positionIsInMindPalace(pos);
	}

	public boolean isWallBlock(BlockPos pos){
		return getLayout().isWallBlock(pos);
	}

	/** Where this player last stood in the given mind palace, or its default spawn if that's not possible */
	public Vec3d getSpawnPos(MindPalaceLayout target) {
		if(this.lastPos != null) {
			BlockPos pos = new BlockPos(this.lastPos);
			if(target.positionIsInMindPalace(pos) && SpawnFinder.isValidSpawnPos(MindPalaces.getMPWorld(), pos))
				return this.lastPos;
		}
		return target.getDefaultSpawnPos();
	}

	public void setLastPos(Vec3d lastPos) {
		if(lastPos.equals(this.lastPos)) return;
		this.lastPos = lastPos;
		MindPalaceData.get().markDirty();
	}

	public int getTicks() {
		return tick;
	}

	public boolean hasTimeLimit() {
		return hasTimeLimit;
	}

	public void setHasTimeLimit(boolean hasTimeLimit) {
		this.hasTimeLimit = hasTimeLimit;
		if(!MindPalaceData.isLoading)
			MindPalaceData.get().markDirty();
	}
}
