package mindpalaces.mindpalace;

import mindpalaces.MindPalaces;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.util.SpawnFinder;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The blocks a mind palace consists of: rooms connected by tunnels, all surrounded by walls.
 * Each room is a list of interior boxes, the first one being the room it started as, the others pushed out wall sections.
 * All walls have to stay inside the claim, which is the space this mind palace may grow into.
 */
public class MindPalaceLayout {
	public enum Mode { NEIGHBOUR, FREE }
	public enum Expansion { WALL, ROOM }
	public enum ExpandResult {
		SUCCESS, NOT_IN_MP, NOT_OWNER, NOT_A_WALL, NO_SPACE, BLOCKED, TOO_MANY_ROOMS, TOO_MANY_WALL_PUSHES, ROOM_TOO_LARGE;

		public String getTranslationKey() {
			return "mindpalaces.expand." + name().toLowerCase(Locale.ROOT);
		}
	}

	private static final int UNLIMITED = 30_000_000;

	private final Mode mode;
	private final int baseX, baseY, baseZ;
	private final Box claim;
	private final List<List<Box>> rooms = new ArrayList<>();
	private final List<Box> tunnels = new ArrayList<>();
	private int wallPushes = 0;
	private Vec3d spawnPos = null;

	private Set<BlockPos> walls = null;
	private boolean wallsFullCubes;

	private MindPalaceLayout(Mode mode, int baseX, int baseY, int baseZ, Box claim) {
		this.mode = mode;
		this.baseX = baseX;
		this.baseY = baseY;
		this.baseZ = baseZ;
		this.claim = claim;
	}

	private MindPalaceLayout withFirstRoom(Box room) {
		List<Box> boxes = new ArrayList<>();
		boxes.add(room);
		this.rooms.add(boxes);
		return this;
	}

	/** Creates a new layout of the given mode whose claim starts at the given z */
	public static MindPalaceLayout create(Mode mode, int startZ) {
		int sizeX = ConfigHandler.layout.sizeX, sizeY = ConfigHandler.layout.sizeY, sizeZ = ConfigHandler.layout.sizeZ;
		int minY = (256 - sizeY) / 2;

		if (mode == Mode.FREE) {
			int plotX = Math.max(ConfigHandler.layout.placement.plotSizeX, sizeX + 2);
			int plotZ = Math.max(ConfigHandler.layout.placement.plotSizeZ, sizeZ + 2);
			Box plot = new Box(-plotX / 2, 0, startZ, -plotX / 2 + plotX - 1, 255, startZ + plotZ - 1);
			Box room = Box.ofSize(plot.minX + (plotX - sizeX) / 2, minY, plot.minZ + (plotZ - sizeZ) / 2, sizeX, sizeY, sizeZ);
			return new MindPalaceLayout(mode, sizeX, sizeY, sizeZ, plot).withFirstRoom(room);
		}

		Box room = Box.ofSize(-sizeX / 2, minY, startZ + 1, sizeX, sizeY, sizeZ);
		return new MindPalaceLayout(Mode.NEIGHBOUR, sizeX, sizeY, sizeZ, neighbourClaim(room)).withFirstRoom(room);
	}

	/** Mind palaces from before layouts existed are a single room which behaves like one in neighbour mode */
	public static MindPalaceLayout fromLegacy(BlockPos pos, int sizeX, int sizeY, int sizeZ, @Nullable Vec3d spawnPos) {
		Box room = Box.ofSize(pos.getX(), pos.getY(), pos.getZ(), sizeX, sizeY, sizeZ);
		MindPalaceLayout layout = new MindPalaceLayout(Mode.NEIGHBOUR, sizeX, sizeY, sizeZ, neighbourClaim(room)).withFirstRoom(room);
		layout.spawnPos = spawnPos;
		return layout;
	}

	/** Neighbours are along z, so neighbour mode mind palaces can only grow along x and y */
	private static Box neighbourClaim(Box room) {
		int cap = ConfigHandler.layout.placement.neighbourMaxGrowthX < 0 ? UNLIMITED : ConfigHandler.layout.placement.neighbourMaxGrowthX;
		return new Box(room.minX - 1 - cap, 0, room.minZ - 1, room.maxX + 1 + cap, 255, room.maxZ + 1);
	}

	// ---------------- NBT ----------------

	public NBTTagCompound writeToNBT() {
		NBTTagCompound nbt = new NBTTagCompound();
		nbt.setString(DataKeys.MODE, mode.name());
		nbt.setIntArray(DataKeys.BASE_SIZE, new int[]{baseX, baseY, baseZ});
		nbt.setTag(DataKeys.CLAIM, claim.toNBT());

		NBTTagList roomList = new NBTTagList();
		for (List<Box> room : rooms) {
			NBTTagList boxList = new NBTTagList();
			for (Box box : room) boxList.appendTag(box.toNBT());
			roomList.appendTag(boxList);
		}
		nbt.setTag(DataKeys.ROOMS, roomList);

		NBTTagList tunnelList = new NBTTagList();
		for (Box tunnel : tunnels) tunnelList.appendTag(tunnel.toNBT());
		nbt.setTag(DataKeys.TUNNELS, tunnelList);
		nbt.setInteger(DataKeys.WALL_PUSHES, wallPushes);

		if (spawnPos != null) nbt.setTag(DataKeys.SPAWNPOS, MindPalace.writeVec3dToNBT(spawnPos));
		return nbt;
	}

	public static MindPalaceLayout readFromNBT(NBTTagCompound nbt) {
		Mode mode;
		try {
			mode = Mode.valueOf(nbt.getString(DataKeys.MODE));
		} catch (IllegalArgumentException e) {
			mode = Mode.NEIGHBOUR;
		}
		int[] base = nbt.getIntArray(DataKeys.BASE_SIZE);
		MindPalaceLayout layout = new MindPalaceLayout(mode, base[0], base[1], base[2], Box.fromNBT(nbt.getIntArray(DataKeys.CLAIM)));

		NBTTagList roomList = nbt.getTagList(DataKeys.ROOMS, 9);
		for (int i = 0; i < roomList.tagCount(); i++) {
			NBTTagList boxList = (NBTTagList) roomList.get(i);
			List<Box> room = new ArrayList<>();
			for (int j = 0; j < boxList.tagCount(); j++) room.add(Box.fromNBT(boxList.getIntArrayAt(j)));
			if (!room.isEmpty()) layout.rooms.add(room);
		}

		NBTTagList tunnelList = nbt.getTagList(DataKeys.TUNNELS, 11);
		for (int i = 0; i < tunnelList.tagCount(); i++) layout.tunnels.add(Box.fromNBT(tunnelList.getIntArrayAt(i)));
		layout.wallPushes = nbt.getInteger(DataKeys.WALL_PUSHES);

		if (nbt.hasKey(DataKeys.SPAWNPOS)) layout.spawnPos = MindPalace.readVec3dFromNBT(nbt.getCompoundTag(DataKeys.SPAWNPOS));
		return layout;
	}

	// ---------------- Geometry ----------------

	public Box getClaim() {
		return claim;
	}

	public Box getMainRoom() {
		return rooms.get(0).get(0);
	}

	public Mode getMode() {
		return mode;
	}

	public int getRoomCount() {
		return rooms.size();
	}

	public int getWallPushes() {
		return wallPushes;
	}

	public void setWallPushes(int wallPushes) {
		this.wallPushes = wallPushes;
		MindPalaceData.get().markDirty();
	}

	private int baseSize(EnumFacing.Axis axis) {
		switch (axis) {
			case X: return baseX;
			case Y: return baseY;
			default: return baseZ;
		}
	}

	private List<Box> getInteriors() {
		List<Box> interiors = new ArrayList<>();
		for (List<Box> room : rooms) interiors.addAll(room);
		interiors.addAll(tunnels);
		return interiors;
	}

	private Set<BlockPos> getWalls() {
		if (walls != null && wallsFullCubes == ConfigHandler.layout.fullCubes) return walls;
		wallsFullCubes = ConfigHandler.layout.fullCubes;

		List<Box> interiors = getInteriors();
		Set<BlockPos> result = new HashSet<>();
		for (Box box : interiors) {
			for (int x = box.minX - 1; x <= box.maxX + 1; x++) {
				for (int y = box.minY - 1; y <= box.maxY + 1; y++) {
					for (int z = box.minZ - 1; z <= box.maxZ + 1; z++) {
						int outside = (x < box.minX || x > box.maxX ? 1 : 0) + (y < box.minY || y > box.maxY ? 1 : 0) + (z < box.minZ || z > box.maxZ ? 1 : 0);
						if (outside == 0) {
							z = box.maxZ; //skip the inside of the box
							continue;
						}
						if (outside >= 2 && !wallsFullCubes) continue; //edges and corners
						boolean isInterior = false;
						for (Box other : interiors) {
							if (other.contains(x, y, z)) {
								isInterior = true;
								break;
							}
						}
						if (!isInterior) result.add(new BlockPos(x, y, z));
					}
				}
			}
		}
		walls = result;
		return walls;
	}

	public boolean isWallBlock(BlockPos pos) {
		return getWalls().contains(pos);
	}

	public boolean positionIsInMindPalace(BlockPos pos) {
		for (Box box : getInteriors())
			if (box.extend(EnumFacing.EAST, 1).extend(EnumFacing.UP, 1).extend(EnumFacing.SOUTH, 1).contains(pos)) //adjusted for head
				return true;
		return false;
	}

	public void generate() {
		World world = MindPalaces.getMPWorld();
		IBlockState wallBlock = MindPalace.getWallBlock();
		for (BlockPos pos : getWalls())
			if (world.getBlockState(pos) != wallBlock)
				world.setBlockState(pos, wallBlock);
	}

	public Vec3d getDefaultSpawnPos() {
		World world = MindPalaces.getMPWorld();
		if (spawnPos != null && SpawnFinder.isValidSpawnPos(world, new BlockPos(spawnPos))) return spawnPos;

		spawnPos = new Vec3d(SpawnFinder.findMPSpawn(world, getMainRoom(), this)).add(0.5, 0, 0.5);
		return spawnPos;
	}

	// ---------------- Expansion ----------------

	public ExpandResult expand(Expansion expansion, BlockPos wallPos, EnumFacing hitSide) {
		return expansion == Expansion.ROOM ? addRoom(wallPos, hitSide) : pushWall(wallPos, hitSide);
	}

	private static class Target {
		final List<Box> room;
		final int index;
		final Box box;

		Target(List<Box> room, int index, Box box) {
			this.room = room;
			this.index = index;
			this.box = box;
		}
	}

	/** The room box behind the given wall block, as seen from the side the wall got hit on */
	@Nullable
	private Target findTarget(BlockPos wallPos, EnumFacing hitSide) {
		if (!isWallBlock(wallPos)) return null;
		BlockPos inner = wallPos.offset(hitSide);
		for (List<Box> room : rooms)
			for (int i = 0; i < room.size(); i++) {
				Box box = room.get(i);
				if (box.contains(inner) && !box.contains(wallPos)) return new Target(room, i, box);
			}
		return null;
	}

	private static int coord(BlockPos pos, EnumFacing.Axis axis) {
		switch (axis) {
			case X: return pos.getX();
			case Y: return pos.getY();
			default: return pos.getZ();
		}
	}

	private static List<EnumFacing.Axis> perpendicularAxes(EnumFacing.Axis axis) {
		List<EnumFacing.Axis> axes = new ArrayList<>();
		for (EnumFacing.Axis other : EnumFacing.Axis.values()) if (other != axis) axes.add(other);
		return axes;
	}

	/** Checks whether new interior space fits into the claim without touching other mind palaces */
	private ExpandResult checkSpace(Box interior) {
		Box withWalls = interior.grow(1);
		if (!claim.contains(withWalls)) return ExpandResult.NO_SPACE;
		for (MindPalaceLayout other : MindPalaceData.get().getAllLayouts()) {
			if (other == this) continue;
			for (Box otherInterior : other.getInteriors())
				if (otherInterior.grow(1).intersects(withWalls)) return ExpandResult.BLOCKED;
		}
		return ExpandResult.SUCCESS;
	}

	/** Moves the wall behind the given wall block out by one block, either the whole wall or a base sized section of it */
	public ExpandResult pushWall(BlockPos wallPos, EnumFacing hitSide) {
		Target target = findTarget(wallPos, hitSide);
		if (target == null) return ExpandResult.NOT_A_WALL;
		if (ConfigHandler.layout.expansion.maxWallPushes >= 0 && wallPushes >= ConfigHandler.layout.expansion.maxWallPushes) return ExpandResult.TOO_MANY_WALL_PUSHES;
		EnumFacing dir = hitSide.getOpposite();
		Box box = target.box;

		Box cell = box;
		if (ConfigHandler.layout.expansion.wallPushMode == ConfigHandler.WallPushMode.SECTION) {
			Box main = target.room.get(0);
			BlockPos inner = wallPos.offset(hitSide);
			for (EnumFacing.Axis axis : perpendicularAxes(dir.getAxis())) {
				int base = baseSize(axis);
				int cellMin = main.min(axis) + Math.floorDiv(coord(inner, axis) - main.min(axis), base) * base;
				cell = cell.withRange(axis, Math.max(cellMin, box.min(axis)), Math.min(cellMin + base - 1, box.max(axis)));
			}
		}

		boolean growBox = cell.equals(box);
		int layer = box.face(dir) + dir.getAxisDirection().getOffset();
		Box newBox = growBox ? box.extend(dir, 1) : cell.withRange(dir.getAxis(), layer, layer);

		if (ConfigHandler.layout.expansion.maxRoomSizeMultiplier >= 0) {
			Box bounds = newBox;
			for (Box roomBox : target.room) bounds = bounds.union(roomBox);
			EnumFacing.Axis axis = dir.getAxis();
			if (bounds.size(axis) > ConfigHandler.layout.expansion.maxRoomSizeMultiplier * baseSize(axis)) return ExpandResult.ROOM_TOO_LARGE;
		}

		ExpandResult result = checkSpace(newBox);
		if (result != ExpandResult.SUCCESS) return result;

		Set<BlockPos> oldWalls = getWalls();
		if (growBox) target.room.set(target.index, newBox);
		else target.room.add(newBox);
		wallPushes++;
		onChanged(oldWalls);
		return ExpandResult.SUCCESS;
	}

	/** Adds a new base sized room behind the given wall block, connected through a tunnel centered on that wall */
	public ExpandResult addRoom(BlockPos wallPos, EnumFacing hitSide) {
		Target target = findTarget(wallPos, hitSide);
		if (target == null) return ExpandResult.NOT_A_WALL;
		if (ConfigHandler.layout.expansion.maxRooms >= 0 && rooms.size() >= ConfigHandler.layout.expansion.maxRooms) return ExpandResult.TOO_MANY_ROOMS;

		EnumFacing dir = hitSide.getOpposite();
		EnumFacing.Axis mainAxis = dir.getAxis();
		int offset = dir.getAxisDirection().getOffset();
		Box box = target.box;

		Box tunnel = box;
		for (EnumFacing.Axis axis : perpendicularAxes(mainAxis)) {
			int wanted = axis == EnumFacing.Axis.Y ? ConfigHandler.layout.expansion.tunnelHeight : ConfigHandler.layout.expansion.tunnelWidth; //vertical tunnels have width x width
			int size = Math.min(wanted, Math.min(box.size(axis), baseSize(axis)));
			int start = box.min(axis) + (box.size(axis) - size) / 2;
			tunnel = tunnel.withRange(axis, start, start + size - 1);
		}
		int length = ConfigHandler.layout.expansion.tunnelLength;
		int tunnelStart = box.face(dir) + offset;
		int roomStart = tunnelStart + offset * length;

		Box room = tunnel;
		for (EnumFacing.Axis axis : perpendicularAxes(mainAxis)) {
			int start = tunnel.min(axis) - (baseSize(axis) - tunnel.size(axis)) / 2; //same rounding as the tunnel on the source room
			room = room.withRange(axis, start, start + baseSize(axis) - 1);
		}
		room = room.withRange(mainAxis, roomStart, roomStart + offset * (baseSize(mainAxis) - 1));
		tunnel = length > 0 ? tunnel.withRange(mainAxis, tunnelStart, roomStart - offset) : null; //without tunnel the rooms touch directly

		for (Box interior : getInteriors()) {
			if (tunnel != null && interior.intersects(tunnel)) return ExpandResult.NO_SPACE;
			if (interior.intersects(interior == box ? room : room.grow(1))) return ExpandResult.NO_SPACE;
		}
		ExpandResult result = checkSpace(room);
		if (result == ExpandResult.SUCCESS && tunnel != null) result = checkSpace(tunnel);
		if (result != ExpandResult.SUCCESS) return result;

		Set<BlockPos> oldWalls = getWalls();
		withFirstRoom(room);
		if (tunnel != null) tunnels.add(tunnel);
		onChanged(oldWalls);
		return ExpandResult.SUCCESS;
	}

	private void onChanged(Set<BlockPos> oldWalls) {
		walls = null;
		World world = MindPalaces.getMPWorld();
		IBlockState wallBlock = MindPalace.getWallBlock();
		Set<BlockPos> newWalls = getWalls();
		for (BlockPos pos : oldWalls)
			if (!newWalls.contains(pos) && world.getBlockState(pos) == wallBlock)
				world.setBlockToAir(pos);
		generate();
		MindPalaceData.get().markDirty();
	}
}
