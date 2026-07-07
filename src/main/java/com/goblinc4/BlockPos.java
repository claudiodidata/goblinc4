package com.goblinc4;

/** Immutable block coordinate. Avoids any com.hypixel.hytale.math.vector.* or org.joml.* dependency. */
public final class BlockPos {
    public final int x, y, z;

    public BlockPos(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /** Extracts x/y/z from any vector object via reflection (handles both Hytale and joml Vector3i). */
    public static BlockPos fromEvent(Object event) {
        try {
            Object vec = event.getClass().getMethod("getTargetBlock").invoke(event);
            int x = vec.getClass().getField("x").getInt(vec);
            int y = vec.getClass().getField("y").getInt(vec);
            int z = vec.getClass().getField("z").getInt(vec);
            return new BlockPos(x, y, z);
        } catch (Exception e) {
            throw new RuntimeException("[GoblinC4] getTargetBlock reflection failed", e);
        }
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof BlockPos other)) return false;
        return x == other.x && y == other.y && z == other.z;
    }

    @Override public int hashCode() {
        int h = x;
        h = h * 31 + y;
        h = h * 31 + z;
        return h;
    }

    @Override public String toString() { return x + "," + y + "," + z; }
}
