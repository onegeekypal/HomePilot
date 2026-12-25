plugins {
    alias(libs.plugins.androidApplication).apply(false)
    alias(libs.plugins.androidKmpLibrary).apply(false)
    alias(libs.plugins.kotlinMultiplatform).apply(false)
    alias(libs.plugins.compose.compiler).apply(false)
    alias(libs.plugins.kspDevTools).apply(false)
    alias(libs.plugins.ktlint).apply(false)
}

// Make the default test task run all tests including shared module tests
tasks.register("test") {
    group = "verification"
    description = "Runs all tests (Android + shared KMM tests)"
    dependsOn(":shared:allTests")
    // Also include Android tests if they exist
    if (project.findProject(":HomePurserAndroid") != null) {
        dependsOn(":HomePurserAndroid:test")
    }
}
