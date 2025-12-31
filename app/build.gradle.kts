plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.google.gms.google.services) apply false
}

// Conditionally apply Google Services plugin only if google-services.json exists
// Check both standard locations: module root and src/main/
val googleServicesFileRoot = file("google-services.json")
val googleServicesFileMain = file("src/main/google-services.json")
val googleServicesFile = if (googleServicesFileRoot.exists()) {
    googleServicesFileRoot
} else if (googleServicesFileMain.exists()) {
    googleServicesFileMain
} else {
    null
}

if (googleServicesFile != null) {
    apply(plugin = "com.google.gms.google-services")
    println("✅ Google Services plugin applied - found google-services.json at: ${googleServicesFile.absolutePath}")
} else {
    println("⚠️ Google Services plugin NOT applied - google-services.json not found in app/ or app/src/main/")
}

android {
    namespace = "com.livein.tenant"
    compileSdk = 35

    buildFeatures {
        viewBinding = true
    }
    packaging {
        resources {
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/*"
        }
    }


    defaultConfig {
        applicationId = "com.livein.tenant"
        minSdk = 28
        targetSdk = 35
        versionCode = 14
        versionName = "1.14"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Enable multi-dex support
        multiDexEnabled = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false  // Temporarily disabled to test
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
    }
}

dependencies {
    implementation(project(":onboarding"))
    implementation(project(":account"))
    implementation(project(":home"))
    implementation(project(":community"))
    implementation(project(":bookings"))
    implementation(project(":polls"))
    implementation(project(":services"))
    implementation(project(":firebase"))
    implementation(project(":core"))
    implementation(project(":shared"))
    implementation(project(":shops"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.firebase.firestore)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    implementation(libs.androidx.core.splashscreen)

    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)

    // Google Play In-App Updates (KTX)
    implementation("com.google.android.play:app-update-ktx:2.1.0")
    implementation(libs.glide)
    implementation(libs.whynotimagecarousel)

    // MultiDex support for handling large apps
    implementation("androidx.multidex:multidex:2.0.1")
    implementation(platform("com.google.firebase:firebase-bom:33.8.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("androidx.media3:media3-exoplayer:1.9.0")
    implementation("androidx.media3:media3-ui:1.9.0")
    implementation("androidx.media3:media3-transformer:1.9.0")
    implementation("androidx.media3:media3-common:1.9.0")
}
