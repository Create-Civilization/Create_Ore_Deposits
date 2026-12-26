package com.createcivilization.create_ore_deposits.mode

import com.createcivilization.create_ore_deposits.config.Config
import com.createcivilization.create_ore_deposits.util.logE
import com.createcivilization.create_ore_deposits.util.logI
import com.createcivilization.create_ore_deposits.util.logW

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.StringRepresentable
import net.minecraft.world.level.Level
import net.minecraft.world.level.saveddata.SavedData
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.event.level.LevelEvent
import java.util.function.BiFunction
import java.util.function.Supplier

/*
 * Which mode a world runs in, where that choice lives, and how it gets frozen.
 *
 * A world picks a mode on its first load and keeps it: the world creation screen in single-player,
 * or the toml on a dedicated server.
 */

enum class DepositMode(private val serializedName: String) : StringRepresentable {

	FINITE("finite"),
	INFINITE("infinite");

	override fun getSerializedName(): String = serializedName

	val displayName: Component
		get() = Component.translatable("create_ore_deposits.deposit_mode.$serializedName")

	val description: Component
		get() = Component.translatable("create_ore_deposits.deposit_mode.$serializedName.info")

	companion object {

		fun byName(name: String): DepositMode = entries.firstOrNull {
			it.name.equals(name, ignoreCase = true) || it.serializedName.equals(name, ignoreCase = true)
		} ?: FINITE
	}
}

// What the toml asks for, or FINITE before that config is loaded, since asking too early throws.
// Only a dedicated server ever consults this.
private fun configuredMode(): DepositMode =
	if (Config.serverSpec.isLoaded) Config.SERVER.DEPOSIT_MODE.mode else DepositMode.FINITE

class DepositModeData private constructor(private var mode: DepositMode?) : SavedData() {

	fun mode(): DepositMode? = mode

	// write-once. a world that already has a mode keeps it, whatever asks.
	fun setMode(value: DepositMode) {
		val existing = mode
		if (existing != null) {
			if (existing != value) logE(
				"Refused to switch this world's deposit mode from ${existing.name} to ${value.name}: " +
					"a world's mode is permanent. New worlds only."
			)
			return
		}
		mode = value
		setDirty()
	}

	override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
		mode?.let { tag.putString(MODE_KEY, it.serializedName) }
		return tag
	}

	companion object {

		@JvmField
		val DATA_NAME: String = "create_ore_deposits_deposit_mode"

		private const val MODE_KEY: String = "DepositMode"

		private fun create(tag: CompoundTag): DepositModeData {
			val stored = tag.getString(MODE_KEY)
			return DepositModeData(if (stored.isEmpty()) null else DepositMode.byName(stored))
		}

		@JvmField
		val FACTORY: SavedData.Factory<DepositModeData> = SavedData.Factory(
			Supplier { DepositModeData(null) },
			BiFunction { tag: CompoundTag, _: HolderLookup.Provider -> create(tag) }
		)
	}
}

// The mode the running world actually uses. 
// Locked on overworld load, cleared on unload, pushed to clients by the server when they join.
data object WorldDepositMode {

	@Volatile
	private var lockedMode: DepositMode? = null

	fun current(): DepositMode = lockedMode ?: DepositMode.FINITE

	fun currentOrNull(): DepositMode? = lockedMode

	fun isInfinite(): Boolean = current() == DepositMode.INFINITE

	// the running world's mode, set once per load. can't be swapped under a live world.
	fun lock(mode: DepositMode) {
		val existing = lockedMode
		if (existing != null && existing != mode) {
			logE(
				"This world is locked to ${existing.name} deposits; ignoring an attempt to " +
					"switch it to ${mode.name}."
			)
			return
		}
		lockedMode = mode
	}

	// a client's copy, straight from the server
	fun syncFromServer(mode: DepositMode) {
		lockedMode = mode
	}

	fun unlock() {
		lockedMode = null
	}
}

// How a world's mode gets decided the first time it loads.
internal fun resolveDepositMode(
	stored: DepositMode?,
	pickedDuringCreation: DepositMode?,
	dedicatedServer: Boolean,
	configured: DepositMode
): DepositMode = when {
	stored != null -> stored
	pickedDuringCreation != null -> pickedDuringCreation
	// single-player worlds get their mode from the creation screen, so an un-picked one is finite.
	dedicatedServer -> configured
	else -> DepositMode.FINITE
}

// One-shot handoff from the world creation screen to the world it is about to create. A dedicated
// server never sets this, so it always falls through to the toml value.
object PendingWorldMode {

	@Volatile
	private var pending: DepositMode? = null

	fun set(mode: DepositMode?) {
		pending = mode
	}

	// read-and-clear, so a stale pick can't leak into a second world in the same session
	fun consume(): DepositMode? {
		val value = pending
		pending = null
		return value
	}
}

// What the world creation screen's toggle currently shows.
object WorldCreationModeSelection {

	@Volatile
	private var choice: DepositMode? = null

	fun current(): DepositMode = choice ?: DepositMode.FINITE

	// What the player actually picked, or null if they never touched the toggle. Only a real pick
	fun explicitChoice(): DepositMode? = choice

	fun set(mode: DepositMode) {
		choice = mode
	}

	// A pick belongs to the world it was made for, so it is dropped when that screen closes.
	fun clear() {
		choice = null
	}
}

// Freezes the mode into the world, once. Hooks the overworld's load, which happens before spawn
// generation, so worldgen already sees the right mode. The first load writes the record, every load
// after that reads it back, so neither the config nor the toggle can change it any more.
object DepositModeLock {

	@SubscribeEvent
	fun onLevelLoad(event: LevelEvent.Load) {
		val level = event.level as? ServerLevel ?: return
		// only the overworld holds the record, and it loads first
		if (level.dimension() != Level.OVERWORLD) return

		val data = level.dataStorage.computeIfAbsent(DepositModeData.FACTORY, DepositModeData.DATA_NAME)
		val stored = data.mode()
		val pickedInWorldCreation = PendingWorldMode.consume()
		val dedicated = level.server.isDedicatedServer
		val configured = configuredMode()
		val resolved = resolveDepositMode(stored, pickedInWorldCreation, dedicated, configured)

		if (stored == null) {
			// brand new world, or one from before this feature: pick now and freeze it
			data.setMode(resolved)
			// save now rather than on the next autosave, so a world that dies in its first few
			// minutes doesn't come back up with nothing recorded
			level.dataStorage.save()
			val how = when {
				pickedInWorldCreation != null -> "chosen during world creation"
				dedicated -> "taken from the server config"
				else -> "defaulted, this world was created without a pick"
			}
			logI(
				"Locked deposit mode for this world to ${resolved.name} ($how). " +
					"This cannot be changed for this world."
			)
		} else {
			if (pickedInWorldCreation != null && pickedInWorldCreation != stored) {
				logW(
					"A deposit mode of ${pickedInWorldCreation.name} was picked during world creation, but this " +
						"world was already locked to ${stored.name}. Keeping ${stored.name}."
				)
			}
			if (dedicated && configured != stored) {
				logW(
					"The server config asks for ${configured.name} deposit mode but this world is locked to " +
						"${stored.name}. A world's mode is permanent; the config only applies to new worlds. " +
						"Create a new world (or point the server at a different world folder) to change it."
				)
			}
		}

		WorldDepositMode.lock(resolved)
	}

	@SubscribeEvent
	fun onLevelUnload(event: LevelEvent.Unload) {
		val level = event.level as? ServerLevel ?: return
		if (level.dimension() != Level.OVERWORLD) return
		// the next world relocks itself, this just stops a stale mode surviving into it
		WorldDepositMode.unlock()
	}
}
