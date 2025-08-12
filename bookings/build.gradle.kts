plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.livein.tenant.bookings"
    compileSdk = 35

    defaultConfig {
        minSdk = 28
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")  // This is correct
    }

    buildTypes {
        release {
            consumerProguardFiles("consumer-rules.pro")  // This is correct
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
    }

    buildFeatures {
        viewBinding = true
    }

}

dependencies {

    implementation(project(":firebase"))
    implementation(project(":core"))
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    implementation(libs.circleindicator)
    implementation(libs.whynotimagecarousel)

    implementation(libs.glide)
    annotationProcessor(libs.compiler)

    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.fragment.ktx)

    implementation(libs.com.razorpay.checkout)

    implementation(libs.retrofit)
    implementation(libs.converter.gson)

    // OkHttp (used by Retrofit)
    implementation(libs.okhttp)
    implementation(libs.logging.interceptor)

    // Gson (for JSON parsing)
    implementation(libs.gson)
}