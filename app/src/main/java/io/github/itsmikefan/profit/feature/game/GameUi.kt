package io.github.itsmikefan.profit.feature.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.DayDot
import io.github.itsmikefan.profit.core.Flame
import io.github.itsmikefan.profit.core.GameState
import io.github.itsmikefan.profit.core.Levels
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.core.WeekState
import io.github.itsmikefan.profit.feature.train.weekdayName
import io.github.itsmikefan.profit.ui.theme.Palettes
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import io.github.itsmikefan.profit.ui.theme.ThemeStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val FlameColours = mapOf(
    "orange" to Color(0xFFFF7A1A), "blue" to Color(0xFF3FA9F5), "violet" to Color(0xFF9B6BFF), "white_gold" to Color(0xFFF4D58D),
)
private val FrozenBlue = Color(0xFF7FC8F8)
private val TrophyColours = mapOf("trophy_iron" to Color(0xFF9AA3AD), "trophy_silver" to Color(0xFFD5DBE1), "trophy_gold" to Color(0xFFE2B84A))
private val RingColours = mapOf("bronze" to Color(0xFFC07A3E), "silver" to Color(0xFFC9D1D9), "gold" to Color(0xFFE2B84A))

/** "badge" + "first_step" → R.string.badge_first_step. shortcut: getIdentifier needs resource shrinking off (it is); switch to a when-table if shrinkResources is ever enabled. */
@Composable
private fun gameText(prefix: String, id: String): String {
    val context = LocalContext.current
    val res = context.resources.getIdentifier("${prefix}_$id", "string", context.packageName)
    return if (res != 0) stringResource(res) else id
}

@Composable
fun FlameBadge(flame: Flame, colour: String, number: Int, size: Dp = 40.dp) {
    val tint = when (flame) {
        Flame.UNLIT -> MaterialTheme.colorScheme.outline
        Flame.FROZEN -> FrozenBlue
        else -> FlameColours[colour] ?: FlameColours.getValue("orange")
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size + 12.dp).clip(CircleShape)
                .background(if (flame == Flame.BLAZING) tint.copy(alpha = 0.18f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (flame == Flame.FROZEN) Icons.Rounded.AcUnit else Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(if (flame == Flame.BLAZING) size + 8.dp else size),
            )
        }
        Text("$number", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun XpBar(s: GameState) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LinearProgressIndicator(progress = { s.xpInLevel.toFloat() / s.xpForNext }, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.game_xp_progress, s.xpInLevel, s.xpForNext), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeekDots(dots: List<DayDot>) {
    val trained = dots.withIndex().filter { it.value == DayDot.TRAINED }.joinToString { weekdayName(it.index + 1) }
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = trained }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        dots.forEachIndexed { i, d ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val shape = CircleShape
                val base = Modifier.size(12.dp).clip(shape)
                Box(
                    when (d) {
                        DayDot.TRAINED -> base.background(MaterialTheme.colorScheme.primary)
                        DayDot.PLANNED -> base.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
                        DayDot.REST -> base.background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    },
                )
                Text(weekdayName(i + 1).take(1), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Top card on Today: flame, level, XP and this week's days. Never says to train on a rest day. */
@Composable
fun StreakStrip(vm: GameViewModel, onClick: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val g by vm.settings
    val state = s ?: return
    if (!g.enabled) return
    ProFitCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FlameBadge(state.flame, g.flame, state.flameDays)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.game_level, state.level) + " · " + gameText("title", state.title),
                    style = MaterialTheme.typography.titleSmall,
                )
                XpBar(state)
                WeekDots(state.weekDots)
                val line = when {
                    state.flame == Flame.FROZEN && state.trainedThisWeek == 0 -> stringResource(R.string.game_paused_week)
                    state.trainedThisWeek > 0 && DayDot.PLANNED !in state.weekDots -> stringResource(R.string.game_week_kept_rest)
                    state.trainedThisWeek > 0 -> stringResource(R.string.game_this_week, state.trainedThisWeek)
                    else -> null
                }
                line?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

/** Level, title, streak and trophies; first item on Progress and the head of the Profile screen. */
@Composable
fun ProfileCard(vm: GameViewModel, onClick: (() -> Unit)?) {
    val s by vm.state.collectAsStateWithLifecycle()
    val g by vm.settings
    val state = s ?: return
    if (!g.enabled) return
    ProFitCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LevelRing(state.level, g.highestLevel)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(gameText("title", state.title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.game_total_xp, state.xp) + " · " + stringResource(R.string.game_workouts_total, state.workouts), style = MaterialTheme.typography.bodySmall)
                    XpBar(state)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FlameBadge(state.flame, g.flame, state.flameDays, 28.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.game_flame_days, state.flameDays), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.game_weeks_kept, state.streakWeeks, maxOf(state.bestStreakWeeks, g.bestStreakWeeks)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Trophy shelf: trophies earned at levels 20, 30 and 50 stay for good.
                Levels.rewards.filter { it.second in TrophyColours && g.highestLevel >= it.first }.forEach { (_, id) ->
                    Icon(Icons.Rounded.EmojiEvents, gameText("reward", id), tint = TrophyColours.getValue(id), modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
private fun LevelRing(level: Int, highest: Int) {
    val ring = Levels.ringFor(highest)?.let { RingColours[it] } ?: MaterialTheme.colorScheme.outlineVariant
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).border(4.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
            Text("$level", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        val stars = Levels.starsFor(highest)
        if (stars > 0) Text("★".repeat(stars), color = RingColours.getValue("gold"), style = MaterialTheme.typography.labelSmall)
    }
}

/** Trophy case, streak history and the rewards ahead. */
@Composable
fun ProfileScreen(vm: GameViewModel, onPause: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val g by vm.settings
    val state = s ?: return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ProfileCard(vm, null) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.game_tokens, state.tokens), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onPause) { Text(stringResource(R.string.game_pauses)) }
            }
        }
        item { Text(stringResource(R.string.game_streak_history), style = MaterialTheme.typography.titleMedium) }
        item { StreakHistory(state.history) }
        item { Text(stringResource(R.string.game_trophy_case), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        items(state.badges.sortedByDescending { it.earned }.chunked(2), key = { it.first().id }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { b ->
                    ProFitCard(Modifier.weight(1f)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                if (b.earned) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock, null,
                                tint = if (b.earned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            )
                            Text(gameText("badge", b.id), style = MaterialTheme.typography.labelLarge)
                            Text(gameText("badge", b.id + "_d"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!b.earned && b.target > 1) Text(stringResource(R.string.game_progress_of, b.progress, b.target), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { Text(stringResource(R.string.game_rewards), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        items(Levels.rewards, key = { it.second }) { (level, id) ->
            val earned = g.highestLevel >= level
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (earned) Icons.Rounded.CheckCircle else Icons.Rounded.Lock, null, tint = if (earned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                Text(gameText("reward", id), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.game_reward_at, level), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** One square per week: kept, frozen by a token, paused, missed (neutral grey, never red) and the current week. */
@Composable
private fun StreakHistory(history: List<Pair<LocalDate, WeekState>>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        history.chunked(13).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (_, w) ->
                    val shape = RoundedCornerShape(3.dp)
                    val base = Modifier.size(18.dp).clip(shape)
                    Box(
                        when (w) {
                            WeekState.KEPT -> base.background(MaterialTheme.colorScheme.primary)
                            WeekState.FROZEN -> base.background(FrozenBlue)
                            WeekState.PAUSED -> base.border(1.5.dp, FrozenBlue, shape)
                            WeekState.MISSED -> base.background(MaterialTheme.colorScheme.outlineVariant)
                            WeekState.CURRENT -> base.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
                        },
                    )
                }
            }
        }
    }
}

/** The sheet after a workout, a level-up, or the first open after the update. */
@Composable
fun CelebrationDialog(vm: GameViewModel) {
    val c by vm.celebration.collectAsStateWithLifecycle()
    val s by vm.state.collectAsStateWithLifecycle()
    val cel = c ?: return
    val state = s ?: return
    val context = LocalContext.current
    val theme = cel.rewards.firstOrNull { it.startsWith("theme_") }?.removePrefix("theme_")?.let { id -> Palettes.firstOrNull { it.id == id } }
    AlertDialog(
        onDismissRequest = { vm.dismiss() },
        icon = { Icon(Icons.Rounded.LocalFireDepartment, null, tint = FlameColours.getValue("orange")) },
        title = {
            Text(
                when {
                    cel.intro -> stringResource(R.string.game_intro_title)
                    cel.newLevel != null -> stringResource(R.string.game_level_up, cel.newLevel)
                    else -> stringResource(R.string.game_xp_gained, cel.gained)
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cel.intro) {
                    Text(stringResource(R.string.game_intro_body, state.workouts, state.xp, state.level, gameText("title", state.title), state.streakWeeks))
                } else {
                    cel.events.forEach { e ->
                        Row {
                            Text(gameText("game_event", e.kind), Modifier.weight(1f))
                            Text("+${e.xp}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Text(stringResource(R.string.game_level, state.level) + " · " + gameText("title", state.title), style = MaterialTheme.typography.titleSmall)
                XpBar(state)
                if (cel.rewards.isNotEmpty()) {
                    Text(stringResource(R.string.game_unlocked), fontWeight = FontWeight.SemiBold)
                    cel.rewards.forEach { Text("• " + gameText("reward", it)) }
                }
                if (cel.badges.isNotEmpty()) {
                    Text(stringResource(R.string.game_new_badges), fontWeight = FontWeight.SemiBold)
                    cel.badges.forEach { Text("• " + gameText("badge", it)) }
                }
            }
        },
        confirmButton = { Button(onClick = { vm.dismiss() }) { Text(stringResource(R.string.game_nice)) } },
        dismissButton = if (theme == null) null else {
            { TextButton(onClick = { ThemeStore.set(context, theme.id); vm.dismiss() }) { Text(stringResource(R.string.game_try_theme, theme.name)) } }
        },
    )
}

/** Settings: the off switch, paused weeks, flame colour and app icon. */
@Composable
fun GameSection(vm: GameViewModel) {
    val g by vm.settings
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.game_section), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.game_enabled))
                Text(stringResource(R.string.game_enabled_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = g.enabled, onCheckedChange = { on -> vm.update { it.copy(enabled = on) } })
        }
        if (!g.enabled) return@Column

        Text(stringResource(R.string.game_pauses), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        Text(stringResource(R.string.game_pauses_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        pausableWeeks(Program.gymDate(LocalDateTime.now())).forEach { (monday, label) ->
            val paused = monday in g.pauses
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = paused, onCheckedChange = { on -> vm.update { it.copy(pauses = if (on) it.pauses + monday else it.pauses - monday) } })
                Text(label?.let { stringResource(it) } ?: stringResource(R.string.game_week_of, monday.format(DateTimeFormatter.ofPattern("d MMM"))))
            }
        }

        Text(stringResource(R.string.game_flame_colour), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        val best = maxOf(g.bestStreakWeeks, vm.state.collectAsStateWithLifecycle().value?.bestStreakWeeks ?: 0)
        ChipRow(Levels.flames.map { (weeks, id) ->
            Triple(id, if (best >= weeks) gameText("flame", id) else stringResource(R.string.game_flame_locked, weeks), best >= weeks)
        }, g.flame) { id -> vm.update { it.copy(flame = id) } }

        Text(stringResource(R.string.game_app_icon), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        val emberLevel = Levels.rewards.first { it.second == "icon_ember" }.first
        ChipRow(listOf(
            Triple(AppIcon.DEFAULT, stringResource(R.string.game_icon_default), true),
            Triple(AppIcon.EMBER, if (g.highestLevel >= emberLevel) stringResource(R.string.game_icon_ember) else stringResource(R.string.game_locked_level, emberLevel), g.highestLevel >= emberLevel),
        ), g.appIcon) { id -> AppIcon.set(context, id); vm.update { it.copy(appIcon = id) } }
    }
}

@Composable
private fun ChipRow(options: List<Triple<String, String, Boolean>>, selected: String, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (id, label, enabled) ->
            FilterChip(
                selected = id == selected, enabled = enabled, onClick = { if (id != selected) onPick(id) },
                label = { Text(label) },
                leadingIcon = if (enabled) null else ({ Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp)) }),
            )
        }
    }
}

/** Last week (until Wednesday, for sickness marked after the fact), this week and the next three. */
private fun pausableWeeks(today: LocalDate): List<Pair<LocalDate, Int?>> {
    val monday = Program.weekStart(today)
    return buildList {
        if (today.dayOfWeek.value <= 3) add(monday.minusWeeks(1) to R.string.game_last_week)
        add(monday to R.string.game_current_week)
        add(monday.plusWeeks(1) to R.string.game_next_week)
        add(monday.plusWeeks(2) to null)
        add(monday.plusWeeks(3) to null)
    }
}
