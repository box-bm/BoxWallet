package com.boxdev.boxwallet.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.LoanStatus
import com.boxdev.boxwallet.ui.theme.BoxTheme

/**
 * Indicator color for a loan's progress. Progress is what has already been settled, so it never
 * turns red: an overdue loan says so with its status chip and due-date line instead.
 */
@Composable
fun LoanStatus.accent(): Color = when (this) {
    LoanStatus.PAID -> BoxTheme.money.income
    LoanStatus.OVERDUE, LoanStatus.ACTIVE -> MaterialTheme.colorScheme.primary
}

/**
 * What a loan needs the user to know about its state: overdue or paid off. An open loan that is on time is the
 * normal case and says nothing. Plain icon and text: a filled pill reads as a chip, and chips are for tapping.
 */
@Composable
fun LoanStatusLabel(status: LoanStatus, modifier: Modifier = Modifier) {
    when (status) {
        LoanStatus.PAID -> StatusLabel(stringResource(R.string.loan_status_paid), Icons.Filled.CheckCircle, BoxTheme.money.income, modifier)
        LoanStatus.OVERDUE -> StatusLabel(stringResource(R.string.loan_overdue), Icons.Filled.ErrorOutline, MaterialTheme.colorScheme.error, modifier)
        LoanStatus.ACTIVE -> Unit
    }
}

/** The next payment of a plan. */
@Composable
fun NextPaymentLabel(modifier: Modifier = Modifier) =
    StatusLabel(stringResource(R.string.loan_next_payment), Icons.Outlined.Event, MaterialTheme.colorScheme.tertiary, modifier)

/** An income or expense whose day has come and isn't marked as received or paid: the balance doesn't count it. */
@Composable
fun PendingLabel(isIncome: Boolean, modifier: Modifier = Modifier) = StatusLabel(
    stringResource(if (isIncome) R.string.transaction_not_received else R.string.transaction_not_paid),
    Icons.Outlined.Schedule, MaterialTheme.colorScheme.tertiary, modifier,
)

/** A state as an icon and its name in one color, with no container: it informs, it can't be tapped. */
@Composable
private fun StatusLabel(label: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}
