package com.relto.world;

/**
 * Fast, deterministic pure-Java 2D/3D gradient noise & FBM utility for procedural Ages.
 */
public final class SimplexNoise {
	private final short[] perm = new short[512];

	public SimplexNoise(long seed) {
		short[] base = new short[256];
		for (int i = 0; i < 256; i++) base[i] = (short) i;
		long s = seed ^ 0x5DEECE66DL;
		for (int i = 255; i > 0; i--) {
			s = (s * 6364136223846793005L + 1442695040888963407L);
			int j = (int) (Math.floorMod(s >>> 16, i + 1));
			short tmp = base[i];
			base[i] = base[j];
			base[j] = tmp;
		}
		for (int i = 0; i < 512; i++) perm[i] = base[i & 255];
	}

	private static double fade(double t) {
		return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
	}

	private static double lerp(double t, double a, double b) {
		return a + t * (b - a);
	}

	private static double grad2(int hash, double x, double y) {
		int h = hash & 7;
		double u = h < 4 ? x : y;
		double v = h < 4 ? y : x;
		return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
	}

	private static double grad3(int hash, double x, double y, double z) {
		int h = hash & 15;
		double u = h < 8 ? x : y;
		double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
		return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
	}

	public double noise2(double x, double y) {
		int X = (int) Math.floor(x) & 255;
		int Y = (int) Math.floor(y) & 255;
		double xf = x - Math.floor(x);
		double yf = y - Math.floor(y);
		double u = fade(xf);
		double v = fade(yf);
		int aa = perm[perm[X] + Y];
		int ab = perm[perm[X] + Y + 1];
		int ba = perm[perm[X + 1] + Y];
		int bb = perm[perm[X + 1] + Y + 1];
		double x1 = lerp(u, grad2(aa, xf, yf), grad2(ba, xf - 1.0, yf));
		double x2 = lerp(u, grad2(ab, xf, yf - 1.0), grad2(bb, xf - 1.0, yf - 1.0));
		return lerp(v, x1, x2) * 0.72;
	}

	public double noise3(double x, double y, double z) {
		int X = (int) Math.floor(x) & 255;
		int Y = (int) Math.floor(y) & 255;
		int Z = (int) Math.floor(z) & 255;
		double xf = x - Math.floor(x);
		double yf = y - Math.floor(y);
		double zf = z - Math.floor(z);
		double u = fade(xf);
		double v = fade(yf);
		double w = fade(zf);
		int A = perm[X] + Y, AA = perm[A] + Z, AB = perm[A + 1] + Z;
		int B = perm[X + 1] + Y, BA = perm[B] + Z, BB = perm[B + 1] + Z;
		return lerp(w,
			lerp(v, lerp(u, grad3(perm[AA], xf, yf, zf), grad3(perm[BA], xf - 1, yf, zf)),
				lerp(u, grad3(perm[AB], xf, yf - 1, zf), grad3(perm[BB], xf - 1, yf - 1, zf))),
			lerp(v, lerp(u, grad3(perm[AA + 1], xf, yf, zf - 1), grad3(perm[BA + 1], xf - 1, yf, zf - 1)),
				lerp(u, grad3(perm[AB + 1], xf, yf - 1, zf - 1), grad3(perm[BB + 1], xf - 1, yf - 1, zf - 1)))
		);
	}

	public double fbm2(double x, double z, int octaves) {
		double sum = 0.0, amp = 0.5, freq = 1.0, norm = 0.0;
		for (int i = 0; i < octaves; i++) {
			sum += noise2(x * freq, z * freq) * amp;
			norm += amp;
			amp *= 0.5;
			freq *= 2.02;
		}
		return sum / norm;
	}

	public double ridged2(double x, double z, int octaves) {
		double sum = 0.0, amp = 0.5, freq = 1.0, norm = 0.0;
		for (int i = 0; i < octaves; i++) {
			double n = 1.0 - Math.abs(noise2(x * freq, z * freq));
			sum += (n * n) * amp;
			norm += amp;
			amp *= 0.5;
			freq *= 2.1;
		}
		return sum / norm;
	}
}
