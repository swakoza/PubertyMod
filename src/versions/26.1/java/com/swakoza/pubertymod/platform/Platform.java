/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import net.fabricmc.loader.api.FabricLoader;

import javax.annotation.Nullable;
import java.nio.file.Path;

/**
 * Loader services used by the shared code. This is the Fabric version; the NeoForge and Forge builds
 * replace this file with their own class of the same name.
 */
public final class Platform {
    private Platform() {}

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static boolean isModLoaded(String id) {
        return FabricLoader.getInstance().isModLoaded(id);
    }

    public static boolean isDevelopment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    /** Version string of a loaded mod, or null. */
    public static @Nullable String modVersion(String id) {
        return FabricLoader.getInstance().getModContainer(id)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(null);
    }
}
