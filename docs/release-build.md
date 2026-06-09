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

## 构建 APK

```bash
./gradlew :app:assembleRelease
```

签名后的 APK 输出位置：

```text
app/build/outputs/apk/release/app-release.apk
```

## 验证签名

```bash
/Users/admin/Library/Android/sdk/build-tools/37.0.0/apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

看到 `Verifies` 且 `Number of signers: 1` 即表示 APK 已签名。
