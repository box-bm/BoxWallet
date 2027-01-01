@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.boxdev.boxwallet.ui.screens.budgets

import com.boxdev.boxwallet.ui.components.nameRes
import com.boxdev.boxwallet.ui.components.iconName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.money.CurrencyCatalog
import com.boxdev.boxwallet.ui.components.AmountField
import com.boxdev.boxwallet.ui.components.AmountKind
import com.boxdev.boxwallet.ui.components.BudgetBadge
import com.boxdev.boxwallet.ui.components.ChoiceToken
import com.boxdev.boxwallet.ui.components.ConnectedChoiceRow
import com.boxdev.boxwallet.ui.components.FullScreenForm
import com.boxdev.boxwallet.ui.components.LabeledBlock
import com.boxdev.boxwallet.ui.components.OptionGroup
import com.boxdev.boxwallet.ui.components.SwitchRow
import com.boxdev.boxwallet.ui.components.ValueRow
import com.boxdev.boxwallet.ui.components.groupShape
import com.boxdev.boxwallet.ui.theme.container
import com.boxdev.boxwallet.ui.theme.onContainer
import com.boxdev.boxwallet.util.categoryIconOptions
import com.boxdev.boxwallet.util.categoryIconVector
import java.util.Locale

/** Full-screen create/edit form for a budget; [onDone] runs after ✕ or a save and returns whether it navigated. */
@Composable
fun BudgetFormScreen(onDone: () -> Boolean, viewModel: BudgetFormViewModel = hiltViewModel()) {
    val formState by viewModel.formState.collectAsState()
    val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsState()
    val currentOnDone by rememberUpdatedState(onDone)
    val scrollState = rememberScrollState()
    val globalName = stringResource(R.string.budget_global_name)
    var finished by rememberSaveable { mutableStateOf(false) }
    // The latch is only set once the exit really navigated, so an early ✕ can't lock the form.
    val finish: () -> Unit = { if (!finished && currentOnDone()) finished = true }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)

    LaunchedEffect(formState.isSaved, resumed) { if (formState.isSaved && resumed) finish() }
    LaunchedEffect(formState.error) { if (formState.error != null) scrollState.animateScrollTo(0) }

    FullScreenForm(
        title = stringResource(if (formState.isEditing) R.string.budget_edit_title else R.string.budget_new),
        onClose = finish,
        onSave = { viewModel.save(globalName) },
        onDelete = null,
        hasUnsavedChanges = hasUnsavedChanges,
        scrollState = scrollState,
    ) {
        if (formState.isLoading) {
            Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            return@FullScreenForm
        }
        formState.error?.let { error ->
            Text(
                if (error.arg != null) stringResource(error.text, error.arg) else stringResource(error.text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        BudgetFormFields(formState, viewModel)
    }
}

@Composable
private fun BudgetFormFields(formState: BudgetFormState, viewModel: BudgetFormViewModel) {
    val locale = remember { Locale.getDefault() }
    val context = LocalContext.current
    var choosingLook by rememberSaveable { mutableStateOf(false) }
    var canNotify by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { canNotify = NotificationManagerCompat.from(context).areNotificationsEnabled() }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (formState.canBeGlobal) {
            ConnectedChoiceRow(
                options = listOf(false, true),
                selected = formState.isGlobal,
                onSelect = viewModel::updateGlobal,
                label = { stringResource(if (it) R.string.budget_type_global else R.string.budget_type_categories) },
            )
        }

        AmountField(
            value = formState.amount,
            onValueChange = viewModel::updateAmount,
            symbol = CurrencyCatalog.symbol(formState.currency, locale),
            kind = AmountKind.Neutral,
            label = stringResource(R.string.budget_limit_label),
            isError = formState.error != null && formState.limit == null,
            autoFocus = !formState.isEditing,
        )

        OutlinedTextField(
            value = formState.name ?: formState.shownName,
            onValueChange = viewModel::updateName,
            label = { Text(stringResource(R.string.budget_name_label)) },
            placeholder = if (formState.isGlobal) ({ Text(stringResource(R.string.budget_global_name)) }) else null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = MaterialTheme.shapes.extraLarge,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (formState.isGlobal) {
            Text(
                stringResource(R.string.budget_global_supporting),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            CategoryChips(formState, viewModel::toggleCategory)
        }

        OptionGroup {
            ValueRow(
                groupShape(0, 2), Icons.Outlined.Palette, stringResource(R.string.budget_look_label),
                stringResource(R.string.budget_look_change), onClick = { choosingLook = true },
            )
            SwitchRow(
                groupShape(1, 2), Icons.Outlined.NotificationsActive, stringResource(R.string.budget_notifications),
                checked = formState.notificationsEnabled,
                onCheckedChange = viewModel::updateNotifications,
                supporting = stringResource(
                    if (formState.notificationsEnabled && !canNotify) R.string.budget_notifications_blocked
                    else R.string.budget_notifications_supporting
                ),
            )
        }
    }

    if (choosingLook) {
        LookSheet(formState, viewModel::updateIcon, viewModel::updateColor, onDismiss = { choosingLook = false })
    }
}

/** Every category as a chip; one in another active budget is off and says which. */
@Composable
private fun CategoryChips(formState: BudgetFormState, onToggle: (Long) -> Unit) {
    LabeledBlock(stringResource(R.string.budget_categories_label)) {
        if (formState.categories.isEmpty()) {
            Text(
                stringResource(R.string.budget_no_categories),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            formState.categories.forEach { category ->
                val selected = category.id in formState.selected
                val owner = formState.taken[category.id]
                FilterChip(
                    selected = selected,
                    // A chosen one can always be taken out, even if another budget took it meanwhile.
                    enabled = selected || owner == null,
                    onClick = { onToggle(category.id) },
                    label = {
                        Text(
                            if (owner != null) stringResource(R.string.budget_category_taken, category.name, owner) else category.name,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (selected) Icons.Filled.Check else categoryIconVector(category.icon),
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    },
                )
            }
        }
    }
}

/** The badge as it will look, over the color and icon grids. */
@Composable
private fun LookSheet(
    formState: BudgetFormState,
    onIcon: (String) -> Unit,
    onColor: (AccountColor) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BudgetBadge(formState.shownIcon, formState.shownColor, Modifier.align(Alignment.CenterHorizontally), size = 72.dp)
            LabeledBlock(stringResource(R.string.categories_color_label)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountColor.entries.forEach { color ->
                        val selected = color == formState.shownColor
                        ChoiceToken(
                            selected = selected,
                            container = color.container(),
                            description = stringResource(color.nameRes),
                            onClick = { onColor(color) },
                        ) { if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = color.onContainer()) }
                    }
                }
            }
            LabeledBlock(stringResource(R.string.categories_icon_label)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categoryIconOptions.forEach { (key, icon) ->
                        val selected = key == formState.shownIcon
                        ChoiceToken(
                            selected = selected,
                            container = if (selected) formState.shownColor.container() else MaterialTheme.colorScheme.surfaceContainerHigh,
                            description = stringResource(iconName(key)),
                            onClick = { onIcon(key) },
                        ) {
                            Icon(
                                icon, contentDescription = null,
                                tint = if (selected) formState.shownColor.onContainer() else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
