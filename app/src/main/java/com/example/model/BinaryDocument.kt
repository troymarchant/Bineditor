package com.example.model

import android.net.Uri

data class BinaryDocument(
  val uri: Uri? = null,
  val fileName: String = "Untitled.bin",
  val data: ByteArray = ByteArray(0),
  val isModified: Boolean = false,
  val fileSize: Int = data.size,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false

    other as BinaryDocument

    if (uri != other.uri) return false
    if (fileName != other.fileName) return false
    if (!data.contentEquals(other.data)) return false
    if (isModified != other.isModified) return false

    return true
  }

  override fun hashCode(): Int {
    var result = uri?.hashCode() ?: 0
    result = 31 * result + fileName.hashCode()
    result = 31 * result + data.contentHashCode()
    result = 31 * result + isModified.hashCode()
    return result
  }
}

enum class ExportFormat(val displayName: String, val fileExtension: String) {
  C_ARRAY("C / C++ Array (uint8_t)", "c"),
  HEX_STRING("Raw Hex Stream", "txt"),
  HEX_DUMP("Formatted Hex Dump", "txt"),
  BASE64("Base64 Encoded", "txt"),
  ASSEMBLY("Assembly .byte Block", "asm"),
}
