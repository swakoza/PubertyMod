/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import com.swakoza.pubertymod.platform.Platform;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * The player's choice between the server's looks and their own: with server sync off, the mod ignores what servers
 * send (and their limits and locks) and shows every player as set on this computer. The player's own look is still
 * shared, so others can see it. Kept in config/pubertymod/client.properties.
 */
public final class SyncSetting {
    private SyncSetting() {}

    private static final String KEY = "server_sync";
    private static volatile Boolean serverSync;

    public static boolean serverSync() {
        Boolean value = serverSync;
        if (value == null) serverSync = value = load();
        return value;
    }

    public static void setServerSync(boolean value) {
        serverSync = value;
        Properties properties = new Properties();
        properties.setProperty(KEY, Boolean.toString(value));
        try {
            Files.createDirectories(file().getParent());
            try (Writer out = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                properties.store(out, "Puberty client settings");
            }
        } catch (IOException | RuntimeException ignored) {
            // The choice still holds for this session.
        }
    }

    private static boolean load() {
        Properties properties = new Properties();
        try (Reader in = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
            properties.load(in);
        } catch (IOException | RuntimeException ignored) {
            return true;
        }
        return !"false".equalsIgnoreCase(properties.getProperty(KEY, "true").trim());
    }

    private static Path file() {
        return Platform.configDir().resolve("pubertymod").resolve("client.properties");
    }
}
