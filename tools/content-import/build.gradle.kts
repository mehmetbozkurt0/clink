plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSerialization)
    application
}

dependencies {
    implementation(libs.firebase.admin)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test)
}

application { mainClass.set("ContentImportKt") }

tasks.test { useJUnitPlatform() }

// Push only content that passed the content tests (format, ids, TR+EN, no drinking words; the free file in
// :shared, the paid file content/paid.json in this module's tests).
tasks.named<JavaExec>("run") {
    dependsOn(":shared:testAndroidHostTest", "test")
    workingDir = rootDir
}

// Writes the theme catalog bundled in the app; no admin key, nothing pushed (spec 2026-12-07-store).
tasks.register<JavaExec>("catalog") {
    group = "application"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("CatalogKt")
    workingDir = rootDir
}
