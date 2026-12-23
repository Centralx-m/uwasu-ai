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
    }

    flavorDimensions += "runtime"
    productFlavors {
        create("legacyArm32") {
            dimension = "runtime"
            ndk { abiFilters += "armeabi-v7a" }
            versionNameSuffix = "-arm32"
        }
        create("edgeArm64") {
            dimension = "runtime"
            ndk { abiFilters += "arm64-v8a" }
            versionNameSuffix = "-edge64"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    add("edgeArm64Implementation", "com.google.ai.edge.litertlm:litertlm-android:0.20.0")
}
