

plugins {
    id("com.android.application")
    id("com.google.gms.google-services") // Firebase plugin
}

android {
    namespace = "com.example.cleanpathai" // Must match Firebase
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.cleanpathai" // Must match Firebase
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        // Cloudinary BuildConfig fields
        buildConfigField(
            "String",
            "CLOUDINARY_CLOUD_NAME",
            "\"${project.findProperty("CLOUDINARY_CLOUD_NAME") ?: ""}\""
        )
        buildConfigField(
            "String",
            "CLOUDINARY_API_KEY",
            "\"${project.findProperty("CLOUDINARY_API_KEY") ?: ""}\""
        )
        buildConfigField(
            "String",
            "CLOUDINARY_API_SECRET",
            "\"${project.findProperty("CLOUDINARY_API_SECRET") ?: ""}\""
        )
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Signing configurations
    signingConfigs {
        // For testing - uses debug keystore for release builds
        // For production, create a proper release keystore
        create("release") {
            // Use debug keystore for testing (works on any device)
            val debugKeystore = file("${System.getProperty("user.home")}${File.separator}.android${File.separator}debug.keystore")
            if (debugKeystore.exists()) {
                storeFile = debugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            versionNameSuffix = "-debug"
        }

        release {
            isMinifyEnabled = false
            isDebuggable = false
            // Use debug signing for testing - will work on any device
            signingConfig = signingConfigs.getByName("release")
            // Enable V1 and V2 signing schemes for compatibility
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // Ensure APK is properly signed with V1 and V2 schemes
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

val room_version = "2.6.1"

dependencies {
    // Cloudinary
    implementation("com.cloudinary:cloudinary-android:2.3.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Firebase BOM + Services
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-analytics")

    // ML Kit
    implementation("com.google.mlkit:image-labeling:17.0.7")
    implementation("com.google.mlkit:vision-common:17.3.0")

    // Google Play Services (location)
    implementation("com.google.android.gms:play-services-location:21.2.0")
    // Google Maps
    implementation("com.google.android.gms:play-services-maps:18.2.0")

    // UI
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.cardview:cardview:1.0.0")

    // Glide
    implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")

    // WorkManager
    implementation("androidx.work:work-runtime:2.9.0")

    //Room ORM
    implementation ("androidx.room:room-runtime:$room_version")
    annotationProcessor ("androidx.room:room-compiler:$room_version")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}
