plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvm()
    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.coroutinesCore)
        }
        jvmMain.dependencies {
            implementation(libs.cadence)
            implementation(libs.gson)
            implementation(libs.jflac)
            implementation(libs.jna.platform)
            implementation(libs.zxing)
            val javafx = libs.versions.javafx.get()
            implementation("org.openjfx:javafx-base:$javafx:win") { isTransitive = false }
            implementation("org.openjfx:javafx-graphics:$javafx:win") { isTransitive = false }
            implementation("org.openjfx:javafx-media:$javafx:win") { isTransitive = false }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmTest.dependencies {
            runtimeOnly(compose.desktop.currentOs)
        }
    }
}
