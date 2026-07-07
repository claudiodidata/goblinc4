package com.goblinc4.explosion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ExplosionHandler {

    private static final int SIDE_LENGTH = 8;
    private static final double BASE_DAMAGE = 50.0;
    private static final double MAX_DIST = 5.0;

    public record BlockOffset(int dx, int dy, int dz) {}

    private final List<BlockOffset> cachedOffsets;

    public ExplosionHandler() {
        this.cachedOffsets = buildOffsets();
    }

    private List<BlockOffset> buildOffsets() {
        int half = SIDE_LENGTH / 2; // 4
        List<BlockOffset> offsets = new ArrayList<>(SIDE_LENGTH * SIDE_LENGTH * SIDE_LENGTH);
        for (int dx = -half; dx < half; dx++)
            for (int dy = -half; dy < half; dy++)
                for (int dz = -half; dz < half; dz++)
                    offsets.add(new BlockOffset(dx, dy, dz));
        return Collections.unmodifiableList(offsets);
    }

    /** Returns all 512 block offsets (relative to explosion center) in the 8x8x8 cube. */
    public List<BlockOffset> getAffectedOffsets() {
        return cachedOffsets;
    }

    /** Linear damage falloff. Returns 0 at distance >= MAX_DIST (3.0 blocks). */
    public double calculateDamage(double distanceFromCenter) {
        if (distanceFromCenter >= MAX_DIST) return 0.0;
        return BASE_DAMAGE * (1.0 - distanceFromCenter / MAX_DIST);
    }
}
