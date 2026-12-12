package com.muster.mieterstrom.metering.domain;

import java.nio.charset.StandardCharsets;

public final class SeededRng {

    private int state;

    public SeededRng(int seed) {
        this.state = seed;
    }

    public static int seedOf(String key) {
        int hash = 0;
        for (byte b : key.getBytes(StandardCharsets.UTF_8)) {
            hash = hash * 131 + (b & 0xff);
        }
        return hash;
    }

    public double next() {
        state = state + 0x6d2b79f5;
        int t = (state ^ (state >>> 15)) * (1 | state);
        t = (t + ((t ^ (t >>> 7)) * (61 | t))) ^ t;
        return Integer.toUnsignedLong(t ^ (t >>> 14)) / 4294967296.0;
    }

    public double gauss() {
        double u = 0.0;
        while (u == 0.0) {
            u = next();
        }
        double v = next();
        return Math.sqrt(-2.0 * Math.log(u)) * Math.cos(2.0 * Math.PI * v);
    }
}
