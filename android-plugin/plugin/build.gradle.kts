plugins { id("com.android.library") }

android {
    namespace = "com.marblestudio.android"
    compileSdk = 35
    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("org.godotengine:godot:4.7.0.stable")
    implementation("androidx.core:core:1.15.0")
}
