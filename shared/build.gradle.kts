import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties
import com.codingfeline.buildkonfig.compiler.FieldSpec

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.konfig)
    alias(libs.plugins.kspDevTools)
    alias(libs.plugins.nativeCoroutines)
    alias(libs.plugins.serialization)
}



kotlin {
    android {
        namespace = "pl.onegeekypal.homepilot"
        compileSdk = 36
        // Enable Android host instrumentation tests (androidHost tests) so the
        // existing `commonTest` sources can be executed on the Android host.
        withHostTest {}
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach {
        it.binaries.framework {
            baseName = "shared"
            isStatic = true
        }
    }
    sourceSets {
        all {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlin.experimental.ExperimentalObjCName")
            languageSettings.optIn("kotlin.experimental.ExperimentalObjCRefinement")
        }
        nativeMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonMain.dependencies {
            api(libs.kmp.observableviewmodel.core)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kstore)
            implementation(libs.kstore.file)
            implementation(libs.dns.sd.kt)
            implementation(libs.kvault)
        }
        androidMain.dependencies {
            implementation(libs.ktor.ktor.client.okhttp)
            implementation(libs.androidx.core.ktx)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

tasks.matching { it.name.startsWith("kspKotlin") && it.name.contains("IosSimulatorArm64") }
    .configureEach {
        dependsOn(tasks.named("generateBuildKonfig"))
    }

tasks.matching { it.name.startsWith("kspKotlin") && it.name.contains("kspKotlinIosArm64") }
    .configureEach {
        dependsOn(tasks.named("generateBuildKonfig"))
    }

buildkonfig {
    packageName = "pl.onegeekypal.homepilot"


    defaultConfigs {
        val allowPlaceholderHomeAssistantToken =
            providers.gradleProperty("allowPlaceholderHomeAssistantToken")
                .orNull
                ?.toBooleanStrictOrNull()
                ?: false
        val homeAssistantToken: String =
            gradleLocalProperties(rootDir, providers).getProperty("homeAssistantToken")
                ?.takeIf { it.isNotBlank() }
                ?: if (allowPlaceholderHomeAssistantToken) {
                    "test-token"
                } else {
                    error("Register your Home Assistant token and place it in local.properties as `homeAssistantToken`")
                }
        buildConfigField(FieldSpec.Type.STRING, "homeAssistantToken", homeAssistantToken)
    }
}
