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
        }
        androidMain.dependencies {
            implementation(libs.ktor.ktor.client.okhttp)
        }
         commonTest.dependencies {
             implementation(libs.kotlin.test)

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
        val homeAssistantToken: String =
            gradleLocalProperties(rootDir, providers).getProperty("homeAssistantToken")
        require(homeAssistantToken.isNotEmpty()) {
            "Register your Home Assistant token and place it in local.properties as `homeAssistantToken`"
        }
        buildConfigField(FieldSpec.Type.STRING, "homeAssistantToken", homeAssistantToken)
    }
}
