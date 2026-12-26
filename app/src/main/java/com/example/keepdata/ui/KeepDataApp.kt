package com.example.keepdata.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.keepdata.BuildConfig
import com.example.keepdata.R
import com.example.keepdata.data.AppInfo

@Composable
fun KeepDataApp(viewModel: KeepDataViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val filteredApps = remember(state.apps, state.query, state.filter) {
        filterApps(state.apps, state.query, state.filter)
    }
    val selectedApp = state.apps.firstOrNull { it.packageName == state.selectedPackage }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, withDismissAction = true)
        viewModel.onMessageShown()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wideLayout = maxWidth >= 840.dp
        val compactHeight = maxHeight < 480.dp
        val listPadding = when {
            maxWidth < 600.dp -> 16.dp
            maxWidth < 840.dp -> 24.dp
            else -> 16.dp
        }
        val detailPadding = when {
            maxWidth < 600.dp -> 16.dp
            maxWidth < 840.dp -> 24.dp
            maxWidth < 1200.dp -> 24.dp
            else -> 32.dp
        }
        val appName = stringResource(R.string.app_name)
        val listPaneWidth = (maxWidth * 0.38f).coerceIn(360.dp, 420.dp)
        val showBack = !wideLayout && selectedApp != null

        if (!wideLayout && selectedApp != null) {
            BackHandler {
                viewModel.clearSelection()
            }
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                KeepDataTopBar(
                    title = if (showBack) selectedApp?.label ?: appName else appName,
                    showBack = showBack,
                    loading = state.loading,
                    onBack = viewModel::clearSelection,
                    onRefresh = viewModel::refreshApps,
                    onAbout = { viewModel.setShowAbout(true) }
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            if (wideLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Surface(
                        modifier = Modifier
                            .width(listPaneWidth)
                            .fillMaxHeight(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        AppListPane(
                            state = state,
                            apps = filteredApps,
                            compactHeight = compactHeight,
                            horizontalPadding = listPadding,
                            onQueryChange = viewModel::setQuery,
                            onFilterChange = viewModel::setFilter,
                            onSelect = { app -> viewModel.select(app.packageName) },
                            onRefreshApps = viewModel::refreshApps,
                            onRefreshGateway = viewModel::refreshGateway,
                            onRequestPermission = viewModel::requestShizukuPermission
                        )
                    }
                    VerticalDivider()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (selectedApp != null) {
                            AppDetailPane(
                                app = selectedApp,
                                busy = state.busyPackage == selectedApp.packageName,
                                horizontalPadding = detailPadding,
                                onUninstallKeepData = {
                                    viewModel.requestUninstall(selectedApp.packageName, keepData = true)
                                },
                                onUninstallFull = {
                                    viewModel.requestUninstall(selectedApp.packageName, keepData = false)
                                }
                            )
                        } else {
                            EmptyDetailPane()
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (selectedApp != null) {
                        AppDetailPane(
                            app = selectedApp,
                            busy = state.busyPackage == selectedApp.packageName,
                            horizontalPadding = detailPadding,
                            onUninstallKeepData = {
                                viewModel.requestUninstall(selectedApp.packageName, keepData = true)
                            },
                            onUninstallFull = {
                                viewModel.requestUninstall(selectedApp.packageName, keepData = false)
                            }
                        )
                    } else {
                        AppListPane(
                            state = state,
                            apps = filteredApps,
                            compactHeight = compactHeight,
                            horizontalPadding = listPadding,
                            onQueryChange = viewModel::setQuery,
                            onFilterChange = viewModel::setFilter,
                            onSelect = { app -> viewModel.select(app.packageName) },
                            onRefreshApps = viewModel::refreshApps,
                            onRefreshGateway = viewModel::refreshGateway,
                            onRequestPermission = viewModel::requestShizukuPermission
                        )
                    }
                }
            }
        }

        state.pendingUninstall?.let { request ->
            UninstallConfirmDialog(
                request = request,
                onConfirm = viewModel::confirmUninstall,
                onDismiss = viewModel::dismissUninstall
            )
        }
        state.resultDialog?.let { dialog ->
            ResultInfoDialog(dialog = dialog, onDismiss = viewModel::dismissResultDialog)
        }
        if (state.showAbout) {
            AboutDialog(onDismiss = { viewModel.setShowAbout(false) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeepDataTopBar(
    title: String,
    showBack: Boolean,
    loading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onAbout: () -> Unit
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            if (showBack) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onRefresh, enabled = !loading) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.refresh_apps)
                )
            }
            IconButton(onClick = onAbout) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = stringResource(R.string.about)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@Composable
private fun UninstallConfirmDialog(
    request: UninstallRequest,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                if (request.keepData) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null
            )
        },
        title = {
            Text(
                text = stringResource(
                    if (request.keepData) R.string.dialog_keep_title else R.string.dialog_full_title,
                    request.label
                )
            )
        },
        text = {
            Text(
                text = stringResource(
                    if (request.keepData) R.string.dialog_keep_body else R.string.dialog_full_body
                )
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (request.keepData) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            ) {
                Text(
                    stringResource(
                        if (request.keepData) R.string.action_uninstall_keep
                        else R.string.action_uninstall_full
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun ResultInfoDialog(dialog: ResultDialog, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                if (dialog.isError) Icons.Default.Warning else Icons.Default.CheckCircle,
                contentDescription = null
            )
        },
        title = { Text(dialog.title) },
        text = {
            Text(
                text = dialog.body,
                style = if (dialog.isError) {
                    MaterialTheme.typography.bodySmall
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(end = 8.dp)
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_title)) },
        text = {
            Text(
                text = stringResource(R.string.about_body, BuildConfig.VERSION_NAME),
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
