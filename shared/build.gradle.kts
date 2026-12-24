plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.kspDevTools)
    alias(libs.plugins.nativeCoroutines)
    alias(libs.plugins.serialization)
    alias(libs.plugins.ktlint)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "pl.onegeekypal.homepurser"
        compileSdk = 37
        // Enable Android host instrumentation tests (androidHost tests) so the
        // existing `commonTest` sources can be executed on the Android host.
        withHostTest {}
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = "shared"
            isStatic = true
        }
        // iOS 26 moved libswift_Concurrency.dylib from /usr/lib/ to /usr/lib/swift/.
        // Adding /usr/lib/swift to the rpath ensures the dylib is found when the
        // test binary is spawned inside the iOS 26+ simulator runtime.
        target.binaries.all {
            linkerOpts += "-rpath"
            linkerOpts += "/usr/lib/swift"
        }
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlin.experimental.ExperimentalObjCName")
            languageSettings.optIn("kotlin.experimental.ExperimentalObjCRefinement")
        }
        nativeMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        nativeMain {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
        }
        appleMain {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
        }
        iosMain {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
        }
        iosArm64Main {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
        }
        iosSimulatorArm64Main {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
        }
        commonMain.dependencies {
            api(libs.kmp.observableviewmodel.core)
            implementation(libs.koin.core)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kstore)
            implementation(libs.kstore.file)
            implementation(libs.dns.sd.kt)
            implementation(libs.kvault)
            implementation(libs.kotlinx.datetime)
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

ktlint {
    version.set(libs.versions.ktlintSharedEngine)
    android.set(false)
    outputToConsole.set(true)
    reporters {
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.CHECKSTYLE)
    }
}
