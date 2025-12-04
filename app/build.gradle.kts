plugins {
    alias(libs.plugins.android.application)
    // If you have a google-services plugin alias in your catalog, use that instead of the line below.
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.autocarcareconnect"
    compileSdk = 36   // required by androidx.activity:activity:1.11.0

    defaultConfig {
        applicationId = "com.example.autocarcareconnect"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // UI
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation(libs.swiperefreshlayout)

    // Firebase from your version catalog
    implementation(libs.firebase.auth)
    implementation(libs.firebase.database)

    // Image loading (Glide)
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation(libs.core)
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")

    // ✅ Cloudinary Android SDK
    implementation("com.cloudinary:cloudinary-android:3.1.2")
    implementation("com.squareup.okhttp3:okhttp:4.11.0")

    // ✅ Room (local database)
    val room_version = "2.6.1"
    implementation("androidx.room:room-runtime:$room_version")
    annotationProcessor("androidx.room:room-compiler:$room_version")

    // Tests
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
