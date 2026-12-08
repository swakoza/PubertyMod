/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.networking;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Limits how many Puberty packets one player may send to a server running the mod. Each upload is passed on to
 * every other player, so without a limit one client could make the server flood everyone.
 *
 * <p>An unmodified client sends at most 8 uploads a second (while a slider is dragged) and requests each player's
 * look once, so it never gets near these limits. Packets over the limit are dropped. Buckets belong to the player
 * object and disappear with it.
 */
public final class ServerGuard {
    private ServerGuard() {}

    /** Looks sent by the player: 40 at once, then 20 a second. */
    private static final Limit UPLOADS = new Limit(40, 20);
    /** Requests for another player's look: 256 at once (joining a full server), then 32 a second. */
    private static final Limit REQUESTS = new Limit(256, 32);

    public static boolean allowUpload(Object player) {
        return UPLOADS.allow(player);
    }

    public static boolean allowRequest(Object player) {
        return REQUESTS.allow(player);
    }

    /** Token bucket per player. */
    private static final class Limit {
        private final double burst;
        private final double perNano;
        private final Map<Object, Bucket> buckets = new WeakHashMap<>();

        Limit(double burst, double perSecond) {
            this.burst = burst;
            this.perNano = perSecond / 1_000_000_000.0;
        }

        synchronized boolean allow(Object player) {
            long now = System.nanoTime();
            Bucket bucket = this.buckets.computeIfAbsent(player, p -> new Bucket(this.burst, now));
            long elapsed = now - bucket.lastRefill;
            if (elapsed > 0) {
                bucket.tokens = Math.min(this.burst, bucket.tokens + elapsed * this.perNano);
                bucket.lastRefill = now;
            }
            if (bucket.tokens < 1) return false;
            bucket.tokens -= 1;
            return true;
        }
    }

    private static final class Bucket {
        double tokens;
        long lastRefill;

        Bucket(double tokens, long lastRefill) {
            this.tokens = tokens;
            this.lastRefill = lastRefill;
        }
    }
}
