plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
}
val downloaderVersion = "2026.12.12"
val downloaderSha256 = "64dc23fcd1838b1c085d20b4e60c63add7d8847f93348f58f28dc91ddf9a07cf"
android {
    ndkVersion = "28.2.13676358"
    namespace = "com.frame.eclipse"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.frame.eclipse"
        manifestPlaceholders["frameAppLabel"] = "FRAME"
        minSdk = 26
        targetSdk = 36
        versionCode = 15
        versionName = "0.4.0-dev.15"
        // Only the first permanent signing fixture uses the preceding version.
        if (providers.gradleProperty("frameFoundationPrevious").orNull == "true") {
            versionCode = 13
            versionName = "0.3.1"
        }
        buildConfigField("String", "DOWNLOADER_VERSION", "\"$downloaderVersion\"")
        buildConfigField("String", "DOWNLOADER_SHA256", "\"$downloaderSha256\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }
    // Instrument the actual release package in the permanent signing workflow.
    if (providers.gradleProperty("frameReleaseTests").orNull == "true") testBuildType = "release"
    buildTypes {
        debug {
            // Only the explicit migration preview uses a different package.
            // Ordinary preview and final release identities remain unchanged.
            val sideBySide = providers.gradleProperty("frameSideBySide").orNull == "true"
            applicationIdSuffix = if (sideBySide) ".sand" else ".preview"
            manifestPlaceholders["frameAppLabel"] = "FRAME"
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    packaging {
        jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/lib*.so" }
        resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/INDEX.LIST")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
val generatedEngine = layout.buildDirectory.dir("generated/frameEngine")
val buildEngine by tasks.registering(Exec::class) {
    inputs.file(rootProject.file("tools/build-engine.sh"))
    outputs.dir(generatedEngine)
    val ndk = providers.environmentVariable("FRAME_NDK").orElse(
        androidComponents.sdkComponents.sdkDirectory.map { it.dir("ndk/28.2.13676358").asFile.absolutePath })
    commandLine("bash", rootProject.file("tools/build-engine.sh"), ndk.get(), generatedEngine.get().asFile)
}
val downloaderResources = layout.buildDirectory.dir("generated/frameDownloaderRes")
val packageDownloader by tasks.registering(Exec::class) {
    val script = rootProject.file("tools/package-downloader.sh")
    val output = downloaderResources.map { it.file("raw/ytdlp") }
    inputs.file(script)
    inputs.property("version", downloaderVersion)
    inputs.property("sha256", downloaderSha256)
    outputs.file(output)
    commandLine("bash", script, downloaderVersion, downloaderSha256, output.get().asFile)
}
android.sourceSets["main"].res.srcDir(downloaderResources)
android.sourceSets["main"].jniLibs.srcDir(generatedEngine)
android.sourceSets["androidTest"].assets.srcDir("schemas")
tasks.named("preBuild").configure { dependsOn(buildEngine, packageDownloader) }
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.ui)
    implementation(libs.material)
    implementation(libs.icons)
    implementation(libs.activity)
    implementation(libs.lifecycle)
    implementation(libs.splash)
    implementation(libs.media.player)
    implementation(libs.media.session)
    implementation(libs.media.ui)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.datastore)
    implementation(libs.yt)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
    androidTestImplementation(libs.android.junit)
    androidTestImplementation(libs.runner)
    androidTestImplementation(libs.uiautomator)
}
