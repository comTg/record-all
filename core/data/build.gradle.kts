plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vetoer.recordall.core.data"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }
}

dependencies {
    implementation(project(":core:database"))
    implementation(project(":core:model"))
    api(project(":core:sync"))
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Android 自带 org.json,JVM 单元测试需要真实实现。
    testImplementation(libs.org.json)
}
