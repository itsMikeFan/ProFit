package io.github.itsmikefan.profit.feature.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.ui.draw.alpha
import io.github.itsmikefan.profit.data.GameStore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.ui.theme.Palette
import io.github.itsmikefan.profit.ui.theme.Palettes
import io.github.itsmikefan.profit.ui.theme.THEME_DYNAMIC
import io.github.itsmikefan.profit.ui.theme.THEME_SYSTEM
import io.github.itsmikefan.profit.ui.theme.ThemeStore

/** Colours a preview tile is drawn with. */
private class Swatch(val bg: Color, val surface: Color, val border: Color, val text: Color, val muted: Color, val accent: Color)

private fun Palette.swatch() = Swatch(bgApp, bgSurface, borderSubtle, textPrimary, textSecondary, accent)

private class Choice(val id: String, val name: String, val kind: String, val swatches: List<Swatch>, val locked: Boolean = false)

/** Settings block: pick one of the themes; applies instantly and is remembered. */
@Composable
fun AppearanceSection() {
    val context = LocalContext.current
    val selected by ThemeStore.state(context)
    val game by GameStore.state(context)
    val day = Palettes.first { it.id == "daylight" }.swatch()
    val night = Palettes.first { it.id == "midnight" }.swatch()
    val choices = buildList {
        add(Choice(THEME_SYSTEM, stringResource(R.string.theme_system), stringResource(R.string.theme_light_dark), listOf(day, night)))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val swatches = listOf(dynamicLightColorScheme(context), dynamicDarkColorScheme(context)).map {
                Swatch(it.background, it.surfaceContainer, it.outlineVariant, it.onSurface, it.onSurfaceVariant, it.primary)
            }
            add(Choice(THEME_DYNAMIC, stringResource(R.string.theme_dynamic), stringResource(R.string.theme_light_dark), swatches))
        }
        Palettes.filter { it.minLevel == 0 }.forEach {
            add(Choice(it.id, it.name, stringResource(if (it.isLight) R.string.theme_light else R.string.theme_dark), listOf(it.swatch())))
        }
    }
    // Earned by level; hidden while levels are switched off unless already earned.
    val earned = Palettes.filter { it.minLevel > 0 && (game.enabled || game.highestLevel >= it.minLevel) }.map {
        val locked = game.highestLevel < it.minLevel
        Choice(it.id, it.name, if (locked) stringResource(R.string.game_locked_level, it.minLevel) else stringResource(R.string.theme_dark), listOf(it.swatch()), locked)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium)
        listOf(choices, earned).forEachIndexed { i, group ->
            if (i == 1 && group.isNotEmpty()) Text(stringResource(R.string.game_earned_themes), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            group.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { c -> ThemeTile(c, c.id == selected, Modifier.weight(1f)) { if (!c.locked) ThemeStore.set(context, c.id) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ThemeTile(choice: Choice, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val outline = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, outline, shape)
            .selectable(selected = selected, enabled = !choice.locked, role = Role.RadioButton, onClick = onClick)
            .alpha(if (choice.locked) 0.45f else 1f)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp))) {
            choice.swatches.forEach { Preview(it, Modifier.weight(1f).fillMaxHeight()) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(choice.name, style = MaterialTheme.typography.labelLarge)
                Text(choice.kind, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (choice.locked) Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(20.dp))
            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

/** A tiny screen: background, a card with two text lines and an accent button. */
@Composable
private fun Preview(s: Swatch, modifier: Modifier) {
    Box(modifier.background(s.bg).padding(8.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(s.surface)
                .border(1.dp, s.border, RoundedCornerShape(6.dp)).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.width(36.dp).height(4.dp).background(s.text, RoundedCornerShape(2.dp)))
            Box(Modifier.width(24.dp).height(4.dp).background(s.muted, RoundedCornerShape(2.dp)))
            Box(Modifier.width(20.dp).height(8.dp).background(s.accent, RoundedCornerShape(4.dp)))
        }
    }
}
