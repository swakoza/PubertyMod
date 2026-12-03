/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.compat;

import com.swakoza.pubertymod.platform.Platform;

/** Version checks for optional mods, independent of the mod loader. */
public final class ModVersions {
    private ModVersions() {}

    /** True when the mod is loaded with version {@code major.minor.patch} where patch >= minPatch. */
    public static boolean isLoaded(String id, int major, int minor, int minPatch) {
        String version = Platform.modVersion(id);
        if (version == null) return false;
        int[] parts = parse(version);
        if (parts[0] == major && parts[1] == minor && parts[2] >= minPatch) return true;
        com.swakoza.pubertymod.main.SwakozaPubertyMod.LOGGER.warn(
                "{} {} is not the supported {}.{}.{}+ API; using the rendered torso pose", id, version, major, minor, minPatch);
        return false;
    }

    static int[] parse(String version) {
        int[] parts = new int[3];
        String core = version.split("[+-]", 2)[0];
        String[] pieces = core.split("\\.");
        for (int i = 0; i < 3 && i < pieces.length; i++) {
            try { parts[i] = Integer.parseInt(pieces[i].replaceAll("[^0-9].*$", "")); } catch (NumberFormatException e) { parts[i] = 0; }
        }
        return parts;
    }
}
