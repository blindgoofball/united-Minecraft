package com.nibblenerds.unitedminecraft.fabric;

import com.nibblenerds.unitedminecraft.cane.WhiteCane;
import com.nibblenerds.unitedminecraft.share.ShareCommand;
import com.nibblenerds.unitedminecraft.share.ShareRelay;
import com.nibblenerds.unitedminecraft.share.SharePayloads;
import com.nibblenerds.unitedminecraft.structure.StructureScanner;
import com.nibblenerds.unitedminecraft.structure.StructuresNearbyPayload;
import com.nibblenerds.unitedminecraft.world.WorldIdPayload;
import com.nibblenerds.unitedminecraft.world.WorldIdRelay;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

/**
 * Fabric's common (both-sides) entrypoint - the only part of the mod that runs on a server. It
 * powers structure voices: {@link StructureScanner} runs on the integrated server in single
 * player, and on a dedicated server when the mod is installed there too. Players without the
 * mod never receive anything from it, and the mod on a client works as before on a server
 * without it.
 */
public class UnitedMinecraftFabricCommon implements ModInitializer {
	private static final StructureScanner.Network NETWORK = new StructureScanner.Network() {
		@Override
		public boolean canSend(ServerPlayer player) {
			return ServerPlayNetworking.canSend(player, StructuresNearbyPayload.TYPE);
		}

		@Override
		public void send(ServerPlayer player, StructuresNearbyPayload payload) {
			ServerPlayNetworking.send(player, payload);
		}
	};

	private static final ShareRelay.Network SHARE_NETWORK = new ShareRelay.Network() {
		@Override
		public boolean canReceive(ServerPlayer player) {
			return ServerPlayNetworking.canSend(player, SharePayloads.Offer.TYPE);
		}

		@Override
		public void sendTargets(ServerPlayer player, SharePayloads.Targets payload) {
			ServerPlayNetworking.send(player, payload);
		}

		@Override
		public void sendOffer(ServerPlayer player, SharePayloads.Offer payload) {
			ServerPlayNetworking.send(player, payload);
		}
	};

	private static final WorldIdRelay.Network WORLD_ID_NETWORK = new WorldIdRelay.Network() {
		@Override
		public boolean canReceive(ServerPlayer player) {
			return ServerPlayNetworking.canSend(player, WorldIdPayload.TYPE);
		}

		@Override
		public void send(ServerPlayer player, WorldIdPayload payload) {
			ServerPlayNetworking.send(player, payload);
		}
	};

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.clientboundPlay().register(StructuresNearbyPayload.TYPE, StructuresNearbyPayload.STREAM_CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> StructureScanner.tick(server, NETWORK));
		PayloadTypeRegistry.clientboundPlay().register(WorldIdPayload.TYPE, WorldIdPayload.STREAM_CODEC);
		ServerPlayConnectionEvents.JOIN.register(
				(handler, sender, server) -> WorldIdRelay.onJoin(handler.getPlayer(), WORLD_ID_NETWORK));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			StructureScanner.clear();
			ShareRelay.clear();
			WorldIdRelay.clear();
			WhiteCane.clear();
		});

		ServerTickEvents.END_SERVER_TICK.register(WhiteCane::tick);
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				WhiteCane.onUse(serverPlayer, hand);
			}
			return InteractionResult.PASS;
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
				player instanceof ServerPlayer attacker && entity instanceof ServerPlayer victim
						&& WhiteCane.onAttack(attacker, victim) ? InteractionResult.SUCCESS : InteractionResult.PASS);

		PayloadTypeRegistry.serverboundPlay().register(SharePayloads.TargetsRequest.TYPE, SharePayloads.TargetsRequest.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SharePayloads.Targets.TYPE, SharePayloads.Targets.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SharePayloads.Send.TYPE, SharePayloads.Send.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SharePayloads.Offer.TYPE, SharePayloads.Offer.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SharePayloads.TargetsRequest.TYPE,
				(payload, context) -> ShareRelay.onTargetsRequest(context.player(), SHARE_NETWORK));
		ServerPlayNetworking.registerGlobalReceiver(SharePayloads.Send.TYPE,
				(payload, context) -> ShareRelay.onSend(context.player(), payload, SHARE_NETWORK));
		CommandRegistrationCallback.EVENT.register(
				(dispatcher, registryAccess, environment) -> ShareCommand.register(dispatcher, SHARE_NETWORK));
	}
}
