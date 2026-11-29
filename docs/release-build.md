# Release 构建与签名

## 本机签名文件

Release 签名读取根目录的 `keystore.properties`：

```properties
storeFile=keystore/recordall-release.jks
storePassword=...
keyAlias=recordall
keyPassword=...
```

真实的 `keystore.properties` 和 `keystore/` 目录已加入 `.gitignore`，不要提交到仓库。仓库中只保留 `keystore.properties.example` 作为模板。

## 本机构建 APK

```bash
./gradlew :app:assembleRelease
```

签名后的 APK 输出位置：

```text
app/build/outputs/apk/release/app-release.apk
```

版本号默认是 `build.gradle.kts` 里的 `0.1.0` / `1`，可以用 Gradle 属性覆盖：

```bash
./gradlew :app:assembleRelease -PversionName=0.2.0 -PversionCode=200
```

## 验证签名

```bash
$ANDROID_HOME/build-tools/<版本>/apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

看到 `Verifies` 且 `Number of signers: 1` 即表示 APK 已签名。

## GitHub Actions 自动发布

`.github/workflows/release.yml` 在推送 `vX.Y.Z` 格式的 tag 时运行：跑单元测试，构建签名 APK，然后创建 GitHub Release 并上传 `record-all-vX.Y.Z.apk`。

```bash
git tag v0.2.0
git push origin v0.2.0
```

版本号由 tag 计算：`versionName = X.Y.Z`，`versionCode = X*10000 + Y*100 + Z`（例如 `v0.2.0` → `200`，`v1.0.3` → `10003`），所以 Y 和 Z 不能超过 99。

需要在仓库 Settings → Secrets and variables → Actions 里配置这些 Secret：

| Secret | 内容 |
| --- | --- |
| `KEYSTORE_BASE64` | `keystore/recordall-release.jks` 的 base64 |
| `STORE_PASSWORD` | `keystore.properties` 里的 `storePassword` |
| `KEY_ALIAS` | `keystore.properties` 里的 `keyAlias` |
| `KEY_PASSWORD` | `keystore.properties` 里的 `keyPassword` |

生成 `KEYSTORE_BASE64`（PowerShell，结果直接复制到剪贴板）：

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("keystore\recordall-release.jks")) | Set-Clipboard
```

CI 必须使用和本机相同的 keystore，否则已安装旧版的设备无法覆盖升级。
