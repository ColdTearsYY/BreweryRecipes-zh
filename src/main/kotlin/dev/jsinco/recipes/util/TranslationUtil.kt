package dev.jsinco.recipes.util

import dev.jsinco.recipes.BreweryRecipes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.translation.GlobalTranslator

object TranslationUtil {

    fun render(component: Component): Component {
        return GlobalTranslator.render(component, BreweryRecipes.recipesConfig.language)
    }

    fun renderItemName(component: Component): Component {
        return renderClientItemTranslations(render(component))
    }

    private fun renderClientItemTranslations(component: Component): Component {
        val withTranslatedChildren = component.children(component.children().map(::renderClientItemTranslations))
        if (withTranslatedChildren !is TranslatableComponent ||
            !(withTranslatedChildren.key().startsWith("item.minecraft.") || withTranslatedChildren.key().startsWith("block.minecraft."))) {
            return withTranslatedChildren
        }

        val localizedName = BreweryRecipes.instance.translator
            ?.findClientSideTranslation(withTranslatedChildren.key())
            ?: return withTranslatedChildren

        return Component.text(localizedName)
            .children(withTranslatedChildren.children())
            .style(withTranslatedChildren.style())
    }
}
