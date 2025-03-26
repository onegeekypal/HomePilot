import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties
import com.codingfeline.buildkonfig.compiler.FieldSpec
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.konfig)
    alias(libs.plugins.kspDevTools)
    alias(libs.plugins.nativeCoroutines)
    alias(libs.plugins.serialization)
}



kotlin {
    androidTarget {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_22)
                }
            }
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
        //noinspection WrongGradleMethod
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
        //noinspection WrongGradleMethod
        nativeMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        //noinspection WrongGradleMethod
        commonMain.dependencies {
            implementation(libs.auth.kt)
            api(libs.kmp.observableviewmodel.core)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
        }
        //noinspection WrongGradleMethod
        androidMain.dependencies {
            implementation(libs.ktor.ktor.client.okhttp)
        }
        //noinspection WrongGradleMethod
        commonTest.dependencies {
            implementation(libs.kotlin.test)

        }
    }
}

buildkonfig {
    packageName = "pl.onegeekypal.homepilot"


    defaultConfigs {
        val supabaseApiKey: String =
            gradleLocalProperties(rootDir, providers).getProperty("supabaseKey")
        require(supabaseApiKey.isNotEmpty()) {
            "Register your supabase api key from developer and place it in local.properties as `supabaseKey`"
        }
        val supabaseUrl: String =
            gradleLocalProperties(rootDir, providers).getProperty("supabaseUrl")
        require(supabaseUrl.isNotEmpty()) {
            "Register your supabase url from developer and place it in local.properties as `supabaseUrl`"
        }
        val homeAssistantToken: String =
            gradleLocalProperties(rootDir, providers).getProperty("homeAssistantToken")
        require(supabaseUrl.isNotEmpty()) {
            "Register your supabase url from developer and place it in local.properties as `supabaseUrl`"
        }
        buildConfigField(FieldSpec.Type.STRING, "supabaseApiKey", supabaseApiKey)
        buildConfigField(FieldSpec.Type.STRING, "supabaseUrl", supabaseUrl)
        buildConfigField(FieldSpec.Type.STRING, "homeAssistantToken", homeAssistantToken)
    }
}

android {
    namespace = "pl.onegeekypal.homepilot"
    compileSdk = 35
    defaultConfig {
        minSdk = 30
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_22
        targetCompatibility = JavaVersion.VERSION_22
    }
}
