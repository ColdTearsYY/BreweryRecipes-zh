package dev.jsinco.recipes.integration

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.inventory.ItemStack

/** Resolves CraftEngine custom item IDs without linking the optional plugin at compile time. */
object CraftEngineItemNameResolver {

    private const val CRAFT_ENGINE_PLUGIN = "CraftEngine"
    private const val ITEMS_API_CLASS = "net.momirealms.craftengine.bukkit.api.CraftEngineItems"
    private const val ITEM_MANAGER_CLASS = "net.momirealms.craftengine.bukkit.item.BukkitItemManager"

    fun displayName(itemId: String): Component? {
        val plugin = Bukkit.getPluginManager().getPlugin(CRAFT_ENGINE_PLUGIN)
            ?.takeIf { it.isEnabled }
            ?: return null

        return try {
            val loader = plugin.javaClass.classLoader
            val definition = findDefinition(itemId, loader)
            val stack = definition?.let(::buildItemStack) ?: buildItemStackFromManager(itemId, loader) ?: return null
            stack.itemMeta.takeIf { it.hasDisplayName() }?.displayName()
        } catch (_: ReflectiveOperationException) {
            null
        } catch (_: LinkageError) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun findDefinition(itemId: String, loader: ClassLoader): Any? {
        val itemsApi = loadClass(ITEMS_API_CLASS, loader) ?: return null
        val byId = itemsApi.methods.firstOrNull {
            it.name == "byId" && it.parameterCount == 1 && it.parameterTypes[0] == String::class.java
        } ?: itemsApi.methods.firstOrNull {
            it.name == "byId" && it.parameterCount == 1 && it.parameterTypes[0].simpleName == "Key"
        } ?: return null

        val argument = if (byId.parameterTypes[0] == String::class.java) {
            itemId
        } else {
            val keyClass = byId.parameterTypes[0]
            keyClass.methods.firstOrNull {
                it.name == "of" && it.parameterCount == 1 && it.parameterTypes[0] == String::class.java
            }?.invoke(null, itemId) ?: return null
        }
        return byId.invoke(null, argument)
    }

    private fun buildItemStack(definition: Any): ItemStack? {
        val buildMethod = definition.javaClass.methods.firstOrNull {
            it.name in setOf("buildBukkitItem", "buildItemStack", "buildItem") && it.parameterCount == 0
        } ?: return null
        return buildMethod.invoke(definition) as? ItemStack
    }

    private fun buildItemStackFromManager(itemId: String, loader: ClassLoader): ItemStack? {
        val managerClass = loadClass(ITEM_MANAGER_CLASS, loader) ?: return null
        val manager = managerClass.methods.firstOrNull {
            it.name == "instance" && it.parameterCount == 0
        }?.invoke(null) ?: return null

        val buildMethod = managerClass.methods.firstOrNull {
            it.name in setOf("buildItemStack", "buildCustomItemStack") &&
                it.parameterCount == 2 && it.parameterTypes[0].simpleName == "Key"
        } ?: return null
        val keyClass = buildMethod.parameterTypes[0]
        val key = keyClass.methods.firstOrNull {
            it.name == "of" && it.parameterCount == 1 && it.parameterTypes[0] == String::class.java
        }?.invoke(null, itemId) ?: return null
        return buildMethod.invoke(manager, key, null) as? ItemStack
    }

    private fun loadClass(name: String, loader: ClassLoader): Class<*>? =
        try {
            Class.forName(name, true, loader)
        } catch (_: ClassNotFoundException) {
            null
        }
}