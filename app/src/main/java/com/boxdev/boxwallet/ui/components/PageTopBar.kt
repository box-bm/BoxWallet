package com.boxdev.boxwallet.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The top bar of every page opened from another one: a large title that collapses as the page scrolls. Full-screen
 * forms (`FullScreenForm`) and screens that host two panes keep a small bar instead.
 *
 * Without [onNavigateBack] the page sits in a pane and the bar takes the pane's tone. Pass [rememberPageScroll]'s
 * behavior and hang its connection on the Scaffold.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PageTopBar(
    title: String,
    onNavigateBack: (() -> Unit)?,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleMaxLines: Int = 1,
    /** False hides the back arrow, for steps the user must not leave. */
    showBack: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val container = if (onNavigateBack == null) Color.Transparent else MaterialTheme.colorScheme.surface
    LargeFlexibleTopAppBar(
        title = { Text(title, maxLines = titleMaxLines, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 16.dp)) },
        subtitle = subtitle?.takeIf { it.isNotBlank() }?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        navigationIcon = { if (showBack && onNavigateBack != null) BackButton(onNavigateBack) },
        actions = actions,
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = container, scrolledContainerColor = container),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberPageScroll(): TopAppBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
