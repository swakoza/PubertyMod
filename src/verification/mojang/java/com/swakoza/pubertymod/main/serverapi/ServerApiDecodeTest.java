/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * What a server can make the client decode: round trips, the entry and key limits, and random bytes. Every
 * failure must be a RuntimeException (Minecraft turns those into a clean disconnect while decoding a packet,
 * e.g. DecoderException, IndexOutOfBoundsException), never an Error such as OutOfMemoryError.
 */
public final class ServerApiDecodeTest {
    private static int cases;

    public static void main(String[] args) {
        UUID uuid = UUID.randomUUID();
        Map<String, Float> values = new LinkedHashMap<>();
        values.put("gender", 1F);
        values.put("body_waist", 0.7F);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        new AppearanceData(uuid, true, values).write(buffer);
        AppearanceData back = AppearanceData.read(buffer);
        require(back.uuid().equals(uuid) && back.locked() && back.values().equals(values) && !buffer.isReadable(), "round trip");

        require(AppearanceData.gender(0) != null && AppearanceData.gender(2) != null, "valid genders");
        require(AppearanceData.gender(3) == null && AppearanceData.gender(-1) == null && AppearanceData.gender(0.5F) == null
                && AppearanceData.gender(Float.NaN) == null, "invalid genders are refused");

        expectRejected(b -> b.writeUUID(uuid).writeByte(0).writeVarInt(ServerApi.MAX_ENTRIES + 1), "too many entries");
        expectRejected(b -> b.writeUUID(uuid).writeByte(0).writeVarInt(-5), "negative entry count");
        expectRejected(b -> b.writeUUID(uuid).writeByte(0).writeVarInt(1).writeUtf("k".repeat(ServerApi.MAX_KEY_LENGTH + 1)), "long key");
        expectRejected(b -> b.writeUUID(uuid).writeByte(0).writeVarInt(1).writeVarInt(1_000_000), "string claims a megabyte");
        expectRejected(b -> b.writeUUID(uuid).writeByte(0).writeVarInt(3).writeUtf("a").writeFloat(1), "entries missing");

        Random random = new Random(42);
        for (int i = 0; i < 200_000; i++) {
            byte[] data = new byte[random.nextInt(200)];
            random.nextBytes(data);
            FriendlyByteBuf in = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            try {
                AppearanceData decoded = AppearanceData.read(in);
                require(decoded.values().size() <= ServerApi.MAX_ENTRIES, "entry limit");
                decoded.values().keySet().forEach(k -> require(k.length() <= ServerApi.MAX_KEY_LENGTH, "key limit"));
            } catch (RuntimeException expected) { // Minecraft turns any of these into a clean disconnect
                cases++;
            }
        }
        System.out.println("ServerApiDecodeTest: " + cases + " cases passed");
    }

    private interface Filler {
        void fill(FriendlyByteBuf buffer);
    }

    private static void expectRejected(Filler filler, String what) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        filler.fill(buffer);
        try {
            AppearanceData.read(buffer);
        } catch (RuntimeException expected) {
            cases++;
            return;
        }
        throw new AssertionError(what + " was accepted");
    }

    private static void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
        cases++;
    }
}
