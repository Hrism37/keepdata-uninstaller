package com.example.keepdata.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.util.Locale

data class AppInfo(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val lastUpdated: Long,
    val apkSize: Long,
    val isSystem: Boolean,
    val icon: ImageBitmap?
)

object AppRepository {

    /**
     * 读取所有已安装应用（排除本应用），图标在 IO 线程解码并限制到 96px。
     */
    suspend fun load(context: Context): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val self = context.packageName
        val flags = PackageManager.GET_META_DATA
        val packages = runCatching { pm.getInstalledPackages(flags) }.getOrElse { emptyList() }
        val collator = Collator.getInstance(Locale.getDefault())
        packages
            .asSequence()
            .filter { it.packageName != self }
            .mapNotNull { pkg ->
                runCatching {
                    val ai = pkg.applicationInfo ?: return@runCatching null
                    val label = ai.loadLabel(pm).toString().ifBlank { pkg.packageName }
                    val versionCode = if (android.os.Build.VERSION.SDK_INT >= 28) {
                        pkg.longVersionCode
                    } else {
                        @Suppress("DEPRECATION")
                        pkg.versionCode.toLong()
                    }
                    val apkSize = runCatching {
                        val src = ai.sourceDir
                        if (src != null) File(src).length() else 0L
                    }.getOrDefault(0L)
                    AppInfo(
                        packageName = pkg.packageName,
                        label = label,
                        versionName = pkg.versionName,
                        versionCode = versionCode,
                        lastUpdated = pkg.lastUpdateTime,
                        apkSize = apkSize,
                        isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                        icon = loadIcon(pm, ai)
                    )
                }.getOrNull()
            }
            .sortedWith { a, b ->
                collator.compare(a.label, b.label).let { if (it != 0) it else a.packageName.compareTo(b.packageName) }
            }
            .toList()
    }

    private fun loadIcon(pm: PackageManager, ai: ApplicationInfo): ImageBitmap? =
        runCatching {
            val d = ai.loadIcon(pm)
            d.toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
}
