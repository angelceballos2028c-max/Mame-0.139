import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.afbnmame.vkrqz"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "1.0.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    val mameSourcePresent = file("src/main/cpp/mame0139/src/emu/emu.h").exists()
    val mameArchivesPresent = file("src/main/cpp/prebuilt/arm64-v8a/libemu.a").exists() ||
      file("src/main/cpp/prebuilt/armeabi-v7a/libemu.a").exists()
    val sdkRoot = System.getenv("ANDROID_SDK_ROOT") ?: System.getenv("ANDROID_HOME")
    val ndkDirPresent =
      (System.getenv("ANDROID_NDK_HOME")?.let { file(it).exists() } == true) ||
        (sdkRoot != null && file("$sdkRoot/ndk").listFiles()?.isNotEmpty() == true)
    val cmakeDirPresent =
      sdkRoot != null && file("$sdkRoot/cmake").listFiles()?.isNotEmpty() == true
    val canBuildNativeMame = mameSourcePresent && ndkDirPresent && cmakeDirPresent
    val requestedAbis = (project.findProperty("MAME_ABIS") as? String)
      ?.split(",")
      ?.map { it.trim() }
      ?.filter { it == "arm64-v8a" || it == "armeabi-v7a" }
      ?.ifEmpty { listOf("arm64-v8a", "armeabi-v7a") }
      ?: listOf("arm64-v8a", "armeabi-v7a")

    buildConfigField("boolean", "MAME_SOURCE_PRESENT", mameSourcePresent.toString())
    buildConfigField("boolean", "MAME_ARCHIVES_PRESENT", mameArchivesPresent.toString())
    buildConfigField("boolean", "NDK_PRESENT", ndkDirPresent.toString())
    buildConfigField("boolean", "CMAKE_PRESENT", cmakeDirPresent.toString())
    buildConfigField("boolean", "MAME_CORE_COMPILED", canBuildNativeMame.toString())
    buildConfigField("String", "MAME_TARGET_ABIS", "\"${requestedAbis.joinToString(",")}\"")

    if (canBuildNativeMame) {
      ndk {
        abiFilters += requestedAbis
      }
      externalNativeBuild {
        cmake {
          cppFlags += listOf("-std=c++14", "-O2", "-fexceptions", "-frtti")
          arguments += listOf(
            "-DANDROID_STL=c++_shared",
            "-DMAME_0139_AVAILABLE=ON",
          )
        }
      }
    }
  }

  val mameSourcePresentGlobal = file("src/main/cpp/mame0139/src/emu/emu.h").exists()
  val sdkRootGlobal = System.getenv("ANDROID_SDK_ROOT") ?: System.getenv("ANDROID_HOME")
  val ndkDirPresentGlobal =
    (System.getenv("ANDROID_NDK_HOME")?.let { file(it).exists() } == true) ||
      (sdkRootGlobal != null && file("$sdkRootGlobal/ndk").listFiles()?.isNotEmpty() == true)
  val cmakeDirPresentGlobal =
    sdkRootGlobal != null && file("$sdkRootGlobal/cmake").listFiles()?.isNotEmpty() == true
  if (mameSourcePresentGlobal && ndkDirPresentGlobal && cmakeDirPresentGlobal) {
    externalNativeBuild {
      cmake {
        path = file("src/main/cpp/CMakeLists.txt")
        version = "3.22.1"
      }
    }
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
