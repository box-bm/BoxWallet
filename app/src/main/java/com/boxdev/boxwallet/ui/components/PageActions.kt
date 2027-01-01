package com.boxdev.boxwallet.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/** A direct action in a detail's top bar; [label] says what it does to what ("Edit loan"). */
@Composable
fun PageAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = label) }
}

/** The pencil of every detail, first among its top bar actions. */
@Composable
fun EditAction(label: String, onClick: () -> Unit) = PageAction(Icons.Outlined.Edit, label, onClick)

/** The trash can of every detail, always the last of its top bar actions. It asks before deleting. */
@Composable
fun DeleteAction(label: String, onClick: () -> Unit) = PageAction(Icons.Outlined.DeleteOutline, label, onClick)
