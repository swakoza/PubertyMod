/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.render;

import javax.annotation.Nullable;

/** Added to every {@code ModelPart} by {@code ModelPartMixin}; only the player model's parts get a role. */
public interface SwakozaModelPart {
    byte swakozapuberty$role();

    @Nullable BodyAttachment swakozapuberty$owner();

    void swakozapuberty$attach(BodyAttachment owner, byte role);
}
