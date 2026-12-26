package com.example.keepdata.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.keepdata.R
import com.example.keepdata.data.AppInfo
import com.example.keepdata.data.AppRepository
import com.example.keepdata.shell.GatewayState
import com.example.keepdata.shell.ShizukuShellGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppFilter { ALL, USER, SYSTEM }

data class UninstallRequest(
    val packageName: String,
    val label: String,
    val keepData: Boolean
)

data class ResultDialog(
    val title: String,
    val body: String,
    val isError: Boolean = false
)

data class KeepDataUiState(
    val apps: List<AppInfo> = emptyList(),
    val loading: Boolean = true,
    val loadError: String? = null,
    val query: String = "",
    val filter: AppFilter = AppFilter.ALL,
    val selectedPackage: String? = null,
    val gateway: GatewayState = GatewayState.NotRunning,
    val busyPackage: String? = null,
    val pendingUninstall: UninstallRequest? = null,
    val resultDialog: ResultDialog? = null,
    val message: String? = null,
    val showAbout: Boolean = false
)

/** 纯函数筛选：UI 可直接用 remember(apps, query, filter) 计算。 */
fun filterApps(apps: List<AppInfo>, query: String, filter: AppFilter): List<AppInfo> {
    val q = query.trim()
    return apps.filter { app ->
        val matchesFilter = when (filter) {
            AppFilter.ALL -> true
            AppFilter.USER -> !app.isSystem
            AppFilter.SYSTEM -> app.isSystem
        }
        val matchesQuery = q.isEmpty() ||
            app.label.contains(q, ignoreCase = true) ||
            app.packageName.contains(q, ignoreCase = true)
        matchesFilter && matchesQuery
    }
}

class KeepDataViewModel(app: Application) : AndroidViewModel(app) {

    private val gateway = ShizukuShellGateway(app)
    private val _uiState = MutableStateFlow(KeepDataUiState())
    val uiState: StateFlow<KeepDataUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            gateway.state.collect { state -> _uiState.update { it.copy(gateway = state) } }
        }
        viewModelScope.launch { gateway.refresh() }
        refreshApps()
    }

    fun refreshApps() {
        _uiState.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            runCatching { AppRepository.load(getApplication()) }
                .onSuccess { apps ->
                    _uiState.update { state ->
                        val selected = state.selectedPackage?.takeIf { pkg ->
                            apps.any { it.packageName == pkg }
                        }
                        state.copy(
                            apps = apps,
                            loading = false,
                            loadError = null,
                            selectedPackage = selected
                        )
                    }
                }
                .onFailure { t ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            loadError = t.message ?: t.javaClass.simpleName
                        )
                    }
                }
        }
    }

    fun refreshGateway() {
        viewModelScope.launch { gateway.refresh() }
    }

    /** 用户从 Shizuku 授权页返回时由 Activity.onResume 调用。 */
    fun onResume() {
        refreshGateway()
    }

    fun requestShizukuPermission() {
        gateway.requestPermission()
    }

    fun setQuery(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun setFilter(filter: AppFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun select(packageName: String) {
        _uiState.update { it.copy(selectedPackage = packageName) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPackage = null) }
    }

    fun requestUninstall(packageName: String, keepData: Boolean) {
        val label = _uiState.value.apps.firstOrNull { it.packageName == packageName }?.label
            ?: packageName
        _uiState.update {
            it.copy(pendingUninstall = UninstallRequest(packageName, label, keepData))
        }
    }

    fun dismissUninstall() {
        _uiState.update { it.copy(pendingUninstall = null) }
    }

    fun confirmUninstall() {
        val request = _uiState.value.pendingUninstall ?: return
        if (_uiState.value.busyPackage != null) return
        val pkg = request.packageName
        if (!PACKAGE_NAME_PATTERN.matches(pkg)) {
            _uiState.update {
                it.copy(
                    pendingUninstall = null,
                    resultDialog = ResultDialog(
                        title = getString(R.string.result_failed_title),
                        body = getString(R.string.result_invalid_package),
                        isError = true
                    )
                )
            }
            return
        }
        _uiState.update { it.copy(pendingUninstall = null, busyPackage = pkg) }
        viewModelScope.launch {
            try {
                val command = if (request.keepData) {
                    "pm uninstall -k --user 0 $pkg"
                } else {
                    "pm uninstall --user 0 $pkg"
                }
                val result = gateway.exec(command)
                when {
                    result.timedOut -> showFailure(request, getString(R.string.result_timeout))
                    result.ok && result.stdout.contains("Success", ignoreCase = true) -> {
                        removeApp(pkg)
                        if (request.keepData) {
                            val verify = gateway.exec("pm list packages -u --user 0 $pkg")
                            val kept = verify.ok && verify.stdout.lineSequence()
                                .any { it.trim() == "package:$pkg" }
                            if (kept) {
                                showMessage(getString(R.string.result_keep_success, request.label))
                            } else {
                                _uiState.update {
                                    it.copy(
                                        resultDialog = ResultDialog(
                                            title = getString(R.string.result_keep_unverified_title),
                                            body = getString(R.string.result_keep_unverified_body)
                                        )
                                    )
                                }
                            }
                        } else {
                            showMessage(getString(R.string.result_full_success, request.label))
                        }
                    }
                    else -> {
                        val output = listOf(result.stdout.trim(), result.stderr.trim())
                            .filter { it.isNotBlank() }
                            .joinToString("\n")
                        val body = if (output.isBlank()) {
                            getString(R.string.result_no_output, result.exitCode)
                        } else {
                            output
                        }
                        showFailure(request, body)
                    }
                }
            } catch (t: Throwable) {
                showFailure(request, t.message ?: t.javaClass.simpleName)
            } finally {
                _uiState.update { it.copy(busyPackage = null) }
            }
        }
    }

    private fun removeApp(packageName: String) {
        _uiState.update { state ->
            state.copy(
                apps = state.apps.filterNot { it.packageName == packageName },
                selectedPackage = state.selectedPackage?.takeIf { it != packageName }
            )
        }
    }

    private fun showFailure(request: UninstallRequest, output: String) {
        val prefix = getString(R.string.result_failed_body, request.label)
        _uiState.update {
            it.copy(
                resultDialog = ResultDialog(
                    title = getString(R.string.result_failed_title),
                    body = prefix + output,
                    isError = true
                )
            )
        }
    }

    private fun showMessage(message: String) {
        _uiState.update { it.copy(message = message) }
    }

    fun onMessageShown() {
        _uiState.update { it.copy(message = null) }
    }

    fun dismissResultDialog() {
        _uiState.update { it.copy(resultDialog = null) }
    }

    fun setShowAbout(show: Boolean) {
        _uiState.update { it.copy(showAbout = show) }
    }

    private fun getString(id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    override fun onCleared() {
        gateway.close()
        super.onCleared()
    }

    companion object {
        // 包名允许单段（如系统包 "android"）或多段，只做 shell 安全校验。
        private val PACKAGE_NAME_PATTERN =
            Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)*")
    }
}
