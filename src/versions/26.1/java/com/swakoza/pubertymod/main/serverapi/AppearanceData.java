/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import com.swakoza.pubertymod.main.Gender;
import com.swakoza.pubertymod.main.config.Configuration;
import com.swakoza.pubertymod.main.config.ExtraSetting;
import com.swakoza.pubertymod.main.config.FloatConfigKey;
import com.swakoza.pubertymod.main.entitydata.Breasts;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One player's look as the server API sends it: the player's UUID, whether the server locks it, and a list of
 * "key → number" pairs. The keys are the same as in the mod's config files (see docs/SERVER_API.md).
 *
 * <p>Everything read from the network is bounded (entry count, key length) and every value is checked against
 * the range of its slider before it is used; unknown keys and invalid numbers are ignored. Nothing from a packet
 * is ever written to disk or shown as text.
 */
public record AppearanceData(UUID uuid, boolean locked, Map<String, Float> values) {
    public static final int FLAG_LOCKED = 1;

    public AppearanceData {
        values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static AppearanceData read(FriendlyByteBuf buffer) {
        UUID uuid = buffer.readUUID();
        int flags = buffer.readUnsignedByte();
        int count = buffer.readVarInt();
        if (count < 0 || count > ServerApi.MAX_ENTRIES) {
            throw new DecoderException("Puberty appearance: " + count + " entries (at most " + ServerApi.MAX_ENTRIES + ")");
        }
        Map<String, Float> values = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            String key = buffer.readUtf(ServerApi.MAX_KEY_LENGTH);
            float value = buffer.readFloat();
            values.put(key, value);
        }
        return new AppearanceData(uuid, (flags & FLAG_LOCKED) != 0, values);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeUUID(this.uuid);
        buffer.writeByte(this.locked ? FLAG_LOCKED : 0);
        buffer.writeVarInt(this.values.size());
        this.values.forEach((key, value) -> {
            buffer.writeUtf(key, ServerApi.MAX_KEY_LENGTH);
            buffer.writeFloat(value);
        });
    }

    /** The player's shared look (no local-only settings such as custom sound files or volume). */
    /** The player's look as they chose it; a server applies its own limits when it shares it. */
    public static AppearanceData of(PlayerConfig plr, boolean locked) {
        return ServerRules.rawValues(() -> chosen(plr, locked));
    }

    private static AppearanceData chosen(PlayerConfig plr, boolean locked) {
        Map<String, Float> values = new LinkedHashMap<>();
        Breasts breasts = plr.getBreasts();
        values.put(Configuration.GENDER.getKey(), (float) plr.getGender().ordinal());
        values.put(Configuration.BUST_SIZE.getKey(), plr.getBustSize());
        values.put(Configuration.BREASTS_OFFSET_X.getKey(), breasts.getXOffset());
        values.put(Configuration.BREASTS_OFFSET_Y.getKey(), breasts.getYOffset());
        values.put(Configuration.BREASTS_OFFSET_Z.getKey(), breasts.getZOffset());
        values.put(Configuration.BREASTS_CLEAVAGE.getKey(), breasts.getCleavage());
        values.put(Configuration.BREASTS_UNIBOOB.getKey(), bool(breasts.isUniboob()));
        values.put(Configuration.BREAST_PHYSICS.getKey(), bool(plr.hasBreastPhysics()));
        values.put(Configuration.SHOW_IN_ARMOR.getKey(), bool(plr.showBreastsInArmor()));
        values.put(Configuration.BOUNCE_MULTIPLIER.getKey(), plr.getBounceMultiplier());
        values.put(Configuration.FLOPPY_MULTIPLIER.getKey(), plr.getFloppiness());
        values.put(Configuration.HURT_SOUNDS.getKey(), bool(plr.hasHurtSounds()));
        for (ExtraSetting setting : ExtraSetting.all()) {
            values.put(setting.key, plr.getExtra(setting));
        }
        return new AppearanceData(plr.uuid, locked, values);
    }

    /** Applies every known, valid value to the player; returns how many were applied. */
    public int applyTo(PlayerConfig plr) {
        int applied = 0;
        Breasts breasts = plr.getBreasts();
        for (Map.Entry<String, Float> entry : this.values.entrySet()) {
            String key = entry.getKey();
            float value = entry.getValue();
            if (!Float.isFinite(value)) continue;
            boolean ok;
            if (key.equals(Configuration.GENDER.getKey())) {
                ok = gender(value) != null && plr.updateGender(gender(value));
            } else if (key.equals(Configuration.BUST_SIZE.getKey())) {
                ok = plr.updateBustSize(clamp(Configuration.BUST_SIZE, value));
            } else if (key.equals(Configuration.BREASTS_OFFSET_X.getKey())) {
                ok = breasts.updateXOffset(clamp(Configuration.BREASTS_OFFSET_X, value));
            } else if (key.equals(Configuration.BREASTS_OFFSET_Y.getKey())) {
                ok = breasts.updateYOffset(clamp(Configuration.BREASTS_OFFSET_Y, value));
            } else if (key.equals(Configuration.BREASTS_OFFSET_Z.getKey())) {
                ok = breasts.updateZOffset(clamp(Configuration.BREASTS_OFFSET_Z, value));
            } else if (key.equals(Configuration.BREASTS_CLEAVAGE.getKey())) {
                ok = breasts.updateCleavage(clamp(Configuration.BREASTS_CLEAVAGE, value));
            } else if (key.equals(Configuration.BREASTS_UNIBOOB.getKey())) {
                ok = breasts.updateUniboob(value != 0);
            } else if (key.equals(Configuration.BREAST_PHYSICS.getKey())) {
                ok = plr.updateBreastPhysics(value != 0);
            } else if (key.equals(Configuration.SHOW_IN_ARMOR.getKey())) {
                ok = plr.updateShowBreastsInArmor(value != 0);
            } else if (key.equals(Configuration.BOUNCE_MULTIPLIER.getKey())) {
                ok = plr.updateBounceMultiplier(clamp(Configuration.BOUNCE_MULTIPLIER, value));
            } else if (key.equals(Configuration.FLOPPY_MULTIPLIER.getKey())) {
                ok = plr.updateFloppiness(clamp(Configuration.FLOPPY_MULTIPLIER, value));
            } else if (key.equals(Configuration.HURT_SOUNDS.getKey())) {
                ok = plr.updateHurtSounds(value != 0);
            } else {
                ExtraSetting setting = ExtraSetting.byKey(key);
                ok = setting != null && plr.updateExtra(setting, setting.clamp(value));
            }
            if (ok) applied++;
        }
        return applied;
    }

    /** 0 = female, 1 = male, 2 = other; anything else is invalid. */
    static Gender gender(float value) {
        Gender[] genders = Gender.values();
        int ordinal = Math.round(value);
        return value == ordinal && ordinal >= 0 && ordinal < genders.length ? genders[ordinal] : null;
    }

    private static float clamp(FloatConfigKey key, float value) {
        return Math.max(key.getMinInclusive(), Math.min(key.getMaxInclusive(), value));
    }

    private static float bool(boolean value) {
        return value ? 1.0F : 0.0F;
    }
}
