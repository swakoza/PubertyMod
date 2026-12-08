/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main;

import com.swakoza.pubertymod.main.networking.ExtraSyncToClientPacket;
import com.swakoza.pubertymod.main.networking.SyncToClientPacket;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Fabric client entry point: wires the shared client logic to Fabric API events. */
@Environment(EnvType.CLIENT)
public class FabricClientEntrypoint implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		SwakozaPubertyMod.initClient();
		KeyBindingHelper.registerKeyBinding(SwakozaEventHandler.toggleEditGUI);
		KeyBindingHelper.registerKeyBinding(SwakozaEventHandler.editTargetPlayerGUI);
		ClientEntityEvents.ENTITY_LOAD.register(SwakozaEventHandler::onEntityLoad);
		ClientEntityEvents.ENTITY_UNLOAD.register(SwakozaEventHandler::onEntityUnload);
		ClientTickEvents.END_CLIENT_TICK.register(SwakozaEventHandler::onClientTick);
		ClientPlayConnectionEvents.DISCONNECT.register(SwakozaEventHandler::disconnect);
		ClientPlayNetworking.registerGlobalReceiver(SyncToClientPacket.PACKET_ID, (packet, context) -> packet.handle(context.player()));
		ClientPlayNetworking.registerGlobalReceiver(ExtraSyncToClientPacket.PACKET_ID, (packet, context) -> packet.handle(context.player()));
		ClientPlayNetworking.registerGlobalReceiver(com.swakoza.pubertymod.main.serverapi.PolicyPacket.PACKET_ID,
				(packet, context) -> com.swakoza.pubertymod.main.serverapi.ClientServerApi.onPolicy(packet));
		ClientPlayNetworking.registerGlobalReceiver(com.swakoza.pubertymod.main.serverapi.AppearancePacket.PACKET_ID,
				(packet, context) -> com.swakoza.pubertymod.main.serverapi.ClientServerApi.onAppearance(packet, context.player()));
	}
}
