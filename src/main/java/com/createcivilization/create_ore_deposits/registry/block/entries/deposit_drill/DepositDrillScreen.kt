package com.createcivilization.create_ore_deposits.registry.block.entries.deposit_drill

import com.createcivilization.create_ore_deposits.network.UpgradeDrillPayload

import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.neoforge.network.PacketDistributor

class DepositDrillScreen(menu: DepositDrillMenu, inventory: Inventory, title: Component) :
	AbstractContainerScreen<DepositDrillMenu>(menu, inventory, title) {

	private var upgradeButton: Button? = null

	override fun init() {
		super.init()
		titleLabelX = (imageWidth - font.width(title)) / 2

		// sits in the empty top right of the existing background, so the GUI never changes size.
		upgradeButton = Button.builder(Component.translatable("create_ore_deposits.gui.drill.upgrade")) {
			PacketDistributor.sendToServer(UpgradeDrillPayload(menu.blockPos))
		}
			.bounds(
				leftPos + DepositDrillMenu.UPGRADE_BUTTON_X,
				topPos + DepositDrillMenu.UPGRADE_BUTTON_Y,
				DepositDrillMenu.UPGRADE_BUTTON_WIDTH,
				DepositDrillMenu.UPGRADE_BUTTON_HEIGHT
			)
			.build()
			.also { addRenderableWidget(it) }
	}

	override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
		// the level only changes on the server and the block entity syncs it, so re-read it every
		// frame rather than caching it
		refreshUpgradePanel()
		super.render(guiGraphics, mouseX, mouseY, partialTick)
		renderTooltip(guiGraphics, mouseX, mouseY)
	}

	// TODO: once the lube/coolant tanks are synced to the client, draw them here as gauges, like
	//  the fluid storage in those backpack mods
	override fun renderBg(guiGraphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
		guiGraphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight)

		if (!isInfiniteMode()) return
		guiGraphics.blit(
			SLOT_TEXTURE,
			leftPos + DepositDrillMenu.UPGRADE_SLOT_X - 1,
			topPos + DepositDrillMenu.UPGRADE_SLOT_Y - 1,
			7,
			83,
			18,
			18
		)
	}

	override fun renderLabels(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int) {
		super.renderLabels(guiGraphics, mouseX, mouseY)
		if (!isInfiniteMode()) return

		val drill = drill() ?: return

		val levelText: Component = Component.translatable(
			"create_ore_deposits.gui.drill.level",
			drill.getUpgradeLevel()
		)
		guiGraphics.drawString(
			font,
			levelText,
			DepositDrillMenu.UPGRADE_PANEL_CENTER_X - font.width(levelText) / 2,
			DepositDrillMenu.UPGRADE_LEVEL_LABEL_Y,
			LABEL_COLOR,
			false
		)

		val priceText: Component = if (drill.isMaxUpgradeLevel()) {
			Component.translatable("create_ore_deposits.gui.drill.price.maxed")
		} else {
			Component.translatable("create_ore_deposits.gui.drill.price", drill.getNextUpgradeCost())
		}
		guiGraphics.drawString(
			font,
			priceText,
			DepositDrillMenu.UPGRADE_PANEL_CENTER_X - font.width(priceText) / 2,
			DepositDrillMenu.UPGRADE_PRICE_LABEL_Y,
			HINT_COLOR,
			false
		)
	}

	private fun refreshUpgradePanel() {
		val button: Button = upgradeButton ?: return
		val drill = drill()
		val infinite: Boolean = drill?.isInfiniteMode() ?: false

		button.visible = infinite
		button.active = infinite && drill != null && !drill.isMaxUpgradeLevel() && canPayForNextUpgrade(drill)
	}

	private fun canPayForNextUpgrade(drill: DepositDrillBlockEntity): Boolean {
		val payment: ItemStack = menu.getSlot(DepositDrillMenu.UPGRADE_SLOT_INDEX).item
		return payment.`is`(Items.DIAMOND) && payment.count >= drill.getNextUpgradeCost()
	}

	private fun isInfiniteMode(): Boolean = drill()?.isInfiniteMode() ?: false

	private fun drill(): DepositDrillBlockEntity? =
		minecraft?.level?.getBlockEntity(menu.blockPos) as? DepositDrillBlockEntity

	companion object {
		private val BACKGROUND: ResourceLocation =
			ResourceLocation.withDefaultNamespace("textures/gui/container/dispenser.png")

		private val SLOT_TEXTURE: ResourceLocation = AbstractContainerScreen.INVENTORY_LOCATION

		// matches the title and inventory labels vanilla draws
		private const val LABEL_COLOR: Int = 0x404040

		// dimmer, for the price under the button
		private const val HINT_COLOR: Int = 0x808080
	}
}
