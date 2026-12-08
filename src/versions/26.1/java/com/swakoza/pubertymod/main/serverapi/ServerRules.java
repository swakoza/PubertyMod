/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import javax.annotation.Nullable;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the server currently allows this client to do. Only meaningful on the client; it is reset on every
 * disconnect. Without a server plugin (no {@link PolicyPacket}) everything stays allowed, as before.
 */
public final class ServerRules {
    private ServerRules() {}

    private static volatile boolean managed;
    private static volatile boolean allowEditSelf = true;
    private static volatile boolean allowEditOthers = true;
    private static volatile boolean helloSent;
    private static volatile ServerLimits limits = ServerLimits.NONE;
    /** Our own player on this connection (set every tick), whose look the limits apply to on our screen. */
    private static volatile @Nullable UUID self;
    private static final Set<UUID> LOCKED = ConcurrentHashMap.newKeySet();

    public static void reset() {
        managed = false;
        allowEditSelf = true;
        allowEditOthers = true;
        helloSent = false;
        limits = ServerLimits.NONE;
        LOCKED.clear();
    }

    /** Returns true when the server's limits changed. */
    public static boolean applyPolicy(PolicyPacket policy) {
        managed = true;
        allowEditSelf = policy.allowEditSelf();
        allowEditOthers = policy.allowEditOthers();
        boolean changed = !policy.limits().equals(limits);
        limits = policy.limits();
        return changed;
    }

    public static void setSelf(@Nullable UUID uuid) {
        self = uuid;
    }

    /** Whether we follow the server (the player's choice; see {@link SyncSetting}). */
    public static boolean followsServer() {
        return SyncSetting.serverSync();
    }

    /** The server's limits, or none when the player chose to see everything as set on this computer. */
    public static ServerLimits limits() {
        ServerLimits current = limits;
        return current.isEmpty() || followsServer() ? current : ServerLimits.NONE;
    }

    /** Like {@link #withoutLimits(Runnable)}, for a task with a result. */
    public static <T> T rawValues(java.util.function.Supplier<T> task) {
        int[] depth = RAW_DEPTH.get();
        depth[0]++;
        try {
            return task.get();
        } finally {
            depth[0]--;
        }
    }

    /** The player turned server sync off: the server's locks no longer apply on this screen. */
    public static void clearLocks() {
        LOCKED.clear();
    }

    /** The player turned server sync back on: say hello again, so the server sends its rules and everyone's look. */
    public static void sayHelloAgain() {
        helloSent = false;
    }

    /**
     * The limits for {@code uuid}'s look on our screen. Only our own unlocked look is limited here: everybody else's
     * arrives from the server already limited, and a locked look is what the server chose.
     */
    public static ServerLimits limitsFor(UUID uuid) {
        ServerLimits current = limits();
        if (current.isEmpty() || !uuid.equals(self) || isLocked(uuid)) return ServerLimits.NONE;
        return RAW_DEPTH.get()[0] > 0 ? ServerLimits.NONE : current;
    }

    static final ThreadLocal<int[]> RAW_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    /**
     * Runs {@code task} seeing the player's own values as they chose them, without the server's limits: for saving
     * them to their file and sending them to the server (which applies the limits itself, and can lift them later).
     */
    public static void withoutLimits(Runnable task) {
        int[] depth = RAW_DEPTH.get();
        depth[0]++;
        try {
            task.run();
        } finally {
            depth[0]--;
        }
    }

    /** True once a server plugin has sent its policy on this connection. */
    public static boolean isManaged() {
        return managed;
    }

    public static boolean isLocked(UUID uuid) {
        return LOCKED.contains(uuid);
    }

    public static void lock(UUID uuid) {
        LOCKED.add(uuid);
    }

    /** The players whose look the server forces right now. */
    public static Set<UUID> lockedPlayers() {
        return Set.copyOf(LOCKED);
    }

    /** Returns true when the player was locked before. */
    public static boolean unlock(UUID uuid) {
        return LOCKED.remove(uuid);
    }

    /** Whether a local file for another player may take precedence over what the server sends. */
    public static boolean allowLocalOverrides() {
        return allowEditOthers || !followsServer();
    }

    /** Null when the player may edit {@code target}; otherwise the translation key of the reason. */
    public static @Nullable String editBlockedReason(UUID target, @Nullable UUID self) {
        if (!followsServer()) return null; // everything shown is ours to set
        if (isLocked(target)) return "swakozas_puberty_mod.server.locked";
        boolean isSelf = target.equals(self);
        if (isSelf && !allowEditSelf) return "swakozas_puberty_mod.server.no_edit_self";
        if (!isSelf && !allowEditOthers) return "swakozas_puberty_mod.server.no_edit_others";
        return null;
    }

    public static boolean helloSent() {
        return helloSent;
    }

    public static void markHelloSent() {
        helloSent = true;
    }
}
