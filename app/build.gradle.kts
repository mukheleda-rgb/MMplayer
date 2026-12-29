plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val videoTabsPreview = providers.gradleProperty("mmVideoTabsPreview").orNull == "true"
val stableSideBySide = providers.gradleProperty("mmStableSideBySide").orNull == "true"
val unsignedStableArtifact = providers.gradleProperty("mmUnsignedStableArtifact").orNull == "true"
require(!(videoTabsPreview && stableSideBySide)) { "Select one package variant" }

// Secret values are provided by a trusted release job or by the owner's local
// environment. Partial configuration is a failure, not a debug-signing fallback.
val releaseKey = System.getenv("MMPLAYER_RELEASE_KEYSTORE").orEmpty()
val releaseStorePassword = System.getenv("MMPLAYER_RELEASE_STORE_PASSWORD").orEmpty()
val releaseKeyAlias = System.getenv("MMPLAYER_RELEASE_KEY_ALIAS").orEmpty()
val releaseKeyPassword = System.getenv("MMPLAYER_RELEASE_KEY_PASSWORD").orEmpty()
val releaseSigningFields = listOf(releaseKey, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
require(releaseSigningFields.all { it.isBlank() } || releaseSigningFields.all { it.isNotBlank() }) {
    "Incomplete private release signing configuration"
}
val persistentSigning = releaseSigningFields.all { it.isNotBlank() }
require(!unsignedStableArtifact || (stableSideBySide && !persistentSigning)) {
    "Unsigned owner-signing artifact requires the stable package and no signing secrets"
}

android {
    namespace = "com.mmplayer.music"
    compileSdk = 35
    defaultConfig {
        applicationId = when {
            videoTabsPreview -> "com.mmplayer.music.preview.toolbar"
            stableSideBySide -> "com.mmplayer.music.stable"
            else -> "com.mmplayer.music"
        }
        manifestPlaceholders["appLabel"] = when {
            videoTabsPreview -> "MMplayer Toolbar Preview"
            stableSideBySide -> "MIRA Stable"
            else -> "MIRA"
        }
        minSdk = 26
        targetSdk = 35
        versionCode = 20
        versionName = when {
            videoTabsPreview -> "0.2.18-preview"
            stableSideBySide -> "0.2.18-stable"
            else -> "0.2.18"
        }
    }
    signingConfigs {
        if (persistentSigning) {
            create("persistentRelease") {
                storeFile = file(releaseKey)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Without the private key this is optimized QA only; CI never delivers
            // these ephemeral signatures as user-installable stable releases.
            signingConfig = if (unsignedStableArtifact) null
                else signingConfigs.getByName(if (persistentSigning) "persistentRelease" else "debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-transformer:1.5.1")
    implementation("androidx.media3:media3-effect:1.5.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    implementation("io.coil-kt:coil-compose:2.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
