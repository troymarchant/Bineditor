import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.compose.multiplatform)
}

java {
  sourceCompatibility = JavaVersion.VERSION_11
  targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
  jvmToolchain(11)
}

dependencies {
  implementation(project(":shared"))
  implementation(compose.desktop.currentOs)
  implementation(compose.material3)
  implementation(compose.materialIconsExtended)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.swing)
  implementation(libs.jna)
  implementation(libs.jna.platform)
  implementation(libs.jserialcomm)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}

compose.desktop {
  application {
    mainClass = "com.example.desktop.MainKt"

    nativeDistributions {
      targetFormats(TargetFormat.Msi, TargetFormat.Exe)
      packageName = "HexBin"
      packageVersion = "29.0.0"
      description = "HexBin v29.0 ECU Calibration, Dependency Flowchart & Found Maps Sidebar, Read/Write ECM, Hex & ASCII Find-and-Replace, OBDX Pro VT & VCX Nano Diagnostics Workstation"
      vendor = "HexBin Engineering"
      copyright = "Copyright (c) HexBin Engineering"

      modules("java.instrument", "java.naming", "java.prefs", "java.sql", "jdk.unsupported")

      windows {
        menuGroup = "HexBin"
        shortcut = true
        dirChooser = true
        perUserInstall = false
        upgradeUuid = "c7d41b39-9e6a-4f1e-9d21-88a6b0148001"
        fileAssociation(
          mimeType = "application/octet-stream",
          extension = "bin",
          description = "ECU Calibration Binary"
        )
        fileAssociation(
          mimeType = "application/xml",
          extension = "xdf",
          description = "TunerPro Parameter Definition"
        )
        fileAssociation(
          mimeType = "application/octet-stream",
          extension = "kp",
          description = "WinOLS Calibration MapPack"
        )
        fileAssociation(
          mimeType = "application/octet-stream",
          extension = "ori",
          description = "Original Factory ECU Dump"
        )
      }
    }
  }
}
