package com.example.model

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class StructFieldType(val displayName: String, val defaultSize: Int) {
  UINT8("uint8 (1 byte)", 1),
  INT8("int8 (1 byte)", 1),
  UINT16_LE("uint16 Little-Endian", 2),
  UINT16_BE("uint16 Big-Endian", 2),
  INT16_LE("int16 Little-Endian", 2),
  INT16_BE("int16 Big-Endian", 2),
  UINT32_LE("uint32 Little-Endian", 4),
  UINT32_BE("uint32 Big-Endian", 4),
  INT32_LE("int32 Little-Endian", 4),
  INT32_BE("int32 Big-Endian", 4),
  FLOAT32_LE("float32 (IEEE 754 LE)", 4),
  FLOAT32_BE("float32 (IEEE 754 BE)", 4),
  FLOAT64_LE("float64 (Double LE)", 8),
  TIMESTAMP_EPOCH_LE("Epoch Timestamp (LE)", 4),
  STRING_FIXED("Fixed-Length ASCII String", 8),
  STRING_NULL_TERM("Null-Terminated String", 0), // dynamic
  HEX_BYTES("Raw Hex Bytes", 4),
  BITFIELD_8("Bitfield Flags (8 bits)", 1),
}

data class StructFieldDefinition(
  val name: String,
  val type: StructFieldType,
  val customLength: Int = type.defaultSize,
  val description: String = "",
)

data class StructTemplate(
  val id: String,
  val name: String,
  val description: String,
  val fields: List<StructFieldDefinition>,
  val isBuiltIn: Boolean = true,
)

data class ParsedStructField(
  val definition: StructFieldDefinition,
  val offset: Int,
  val length: Int,
  val rawBytes: ByteArray,
  val rawHex: String,
  val humanReadableValue: String,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false
    other as ParsedStructField
    return offset == other.offset && length == other.length && definition == other.definition
  }

  override fun hashCode(): Int {
    return offset.hashCode() * 31 + length.hashCode()
  }
}

data class ParsedStructure(
  val templateName: String,
  val startOffset: Int,
  val totalLength: Int,
  val fields: List<ParsedStructField>,
)

data class DetectedSignature(
  val name: String,
  val category: String,
  val description: String,
  val matchedOffset: Int,
  val associatedTemplate: StructTemplate?,
)

data class ExtractedString(
  val offset: Int,
  val length: Int,
  val text: String,
)
