package dev.redfox.alarmzy.presentation.alarmedit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.redfox.alarmzy.R
import dev.redfox.alarmzy.presentation.common.shortTime
import dev.redfox.alarmzy.presentation.common.timeUntil
import dev.redfox.bedrock.components.BrIconButton
import dev.redfox.bedrock.components.IconButtonVariant
import dev.redfox.bedrock.effects.pressable
import dev.redfox.bedrock.motion.BrMotion
import dev.redfox.bedrock.motion.BrTransitions
import dev.redfox.bedrock.theme.BedrockTheme
import dev.redfox.bedrock.theme.BrShapes
import dev.redfox.bedrock.theme.BrSpacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * One month to pick the alarm's day from. Weeks start on Monday, like the Custom repeat days above
 * it. Days before [today] can't be picked.
 */
@Composable
internal fun AlarmCalendar(
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BedrockTheme.colors
    val type = BedrockTheme.typography
    // Opens on the chosen month; an alarm whose day has passed opens on this one instead.
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(maxOf(selected, today)).toString()) }
    val month = YearMonth.parse(monthText)

    Column(
        modifier
            .fillMaxWidth()
            .clip(BrShapes.Large)
            .background(colors.surface)
            .border(1.dp, colors.line, BrShapes.Large)
            .padding(horizontal = BrSpacing.M, vertical = BrSpacing.S)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                style = type.label,
                color = colors.textPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = BrSpacing.S)
                    .semantics { heading(); liveRegion = LiveRegionMode.Polite }
            )
            BrIconButton(
                icon = painterResource(R.drawable.ic_month_next),
                contentDescription = "Previous month",
                onClick = { monthText = month.minusMonths(1).toString() },
                modifier = Modifier.rotate(180f),
                variant = IconButtonVariant.Plain,
                enabled = month > YearMonth.from(today)
            )
            BrIconButton(
                icon = painterResource(R.drawable.ic_month_next),
                contentDescription = "Next month",
                onClick = { monthText = month.plusMonths(1).toString() },
                variant = IconButtonVariant.Plain
            )
        }
        Row(Modifier.fillMaxWidth().padding(vertical = BrSpacing.XS).clearAndSetSemantics { }) {
            DayOfWeek.entries.forEach { day ->
                Text(
                    day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = type.caption,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        AnimatedContent(targetState = month, transitionSpec = { BrTransitions.swap }, label = "month") { shown ->
            val first = shown.atDay(1)
            val lead = first.dayOfWeek.value - 1
            Column {
                // Always six weeks tall, so what sits below never moves between months.
                for (week in 0..5) {
                    Row(Modifier.fillMaxWidth()) {
                        for (column in 0..6) {
                            val day = week * 7 + column - lead + 1
                            Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                                if (day in 1..shown.lengthOfMonth()) {
                                    val date = shown.atDay(day)
                                    DayCell(date, date == selected, date == today, date >= today) { onSelect(date) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, selected: Boolean, today: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = BedrockTheme.colors
    val type = BedrockTheme.typography
    val fill by animateColorAsState(
        if (selected) colors.accentMain else colors.accentMain.copy(alpha = 0f), BrMotion.quick(), label = "dateFill"
    )
    val text by animateColorAsState(
        when {
            selected -> colors.onAccent
            enabled -> colors.textPrimary
            else -> colors.textDisabled
        },
        BrMotion.quick(), label = "dateText"
    )
    val spoken = date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))
    // The whole cell is the target; the circle is only what's drawn.
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .pressable(
                enabled = enabled,
                role = Role.RadioButton,
                pressedScale = 0.92f,
                haptic = HapticFeedbackType.SegmentTick,
                onClick = onClick
            )
            .then(
                // Past days are skipped by screen readers: up to a month of dead stops otherwise.
                if (!enabled) Modifier.clearAndSetSemantics { }
                else Modifier.semantics {
                    contentDescription = if (today) "Today, $spoken" else spoken
                    this.selected = selected
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .sizeIn(maxWidth = 40.dp, maxHeight = 40.dp)
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(fill)
                .border(1.dp, if (today && !selected) colors.accentSoft else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("${date.dayOfMonth}", style = type.figure, color = text, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

/** When the dated alarm ([seriesCount] of them for a series, 0 for one) will ring, or why it can't. */
@Composable
internal fun AlarmDateSummary(at: LocalDateTime, now: LocalDateTime, seriesCount: Int, modifier: Modifier = Modifier) {
    val colors = BedrockTheme.colors
    val type = BedrockTheme.typography
    val passed = at <= now
    val tone by animateColorAsState(if (passed) colors.critical else colors.accentSoft, BrMotion.quick(), label = "dateTone")
    val container by animateColorAsState(
        if (passed) colors.critical.copy(alpha = 0.12f) else colors.accentContainer, BrMotion.quick(), label = "dateContainer"
    )
    val date = at.format(DateTimeFormatter.ofPattern(if (at.year == now.year) "EEE, MMMM d" else "EEE, MMMM d, yyyy", Locale.getDefault()))
    val time = shortTime(at.hour, at.minute)
    val wait = timeUntil(now, at)
    Column(
        modifier
            .fillMaxWidth()
            .clip(BrShapes.Large)
            .background(container)
            .padding(horizontal = BrSpacing.L, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            when {
                passed && at.toLocalDate() == now.toLocalDate() -> "$time today has already passed"
                passed -> "$date at $time has already passed"
                else -> "$date at $time"
            },
            style = type.label,
            color = tone,
            // Only this line is announced; the wait below changes every minute.
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        Text(
            when {
                passed -> "Pick a later time or another day."
                seriesCount > 0 -> "First of $seriesCount alarms, in $wait"
                else -> "Rings once, in $wait"
            },
            style = type.caption,
            color = colors.textSecondary
        )
    }
}
