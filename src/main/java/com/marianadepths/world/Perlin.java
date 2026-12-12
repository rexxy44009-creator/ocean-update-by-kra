package com.marianadepths.world;

import java.util.Random;

/**
 * Small, self-contained 2D gradient noise. Deliberately has no Minecraft dependencies so the
 * terrain maths can be unit-tested with plain javac.
 */
final class Perlin {
    private static final double[] GX = {1, -1, 1, -1, 1, -1, 0, 0};
    private static final double[] GZ = {1, 1, -1, -1, 0, 0, 1, -1};

    private final int[] perm = new int[512];

    Perlin(long seed) {
        Random random = new Random(seed);
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) {
            p[i] = i;
        }
        for (int i = 255; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
        for (int i = 0; i < 512; i++) {
            perm[i] = p[i & 255];
        }
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    private double grad(int hash, double x, double z) {
        int h = hash & 7;
        return GX[h] * x + GZ[h] * z;
    }

    /** Roughly -1..1 (in practice about -0.8..0.8). */
    double noise(double x, double z) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        double xf = x - xi;
        double zf = z - zi;
        int X = xi & 255;
        int Z = zi & 255;
        double u = fade(xf);
        double v = fade(zf);
        int aa = perm[perm[X] + Z];
        int ab = perm[perm[X] + Z + 1];
        int ba = perm[perm[X + 1] + Z];
        int bb = perm[perm[X + 1] + Z + 1];
        double x1 = lerp(u, grad(aa, xf, zf), grad(ba, xf - 1, zf));
        double x2 = lerp(u, grad(ab, xf, zf - 1), grad(bb, xf - 1, zf - 1));
        return lerp(v, x1, x2);
    }

    /** Fractal sum of {@code octaves} noise layers, normalised so the weights add up to 1. */
    double fbm(double x, double z, int octaves) {
        double sum = 0;
        double amp = 1;
        double norm = 0;
        double freq = 1;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x * freq, z * freq);
            norm += amp;
            amp *= 0.5;
            freq *= 2;
        }
        return sum / norm;
    }
}
