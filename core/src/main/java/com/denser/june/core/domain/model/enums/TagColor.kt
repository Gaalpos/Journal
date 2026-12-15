package com.denser.june.core.domain.model.enums

/**
 * A colour chosen for a tag's avatar. Stored by name, so the app can pick shades that suit
 * the light and dark themes. A tag with no colour uses its category's colour.
 */
enum class TagColor {
    Red, Orange, Amber, Yellow, Lime, Green, Teal, Cyan, Blue, Indigo, Purple, Pink, Brown, Slate;

    companion object {
        fun fromName(name: String?): TagColor? = entries.firstOrNull { it.name == name }
    }
}
