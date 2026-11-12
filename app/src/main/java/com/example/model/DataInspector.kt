package com.example.model

import java.nio.ByteBuffer
import java.nio.ByteOrder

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

object DataInspector {

  fun inspect(data: ByteArray, offset: Int): DecodedInspection? {
    if (offset < 0 || offset >= data.size) return null

    val rawByte = data[offset]
    val u8 = rawByte.toInt() and 0xFF
    val hex = String.format("0x%02X", u8)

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
      val intLE = bbLE.int
      val intBE = bbBE.int
      bbLE.position(0)
      bbBE.position(0)
      val fltLE = bbLE.float
      val fltBE = bbBE.float
      Tuple4(intLE, intBE, fltLE, fltBE)
    } else {
      Tuple4(null, null, null, null)
    }

    // 64-bit
    val (i64LE, i64BE) = if (offset + 7 < data.size) {
      val bbLE = ByteBuffer.wrap(data, offset, 8).order(ByteOrder.LITTLE_ENDIAN)
      val bbBE = ByteBuffer.wrap(data, offset, 8).order(ByteOrder.BIG_ENDIAN)
      Pair(bbLE.long, bbBE.long)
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

  private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
