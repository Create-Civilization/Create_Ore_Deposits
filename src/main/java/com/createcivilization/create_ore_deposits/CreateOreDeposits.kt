@file:Suppress("UnusedExpression") // Calling the objects implicitly invokes their initialisers
package com.createcivilization.create_ore_deposits

import com.createcivilization.create_ore_deposits.config.Config
import com.createcivilization.create_ore_deposits.mode.DepositModeLock
import com.createcivilization.create_ore_deposits.network.CreateOreDepositsNetwork
import com.createcivilization.create_ore_deposits.registry.block.CreateOreDepositsBlockEntities
import com.createcivilization.create_ore_deposits.registry.block.entries.deposit_drill.DepositDrillMenus
import com.createcivilization.create_ore_deposits.registry.block.CreateOreDepositsBlocks
import com.createcivilization.create_ore_deposits.registry.datamap.CreateOreDepositsDataMaps
import com.createcivilization.create_ore_deposits.registry.fluid.CreateOreDepositsFluids
import com.createcivilization.create_ore_deposits.registry.item.CreateOreDepositsItems
import com.createcivilization.create_ore_deposits.registry.tab.CreateOreDepositsTabs
import com.createcivilization.create_ore_deposits.registry.tag.CreateOreDepositsTags
import com.createcivilization.create_ore_deposits.registry.worldgen.CreateOreDepositsFeatures
import com.createcivilization.create_ore_deposits.registry.worldgen.CreateOreDepositsPlacementModifiers
import com.createcivilization.create_ore_deposits.util.logI

import com.simibubi.create.foundation.data.CreateRegistrate
import com.simibubi.create.foundation.item.ItemDescription
import com.simibubi.create.foundation.item.KineticStats
import com.simibubi.create.foundation.item.TooltipModifier
import net.createmod.catnip.lang.FontHelper

import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.config.ModConfig
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.server.ServerStartingEvent
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent

import thedarkcolour.kotlinforforge.neoforge.forge.FORGE_BUS
import thedarkcolour.kotlinforforge.neoforge.forge.LOADING_CONTEXT
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS

@Mod(CreateOreDeposits.MOD_ID)
data object CreateOreDeposits {

	@JvmField
	val REGISTRATE: CreateRegistrate = CreateRegistrate
		.create(MOD_ID)
		.defaultCreativeTab(CreateOreDepositsTabs.BASE_CREATIVE_TAB.key!!)
		.setTooltipModifierFactory { item ->
			ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
				.andThen(TooltipModifier.mapNull(KineticStats.create(item)))
		}
		.skipErrors(true) // Due to us not having all the textures, models, jsons, etc. yet, this avoids datagen crashing

	init {
		MOD_BUS.addListener(this::commonSetup)
		MOD_BUS.addListener(this::registerDataMapTypes)
		MOD_BUS.addListener(this::registerPayloads)

		val container: ModContainer = LOADING_CONTEXT.activeContainer!!
		container.registerConfig(ModConfig.Type.SERVER, Config.serverSpec)

		REGISTRATE.registerEventListeners(MOD_BUS)
		CreateOreDepositsFeatures.register(MOD_BUS)
		CreateOreDepositsPlacementModifiers.register(MOD_BUS)

		FORGE_BUS.register(this)
		FORGE_BUS.register(DepositModeLock)
		CreateOreDepositsItems
		CreateOreDepositsBlocks
		CreateOreDepositsBlockEntities
		DepositDrillMenus
		CreateOreDepositsFluids
		CreateOreDepositsTags
		CreateOreDepositsDataMaps

		CreateOreDepositsTabs.register(MOD_BUS)
	}

	private fun commonSetup(event: FMLCommonSetupEvent) {
		// Some common setup code
	}

	private fun registerPayloads(event: RegisterPayloadHandlersEvent) {
		CreateOreDepositsNetwork.register(event)
	}

	private fun registerDataMapTypes(event: RegisterDataMapTypesEvent) {
		event.register(CreateOreDepositsDataMaps.DEPOSIT_DATA)
		event.register(CreateOreDepositsDataMaps.COOLING_FACTOR_DATA)
		event.register(CreateOreDepositsDataMaps.LUBRICANT_FACTOR_DATA)
		event.register(CreateOreDepositsDataMaps.TIP_TIER_DATA)
	}

	@SubscribeEvent
	fun onServerStarting(event: ServerStartingEvent) {
		logI("Starting server...")

		logI("Server started successfully.")
	}

	// a joining client needs the world's mode
	@SubscribeEvent
	fun onPlayerLoggedIn(event: PlayerEvent.PlayerLoggedInEvent) {
		val player = event.entity as? ServerPlayer ?: return
		CreateOreDepositsNetwork.sendDepositMode(player)
	}

	const val MOD_ID: String = "create_ore_deposits"
}
