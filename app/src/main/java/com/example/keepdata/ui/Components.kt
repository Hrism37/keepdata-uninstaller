package com.example.keepdata.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.keepdata.R
import com.example.keepdata.shell.GatewayState

/**
 * Shizuku 状态横幅：仅在未就绪时显示。
 * 小高度窗口（横屏手机）隐藏说明正文，保留标题与操作按钮。
 */
@Composable
fun GatewayBanner(
    state: GatewayState,
    compactHeight: Boolean,
    onRecheck: () -> Unit,
    onAuthorize: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state is GatewayState.Ready) return

    val titleRes = when (state) {
        GatewayState.NotInstalled -> R.string.shizuku_not_installed_title
        GatewayState.NotRunning -> R.string.shizuku_not_running_title
        GatewayState.PermissionDenied -> R.string.shizuku_denied_title
        is GatewayState.Ready -> return
    }
    val bodyRes = when (state) {
        GatewayState.NotInstalled -> R.string.shizuku_not_installed_body
        GatewayState.NotRunning -> R.string.shizuku_not_running_body
        GatewayState.PermissionDenied -> R.string.shizuku_denied_body
        is GatewayState.Ready -> return
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
            }
            if (!compactHeight) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(bodyRes),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 36.dp, end = 8.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state == GatewayState.PermissionDenied) {
                    TextButton(
                        onClick = onAuthorize,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Text(stringResource(R.string.action_authorize))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(
                    onClick = onRecheck,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Text(stringResource(R.string.action_recheck))
                }
            }
        }
    }
}

/** 居中展示空/错误状态，可带一个操作按钮。 */
@Composable
fun CenteredState(
    title: String,
    body: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (body != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
