/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.compat;

import net.minecraft.item.equipment.EquipmentModel;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.util.Identifier;

/** 1.21.2-1.21.3: the trim texture comes straight from the trim and the equipment model's Identifier. */
public final class ArmorTrimCompat {
    private ArmorTrimCompat() {}

    public static Identifier getTextureId(ArmorTrim trim, EquipmentModel.LayerType layerType, Identifier modelId) {
        return trim.getTexture(layerType, modelId);
    }
}
