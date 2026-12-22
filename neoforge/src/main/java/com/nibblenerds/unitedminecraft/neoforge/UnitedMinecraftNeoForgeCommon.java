package com.nibblenerds.unitedminecraft.neoforge;

import com.nibblenerds.unitedminecraft.cane.WhiteCane;
import com.nibblenerds.unitedminecraft.share.ShareCommand;
import com.nibblenerds.unitedminecraft.share.ShareRelay;
import com.nibblenerds.unitedminecraft.share.SharePayloads;
import com.nibblenerds.unitedminecraft.structure.StructureScanner;
import com.nibblenerds.unitedminecraft.structure.StructuresNearbyPayload;
import com.nibblenerds.unitedminecraft.world.WorldIdPayload;
import com.nibblenerds.unitedminecraft.world.WorldIdRelay;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * NeoForge's common (both-sides) entrypoint - the only part of the mod that runs on a server. It
 * powers structure voices: {@link StructureScanner} runs on the integrated server in single
 * player, and on a dedicated server when the mod is installed there too. The payload is
 * registered as optional, so players without the mod can still join such a server, and the mod
 * on a client can still join a server without it. The client-side handler is registered by
 * {@link UnitedMinecraftNeoForge}.
 */
@Mod("united_minecraft")
public class UnitedMinecraftNeoForgeCommon {
	private static final StructureScanner.Network NETWORK = new StructureScanner.Network() {
		@Override
		public boolean canSend(ServerPlayer player) {
			return player.connection.hasChannel(StructuresNearbyPayload.TYPE);
		}

		@Override
		public void send(ServerPlayer player, StructuresNearbyPayload payload) {
			PacketDistributor.sendToPlayer(player, payload);
		}
	};

	private static final ShareRelay.Network SHARE_NETWORK = new ShareRelay.Network() {
		@Override
		public boolean canReceive(ServerPlayer player) {
			return player.connection.hasChannel(SharePayloads.Offer.TYPE);
		}

		@Override
		public void sendTargets(ServerPlayer player, SharePayloads.Targets payload) {
			PacketDistributor.sendToPlayer(player, payload);
		}

		@Override
		public void sendOffer(ServerPlayer player, SharePayloads.Offer payload) {
			PacketDistributor.sendToPlayer(player, payload);
		}
	};

	private static final WorldIdRelay.Network WORLD_ID_NETWORK = new WorldIdRelay.Network() {
		@Override
		public boolean canReceive(ServerPlayer player) {
			return player.connection.hasChannel(WorldIdPayload.TYPE);
		}

		@Override
		public void send(ServerPlayer player, WorldIdPayload payload) {
			PacketDistributor.sendToPlayer(player, payload);
		}
	};

	public UnitedMinecraftNeoForgeCommon(IEventBus modBus) {
		modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("1").optional()
				.playToClient(StructuresNearbyPayload.TYPE, StructuresNearbyPayload.STREAM_CODEC)
				.playToServer(SharePayloads.TargetsRequest.TYPE, SharePayloads.TargetsRequest.STREAM_CODEC,
						(payload, context) -> ShareRelay.onTargetsRequest((ServerPlayer) context.player(), SHARE_NETWORK))
				.playToClient(SharePayloads.Targets.TYPE, SharePayloads.Targets.STREAM_CODEC)
				.playToServer(SharePayloads.Send.TYPE, SharePayloads.Send.STREAM_CODEC,
						(payload, context) -> ShareRelay.onSend((ServerPlayer) context.player(), payload, SHARE_NETWORK))
				.playToClient(SharePayloads.Offer.TYPE, SharePayloads.Offer.STREAM_CODEC)
				.playToClient(WorldIdPayload.TYPE, WorldIdPayload.STREAM_CODEC));
		NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class,
				event -> WorldIdRelay.onJoin((ServerPlayer) event.getEntity(), WORLD_ID_NETWORK));
		NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> StructureScanner.tick(event.getServer(), NETWORK));
		NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class,
				event -> ShareCommand.register(event.getDispatcher(), SHARE_NETWORK));
		NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
			StructureScanner.clear();
			ShareRelay.clear();
			WorldIdRelay.clear();
			WhiteCane.clear();
		});

		NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> WhiteCane.tick(event.getServer()));
		NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, event -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				WhiteCane.onUse(player, event.getHand());
			}
		});
		NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, event -> {
			if (event.getEntity() instanceof ServerPlayer attacker && event.getTarget() instanceof ServerPlayer victim
					&& WhiteCane.onAttack(attacker, victim)) {
				event.setCanceled(true);
			}
		});
	}
}
