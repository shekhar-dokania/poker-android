import groovy.json.JsonSlurper
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
  val f = rootProject.file("local.properties")
  if (f.exists()) f.inputStream().use { load(it) }
}
val googleWebClientId: String = localProps.getProperty("GOOGLE_WEB_CLIENT_ID", "")

android {
  namespace = "com.example.clubpoker"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.shekhardokania.clubpoker"
    minSdk = 24
    targetSdk = 36
    versionCode = 49
    versionName = "1.0.48"
    buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    buildConfigField("String", "DEFAULT_SERVER_URL", "\"http://127.0.0.1:8443\"")
    buildConfigField("boolean", "ALLOW_ENV_SWITCH", "true")
    buildConfigField(
      "String",
      "SENTRY_DSN",
      "\"https://b2d8beb1a26daec55d976f72908d91ed@o4512620892979200.ingest.us.sentry.io/4512621804847104\"",
    )
    buildConfigField("String", "SENTRY_ENVIRONMENT", "\"debug\"")

    val gsFile = file("google-services.json")
    if (gsFile.exists()) {
      val root = JsonSlurper().parse(gsFile) as? Map<*, *>
      val projectInfo = root?.get("project_info") as? Map<*, *>
      val projectId = projectInfo?.get("project_id") as? String
      val projectNumber = projectInfo?.get("project_number") as? String
      val storageBucket = projectInfo?.get("storage_bucket") as? String
      val clients = (root?.get("client") as? List<*>)?.mapNotNull { it as? Map<*, *> }
      val matchingClient = clients?.firstOrNull { client ->
        val clientInfo = client["client_info"] as? Map<*, *>
        val androidInfo = clientInfo?.get("android_client_info") as? Map<*, *>
        androidInfo?.get("package_name") == applicationId
      } ?: clients?.firstOrNull()

      if (matchingClient != null) {
        val clientInfo = matchingClient["client_info"] as? Map<*, *>
        val mobilesdkAppId = clientInfo?.get("mobilesdk_app_id") as? String
        val apiKeys = (matchingClient["api_key"] as? List<*>)?.mapNotNull { it as? Map<*, *> }
        val currentKey = apiKeys?.firstOrNull()?.get("current_key") as? String
        val oauthClients = (matchingClient["oauth_client"] as? List<*>)?.mapNotNull { it as? Map<*, *> }
        val webClientId = oauthClients?.firstOrNull {
          (it["client_type"] as? Number)?.toInt() == 3
        }?.get("client_id") as? String

        if (!mobilesdkAppId.isNullOrBlank()) {
          resValue("string", "google_app_id", mobilesdkAppId)
        }
        if (!projectNumber.isNullOrBlank()) {
          resValue("string", "gcm_defaultSenderId", projectNumber)
        }
        if (!currentKey.isNullOrBlank()) {
          resValue("string", "google_api_key", currentKey)
          resValue("string", "google_crash_reporting_api_key", currentKey)
        }
        if (!projectId.isNullOrBlank()) {
          resValue("string", "project_id", projectId)
        }
        if (!storageBucket.isNullOrBlank()) {
          resValue("string", "google_storage_bucket", storageBucket)
        }
        if (!webClientId.isNullOrBlank()) {
          resValue("string", "default_web_client_id", webClientId)
        }
      }
    }
  }

  signingConfigs {
    val storeFilePath = localProps.getProperty("UPLOAD_STORE_FILE", "")
    if (storeFilePath.isNotBlank() && file(storeFilePath).exists()) {
      create("release") {
        storeFile = file(storeFilePath)
        storePassword = localProps.getProperty("UPLOAD_STORE_PASSWORD", "")
        keyAlias = localProps.getProperty("UPLOAD_KEY_ALIAS", "upload")
        keyPassword = localProps.getProperty("UPLOAD_KEY_PASSWORD", "")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      buildConfigField("String", "DEFAULT_SERVER_URL", "\"https://api.acekicker.app\"")
      buildConfigField("boolean", "ALLOW_ENV_SWITCH", "false")
      buildConfigField("String", "SENTRY_ENVIRONMENT", "\"production\"")
      signingConfig = signingConfigs.findByName("release")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
    create("sandbox") {
      initWith(getByName("release"))
      buildConfigField("String", "DEFAULT_SERVER_URL", "\"https://staging-api.acekicker.app\"")
      buildConfigField("boolean", "ALLOW_ENV_SWITCH", "true")
      buildConfigField("String", "SENTRY_ENVIRONMENT", "\"sandbox\"")
      matchingFallbacks += listOf("release")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    resValues = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

gradle.taskGraph.whenReady {
  val releaseSigningTaskPattern =
    Regex("^(assemble|bundle|package|install|sign|validateSigning)(Release|Sandbox)(Bundle)?$")
  val requestedReleaseTasks = allTasks.filter { task ->
    task.project == project && releaseSigningTaskPattern.matches(task.name)
  }
  if (requestedReleaseTasks.isNotEmpty()) {
    val storeFilePath = localProps.getProperty("UPLOAD_STORE_FILE", "")
    val storePassword = localProps.getProperty("UPLOAD_STORE_PASSWORD", "")
    val keyAlias = localProps.getProperty("UPLOAD_KEY_ALIAS", "upload")
    val keyPassword = localProps.getProperty("UPLOAD_KEY_PASSWORD", "")
    val hasValidKeystore = storeFilePath.isNotBlank() &&
      file(storeFilePath).exists() &&
      storePassword.isNotBlank() &&
      keyAlias.isNotBlank() &&
      keyPassword.isNotBlank()
    if (!hasValidKeystore) {
      throw GradleException(
        "Missing release signing keystore credentials for ${requestedReleaseTasks.joinToString { it.path }}. " +
          "Configure UPLOAD_STORE_FILE, UPLOAD_STORE_PASSWORD, UPLOAD_KEY_ALIAS, and UPLOAD_KEY_PASSWORD in local.properties.",
      )
    }
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  // Networking (REST + wss:// WebSocket)
  implementation(libs.okhttp)

  // Google Sign-In via Credential Manager
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)

  // Biometric & device-credential authentication gate
  implementation(libs.androidx.biometric)

  // Google Play Billing
  implementation(libs.play.billing.ktx)

  // Firebase Cloud Messaging (graceful no-op when google-services.json is absent)
  implementation(libs.firebase.messaging)

  // EncryptedSharedPreferences
  implementation(libs.androidx.security.crypto)

  // Sentry crash, error, and breadcrumb telemetry
  implementation(libs.sentry.android)
}
