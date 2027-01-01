package com.boxdev.boxwallet.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.util.DateFormats
import java.time.YearMonth

/**
 * The shown period between its two arrows, the same everywhere; an arrow is off at the end of its side. Only with
 * [onLabelClick] (it opens a picker) does the label look like a button.
 */
@Composable
fun PeriodSwitcher(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    hasPrevious: Boolean = true,
    hasNext: Boolean = true,
    @StringRes previousDescription: Int = R.string.analytics_previous_period,
    @StringRes nextDescription: Int = R.string.analytics_next_period,
    onLabelClick: (() -> Unit)? = null,
    /** An extra control before the next arrow, such as "back to today". */
    extra: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, enabled = hasPrevious, modifier = Modifier.size(56.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(previousDescription))
        }
        val announced = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        if (onLabelClick != null) {
            FilledTonalButton(
                onClick = onLabelClick,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = announced)
            }
        } else {
            Box(Modifier.weight(1f).heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = announced)
            }
        }
        extra()
        IconButton(onClick = onNext, enabled = hasNext, modifier = Modifier.size(56.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(nextDescription))
        }
    }
}

/** [PeriodSwitcher] for a month. */
@Composable
fun MonthSwitcher(
    month: YearMonth,
    onChange: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    hasPrevious: Boolean = true,
    hasNext: Boolean = true,
) = PeriodSwitcher(
    label = DateFormats.monthLabel(month),
    onPrevious = { onChange(month.minusMonths(1)) },
    onNext = { onChange(month.plusMonths(1)) },
    modifier = modifier,
    hasPrevious = hasPrevious,
    hasNext = hasNext,
    previousDescription = R.string.budget_previous_month,
    nextDescription = R.string.budget_next_month,
)
