package com.denser.june.presentation.utils

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.denser.june.core.domain.model.Tag
import com.denser.june.core.domain.model.enums.TagColor

/** Container and content colours of a tag avatar or pill. */
data class TagColors(val container: Color, val content: Color)

object TagColorUi {

    /** The hue behind each colour; shades for the current theme are derived from it. */
    fun seed(color: TagColor): Color = when (color) {
        TagColor.Red -> Color(0xFFE53935)
        TagColor.Orange -> Color(0xFFF57C00)
        TagColor.Amber -> Color(0xFFFFB300)
        TagColor.Yellow -> Color(0xFFFDD835)
        TagColor.Lime -> Color(0xFF9CCC65)
        TagColor.Green -> Color(0xFF43A047)
        TagColor.Teal -> Color(0xFF00897B)
        TagColor.Cyan -> Color(0xFF00ACC1)
        TagColor.Blue -> Color(0xFF1E88E5)
        TagColor.Indigo -> Color(0xFF5C6BC0)
        TagColor.Purple -> Color(0xFF8E24AA)
        TagColor.Pink -> Color(0xFFD81B60)
        TagColor.Brown -> Color(0xFF8D6E63)
        TagColor.Slate -> Color(0xFF607D8B)
    }

    /** A soft container and a readable content colour for [color] in the current theme. */
    @Composable
    @ReadOnlyComposable
    fun colors(color: TagColor): TagColors {
        val surface = MaterialTheme.colorScheme.surface
        val isDark = surface.luminance() < 0.5f
        val seed = seed(color)
        return if (isDark) {
            TagColors(
                container = seed.copy(alpha = 0.42f).compositeOver(surface),
                content = lerp(seed, Color.White, 0.72f)
            )
        } else {
            TagColors(
                container = seed.copy(alpha = 0.28f).compositeOver(surface),
                content = lerp(seed, Color.Black, 0.55f)
            )
        }
    }

    /** The tag's own colours, or its category's when it has none. */
    @Composable
    fun colorsFor(tag: Tag): TagColors {
        tag.color?.let { return colors(it) }
        val spec = TagUiUtils.getCategoryUiSpec(tag.category)
        return TagColors(container = spec.containerColor, content = spec.color)
    }
}
