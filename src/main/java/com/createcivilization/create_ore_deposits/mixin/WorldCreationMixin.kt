package com.createcivilization.create_ore_deposits.mixin

import com.createcivilization.create_ore_deposits.mode.DepositMode
import com.createcivilization.create_ore_deposits.mode.PendingWorldMode
import com.createcivilization.create_ore_deposits.mode.WorldCreationModeSelection

import com.mojang.serialization.Lifecycle
import net.minecraft.client.gui.components.CycleButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.layouts.GridLayout
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.core.LayeredRegistryAccess
import net.minecraft.network.chat.Component
import net.minecraft.server.RegistryLayer
import net.minecraft.world.level.storage.PrimaryLevelData
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.Redirect
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

// Adds the toggle to the "World" tab. The tab builds itself with a GridLayout.RowHelper
// so there is no way to append from outside; redirecting the createRowHelper call that
// makes it hands us the layout. The toggle only suggests a mode for the new world, existing worlds ignore it.

@Mixin(targets = ["net.minecraft.client.gui.screens.worldselection.CreateWorldScreen\$WorldTab"])
open class CreateWorldScreenWorldTabMixin {

	@Redirect(
		method = ["<init>"],
		at = At("INVOKE", target = "Lnet/minecraft/client/gui/layouts/GridLayout;createRowHelper(I)Lnet/minecraft/client/gui/layouts/GridLayout\$RowHelper;")
	)
	private fun createOreDepositsAddDepositModeToggle(
		layout: GridLayout,
		columns: Int
	): GridLayout.RowHelper {
		val rowHelper: GridLayout.RowHelper = layout.createRowHelper(columns)

		val toggle = CycleButton.builder<DepositMode> { mode -> mode.displayName }
			.withValues(DepositMode.FINITE, DepositMode.INFINITE)
			.withTooltip { mode: DepositMode -> Tooltip.create(mode.description) }
			.create(
				0,
				0,
				310,
				20,
				Component.translatable("create_ore_deposits.gui.world_creation.deposit_mode"),
				{ _, mode -> WorldCreationModeSelection.set(mode) }
			)
		toggle.value = WorldCreationModeSelection.current()

		// full width, and it counts as both columns of the row it lands on
		rowHelper.addChild(toggle, 2)

		return rowHelper
	}
}


@Mixin(CreateWorldScreen::class)
open class CreateWorldScreenMixin {

	@Suppress("DEPRECATION")
	@Inject(method = ["createNewWorld"], at = [At("HEAD")])
	private fun createOreDepositsPublishSelectedMode(
		specialWorldProperty: PrimaryLevelData.SpecialWorldProperty,
		registries: LayeredRegistryAccess<RegistryLayer>,
		worldGenSettingsLifecycle: Lifecycle,
		cir: CallbackInfo
	) {
		PendingWorldMode.set(WorldCreationModeSelection.explicitChoice())
	}

	@Inject(method = ["onClose"], at = [At("HEAD")])
	private fun createOreDepositsDropSelectedModeOnClose(cir: CallbackInfo) {
		PendingWorldMode.set(null)
		WorldCreationModeSelection.clear()
	}

	@Inject(method = ["popScreen"], at = [At("HEAD")])
	private fun createOreDepositsDropSelectedModeOnPop(cir: CallbackInfo) {
		PendingWorldMode.set(null)
		WorldCreationModeSelection.clear()
	}
}
