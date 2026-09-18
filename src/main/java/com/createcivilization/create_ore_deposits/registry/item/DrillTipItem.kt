package com.createcivilization.create_ore_deposits.registry.item

import net.minecraft.core.Holder
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.EnchantmentInstance
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.item.enchantment.ItemEnchantments
import java.util.ArrayList


// A drill tip is Disposable, and allowed exactly two enchantments: Unbreaking I and Fortune III.

class DrillTipItem(properties: Properties) : Item(properties) {


	override fun getEnchantmentValue(stack: ItemStack): Int = ENCHANTMENT_VALUE

	override fun supportsEnchantment(stack: ItemStack, enchantment: Holder<Enchantment>): Boolean =
		isAllowedEnchantment(enchantment)

	override fun isPrimaryItemFor(stack: ItemStack, enchantment: Holder<Enchantment>): Boolean =
		isAllowedEnchantment(enchantment)

	companion object {

		const val ENCHANTMENT_VALUE: Int = 30

		@JvmStatic
		fun isAllowedEnchantment(enchantment: Holder<Enchantment>): Boolean {
			val key: ResourceKey<Enchantment> = enchantment.unwrapKey().orElse(null) ?: return false
			return key == Enchantments.UNBREAKING || key == Enchantments.FORTUNE
		}

		@JvmStatic
		fun maxLevelFor(enchantment: Holder<Enchantment>): Int {
			val key: ResourceKey<Enchantment> = enchantment.unwrapKey().orElse(null) ?: return 0
			return when (key) {
				Enchantments.UNBREAKING -> 1
				Enchantments.FORTUNE -> 3
				else -> 0
			}
		}

		@JvmStatic
		fun clampEnchantments(stack: ItemStack, enchantments: ItemEnchantments): ItemEnchantments {
			if (stack.item !is DrillTipItem) return enchantments

			var changed = false
			val clamped = ItemEnchantments.Mutable(ItemEnchantments.EMPTY)

			for (holder in enchantments.keySet()) {
				val max: Int = maxLevelFor(holder)
				if (max <= 0) {
					changed = true
					continue
				}
				val level: Int = enchantments.getLevel(holder)
				if (level > max) changed = true
				clamped.set(holder, level.coerceAtMost(max))
			}

			return if (changed) clamped.toImmutable() else enchantments
		}

		@JvmStatic
		fun clampInstances(
			stack: ItemStack,
			instances: List<EnchantmentInstance>
		): List<EnchantmentInstance> {
			if (stack.item !is DrillTipItem) return instances

			var changed = false
			val clamped = ArrayList<EnchantmentInstance>(instances.size)

			for (instance in instances) {
				val max: Int = maxLevelFor(instance.enchantment)
				if (max <= 0) {
					changed = true
					continue
				}
				val level: Int = instance.level
				if (level > max) changed = true
				clamped += EnchantmentInstance(instance.enchantment, level.coerceAtMost(max))
			}

			return if (changed) clamped else instances
		}
	}
}
