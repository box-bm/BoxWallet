package com.boxdev.boxwallet.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.ui.res.stringResource
import com.boxdev.boxwallet.R
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import com.boxdev.boxwallet.ui.theme.BoxTheme
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex

/** One thing a floating menu offers. */
data class FabAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * What a floating menu can create, always in this order and with the same names and icons on every screen: a movement
 * (on a card, an installment purchase), a transfer, a loan. A null action isn't available there.
 */
@Composable
fun createActions(
    onNewMovement: (() -> Unit)? = null,
    onNewInstallments: (() -> Unit)? = null,
    onTransfer: (() -> Unit)? = null,
    onNewLoan: (() -> Unit)? = null,
): List<FabAction> = listOfNotNull(
    onNewMovement?.let { FabAction(stringResource(R.string.fab_add_transaction), Icons.AutoMirrored.Outlined.ReceiptLong, it) },
    onNewInstallments?.let { FabAction(stringResource(R.string.card_new_installments), Icons.Outlined.CreditScore, it) },
    onTransfer?.let { FabAction(stringResource(R.string.fab_add_transfer), Icons.Outlined.SwapHoriz, it) },
    onNewLoan?.let { FabAction(stringResource(R.string.fab_add_loan), Icons.Outlined.Handshake, it) },
)

/**
 * The floating button for a screen with several actions. [actions] go from the most to the least used: the
 * first one opens right above the button, closest to the thumb. [label] names the button for TalkBack.
 * Put a [FabMenuScrim] over the content, so a tap outside closes it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActionFabMenu(
    label: String,
    actions: List<FabAction>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    visible: Boolean,
) {
    BackHandler(enabled = expanded) { onExpandedChange(false) }
    AnimatedVisibility(
        visible = visible || expanded,
        enter = scaleIn() + fadeIn(),
        exit = scaleOut() + fadeOut(),
    ) {
        if (BoxTheme.layout.compactHeight) {
            // A phone on its side can't stack the buttons: the same actions open as a menu that scrolls.
            Box {
                FloatingActionButton(onClick = { onExpandedChange(!expanded) }) {
                    Icon(Icons.Filled.Add, contentDescription = label)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
                    actions.forEach { action ->
                        DropdownMenuItem(
                            text = { Text(action.label) },
                            leadingIcon = { Icon(action.icon, contentDescription = null) },
                            onClick = { onExpandedChange(false); action.onClick() },
                        )
                    }
                }
            }
        } else FloatingActionButtonMenu(
            expanded = expanded,
            // The menu pads itself by 16dp on top of the Scaffold's: undone, so its button sits where a plain one does.
            modifier = Modifier.offset(x = 16.dp, y = 16.dp).semantics { traversalIndex = -1f },
            button = {
                ToggleFloatingActionButton(checked = expanded, onCheckedChange = onExpandedChange) {
                    Icon(
                        imageVector = if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Add,
                        contentDescription = label,
                        modifier = Modifier.animateIcon({ checkedProgress }),
                    )
                }
            },
        ) {
            actions.asReversed().forEach { action ->
                FloatingActionButtonMenuItem(
                    onClick = { onExpandedChange(false); action.onClick() },
                    text = { Text(action.label) },
                    icon = { Icon(action.icon, contentDescription = null) },
                )
            }
        }
    }
}

/** Covers the content while a floating menu is open: a tap outside the menu only closes it. */
@Composable
fun FabMenuScrim(expanded: Boolean, onClose: () -> Unit) {
    if (!expanded) return
    Box(
        Modifier
            .fillMaxSize()
            .clearAndSetSemantics { }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
    )
}
