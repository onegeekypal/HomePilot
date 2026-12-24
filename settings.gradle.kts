enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
pluginManagement {
    repositories {
        // KSP's plugin marker and implementation are both published to Maven Central.
        google {
            content { excludeGroup("com.google.devtools.ksp") }
        }
        gradlePluginPortal {
            content { excludeGroup("com.google.devtools.ksp") }
        }
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "HomePurser"
include(":HomePurserAndroid")
include(":shared")