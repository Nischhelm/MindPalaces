package mindpalaces.mindpalace;

import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/** Immutable axis aligned box of blocks, min and max inclusive. */
public class Box {
	public final int minX, minY, minZ, maxX, maxY, maxZ;

	public Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
		this.minX = Math.min(minX, maxX);
		this.minY = Math.min(minY, maxY);
		this.minZ = Math.min(minZ, maxZ);
		this.maxX = Math.max(minX, maxX);
		this.maxY = Math.max(minY, maxY);
		this.maxZ = Math.max(minZ, maxZ);
	}

	public static Box ofSize(int x, int y, int z, int sizeX, int sizeY, int sizeZ) {
		return new Box(x, y, z, x + sizeX - 1, y + sizeY - 1, z + sizeZ - 1);
	}

	public int min(EnumFacing.Axis axis) {
		switch (axis) {
			case X: return minX;
			case Y: return minY;
			default: return minZ;
		}
	}

	public int max(EnumFacing.Axis axis) {
		switch (axis) {
			case X: return maxX;
			case Y: return maxY;
			default: return maxZ;
		}
	}

	public int size(EnumFacing.Axis axis) {
		return max(axis) - min(axis) + 1;
	}

	/** Coordinate of the outermost layer of this box towards the given side */
	public int face(EnumFacing side) {
		return side.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? max(side.getAxis()) : min(side.getAxis());
	}

	public Box withRange(EnumFacing.Axis axis, int min, int max) {
		switch (axis) {
			case X: return new Box(min, minY, minZ, max, maxY, maxZ);
			case Y: return new Box(minX, min, minZ, maxX, max, maxZ);
			default: return new Box(minX, minY, min, maxX, maxY, max);
		}
	}

	public Box grow(int amount) {
		return new Box(minX - amount, minY - amount, minZ - amount, maxX + amount, maxY + amount, maxZ + amount);
	}

	/** Extends the box by the given amount towards the given side */
	public Box extend(EnumFacing side, int amount) {
		EnumFacing.Axis axis = side.getAxis();
		if (side.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE) return withRange(axis, min(axis), max(axis) + amount);
		return withRange(axis, min(axis) - amount, max(axis));
	}

	public Box union(Box other) {
		return new Box(Math.min(minX, other.minX), Math.min(minY, other.minY), Math.min(minZ, other.minZ),
				Math.max(maxX, other.maxX), Math.max(maxY, other.maxY), Math.max(maxZ, other.maxZ));
	}

	public boolean contains(int x, int y, int z) {
		return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
	}

	public boolean contains(BlockPos pos) {
		return contains(pos.getX(), pos.getY(), pos.getZ());
	}

	public boolean contains(Box other) {
		return other.minX >= minX && other.maxX <= maxX && other.minY >= minY && other.maxY <= maxY && other.minZ >= minZ && other.maxZ <= maxZ;
	}

	public boolean intersects(Box other) {
		return other.maxX >= minX && other.minX <= maxX && other.maxY >= minY && other.minY <= maxY && other.maxZ >= minZ && other.minZ <= maxZ;
	}

	public BlockPos getMin() {
		return new BlockPos(minX, minY, minZ);
	}

	public NBTTagIntArray toNBT() {
		return new NBTTagIntArray(new int[]{minX, minY, minZ, maxX, maxY, maxZ});
	}

	public static Box fromNBT(int[] arr) {
		return new Box(arr[0], arr[1], arr[2], arr[3], arr[4], arr[5]);
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;
		if (!(o instanceof Box)) return false;
		Box b = (Box) o;
		return minX == b.minX && minY == b.minY && minZ == b.minZ && maxX == b.maxX && maxY == b.maxY && maxZ == b.maxZ;
	}

	@Override
	public int hashCode() {
		int h = minX;
		h = 31 * h + minY;
		h = 31 * h + minZ;
		h = 31 * h + maxX;
		h = 31 * h + maxY;
		h = 31 * h + maxZ;
		return h;
	}

	@Override
	public String toString() {
		return "[" + minX + "," + minY + "," + minZ + " -> " + maxX + "," + maxY + "," + maxZ + "]";
	}
}
