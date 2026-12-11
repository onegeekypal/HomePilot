import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.serialization)
    alias(libs.plugins.ktlint)
}

project.extensions.configure<ApplicationExtension>("android") {
    namespace = "pl.onegeekypal.homepilot.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "pl.onegeekypal.homepilot.android"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // An unconfigured build uses a reserved, non-deployed host and cannot launch sign-in.
        val callbackHost =
            providers
                .gradleProperty("homepilotOAuthCallbackHost")
                .orNull
                .orEmpty()
                .trim()
                .lowercase()
        val clientId =
            providers
                .gradleProperty("homepilotOAuthClientId")
                .orNull
                .orEmpty()
                .trim()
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    buildTypes {
        release {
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
    systemProperty("homepilot.designTokens", designTokens.asFile.absolutePath)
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
