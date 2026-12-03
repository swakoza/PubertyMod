/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

import javax.annotation.Nullable;
import java.nio.file.Path;

/** Loader services used by the shared code: Forge version. */
public final class Platform {
    private Platform() {}

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    public static boolean isModLoaded(String id) {
        ModList mods = ModList.get();
        return mods != null && mods.isLoaded(id);
    }

    public static @Nullable String modVersion(String id) {
        ModList mods = ModList.get();
        if (mods == null) return null;
        return mods.getModContainerById(id).map(c -> c.getModInfo().getVersion().toString()).orElse(null);
    }

    public static boolean isDevelopment() {
        return !FMLEnvironment.production;
    }
}
