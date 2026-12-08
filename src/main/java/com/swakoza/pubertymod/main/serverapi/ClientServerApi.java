/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import com.swakoza.pubertymod.main.networking.SwakozaSync;
import com.swakoza.pubertymod.platform.Network;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

import java.util.UUID;

/** Client side of the server API: handles {@link PolicyPacket} and {@link AppearancePacket}, sends hello and uploads. */
@Environment(EnvType.CLIENT)
public final class ClientServerApi {
    private ClientServerApi() {}

    /** Every client tick: introduce ourselves once the server has registered the hello channel. */
    public static void tick(MinecraftClient client) {
        if (client.player == null) return;
        ServerRules.setSelf(client.player.getUuid());
        if (ServerRules.helloSent()) return;
        if (Network.canSendToServer(HelloPacket.PACKET_ID)) {
            Network.sendToServer(new HelloPacket(ServerApi.PROTOCOL_VERSION));
            ServerRules.markHelloSent();
        }
    }

    /**
     * A proxy moved us to another server: the connection is new but there was no disconnect. Forget the last server's
     * rules and locks, so we say hello to the new one, and share our own look with it again.
     */
    public static void onServerChanged(@javax.annotation.Nullable UUID self) {
        java.util.Set<UUID> wereLocked = ServerRules.lockedPlayers();
        ServerRules.reset();
        SwakozaSync.clearRequestedPlayerData();
        for (UUID uuid : wereLocked) {
            if (!uuid.equals(self)) PlayerConfig.loadCachedPlayer(uuid, false);
        }
        if (self != null) PlayerConfig.loadCachedPlayer(self, true);
    }

    /**
     * The player switched between the server's looks and their own (the toggle in the player list). Off: every
     * other player as set on this computer (their file here, or the defaults), and our own look from our file.
     * On: say hello again, and the server sends its rules and everyone's look.
     */
    public static void setServerSync(boolean on, @javax.annotation.Nullable UUID self, boolean hostingWorld) {
        if (SyncSetting.serverSync() == on) return;
        SyncSetting.setServerSync(on);
        // In a world we host, the server's looks are this computer's anyway (and the server shares the cache).
        if (hostingWorld) return;
        if (on) {
            ServerRules.sayHelloAgain();
            SwakozaSync.clearRequestedPlayerData();
            return;
        }
        boolean selfWasLocked = self != null && ServerRules.isLocked(self);
        ServerRules.clearLocks();
        for (UUID uuid : java.util.List.copyOf(SwakozaPubertyMod.PLAYER_CACHE.keySet())) {
            if (uuid.equals(self)) continue;
            SwakozaPubertyMod.PLAYER_CACHE.put(uuid, new PlayerConfig(uuid));
        }
        if (selfWasLocked) PlayerConfig.loadCachedPlayer(self, true);
    }

    public static void onPolicy(PolicyPacket policy) {
        if (policy.protocolVersion() < 1) return;
        ServerRules.applyPolicy(policy);
    }

    public static void onAppearance(AppearancePacket packet, PlayerEntity self) {
        if (!ServerRules.followsServer()) return; // the player chose to see everyone as set on this computer
        AppearanceData data = packet.data();
        UUID uuid = data.uuid();
        boolean isSelf = self != null && uuid.equals(self.getUuid());

        if (!data.locked()) {
            boolean wasLocked = ServerRules.unlock(uuid);
            if (isSelf) {
                // Our own look comes from our own file; after a lock ends, go back to it and share it again.
                if (wasLocked) PlayerConfig.loadCachedPlayer(uuid, true);
                return;
            }
        }

        PlayerConfig plr = SwakozaPubertyMod.getOrAddRemotePlayer(uuid);
        if (plr == null) return;

        if (data.locked()) {
            ServerRules.lock(uuid);
            data.applyTo(plr);
            plr.syncStatus = PlayerConfig.SyncStatus.SYNCED;
            SwakozaSync.markPlayerDataReceived(uuid);
            return;
        }
        if (ServerRules.allowLocalOverrides() && plr.hasLocalConfig()) {
            plr.syncStatus = PlayerConfig.SyncStatus.CACHED;
        } else {
            data.applyTo(plr);
            plr.syncStatus = PlayerConfig.SyncStatus.SYNCED;
        }
        SwakozaSync.markPlayerDataReceived(uuid);
    }

    /**
     * Sends our look in the server API format when a server plugin manages this connection; returns false to use
     * the old packets. Servers running the mod itself register the channel but never send a policy, so they keep
     * getting the old packets.
     */
    public static boolean upload(PlayerConfig plr) {
        if (ServerRules.isLocked(plr.uuid)) return true; // the server decides how we look; nothing to share
        if (!ServerRules.isManaged() || !Network.canSendToServer(AppearancePacket.PACKET_ID)) return false;
        Network.sendToServer(new AppearancePacket(AppearanceData.of(plr, false)));
        return true;
    }
}
