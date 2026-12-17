import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    // Add this line to apply the plugin to the app module
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example.apnaghar"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.apnaghar"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val mapsApiKey = project.findProperty("MAPS_API_KEY") as String?
            ?: rootProject.file("local.properties").inputStream().use { propertiesFile ->
                Properties().apply { load(propertiesFile) }.getProperty("MAPS_API_KEY", "")
            }
        val localProperties = rootProject.file("local.properties").inputStream().use { input ->
            Properties().apply { load(input) }
        }
        val supabaseUrl = (project.findProperty("SUPABASE_URL") as String?)
            ?: localProperties.getProperty("SUPABASE_URL", "")
        val supabasePublishableKey = (project.findProperty("SUPABASE_PUBLISHABLE_KEY") as String?)
            ?: localProperties.getProperty("SUPABASE_PUBLISHABLE_KEY", "")
        val supabaseBucket = (project.findProperty("SUPABASE_BUCKET") as String?)
            ?: localProperties.getProperty("SUPABASE_BUCKET", "property-images")
        resValue("string", "google_maps_key", mapsApiKey)
        resValue("string", "supabase_url", supabaseUrl.trimEnd('/'))
        resValue("string", "supabase_publishable_key", supabasePublishableKey)
        resValue("string", "supabase_bucket", supabaseBucket)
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

    implementation(platform(libs.firebase.bom))
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)

    // Add the Firebase, Maps, and Glide libraries
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.play.services.maps)
    implementation(libs.glide)
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // Google Sign-In
    implementation("com.google.android.gms:play-services-auth:20.7.0")

    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.firebaseui:firebase-ui-firestore:8.0.2")

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
