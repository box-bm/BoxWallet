package com.boxdev.boxwallet.ui.components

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
            modifier = Modifier.semantics { traversalIndex = -1f },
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
