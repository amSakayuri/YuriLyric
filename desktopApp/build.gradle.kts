import java.util.zip.ZipFile
import org.gradle.api.tasks.bundling.Zip
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.jna.platform)

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.uiToolingPreview)
}

val appName = "YuriLyric"
val appVersion = "1.3.2"

tasks.processResources {
    val versionProperties = mapOf("appVersion" to appVersion)
    inputs.properties(versionProperties)
    filesMatching("yurilyric-build.properties") {
        expand(versionProperties)
    }
}

compose.desktop {
    application {
        mainClass = "cn.amsakayuri.music.MainKt"

        nativeDistributions {
            modules("java.scripting", "java.prefs", "jdk.unsupported")
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = appName
            packageVersion = appVersion

            windows {
                iconFile.set(project.file("src/main/icons/YuriLyric.ico"))
                // Keep the MSI upgrade code from the previous package name.
                upgradeUuid = "89ED3B7B-C013-3DEB-B50C-253A5DB5CA11"
            }
        }
    }
}

if (providers.systemProperty("os.name").get().startsWith("Windows", ignoreCase = true)) {
    val architecture = when (val host = providers.systemProperty("os.arch").get()) {
        "amd64", "x86_64" -> "x64"
        "aarch64" -> "arm64"
        else -> host
    }
    val binariesDir = layout.buildDirectory.dir("compose/binaries/main")
    val portableRoot = "$appName/"
    val portableLauncher = "$portableRoot$appName.exe"
    val portableZip = tasks.register<Zip>("packagePortableZip") {
        group = "distribution"
        description = "Builds the Windows portable ZIP with the bundled runtime."
        dependsOn("createDistributable")

        from(binariesDir.map { it.dir("app/$appName") }) {
            into(appName)
            exclude("theme", "theme/**")
        }
        from("src/main/portable") { into(appName) }
        destinationDirectory.set(binariesDir.map { it.dir("portable") })
        archiveFileName.set("$appName-$appVersion-windows-$architecture.zip")
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true

        val output = archiveFile
        doLast {
            ZipFile(output.get().asFile).use { archive ->
                check(archive.getEntry(portableLauncher)?.isDirectory == false) {
                    "Windows portable ZIP must contain $portableLauncher"
                }
                check(archive.entries().asSequence().all { it.name.startsWith(portableRoot) }) {
                    "Windows portable ZIP entries must all be under $portableRoot"
                }
            }
        }
    }

    tasks.register("packageWindows") {
        group = "distribution"
        description = "Builds the Windows portable ZIP and MSI installer."
        dependsOn(portableZip, "packageMsi")
    }
}
