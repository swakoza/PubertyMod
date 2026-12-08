/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * A server's limits on looks (protocol 2, sent with the policy): which genders may be chosen and a range per number,
 * by config key. The server shares everyone's look within them; the mod keeps the player's own look and sliders
 * inside them, so the player sees themself as everybody else does. The rule for a gender that is not allowed is the
 * plugin's: the first allowed one (female, male, other).
 */
public final class ServerLimits {
    public static final int ALL_GENDERS = 0b111;
    public static final ServerLimits NONE = new ServerLimits(ALL_GENDERS, Map.of());
    /** The plugin sends at most 32 ranges; more are ignored, and a count above this is a broken message. */
    static final int MAX_RANGES = 32;
    static final int MAX_COUNT = 256;
    public static final int MAX_KEY_LENGTH = 64;

    private final int genders;
    private final Map<String, float[]> ranges;

    private ServerLimits(int genders, Map<String, float[]> ranges) {
        this.genders = genders;
        this.ranges = Collections.unmodifiableMap(ranges);
    }

    /** Reads what a server sent: anything invalid is dropped, never trusted. */
    public static ServerLimits read(Source in) {
        int genders = in.readVarInt() & ALL_GENDERS;
        if (genders == 0) genders = ALL_GENDERS;
        int count = in.readVarInt();
        if (count < 0 || count > MAX_COUNT) throw new IllegalArgumentException("Puberty: " + count + " limits");
        Map<String, float[]> ranges = new HashMap<>();
        for (int i = 0; i < count; i++) {
            String key = in.readString();
            float min = in.readFloat();
            float max = in.readFloat();
            if (ranges.size() < MAX_RANGES && Float.isFinite(min) && Float.isFinite(max) && min <= max) {
                ranges.put(key, new float[]{min, max});
            }
        }
        return ranges.isEmpty() && genders == ALL_GENDERS ? NONE : new ServerLimits(genders, ranges);
    }

    public void write(Sink out) {
        out.writeVarInt(this.genders);
        out.writeVarInt(this.ranges.size());
        this.ranges.forEach((key, range) -> {
            out.writeString(key);
            out.writeFloat(range[0]);
            out.writeFloat(range[1]);
        });
    }

    public boolean isEmpty() {
        return this == NONE;
    }

    /** The gender ordinal itself when allowed, otherwise the first allowed one. */
    public int gender(int gender) {
        if (gender >= 0 && gender < 3 && (this.genders & (1 << gender)) != 0) return gender;
        return Integer.numberOfTrailingZeros(this.genders);
    }

    public boolean allowsGender(int gender) {
        return gender(gender) == gender;
    }

    public float clamp(String key, float value) {
        float[] range = this.ranges.get(key);
        return range == null ? value : Math.max(range[0], Math.min(range[1], value));
    }

    public float min(String key, float fallback) {
        float[] range = this.ranges.get(key);
        return range == null ? fallback : Math.max(fallback, range[0]);
    }

    public float max(String key, float fallback) {
        float[] range = this.ranges.get(key);
        return range == null ? fallback : Math.min(fallback, range[1]);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ServerLimits other) || other.genders != this.genders || !other.ranges.keySet().equals(this.ranges.keySet())) return false;
        for (Map.Entry<String, float[]> entry : this.ranges.entrySet()) {
            if (!Arrays.equals(entry.getValue(), other.ranges.get(entry.getKey()))) return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        return this.genders * 31 + this.ranges.keySet().hashCode();
    }

    /** The packet buffer, without depending on Minecraft's class names. */
    public interface Source {
        int readVarInt();
        String readString();
        float readFloat();
    }

    public interface Sink {
        void writeVarInt(int value);
        void writeString(String value);
        void writeFloat(float value);
    }
}
