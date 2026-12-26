# 设计说明

## 1. 信息架构与流程

- **列表页**：Shizuku 状态横幅（仅未就绪时）→ 搜索框 → 筛选（全部/用户/系统）→ 应用列表。
- **详情页**：应用头部（图标、名称、包名、类型）→ 信息（版本、最近更新、安装包大小）→ 卸载区（保数据主按钮、彻底卸载次按钮、说明与系统应用警告）。
- **关键流程**：
  1. 打开应用：并行读取应用列表与探测 Shizuku 通道。
  2. 选择应用 → 阅读保留数据说明 → 点「卸载并保留数据」。
  3. 二次确认 → 按钮禁用并显示进度 → `pm uninstall -k --user 0 <pkg>`。
  4. 输出 `Success` 后执行 `pm list packages -u --user 0 <pkg>` 校验数据仍被系统记录。
  5. 校验通过：列表移除并 snackbar 提示；未确认：对话框说明可能原因；失败：对话框展示 `pm` 原始输出。
- **权限状态**：未安装 / 未运行 / 需要授权 → 横幅提供「重新检测」与「允许访问」；从授权页返回时 `onResume` 自动重新探测。

## 2. 自适应布局

| 可用宽度 | 布局 | 水平边距 |
|---|---|---|
| `<600dp` | 单栏；选中后进入独立详情页，顶部返回按钮 + 系统返回键 | 16dp |
| `600–839dp` | 单栏，更宽边距 | 24dp |
| `≥840dp` | 双栏：左列表 360–420dp（占 38% 并夹取），右详情；未选中时显示引导 | 列表 16dp / 详情 24dp |
| `≥1200dp` | 双栏；详情内容最大宽 640dp 居中 | 详情 32dp |

- 不按设备类型写 `isTablet`，仅按窗口宽度决定布局，支持分屏、横竖屏切换。
- 小高度窗口（可用高度 `<480dp`）隐藏状态横幅正文，仅保留标题与操作，避免挤压列表。
- 返回处理：仅单栏且有选中项时拦截返回键回到列表（`BackHandler`）。
- 窗口尺寸变化时，选中状态保留在同一 ViewModel 中。

## 3. 视觉与主题

- 目标：Material 3 原生表达，克制、安静、以内容为中心；不用渐变、玻璃拟态或装饰性动效。
- 配色：自定义青色种子 `#00696D` 的亮/暗两套 `ColorScheme`（不启用动态取色），满足正文对比度。
- 字体：默认 Material 3 `Typography`；标题、正文、标签层级清晰，支持 200% 字号。
- 形状：搜索框/卡片/按钮圆角来自 `MaterialTheme.shapes`；应用图标 24% 圆角。
- 颜色语义：主操作「保留数据」用 primary 实心按钮；「彻底卸载」用 error 描边按钮；状态提示用 errorContainer，保留数据说明用 secondaryContainer。
- 触达：列表行最小高度 72dp；所有图标按钮有 `contentDescription`；主要按钮最小高度 56dp。
- 状态：加载（加载指示器）、空列表、无匹配、加载失败（可重试）、Shizuku 未就绪（可操作）、卸载中（禁用 + 线性进度）、成功（snackbar）、失败（可滚动对话框）。

## 4. 特权通道

- 使用 Shizuku 的 **UserService**：`ShizukuShellGateway` 绑定 `ShellService`（AIDL `IShellService`），在独立进程以 shell 身份运行 `/system/bin/sh -c`。
- 不使用 `Shizuku.pingBinder()` 作为门禁：部分 Android 17 设备会假阴性；以「能否实际绑定 UserService」作为判据。此实现沿用已在荣耀平板上验证通过的 ShizukuFreeze 方案。
- `Shizuku.requestPermission(1001)` 用于请求授权；Shizuku 13.1.5 的 `bindUserService(args, ServiceConnection)` 签名已核对。
- 业务层（ViewModel/UI）不 import `rikka.shizuku.*`；异常统一映射为 `NotInstalled / NotRunning / PermissionDenied / Ready`。
- 安全：包名经过正则校验后才拼入命令；命令不接收用户任意输入；`pm` 输出原样展示便于排查。
- 超时：绑定 10s（探测 3s）；命令 30s（UserService 内部上限 120s），超时强制结束进程并返回失败。

## 5. 数据与状态

- `AppRepository.load`：在 `Dispatchers.IO` 读取 `PackageManager.getInstalledPackages`，解码 96px 图标，按本地化 `Collator` 排序；排除自身包名。
- `KeepDataUiState`：apps / loading / loadError / query / filter / selectedPackage / gateway / busyPackage / pendingUninstall / resultDialog / message / showAbout。
- `filterApps` 为纯函数，UI 用 `remember(apps, query, filter)` 计算，避免重复过滤。
- 卸载成功后仅更新内存列表；下次启动重新读取 PackageManager。

## 6. 待真机验证的项

本地不编译、不运行；以下项需在荣耀平板 GT Pro 上验证后记录：

1. APK 安装成功、主界面加载应用列表与图标。
2. Shizuku 已运行且已授权时，状态为 Ready；未授权时请求授权并返回后变为 Ready。
3. 对一个测试用户应用执行「保留数据卸载」，确认应用从列表消失、`pm list packages -u` 仍显示该包、重装同签名 APK 后原数据仍在。
4. 彻底卸载后 `pm list packages -u` 不再显示该包。
5. 手机竖屏单栏、平板横屏双栏、分屏/旋转时选中状态保留。
6. 200% 字体、暗色模式下无截断/遮挡（检查点：应用行、详情信息、对话框按钮）。
7. 卸载一个不允许卸载的应用（如设备策略管理）时显示失败原因。
