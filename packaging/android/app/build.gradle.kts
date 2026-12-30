plugins {
    id("com.android.application")
}

val workspaceCargo = rootProject.file("../../Cargo.toml").readText()
val workspaceVersion = Regex("""(?m)^version\s*=\s*"([^"]+)"""")
    .find(workspaceCargo)
    ?.groupValues
    ?.get(1)
    ?: error("Could not read version from root Cargo.toml")

val versionParts = workspaceVersion.substringBefore('-').split('.')
val computedVersionCode = (versionParts.getOrNull(0)?.toIntOrNull() ?: 0) * 10000 +
    (versionParts.getOrNull(1)?.toIntOrNull() ?: 0) * 100 +
    (versionParts.getOrNull(2)?.toIntOrNull() ?: 0)
val androidVersionCode = System.getenv("RUSTCORD_ANDROID_VERSION_CODE")?.toIntOrNull()
    ?: computedVersionCode.coerceAtLeast(1)

val abis = (System.getenv("RUSTCORD_ANDROID_ABIS") ?: "arm64-v8a")
    .split(',')
    .map { it.trim() }
    .filter { it.isNotEmpty() }

val keystorePath = System.getenv("RUSTCORD_ANDROID_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val keystorePassword = System.getenv("RUSTCORD_ANDROID_KEYSTORE_PASSWORD")
val keyAliasValue = System.getenv("RUSTCORD_ANDROID_KEY_ALIAS")
val keyPasswordValue = System.getenv("RUSTCORD_ANDROID_KEY_PASSWORD")
val hasReleaseKeystore = keystorePath != null &&
    file(keystorePath).isFile &&
    !keystorePassword.isNullOrEmpty() &&
    !keyAliasValue.isNullOrEmpty() &&
    !keyPasswordValue.isNullOrEmpty()

val gamesActivityVersion = (findProperty("gamesActivityVersion") as String?) ?: "4.4.0"

android {
    namespace = "app.rustcord.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.rustcord.android"
        // cpal's Android AAudio backend requires API 26+.
        minSdk = 26
        targetSdk = 35
        versionCode = androidVersionCode
        versionName = workspaceVersion

        ndk {
            abiFilters.addAll(abis)
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

val copyAppIcon by tasks.registering(Copy::class) {
    from(rootProject.file("../../apps/rustcord/assets/app-icons/orange.png"))
    into(layout.projectDirectory.dir("src/main/res/mipmap-xxxhdpi"))
    rename { "ic_launcher.png" }
}

tasks.named("preBuild").configure {
    dependsOn(copyAppIcon)
}

dependencies {
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:1.8.22"))
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core:1.15.0")
    implementation("androidx.games:games-activity:$gamesActivityVersion")
}
