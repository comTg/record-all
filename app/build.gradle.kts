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

// 版本号默认取下面的值;CI 打 release 时用 -PversionName=0.2.0 -PversionCode=200 覆盖。
val appVersionName = providers.gradleProperty("versionName").orNull ?: "0.1.0"
val appVersionCode = providers.gradleProperty("versionCode").orNull?.toInt() ?: 1

android {
    namespace = "com.vetoer.recordall"
    compileSdk = 36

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
        versionCode = appVersionCode
        versionName = appVersionName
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
