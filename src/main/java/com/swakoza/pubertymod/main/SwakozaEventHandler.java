/*
    Wildfire's Female Gender Mod is a female gender mod created for Minecraft.
    Copyright (C) 2023 WildfireRomeo

    This program is free software; you can redistribute it and/or
    modify it under the terms of the GNU Lesser General Public
    License as published by the Free Software Foundation; either
    version 3 of the License, or (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
    Lesser General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main;

import com.swakoza.pubertymod.platform.Network;

import com.swakoza.pubertymod.gui.screen.SwakozaPlayerListScreen;
import com.swakoza.pubertymod.gui.screen.WardrobeBrowserScreen;
import com.swakoza.pubertymod.compat.KeyBindingCompat;
import com.swakoza.pubertymod.main.entitydata.EntityConfig;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import com.swakoza.pubertymod.main.networking.ExtraSyncToClientPacket;
import com.swakoza.pubertymod.main.networking.SyncToClientPacket;
import com.swakoza.pubertymod.main.networking.SyncToServerPacket;
import com.swakoza.pubertymod.main.networking.SwakozaSync;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

@Environment(EnvType.CLIENT)
public class SwakozaEventHandler {
	public static final KeyBinding toggleEditGUI = KeyBindingCompat.create(
			"key.swakozas_puberty_mod.gender_menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, SwakozaPubertyMod.id("generic"));
	public static final KeyBinding editTargetPlayerGUI = KeyBindingCompat.create(
			"key.swakozas_puberty_mod.target_player_menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, SwakozaPubertyMod.id("generic"));
	private static long timer = 0;
	/** The connection we last ticked on; a proxy moving us to another server opens a new one without a disconnect. */
	private static Object lastConnection;


	public static void onEntityLoad(Entity entity, World world) {
		if(!world.isClient() || MinecraftClient.getInstance().player == null) return;
		if(entity instanceof AbstractClientPlayerEntity plr) {
			UUID uuid = plr.getUuid();
			PlayerConfig aPlr = SwakozaPubertyMod.getPlayerById(plr.getUuid());
			if(aPlr == null) {
				aPlr = new PlayerConfig(uuid);
				SwakozaPubertyMod.PLAYER_CACHE.put(uuid, aPlr);
				SwakozaPubertyMod.loadGenderInfo(uuid, uuid.equals(MinecraftClient.getInstance().player.getUuid()));
			}
		}
	}

	public static void onEntityUnload(Entity entity, World world) {
		// note that we don't attempt to unload players; they're instead only ever unloaded once we leave a world
		EntityConfig.ENTITY_CACHE.remove(entity.getUuid());
	}

	public static void onClientTick(MinecraftClient client) {
		if(client.world == null || client.player == null) return;
		Object connection = client.getNetworkHandler();
		if (connection != lastConnection) {
			if (lastConnection != null) com.swakoza.pubertymod.main.serverapi.ClientServerApi.onServerChanged(client.player.getUuid());
			lastConnection = connection;
		}

		// Only attempt to sync if the server will accept the packet, and only once every 5 ticks, or around 4 times a second
		com.swakoza.pubertymod.main.serverapi.ClientServerApi.tick(client);
		if((Network.canSendToServer(SyncToServerPacket.PACKET_ID)
				|| Network.canSendToServer(com.swakoza.pubertymod.main.serverapi.AppearancePacket.PACKET_ID)) && timer++ % 5 == 0) {
			PlayerConfig aPlr = SwakozaPubertyMod.getPlayerById(client.player.getUuid());
			// sendToServer will only actually send a packet if any changes have been made that need to be synced,
			// or if we haven't synced before.
			if(aPlr != null) SwakozaSync.sendToServer(aPlr);
		}

		if(toggleEditGUI.wasPressed() && client.currentScreen == null) {
			client.setScreen(new SwakozaPlayerListScreen());
		}

		if(editTargetPlayerGUI.wasPressed() && client.currentScreen == null) {
			openTargetPlayerMenu(client);
		}
	}

	private static void openTargetPlayerMenu(MinecraftClient client) {
        // Editing is not limited to the attack/interact reach of the vanilla crosshair.
        Entity camera = client.getCameraEntity();
        if (camera == null) return;
        Vec3d start = camera.getCameraPosVec(1.0F);
        Vec3d ray = camera.getRotationVec(1.0F).multiply(32.0);
        Vec3d end = start.add(ray);
        HitResult obstruction = client.world.raycast(new RaycastContext(start, end,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, camera));
        double distanceSquared = start.squaredDistanceTo(obstruction.getPos());
        EntityHitResult target = ProjectileUtil.raycast(camera, start, end,
                camera.getBoundingBox().stretch(ray).expand(1.0),
                entity -> entity instanceof PlayerEntity && entity != client.player && !entity.isSpectator(),
                distanceSquared);
        if (target == null || start.squaredDistanceTo(target.getPos()) >= distanceSquared) return;
        PlayerEntity targetPlayer = (PlayerEntity) target.getEntity();

		PlayerConfig targetConfig = SwakozaPubertyMod.getOrAddPlayerById(targetPlayer.getUuid());
		if(!targetPlayer.getUuid().equals(client.player.getUuid()) && targetConfig.getSyncStatus() == PlayerConfig.SyncStatus.UNKNOWN) {
			SwakozaSync.requestPlayerData(targetPlayer.getUuid());
		}
		String blocked = com.swakoza.pubertymod.main.serverapi.ServerRules.editBlockedReason(targetPlayer.getUuid(), client.player.getUuid());
		if (blocked != null) {
			client.player.sendMessage(net.minecraft.text.Text.translatable(blocked), true);
			return;
		}
		client.setScreen(new WardrobeBrowserScreen(null, targetPlayer.getUuid()));
	}

	public static void disconnect(ClientPlayNetworkHandler networkHandler, MinecraftClient client) {
		SwakozaPubertyMod.PLAYER_CACHE.clear();
		SwakozaSync.clearRequestedPlayerData();
		com.swakoza.pubertymod.main.serverapi.ServerRules.reset();
		EntityConfig.ENTITY_CACHE.clear();
		lastConnection = null;
	}
}
