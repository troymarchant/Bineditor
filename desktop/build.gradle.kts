import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.compose.multiplatform)
}

java {
  sourceCompatibility = JavaVersion.VERSION_21
  targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
  jvmToolchain(21)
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
      packageVersion = "42.0.0"
      description = "HexBin v42.0 ECU Calibration, Indexed Maps and Tables, Read/Write ECM, GM Class 2 VPW Sweep, VXDIAG VCX Nano Primary, and Windows COM Port Workstation"
      vendor = "HexBin Engineering"
      copyright = "Copyright (c) HexBin Engineering"

      modules("java.instrument", "java.logging", "java.naming", "java.prefs", "java.sql", "java.xml", "jdk.unsupported")

      windows {
        menuGroup = "HexBin"
        shortcut = true
        dirChooser = true
        perUserInstall = false
        upgradeUuid = "c7d41b39-9e6a-4f1e-9d21-88a6b0148001"
        fileAssociation(
          mimeType = "application/x-hexbin-bin",
          extension = "bin",
          description = "ECU Calibration Binary"
        )
        fileAssociation(
          mimeType = "application/x-tunerpro-xdf",
          extension = "xdf",
          description = "TunerPro Parameter Definition"
        )
        fileAssociation(
          mimeType = "application/x-winols-kp",
          extension = "kp",
          description = "WinOLS Calibration MapPack"
        )
        fileAssociation(
          mimeType = "application/x-ecu-ori",
          extension = "ori",
          description = "Original Factory ECU Dump"
        )
      }
    }
  }
}
