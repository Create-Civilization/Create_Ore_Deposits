package com.createcivilization.create_ore_deposits

import com.createcivilization.create_ore_deposits.ponder.CODPonderPlugin
import com.createcivilization.create_ore_deposits.registry.block.entries.deposit_drill.DepositDrillBlockModels
import com.createcivilization.create_ore_deposits.registry.block.entries.deposit_drill.DepositDrillBlockModel
import com.createcivilization.create_ore_deposits.registry.fluid.FluidTierTooltips
import com.createcivilization.create_ore_deposits.util.logI
import com.createcivilization.create_ore_deposits.util.logW
import com.createcivilization.create_ore_deposits.util.asResource

import net.createmod.ponder.foundation.PonderIndex
import net.minecraft.client.model.geom.ModelLayerLocation

import net.neoforged.api.distmarker.Dist
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions
import net.neoforged.neoforge.client.gui.ConfigurationScreen
import net.neoforged.neoforge.client.gui.IConfigScreenFactory

import thedarkcolour.kotlinforforge.neoforge.forge.FORGE_BUS
import thedarkcolour.kotlinforforge.neoforge.forge.LOADING_CONTEXT
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS

@Mod(value = CreateOreDeposits.MOD_ID, dist = [Dist.CLIENT])
data object CreateOreDepositsClient {

	init {
		val container = LOADING_CONTEXT.activeContainer
		if (container != null) registerConfigScreen(container)
		else logW("No loading container while setting up, the deposit mode entry stays visible in the config screen.")

		MOD_BUS.addListener(this::clientInit)
		MOD_BUS.addListener(this::onRegisterLayerDefinitions)
	}

	// A client never gets to pick a world's mode. 
	// in single-player its picked at world creation
	// on a server the server it can be changed from the config files
	private fun registerConfigScreen(container: ModContainer) {
		container.registerExtensionPoint(IConfigScreenFactory::class.java) {
			IConfigScreenFactory { mod, parent ->
				ConfigurationScreen(
					mod,
					parent,
					ConfigurationScreen.ConfigurationSectionScreen.Filter { context, key, original ->
						hideDepositModeEntry(context, key, original)
					}
				)
			}
		}
	}

	private fun hideDepositModeEntry(
		context: ConfigurationScreen.ConfigurationSectionScreen.Context,
		key: String,
		original: ConfigurationScreen.ConfigurationSectionScreen.Element?
	): ConfigurationScreen.ConfigurationSectionScreen.Element? =
		if (key == DEPOSIT_MODE_KEY && context.keylist().contains(DEPOSIT_MODE_SECTION)) null else original

	@Suppress("UnusedExpression") // Calls static initialiser
	fun clientInit(event: FMLClientSetupEvent) {
		logI("In client init!")
		DepositDrillBlockModels
		PonderIndex.addPlugin(CODPonderPlugin)
		FORGE_BUS.register(FluidTierTooltips)
	}

	fun onRegisterLayerDefinitions(event: RegisterLayerDefinitions) {
		event.registerLayerDefinition(DRILL_LAYER, DepositDrillBlockModel::createModel)
	}

	@JvmField
	val DRILL_LAYER: ModelLayerLocation = ModelLayerLocation("drill".asResource(), "main")

	private const val DEPOSIT_MODE_SECTION: String = "deposit_mode"
	private const val DEPOSIT_MODE_KEY: String = "mode"
}
