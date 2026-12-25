import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.serialization)
    alias(libs.plugins.ktlint)
}

// Private build values: a -P option wins, then the git-ignored local.properties.
val localProperties =
    Properties().apply {
        providers
            .fileContents(rootProject.layout.projectDirectory.file("local.properties"))
            .asText
            .orNull
            ?.let { load(it.reader()) }
    }

fun privateValue(name: String): String =
    (providers.gradleProperty(name).orNull ?: localProperties.getProperty(name)).orEmpty().trim()

project.extensions.configure<ApplicationExtension>("android") {
    namespace = "pl.onegeekypal.homepurser.android"
    compileSdk = 37

    defaultConfig {
        // Placeholder: the real ID stays out of the repository. See docs/ANDROID_OAUTH_SETUP.md.
        applicationId = privateValue("homepurserApplicationId").ifEmpty { "com.example.homepurser" }
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // An unconfigured build uses a reserved, non-deployed host and cannot launch sign-in.
        val callbackHost = privateValue("homepurserOAuthCallbackHost").lowercase()
        val clientId = privateValue("homepurserOAuthClientId")
        require(
            callbackHost.isEmpty() || callbackHost.matches(Regex("[A-Za-z0-9.-]+")),
        ) { "Invalid OAuth callback host" }
        require(!clientId.contains('"') && !clientId.contains('\\')) { "Invalid OAuth client ID" }
        manifestPlaceholders["oauthCallbackHost"] = callbackHost.ifEmpty { "oauth.invalid" }
        resValue("string", "oauth_callback_host", callbackHost)
        resValue("string", "oauth_client_id", clientId)
    }

    buildFeatures {
        compose = true
        resValues = true
    }

    // The third-party notices and licence texts, shown under Profile → About.
    sourceSets.named("main") {
        assets.directories += rootProject.file("third-party").path
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // Debug doesn't need a domain with a deployed assetlinks.json.
            manifestPlaceholders["oauthAutoVerify"] = "false"
        }
        release {
            manifestPlaceholders["oauthAutoVerify"] = "true"
            // R8 shrinking/obfuscation. Libraries ship their own consumer rules; app rules are in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_23
        targetCompatibility = JavaVersion.VERSION_23
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        // Dependency updates are tracked separately from source-quality checks.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.koin.android)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.icons.extended)
    implementation(libs.androidx.core.ktx)
    implementation(libs.coil.compose)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(kotlin("test-junit"))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    // Newer than what Compose's test artifact pulls in; see libs.versions.toml.
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

// DesignTokenSpec reads DESIGN.md's tokens from docs/design-tokens.json (HP-36): rerun tests when it changes.
tasks.withType<Test>().configureEach {
    val designTokens = rootProject.layout.projectDirectory.file("docs/design-tokens.json")
    inputs.file(designTokens).withPropertyName("designTokens").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("homepurser.designTokens", designTokens.asFile.absolutePath)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_23)
}

ktlint {
    version.set(libs.versions.ktlintAndroidEngine)
    android.set(true)
    outputToConsole.set(true)
    reporters {
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.CHECKSTYLE)
    }
}
