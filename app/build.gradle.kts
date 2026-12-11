
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps: Properties = run {
    val props = Properties()
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { props.load(it) }
    props
}

android {
    namespace = "cz.promptlab.h3video"
    compileSdk = 35

    defaultConfig {

        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }

        applicationId = "cz.promptlab.h3video"
        minSdk = 26
        targetSdk = 35
        versionCode = 620
        versionName = "8.09"
        vectorDrawables { useSupportLibrary = true }
        buildConfigField("String", "GITHUB_TOKEN", "\"\"")
        buildConfigField("String", "DEFAULT_SERVER", "\"\"")
        buildConfigField("String", "SERVER_PRESETS", "\"\"")
    }

    val storePwd = localProps.getProperty("storePassword")
    val keyPwd = localProps.getProperty("keyPassword")
    signingConfigs {
        if (storePwd != null && keyPwd != null) {
            create("release") {

                storeFile = file(localProps.getProperty("storeFile") ?: "../keystore/h3video.jks")
                storePassword = storePwd
                keyAlias = localProps.getProperty("keyAlias") ?: "h3video"
                keyPassword = keyPwd
            }
        } else {
            logger.warn("local.properties nemá storePassword/keyPassword – release APK bude nepodepsané.")
        }
    }

    buildTypes {
        release {

            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    sourceSets {
        getByName("main") {
            java.srcDir("src/soukrome/main/java")
            resources.srcDir("src/soukrome/main/resources")
        }
        getByName("test") {
            java.srcDir("src/soukrome/test/java")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

composeCompiler {
    stabilityConfigurationFile = layout.projectDirectory.file("compose_stability.conf")
}

dependencies {

    implementation(project(":core")) { exclude(group = "org.json", module = "json") }
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    implementation("androidx.work:work-runtime-ktx:2.9.1")

    implementation("io.github.sceneview:sceneview:2.2.1")

    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    testImplementation("junit:junit:4.13.2")

    testImplementation("org.json:json:20240303")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
