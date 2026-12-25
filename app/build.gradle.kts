import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.hilt.android)
  alias(libs.plugins.roborazzi)
  jacoco
}

val localProps = Properties().apply {
  val file = rootProject.file("local.properties")
  if (file.exists()) {
    file.inputStream().use(::load)
  }
}

val mapsApiKey: String =
  (localProps.getProperty("MAPS_API_KEY") ?: System.getenv("MAPS_API_KEY") ?: "").trim()

android {
  namespace = "dev.geopulse.app"
  compileSdk = 36

  defaultConfig {
    applicationId = "dev.geopulse.app"
    minSdk = 26
    targetSdk = 36
    versionCode = 4
    versionName = "2.0.1"

    testInstrumentationRunner = "dev.geopulse.app.HiltTestRunner"
    manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey.ifBlank { "UNCONFIGURED" }
    buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
  }

  signingConfigs {
    val storePath = (findProperty("GEOPULSE_STORE_FILE") as String?)
      ?: System.getenv("GEOPULSE_STORE_FILE")
    if (!storePath.isNullOrBlank()) {
      create("release") {
        storeFile = file(storePath)
        storePassword = (findProperty("GEOPULSE_STORE_PASSWORD") as String?)
          ?: System.getenv("GEOPULSE_STORE_PASSWORD")
          ?: ""
        keyAlias = (findProperty("GEOPULSE_KEY_ALIAS") as String?)
          ?: System.getenv("GEOPULSE_KEY_ALIAS")
          ?: ""
        keyPassword = (findProperty("GEOPULSE_KEY_PASSWORD") as String?)
          ?: System.getenv("GEOPULSE_KEY_PASSWORD")
          ?: ""
      }
    }
  }

  buildTypes {
    release {
      signingConfig = signingConfigs.findByName("release")
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    buildConfig = true
    aidl = false
    shaders = false
  }

  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        it.jvmArgs(
          "-Xmx2048m",
          "--add-opens=java.base/java.lang=ALL-UNNAMED",
          "--add-opens=java.base/java.util=ALL-UNNAMED"
        )
      }
    }
  }

  packaging {
    resources {
      excludes += setOf(
        "/META-INF/{AL2.0,LGPL2.1}",
        "META-INF/LICENSE.md",
        "META-INF/LICENSE-notice.md",
        "META-INF/LICENSE.txt",
        "META-INF/NOTICE.md",
        "META-INF/NOTICE.txt",
        "META-INF/DEPENDENCIES",
        "META-INF/INDEX.LIST"
      )
    }
  }
}

kotlin {
  jvmToolchain(17)
  compilerOptions {
    freeCompilerArgs.add("-Xannotation-default-target=param-property")
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  testImplementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android & Splashscreen
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.activity.compose)

  // Lifecycle & Service
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.service)

  // Jetpack Compose & Material 3
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  debugImplementation(libs.androidx.compose.ui.tooling)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Navigation 3
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  // Hilt DI
  implementation(libs.hilt.android)
  ksp(libs.hilt.compiler)
  implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
  implementation(libs.androidx.hilt.work)
  ksp(libs.androidx.hilt.compiler)

  // Storage & Crypto (DataStore + Tink Android Keystore + Room)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.tink.android)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  ksp(libs.androidx.room.compiler)

  // Background Work
  implementation(libs.androidx.work.runtime.ktx)

  // Google Play Services Location & Maps Compose
  implementation(libs.play.services.location)
  implementation(libs.play.services.maps)
  implementation(libs.maps.compose)
  implementation(libs.kotlinx.coroutines.play.services)
  implementation(libs.kotlinx.coroutines.android)

  // Networking & Serialization
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.retrofit)
  implementation(libs.retrofit.converter.kotlinx.serialization)
  implementation(libs.okhttp)
  implementation(libs.okhttp.logging.interceptor)

  // MQTT & Email SMTP
  implementation(libs.paho.mqtt.v3)
  implementation(libs.jakarta.mail.api)
  implementation(libs.angus.mail)
  implementation(libs.angus.activation)

  // Local Unit, Behavior, Screenshot & Mock Server Tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.androidx.test.ext.junit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.androidx.room.testing)
  testImplementation(libs.androidx.work.testing)
  testImplementation(libs.hilt.android.testing)
  kspTest(libs.hilt.compiler)

  // Instrumented Tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
  androidTestImplementation(libs.hilt.android.testing)
  kspAndroidTest(libs.hilt.compiler)
}
