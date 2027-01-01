package com.boxdev.boxwallet.ui.components

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * A page's floating button with its name. Material hides the text of [ExtendedFloatingActionButton] from screen readers
 * and takes the name from the icon, so without a description there the button has no name at all: always use this one.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LabelledFab(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(icon, contentDescription = label) },
        text = { Text(label) },
        modifier = modifier,
    )
}
