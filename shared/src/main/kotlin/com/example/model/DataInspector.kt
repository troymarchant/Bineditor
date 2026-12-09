package com.example.model

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

data class DecodedInspection(
  val offset: Int,
  val hexValue: String, // "0x2A"
  val uint8: Int,
  val int8: Byte,
  val bits: BooleanArray, // 8 bits: b7, b6, b5, b4, b3, b2, b1, b0
  val asciiChar: String,
  val uint16LE: Int?,
  val uint16BE: Int?,
  val int16LE: Short?,
  val int16BE: Short?,
  val int32LE: Int?,
  val int32BE: Int?,
  val float32LE: Float?,
  val float32BE: Float?,
  val int64LE: Long?,
  val int64BE: Long?,
)

data class ByteRangeTranslation(
  val startOffset: Int,
  val endOffset: Int,
  val byteCount: Int,
  val hexBytes: String,
  val binaryFirstByte: String,
  val uint8: Int,
  val int8: Int,
  val uint16LE: Int?,
  val uint16BE: Int?,
  val int16LE: Short?,
  val int16BE: Short?,
  val uint32LE: Long?,
  val uint32BE: Long?,
  val int32LE: Int?,
  val int32BE: Int?,
  val float32LE: Float?,
  val float32BE: Float?,
  val int64LE: Long?,
  val int64BE: Long?,
  val float64LE: Double?,
  val float64BE: Double?,
  val asciiText: String,
  val utf8Text: String,
  val utf16LeText: String?,
)

object DataInspector {

  fun inspect(data: ByteArray, offset: Int): DecodedInspection? {
    if (offset < 0 || offset >= data.size) return null

    val rawByte = data[offset]
    val u8 = rawByte.toInt() and 0xFF
    val hex = String.format(Locale.US, "0x%02X", u8)

    val bits = BooleanArray(8) { i ->
      val bitIndex = 7 - i
      ((u8 shr bitIndex) and 1) == 1
    }

    val asciiChar = if (u8 in 32..126) {
      rawByte.toInt().toChar().toString()
    } else {
      "."
    }

    // 16-bit
    val (u16LE, u16BE, i16LE, i16BE) = if (offset + 1 < data.size) {
      val bbLE = ByteBuffer.wrap(data, offset, 2).order(ByteOrder.LITTLE_ENDIAN)
      val bbBE = ByteBuffer.wrap(data, offset, 2).order(ByteOrder.BIG_ENDIAN)
      val sLE = bbLE.short
      val sBE = bbBE.short
      val uLE = sLE.toInt() and 0xFFFF
      val uBE = sBE.toInt() and 0xFFFF
      Tuple4(uLE, uBE, sLE, sBE)
    } else {
      Tuple4(null, null, null, null)
    }

    // 32-bit
    val (i32LE, i32BE, f32LE, f32BE) = if (offset + 3 < data.size) {
      val bbLE = ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN)
      val bbBE = ByteBuffer.wrap(data, offset, 4).order(ByteOrder.BIG_ENDIAN)
      Tuple4(
        bbLE.getInt(offset),
        bbBE.getInt(offset),
        bbLE.getFloat(offset),
        bbBE.getFloat(offset),
      )
    } else {
      Tuple4(null, null, null, null)
    }

    // 64-bit
    val (i64LE, i64BE) = if (offset + 7 < data.size) {
      val bbLE = ByteBuffer.wrap(data, offset, 8).order(ByteOrder.LITTLE_ENDIAN)
      val bbBE = ByteBuffer.wrap(data, offset, 8).order(ByteOrder.BIG_ENDIAN)
      Pair(bbLE.getLong(offset), bbBE.getLong(offset))
    } else {
      Pair(null, null)
    }

    return DecodedInspection(
      offset = offset,
      hexValue = hex,
      uint8 = u8,
      int8 = rawByte,
      bits = bits,
      asciiChar = asciiChar,
      uint16LE = u16LE,
      uint16BE = u16BE,
      int16LE = i16LE,
      int16BE = i16BE,
      int32LE = i32LE,
      int32BE = i32BE,
      float32LE = f32LE,
      float32BE = f32BE,
      int64LE = i64LE,
      int64BE = i64BE,
    )
  }

  /**
   * Translates an explicitly selected byte range (or falls back to [fallbackOffset] + up to available
   * bytes) into 8/16/32/64-bit signed & unsigned integers, IEEE 754 floating point, binary, and ASCII/UTF strings.
   *
   * Multi-byte numeric formats respect the selected range boundary when [range] spans >= 2 bytes,
   * or read starting from `startOffset` up to [data.size] when inspecting a 1-byte cursor so single-tap
   * analysis remains immediately useful.
   */
  fun translateRange(
    data: ByteArray,
    range: IntRange?,
    fallbackOffset: Int = 0,
  ): ByteRangeTranslation? {
    if (data.isEmpty()) return null

    val rawStart = (range?.first ?: fallbackOffset).coerceIn(0, data.size - 1)
    val rawEnd = (range?.last ?: rawStart).coerceIn(rawStart, data.size - 1)
    val selectedLen = (rawEnd - rawStart) + 1
    // When a user selects a single byte (1B cursor), allow multi-byte lookahead from that offset;
    // when a multi-byte range is explicitly highlighted, scope numeric decoding to the selected range.
    val numericWindowEndExclusive = if (selectedLen > 1) {
      (rawEnd + 1).coerceAtMost(data.size)
    } else {
      data.size
    }
    val numericAvailable = numericWindowEndExclusive - rawStart

    val previewLimit = minOf(selectedLen, 64)
    val hexBytes = (0 until previewLimit).joinToString(" ") { idx ->
      "%02X".format(Locale.US, data[rawStart + idx].toInt() and 0xFF)
    } + if (selectedLen > previewLimit) " … (+${selectedLen - previewLimit}B)" else ""

    val u8 = data[rawStart].toInt() and 0xFF
    val i8 = data[rawStart].toInt()
    val binaryFirstByte = (7 downTo 0).joinToString("") { bit ->
      if (((u8 shr bit) and 1) == 1) "1" else "0"
    }

    val (u16LE, u16BE, i16LE, i16BE) = if (numericAvailable >= 2) {
      val bbLE = ByteBuffer.wrap(data, rawStart, 2).order(ByteOrder.LITTLE_ENDIAN)
      val bbBE = ByteBuffer.wrap(data, rawStart, 2).order(ByteOrder.BIG_ENDIAN)
      val sLE = bbLE.short
      val sBE = bbBE.short
      Tuple4(sLE.toInt() and 0xFFFF, sBE.toInt() and 0xFFFF, sLE, sBE)
    } else {
      Tuple4(null, null, null, null)
    }

    val (i32LE, i32BE, f32LE, f32BE) = if (numericAvailable >= 4) {
      val bbLE = ByteBuffer.wrap(data, rawStart, 4).order(ByteOrder.LITTLE_ENDIAN)
      val bbBE = ByteBuffer.wrap(data, rawStart, 4).order(ByteOrder.BIG_ENDIAN)
      Tuple4(
        bbLE.getInt(rawStart),
        bbBE.getInt(rawStart),
        bbLE.getFloat(rawStart),
        bbBE.getFloat(rawStart),
      )
    } else {
      Tuple4(null, null, null, null)
    }

    val u32LE = i32LE?.let { it.toLong() and 0xFFFFFFFFL }
    val u32BE = i32BE?.let { it.toLong() and 0xFFFFFFFFL }

    val (i64LE, i64BE, f64LE, f64BE) = if (numericAvailable >= 8) {
      val bbLE = ByteBuffer.wrap(data, rawStart, 8).order(ByteOrder.LITTLE_ENDIAN)
      val bbBE = ByteBuffer.wrap(data, rawStart, 8).order(ByteOrder.BIG_ENDIAN)
      Tuple4(
        bbLE.getLong(rawStart),
        bbBE.getLong(rawStart),
        bbLE.getDouble(rawStart),
        bbBE.getDouble(rawStart),
      )
    } else {
      Tuple4(null, null, null, null)
    }

    val sliceLen = minOf(selectedLen, 256)
    val asciiBuilder = StringBuilder(sliceLen)
    for (i in 0 until sliceLen) {
      val byteVal = data[rawStart + i].toInt() and 0xFF
      asciiBuilder.append(if (byteVal in 32..126) byteVal.toChar() else '.')
    }
    val asciiText = asciiBuilder.toString() + if (selectedLen > sliceLen) "…" else ""

    val rawSlice = data.copyOfRange(rawStart, rawStart + sliceLen)
    val utf8Text = runCatching {
      String(rawSlice, Charsets.UTF_8).map { ch ->
        if (ch.code in 32..126 || (ch.code >= 0xA0 && !ch.isISOControl())) ch else '.'
      }.joinToString("")
    }.getOrDefault(asciiText)

    val utf16LeText = if (sliceLen >= 2) {
      val evenLen = sliceLen - (sliceLen % 2)
      runCatching {
        String(data.copyOfRange(rawStart, rawStart + evenLen), Charsets.UTF_16LE).map { ch ->
          if (ch.code in 32..126 || (ch.code >= 0xA0 && !ch.isISOControl())) ch else '.'
        }.joinToString("")
      }.getOrNull()
    } else {
      null
    }

    return ByteRangeTranslation(
      startOffset = rawStart,
      endOffset = rawEnd,
      byteCount = selectedLen,
      hexBytes = hexBytes,
      binaryFirstByte = binaryFirstByte,
      uint8 = u8,
      int8 = i8,
      uint16LE = u16LE,
      uint16BE = u16BE,
      int16LE = i16LE,
      int16BE = i16BE,
      uint32LE = u32LE,
      uint32BE = u32BE,
      int32LE = i32LE,
      int32BE = i32BE,
      float32LE = f32LE,
      float32BE = f32BE,
      int64LE = i64LE,
      int64BE = i64BE,
      float64LE = f64LE,
      float64BE = f64BE,
      asciiText = asciiText,
      utf8Text = utf8Text,
      utf16LeText = utf16LeText,
    )
  }

  fun formatFloat(value: Float?): String {
    if (value == null) return "N/A (need 4B)"
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "+Infinity" else "-Infinity"
    val absVal = kotlin.math.abs(value)
    return if (absVal != 0f && (absVal >= 1e7f || absVal < 1e-4f)) {
      String.format(Locale.US, "%.6e", value)
    } else {
      String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
        .let { if (it == "-0") "0" else it }
    }
  }

  fun formatDouble(value: Double?): String {
    if (value == null) return "N/A (need 8B)"
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "+Infinity" else "-Infinity"
    val absVal = kotlin.math.abs(value)
    return if (absVal != 0.0 && (absVal >= 1e9 || absVal < 1e-5)) {
      String.format(Locale.US, "%.8e", value)
    } else {
      String.format(Locale.US, "%.8f", value).trimEnd('0').trimEnd('.')
        .let { if (it == "-0") "0" else it }
    }
  }

  private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
