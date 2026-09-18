package com.createcivilization.create_ore_deposits.mixin

import com.createcivilization.create_ore_deposits.registry.item.DrillTipItem

import net.minecraft.core.RegistryAccess
import net.minecraft.world.inventory.AnvilMenu
import net.minecraft.world.inventory.EnchantmentMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.EnchantmentInstance
import net.minecraft.world.item.enchantment.ItemEnchantments
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.Redirect
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(AnvilMenu::class)
open class AnvilMenuMixin {

	@Redirect(
		method = ["createResult"],
		at = At("INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;setEnchantments(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/enchantment/ItemEnchantments;)V")
	)
	private fun createOreDepositsClampDrillTipAnvilEnchantments(
		stack: ItemStack,
		enchantments: ItemEnchantments
	) {
		EnchantmentHelper.setEnchantments(stack, DrillTipItem.clampEnchantments(stack, enchantments))
	}
}

@Mixin(EnchantmentMenu::class)
open class EnchantmentMenuMixin {

	@Inject(method = ["getEnchantmentList"], at = [At("RETURN")], cancellable = true)
	private fun createOreDepositsClampDrillTipEnchantments(
		registryAccess: RegistryAccess,
		stack: ItemStack,
		slot: Int,
		cost: Int,
		cir: CallbackInfoReturnable<List<EnchantmentInstance>>
	) {
		val clamped: List<EnchantmentInstance> = DrillTipItem.clampInstances(stack, cir.returnValue)
		if (clamped !== cir.returnValue) cir.returnValue = clamped
	}
}
