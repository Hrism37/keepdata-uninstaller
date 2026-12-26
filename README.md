# 留数卸载（KeepData）

一个通过 **Shizuku** 以 shell 身份卸载 Android 应用、同时**保留应用数据**的小工具。适配手机与平板：手机单栏列表→详情，`≥840dp` 平板双栏列表—详情。界面使用 Jetpack Compose + Material 3，亮/暗主题跟随系统。

> 应用名「留数卸载」，包名 `com.example.keepdata`，仓库 `Hrism37/keepdata-uninstaller`。

## 功能

- 读取已安装应用（排除本应用），显示图标、应用名、包名、系统/用户标记
- 按应用名或包名搜索；按「全部 / 用户应用 / 系统应用」筛选
- **卸载并保留数据**：执行 `pm uninstall -k --user 0 <pkg>`，并用 `pm list packages -u --user 0 <pkg>` 校验保留的数据仍被系统记录
- **彻底卸载（删除数据）**：执行 `pm uninstall --user 0 <pkg>`，需二次确认
- 二次确认对话框区分「保留数据」与「彻底卸载」；系统应用显示风险提示
- Shizuku 状态横幅：未安装 / 未运行 / 需要授权，一键重新检测或请求授权
- 卸载中禁用按钮并显示进度；成功用 snackbar 轻提示，失败/无法确认时用对话框展示系统原始输出
- 加载、空、无匹配、错误状态齐全；失败可重试
- 支持 200% 字体缩放、暗色模式、横竖屏与窗口尺寸变化

## 使用前提

1. 安装并启动 **Shizuku**（或 Sui）；通过无线调试等方式激活。
2. 首次打开「留数卸载」时，如果状态显示「需要 Shizuku 授权」，点 **允许访问** 并在 Shizuku 弹窗中允许（或到 Shizuku 应用内手动授权）。
3. 返回应用后会自动重新检测；也可点 **重新检测**。

## 原理与限制

- `pm uninstall -k` 只移除应用本体，保留 `/data/data/<pkg>` 等数据目录；重新安装**同一包名、同一签名**的应用后才能继续使用旧数据。
- 应用由 Shizuku 以 shell（`uid=2000`）身份执行命令，因此对别的应用数据有 shell 权限；**本应用自身不收集、不上传任何数据**。
- 系统应用可能不允许卸载，或卸载后影响系统功能；界面会提示，但仍可尝试。
- 保留的数据会继续占用存储空间；本版不提供「清理残留数据」入口（可用系统设置或重装后清除）。
- 卸载失败时，对话框会原样展示 `pm` 的输出，便于排查（例如 `DELETE_FAILED_DEVICE_POLICY_MANAGER`、`USER_OWNER` 等）。

## 构建（云端）

不在平板上本地编译。工程使用 GitHub Actions 构建：

- 工作流：`.github/workflows/build.yml`，在 push 到 `main` 或手动 `workflow_dispatch` 时运行
- JDK 17 + Android SDK `platforms;android-37.2`、`build-tools;37.0.0` + Gradle 9.9.3
- `assembleDebug` 始终执行并上传 `app-debug` / `keepdata-apks` artifact
- `assembleRelease` 使用仓库 Secrets 中的 release keystore 签名，并上传 `app-release` / `keepdata-apks` artifact
  - `KEYSTORE_BASE64`（jks 的 base64）、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`
  - 本地生成脚本说明见 `docs/BUILD.md`；私钥与 `keys/keystore.properties` 已被 `.gitignore` 忽略，且未随仓库上传

## 从 GitHub 下载 APK

```bash
# 查看最近一次成功运行
gh run list -R Hrism37/keepdata-uninstaller --workflow build --limit 5
# 下载合并 artifact（keepdata-apks）
gh run download <run-id> -R Hrism37/keepdata-uninstaller -n keepdata-apks -D ./keepdata-apks
```

`dist/keepdata-debug.apk` 为 debug 构建；`dist/keepdata-release.apk` 为已签名的 release 构建。

## 工程结构

```
app/src/main/
  AndroidManifest.xml
  aidl/com/example/keepdata/shell/IShellService.aidl  # UserService 的 AIDL 接口
  java/com/example/keepdata/
    MainActivity.kt
    data/AppRepository.kt                             # 枚举已安装应用、图标、大小
    shell/
      GatewayState.kt                                 # 通道状态与命令结果
      ShizukuShellGateway.kt                          # 绑定/执行/授权，唯一碰 Shizuku 的类
      ShellService.kt                                 # 以 shell 身份运行的 UserService
    ui/
      KeepDataViewModel.kt                            # 状态、筛选、卸载流程与验证
      KeepDataApp.kt                                  # Scaffold、自适应布局、对话框
      AppListPane.kt / AppDetailPane.kt / Components.kt
      theme/Theme.kt                                  # Material 3 亮/暗配色
  res/                                                # 中文文案、主题、图标
```

## 计划

进度以仓库根目录的 [PLAN.md](PLAN.md) 为准，完成一项打一个勾。

## 许可

MIT
