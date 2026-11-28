import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val signingPropertiesFile = rootProject.file("keystore.properties")
val signingProperties = Properties().apply {
    if (signingPropertiesFile.isFile) {
        signingPropertiesFile.inputStream().use(::load)
    }
}

fun signingProperty(name: String): String? =
    signingProperties.getProperty(name)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingProperty("storeFile")?.let { rootProject.file(it) }
val hasReleaseSigningFile = signingPropertiesFile.isFile
val releaseSigningReady = hasReleaseSigningFile &&
    releaseStoreFile?.isFile == true &&
    signingProperty("storePassword") != null &&
    signingProperty("keyAlias") != null &&
    signingProperty("keyPassword") != null

if (hasReleaseSigningFile && !releaseSigningReady) {
    throw GradleException(
        "keystore.properties exists but release signing values are incomplete or storeFile does not exist."
    )
}

// WebDAV 同步的默认连接信息,来自根目录的 webdav.properties(含密码,不提交到仓库)。
// 文件不存在时默认值为空,需要在 App 的设置页里手动填写。
val webDavPropertiesFile = rootProject.file("webdav.properties")
val webDavProperties = Properties().apply {
    if (webDavPropertiesFile.isFile) {
        webDavPropertiesFile.reader(Charsets.UTF_8).use(::load)
    }
}

fun webDavBuildConfigValue(name: String): String {
    val value = webDavProperties.getProperty(name)?.trim().orEmpty()
    return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

android {
    namespace = "com.vetoer.recordall"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        if (releaseSigningReady) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = signingProperty("storePassword")
                keyAlias = signingProperty("keyAlias")
                keyPassword = signingProperty("keyPassword")
            }
        }
    }

    defaultConfig {
        applicationId = "com.vetoer.recordall"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "WEBDAV_SERVER_URL", webDavBuildConfigValue("serverUrl"))
        buildConfigField("String", "WEBDAV_BACKUP_URL", webDavBuildConfigValue("backupUrl"))
        buildConfigField("String", "WEBDAV_USERNAME", webDavBuildConfigValue("username"))
        buildConfigField("String", "WEBDAV_PASSWORD", webDavBuildConfigValue("password"))
        buildConfigField("String", "WEBDAV_DIRECTORY", webDavBuildConfigValue("directory"))
    }

    buildTypes {
        release {
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:database"))
    implementation(project(":core:domain"))
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:sync"))
    implementation(project(":feature:records"))
    implementation(project(":feature:notes"))
    implementation(project(":feature:calendar"))
    implementation(project(":feature:stats"))
    implementation(project(":feature:vehicle"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.core)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
