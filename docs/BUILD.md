# 云端构建说明

本工程不在平板本地执行 Gradle 编译。所有构建由 GitHub Actions 完成。

## 工作流

`.github/workflows/build.yml` 在以下情况触发：

- push 到 `main`
- 手动 `workflow_dispatch`
- （pull_request 也会触发，用于检查）

步骤：JDK 17 → 安装 Android SDK `platforms;android-37.2`、`build-tools;37.0.0` → Gradle 9.9.3 → `:app:assembleDebug` → 上传 `app-debug` → 若有签名 secrets，恢复 keystore 并 `:app:assembleRelease` → 上传 `app-release` → 汇总 `keepdata-apks`（包含 debug/release）。

## 签名 Secrets

仓库已配置：

| Secret | 含义 |
|---|---|
| `KEYSTORE_BASE64` | release keystore（PKCS12 JKS）的 Base64 |
| `KEYSTORE_PASSWORD` | keystore 密码 |
| `KEY_ALIAS` | 密钥别名（当前 `keepdata`） |
| `KEY_PASSWORD` | 密钥密码（当前与 keystore 密码相同） |

本地生成示例（keystore 与 `keys/keystore.properties` 已被 `.gitignore` 忽略，**不要提交**）：

```bash
keytool -genkeypair -keystore keys/keepdata-release.jks -storetype PKCS12 \
  -alias keepdata -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass '<随机密码>' -keypass '<同一个随机密码>' \
  -dname 'CN=KeepData, OU=Personal, O=Personal, L=Local, ST=Local, C=CN'

gh secret set KEYSTORE_BASE64 -R Hrism37/keepdata-uninstaller \
  --body "$(base64 -w0 keys/keepdata-release.jks)"
gh secret set KEYSTORE_PASSWORD -R Hrism37/keepdata-uninstaller --body '<随机密码>'
gh secret set KEY_ALIAS -R Hrism37/keepdata-uninstaller --body 'keepdata'
gh secret set KEY_PASSWORD -R Hrism37/keepdata-uninstaller --body '<随机密码>'
```

## 常见问题

- **release 没产出**：检查四个 secrets 是否都存在；`KEYSTORE_BASE64` 为空时工作流只跑 debug。
- **debug 与 release 签名不同**：debug 使用 Android 默认 debug 签名；重新安装已有应用前先卸载旧版本，否则会因签名不一致失败。release 包后续升级必须使用同一 keystore。
- **升级 Android SDK 版本**：同时更新 `app/build.gradle.kts` 的 `compileSdk` 与工作流的 `platforms;android-XX` 包名。
