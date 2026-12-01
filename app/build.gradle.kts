plugins {
    alias(libs.plugins.android.application) // Phải nằm ở dòng ĐẦU TIÊN
    id("com.google.dagger.hilt.android")
    id("com.google.gms.google-services")
}

configurations.configureEach {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-metadata-jvm:2.2.0")
        dependencySubstitution {
            substitute(module("org.jetbrains.kotlinx:kotlinx-metadata-jvm"))
                .using(module("org.jetbrains.kotlin:kotlin-metadata-jvm:2.2.0"))
        }
    }
}

android {
    namespace = "com.roamroots.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.roamroots.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        javaCompileOptions {
            annotationProcessorOptions {
                arguments += mapOf("room.schemaLocation" to "$projectDir/schemas")
            }
        }
    }

    sourceSets {
        getByName("main") {
            assets.directories.add("src/main/assets")
        }
        // Schema Room đã xuất, để MigrationTestHelper (androidTest) đọc được 4.json và 5.json
        getByName("androidTest") {
            assets.directories.add("schemas")
        }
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
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        viewBinding = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    // Thư viện ứng dụng
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation("androidx.activity:activity:1.9.3")
    implementation(libs.constraintlayout)

    // Navigation Component
    implementation("androidx.navigation:navigation-fragment:2.8.5")
    implementation("androidx.navigation:navigation-ui:2.8.5")
    implementation(libs.navigation.fragment.ktx)
    implementation(libs.navigation.ui.ktx)
    implementation(libs.viewbinding)

    // Room Database
    implementation("androidx.room:room-runtime:2.8.5")
    annotationProcessor("androidx.room:room-compiler:2.8.5")

    // Vị trí (Fused Location)
    implementation("com.google.android.gms:play-services-location:21.4.0")

    // Chức năng 1 (Bản đồ): osmdroid + gom cụm marker (không cần API key / thanh toán)
    implementation("org.osmdroid:osmdroid-android:6.1.18")
    implementation("com.github.MKergall:osmbonuspack:6.9.0")

    // Chức năng 6, 7 (Tài khoản, Hồ sơ): băm mật khẩu và lưu phiên đăng nhập mã hóa
    implementation("com.google.firebase:firebase-auth")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Glide
    implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")

    // Chức năng 3 (Hộ chiếu): ViewPager2, RecyclerView, Service theo dõi vị trí
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")

    // Lifecycle & ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.7")

    // ROAM-PLANNER-MODULE DEPENDENCIES
    implementation("com.google.code.gson:gson:2.10.1")

    // Dependency Injection - Hilt
    implementation("com.google.dagger:hilt-android:2.60.1")
    annotationProcessor("com.google.dagger:hilt-compiler:2.60.1")

    // Firebase BoM & AI Logic (Gemini)
    implementation(platform("com.google.firebase:firebase-bom:34.14.1"))
    implementation("com.google.firebase:firebase-ai")
    // App Check: Firebase AI Logic yêu cầu App Check; debug provider cho máy phát triển, Play Integrity cho bản phát hành
    implementation("com.google.firebase:firebase-appcheck-debug")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    implementation("com.google.guava:guava:33.4.0-android")

    // Desugaring Library
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")

    // Testing
    testImplementation(libs.junit)
    testImplementation("org.mockito:mockito-core:5.11.0")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation("androidx.room:room-testing:2.8.5")
}