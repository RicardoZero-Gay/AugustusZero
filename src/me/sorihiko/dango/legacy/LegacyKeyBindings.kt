package me.sorihiko.dango.legacy

import me.sorihiko.dango.platform.KeyBindingLink
import me.sorihiko.dango.platform.PlayerAction
import me.sorihiko.dango.platform.PlayerKeyBinding
import me.sorihiko.dango.platform.savedPlayerKeys
import net.minecraft.client.settings.KeyBinding

/**
 * Augustus 版按键绑定。
 *
 * 原版用 Forge 的 ClientRegistry.registerKeyBinding()；这里直接挂到
 * GameSettings.keyBindings 数组上，1.8.9 的原版逻辑就会负责按键分发，
 * KeyBinding.resetKeyBindingArrayAndHash() / settings.saveOptions() 也照常工作。
 */
object LegacyKeyBindings {
    private val mappings by lazy {
        PlayerAction.values().associateWith { KeyBinding(it.translationKey, it.defaultKey, "key.categories.dangomusic") }
    }
    private var registered = false
    private var links: List<KeyBindingLink>? = null

    @JvmStatic
    fun register() {
        if (registered) return
        val settings = mc?.gameSettings ?: return
        val existing = settings.keyBindings.toMutableList()
        for (binding in mappings.values) {
            if (existing.none { it.keyDescription == binding.keyDescription }) {
                existing.add(binding)
            }
        }
        settings.keyBindings = existing.toTypedArray()
        KeyBinding.resetKeyBindingArrayAndHash()
        registered = true
    }

    fun sync(bindings: List<PlayerKeyBinding>) {
        if (!registered) return
        val settings = mc?.gameSettings ?: return
        var dirty = false
        if (links == null) {
            val saved = savedPlayerKeys(mc.mcDataDir.toPath().resolve("options.txt"))
            links = bindings.map { binding ->
                val mapping = mappings.getValue(binding.action)
                val before = mapping.keyCode
                KeyBindingLink(binding, { mapping.keyCode }, { mapping.keyCode = it },
                    saved[binding.action.translationKey]?.toIntOrNull())
                    .also { if (mapping.keyCode != before) dirty = true }
            }
        }
        links!!.forEach { if (it.sync()) dirty = true }
        if (dirty) {
            KeyBinding.resetKeyBindingArrayAndHash()
            settings.saveOptions()
        }
    }
}
