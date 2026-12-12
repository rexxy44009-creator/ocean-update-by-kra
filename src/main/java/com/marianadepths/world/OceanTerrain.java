package com.marianadepths.world;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The shape of the Deep Ocean world: pure maths, no Minecraft classes.
 *
 * <ul>
 *   <li>Ordinary seabed: about 100 blocks of water on average (roughly 68 to 132).</li>
 *   <li>Mariana Trench: long winding canyons whose floor is 500 to 600 blocks below the surface.</li>
 *   <li>A big island at (0, 0) so there is somewhere to spawn, plus rare natural islands.</li>
 * </ul>
 *
 * "Depth" always means the number of water blocks above the seabed in a column.
 */
public final class OceanTerrain {
    public static final int SEA_LEVEL = 63;
    /** Highest water block. Water fills everything above the seabed up to and including this Y. */
    public static final int WATER_TOP = SEA_LEVEL - 1;
    public static final int MIN_Y = -576;
    public static final int HEIGHT = 896;

    /** Normal seabed never gets deeper than this, so a deeper column can only be trench. */
    public static final int NORMAL_MAX_DEPTH = 132;
    /** A column with at least this much water above it counts as being "in the trench". */
    public static final int TRENCH_COLUMN_DEPTH = 140;

    private static final double AXIS_SCALE = 6500.0;
    private static final double G_MIN = 0.00001;
    private static final double MASK_LO = -0.02;
    private static final double MASK_HI = 0.14;

    public enum Surface { SAND, GRAVEL, CLAY, GRASS, TUFF, BASALT, MAGMA, DEEPSLATE }

    /** Everything the chunk generator needs to know about one (x, z) column. */
    public static final class Column {
        /** Y of the highest solid block. */
        public final int top;
        public final Surface surface;
        /** 0 = no trench, 1 = trench axis. */
        public final double trench;

        Column(int top, Surface surface, double trench) {
            this.top = top;
            this.surface = surface;
            this.trench = trench;
        }

        /** Number of water blocks above the seabed (0 on dry land). */
        public int waterDepth() {
            return Math.max(0, WATER_TOP - top);
        }
    }

    private static final Map<Long, OceanTerrain> CACHE = new LinkedHashMap<>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, OceanTerrain> eldest) {
            return size() > 6;
        }
    };

    public static OceanTerrain forSeed(long seed) {
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(seed, OceanTerrain::new);
        }
    }

    private final long seed;
    private final Perlin baseN;
    private final Perlin detailN;
    private final Perlin islandN;
    private final Perlin warpA;
    private final Perlin warpB;
    private final Perlin axisN;
    private final Perlin maskN;
    private final Perlin floorN;
    private final Perlin widthN;
    private final Perlin patchN;

    public OceanTerrain(long seed) {
        this.seed = seed;
        long s = seed * 0x9E3779B97F4A7C15L;
        baseN = new Perlin(s + 1);
        detailN = new Perlin(s + 2);
        islandN = new Perlin(s + 3);
        warpA = new Perlin(s + 4);
        warpB = new Perlin(s + 5);
        axisN = new Perlin(s + 6);
        maskN = new Perlin(s + 7);
        floorN = new Perlin(s + 8);
        widthN = new Perlin(s + 9);
        patchN = new Perlin(s + 10);
    }

    public long seed() {
        return seed;
    }

    // ------------------------------------------------------------------ helpers

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = clamp((x - edge0) / (edge1 - edge0), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Deterministic per-block random number in [0, 1). */
    public double hash01(int x, int y, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    // ------------------------------------------------------------------ ocean floor

    /** Water depth of the ordinary ocean floor: about 100 on average, 68 to 132 at the extremes. */
    private double baseDepth(int x, int z) {
        double n = clamp(baseN.fbm(x / 520.0, z / 520.0, 4) * 1.6, -1, 1);
        double d = clamp(detailN.fbm(x / 70.0, z / 70.0, 2) * 1.6, -1, 1);
        return clamp(100.7 + 30 * n + 2 * d, 68, NORMAL_MAX_DEPTH);
    }

    // ------------------------------------------------------------------ islands

    private double islandNoise(int x, int z) {
        return clamp(islandN.fbm(x / 1100.0, z / 1100.0, 3) * 1.6, -1, 1);
    }

    private double landFactor(int x, int z) {
        double natural = smoothstep(0.50, 0.75, islandNoise(x, z));
        double d = Math.hypot(x, z);
        double spawn = 1 - smoothstep(55, 150, d);
        return Math.max(natural, spawn);
    }

    private double landTop(int x, int z) {
        double d = Math.hypot(x, z);
        double bump = 6 * (1 - smoothstep(0, 100, d));
        double hills = 14 * smoothstep(0.7, 1.0, islandNoise(x, z));
        double detail = 2.0 * detailN.fbm(x / 40.0, z / 40.0, 2);
        return SEA_LEVEL + 2 + bump + hills + detail;
    }

    // ------------------------------------------------------------------ Mariana Trench

    private double axis(double x, double z) {
        double wx = x + 260 * warpA.fbm(x / 900.0, z / 900.0, 2);
        double wz = z + 260 * warpB.fbm(x / 900.0, z / 900.0, 2);
        return axisN.fbm(wx / AXIS_SCALE, wz / AXIS_SCALE, 3);
    }

    /**
     * 0 outside the trench, rising to 1 along its axis. The trench follows the zero contour of a
     * large noise field, which gives long winding canyons, and a second noise field switches whole
     * stretches of it on and off so it tapers out like a real trench does.
     */
    public double trenchWeight(int x, int z) {
        double dFromSpawn = Math.hypot(x, z);
        double clear = smoothstep(300, 700, dFromSpawn);
        if (clear <= 0) {
            return 0;
        }
        double mask = smoothstep(MASK_LO, MASK_HI, maskN.fbm(x / 3000.0, z / 3000.0, 2) * 1.6);
        if (mask <= 0) {
            return 0;
        }
        double a = axis(x, z);
        if (Math.abs(a) > 0.2) {
            return 0;
        }
        final double h = 12;
        double gx = (axis(x + h, z) - axis(x - h, z)) / (2 * h);
        double gz = (axis(x, z + h) - axis(x, z - h)) / (2 * h);
        double g = Math.max(Math.hypot(gx, gz), G_MIN);
        double dist = Math.abs(a) / g;
        double halfWidth = 230 + 110 * (0.5 + 0.5 * clamp(widthN.fbm(x / 1500.0, z / 1500.0, 2) * 1.6, -1, 1));
        double s = clamp(1 - dist / halfWidth, 0, 1);
        return s * mask * clear;
    }

    /** Floor depth of the trench itself: 500 to 600 blocks of water. */
    private double trenchFloorDepth(int x, int z) {
        return 550 + 50 * clamp(floorN.fbm(x / 260.0, z / 260.0, 2) * 1.8, -1, 1);
    }

    // ------------------------------------------------------------------ public sampling

    public Column sample(int x, int z) {
        double base = baseDepth(x, z);
        double land = landFactor(x, z);
        double trench = land >= 1 ? 0 : trenchWeight(x, z) * (1 - land);

        double p = smoothstep(0, 1, clamp(trench / 0.75, 0, 1));
        double depth = trench > 0 ? lerp(base, trenchFloorDepth(x, z), p) : base;
        double topD = WATER_TOP - depth;
        if (land > 0) {
            topD = lerp(topD, landTop(x, z), land);
        }
        int top = (int) Math.round(topD);
        return new Column(top, surfaceFor(x, z, top, land, trench), trench);
    }

    /** Water depth only, for callers that do not need block information. */
    public int waterDepth(int x, int z) {
        return sample(x, z).waterDepth();
    }

    public boolean isTrenchColumn(int x, int z) {
        return waterDepth(x, z) >= TRENCH_COLUMN_DEPTH;
    }

    private Surface surfaceFor(int x, int z, int top, double land, double trench) {
        int depth = WATER_TOP - top;
        double p = patchN.fbm(x / 45.0, z / 45.0, 2) * 1.6;
        if (top >= SEA_LEVEL) {
            return top <= SEA_LEVEL + 2 ? Surface.SAND : Surface.GRASS;
        }
        if (depth <= 45) {
            return p > 0.55 ? Surface.GRAVEL : Surface.SAND;
        }
        if (depth <= NORMAL_MAX_DEPTH + 6 && trench < 0.02) {
            if (p > 0.30) {
                return Surface.GRAVEL;
            }
            if (p < -0.40) {
                return Surface.CLAY;
            }
            return Surface.SAND;
        }
        // trench walls and floor: dark, bare rock
        if (depth > 430) {
            double r = hash01(x, 0, z);
            if (p > 0.45 && r < 0.45) {
                return Surface.MAGMA;
            }
            return p < -0.25 ? Surface.BASALT : Surface.DEEPSLATE;
        }
        if (p > 0.5) {
            return Surface.BASALT;
        }
        return p < -0.35 ? Surface.GRAVEL : Surface.TUFF;
    }

    /**
     * Looks outwards from (x, z) for the closest stretch of trench that is at least {@code minDepth}
     * deep. Returns {x, z} or null if nothing was found within {@code maxRadius} blocks.
     */
    public int[] findTrench(int x, int z, int minDepth, int maxRadius) {
        final int step = 48;
        if (waterDepth(x, z) >= minDepth) {
            return new int[] {x, z};
        }
        for (int r = step; r <= maxRadius; r += step) {
            int[] best = null;
            int bestDepth = -1;
            for (int dx = -r; dx <= r; dx += step) {
                for (int dz = -r; dz <= r; dz += step) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int depth = waterDepth(x + dx, z + dz);
                    if (depth >= minDepth && depth > bestDepth) {
                        bestDepth = depth;
                        best = new int[] {x + dx, z + dz};
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }
}
