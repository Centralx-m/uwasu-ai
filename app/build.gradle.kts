plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.uwasu.agent"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.uwasu.agent"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
        ndk { abiFilters += "arm64-v8a" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies { implementation("com.google.ai.edge.litertlm:litertlm-android:0.20.0") }
