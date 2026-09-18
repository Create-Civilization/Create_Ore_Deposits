package com.createcivilization.create_ore_deposits.network

import com.createcivilization.create_ore_deposits.mode.DepositMode
import com.createcivilization.create_ore_deposits.mode.WorldDepositMode
import com.createcivilization.create_ore_deposits.registry.block.entries.deposit_drill.DepositDrillBlockEntity
import com.createcivilization.create_ore_deposits.util.asResource
import com.createcivilization.create_ore_deposits.util.logW

import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.network.registration.PayloadRegistrar

class UpgradeDrillPayload(val pos: BlockPos) : CustomPacketPayload {

	override fun type(): CustomPacketPayload.Type<UpgradeDrillPayload> = TYPE

	companion object {

		@JvmField
		val TYPE: CustomPacketPayload.Type<UpgradeDrillPayload> =
			CustomPacketPayload.Type("upgrade_drill".asResource())

		@JvmField
		val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, UpgradeDrillPayload> =
			StreamCodec.composite(
				BlockPos.STREAM_CODEC,
				UpgradeDrillPayload::pos
			) { pos -> UpgradeDrillPayload(pos) }
	}
}

// Hands the world's locked mode to a client
class SyncDepositModePayload(val mode: DepositMode) : CustomPacketPayload {

	override fun type(): CustomPacketPayload.Type<SyncDepositModePayload> = TYPE

	companion object {

		@JvmField
		val TYPE: CustomPacketPayload.Type<SyncDepositModePayload> =
			CustomPacketPayload.Type("sync_deposit_mode".asResource())

		@JvmField
		val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, SyncDepositModePayload> =
			StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8,
				{ payload: SyncDepositModePayload -> payload.mode.getSerializedName() }
			) { name: String -> SyncDepositModePayload(DepositMode.byName(name)) }
	}
}

object CreateOreDepositsNetwork {

	private const val PROTOCOL_VERSION: String = "1"

	fun sendDepositMode(player: ServerPlayer) {
		PacketDistributor.sendToPlayer(player, SyncDepositModePayload(WorldDepositMode.current()))
	}

	fun register(event: RegisterPayloadHandlersEvent) {
		val registrar: PayloadRegistrar = event.registrar(PROTOCOL_VERSION)

		registrar.playToClient(
			SyncDepositModePayload.TYPE,
			SyncDepositModePayload.STREAM_CODEC
		) { payload, context ->
			context.enqueueWork { WorldDepositMode.syncFromServer(payload.mode) }
		}

		registrar.playToServer(
			UpgradeDrillPayload.TYPE,
			UpgradeDrillPayload.STREAM_CODEC
		) { payload, context ->
			context.enqueueWork {
				val player = context.player() as? ServerPlayer
				if (player == null) {
					logW("Received a drill upgrade request with no player attached, ignoring it.")
					return@enqueueWork
				}

				val level = player.level() as? ServerLevel
				if (level == null) {
					logW("Received a drill upgrade request outside the server, ignoring it.")
					return@enqueueWork
				}

				// never trust the click, so re-check the distance on the server
				if (player.distanceToSqr(
						payload.pos.x + 0.5,
						payload.pos.y + 0.5,
						payload.pos.z + 0.5
					) > 64.0
				) {
					logW("Ignoring a drill upgrade request from ${player.name.string}: too far away.")
					return@enqueueWork
				}

				val drill = level.getBlockEntity(payload.pos) as? DepositDrillBlockEntity
				if (drill == null) {
					logW("Ignoring a drill upgrade request for ${payload.pos}: no deposit drill there.")
					return@enqueueWork
				}

				drill.tryUpgrade(player)
			}
		}
	}
}
