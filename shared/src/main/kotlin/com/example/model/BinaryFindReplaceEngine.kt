package com.example.model

import java.io.ByteArrayOutputStream
import java.util.Locale

enum class BinarySearchKind {
  HEX_PATTERN,
  ASCII_CASE_INSENSITIVE,
  ASCII_EXACT,
  BYTE_VALUE,
}

data class BinarySearchMatch(
  val offset: Int,
  val length: Int,
  val hexPreview: String,
  val asciiPreview: String,
)

data class ByteInputPreview(
  val concreteBytes: ByteArray?,
  val wildcardPattern: List<Int?>?,
  val byteCount: Int,
  val hasWildcards: Boolean,
  val hexPreview: String,
  val asciiPreview: String,
  val isValid: Boolean,
  val errorMessage: String? = null,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is ByteInputPreview) return false
    return byteCount == other.byteCount &&
      hasWildcards == other.hasWildcards &&
      hexPreview == other.hexPreview &&
      asciiPreview == other.asciiPreview &&
      isValid == other.isValid &&
      errorMessage == other.errorMessage &&
      concreteBytes.contentEquals(other.concreteBytes) &&
      wildcardPattern == other.wildcardPattern
  }

  override fun hashCode(): Int {
    var result = concreteBytes?.contentHashCode() ?: 0
    result = 31 * result + (wildcardPattern?.hashCode() ?: 0)
    result = 31 * result + byteCount
    result = 31 * result + hasWildcards.hashCode()
    result = 31 * result + hexPreview.hashCode()
    result = 31 * result + isValid.hashCode()
    return result
  }
}

data class BinaryReplaceResult(
  val updatedData: ByteArray,
  val replacedCount: Int,
  val firstReplacedOffset: Int,
  val nextCursorOffset: Int,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is BinaryReplaceResult) return false
    return replacedCount == other.replacedCount &&
      firstReplacedOffset == other.firstReplacedOffset &&
      nextCursorOffset == other.nextCursorOffset &&
      updatedData.contentEquals(other.updatedData)
  }

  override fun hashCode(): Int {
    var result = updatedData.contentHashCode()
    result = 31 * result + replacedCount
    result = 31 * result + firstReplacedOffset
    result = 31 * result + nextCursorOffset
    return result
  }
}

object BinaryFindReplaceEngine {

  fun parseHexWithWildcards(query: String): List<Int?>? {
    val clean = query.trim().replace("0x", "", ignoreCase = true).replace(",", " ")
    if (clean.isBlank()) return null
    val tokens = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return null

    val result = mutableListOf<Int?>()

    if (tokens.size > 1 || tokens.any { it == "??" || it == "?" || it == "*" || it.equals("XX", ignoreCase = true) }) {
      for (tok in tokens) {
        if (tok == "??" || tok == "?" || tok == "*" || tok.equals("XX", ignoreCase = true)) {
          result.add(null)
        } else {
          val parsed = tok.toIntOrNull(16) ?: return null
          if (parsed !in 0..255) return null
          result.add(parsed)
        }
      }
      return result
    }

    val single = tokens.first()
    if (single.length == 1) {
      val parsed = single.toIntOrNull(16) ?: return null
      if (parsed !in 0..255) return null
      return listOf(parsed)
    }
    if (single.length % 2 != 0) return null
    for (i in single.indices step 2) {
      val pair = single.substring(i, i + 2)
      if (pair == "??" || pair.equals("XX", ignoreCase = true)) {
        result.add(null)
      } else {
        val parsed = pair.toIntOrNull(16) ?: return null
        if (parsed !in 0..255) return null
        result.add(parsed)
      }
    }
    return result
  }

  fun parseHexExact(query: String): ByteArray? {
    val clean = query.trim()
      .replace("0x", "", ignoreCase = true)
      .replace(",", " ")
    if (clean.isBlank()) return null

    val tokens = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return null

    return if (tokens.size > 1) {
      val bytes = ByteArray(tokens.size)
      for (i in tokens.indices) {
        val tok = tokens[i]
        if (tok.length > 2) return null
        val parsed = tok.toIntOrNull(16) ?: return null
        if (parsed !in 0..255) return null
        bytes[i] = parsed.toByte()
      }
      bytes
    } else {
      val single = tokens.first()
      if (single.length % 2 != 0) return null
      val bytes = ByteArray(single.length / 2)
      for (i in bytes.indices) {
        val pair = single.substring(i * 2, i * 2 + 2)
        val parsed = pair.toIntOrNull(16) ?: return null
        if (parsed !in 0..255) return null
        bytes[i] = parsed.toByte()
      }
      bytes
    }
  }

  fun parseByteValue(query: String): Byte? {
    val trimmed = query.trim()
    val parsed = if (trimmed.startsWith("0x", ignoreCase = true)) {
      trimmed.substring(2).toIntOrNull(16)
    } else {
      trimmed.toIntOrNull()
    }
    return if (parsed != null && parsed in 0..255) parsed.toByte() else null
  }

  fun previewInput(
    query: String,
    kind: BinarySearchKind,
    allowWildcards: Boolean = true,
  ): ByteInputPreview {
    if (query.isBlank()) {
      return ByteInputPreview(
        concreteBytes = null,
        wildcardPattern = null,
        byteCount = 0,
        hasWildcards = false,
        hexPreview = "",
        asciiPreview = "",
        isValid = false,
        errorMessage = null,
      )
    }

    return when (kind) {
      BinarySearchKind.HEX_PATTERN -> {
        if (allowWildcards) {
          val pattern = parseHexWithWildcards(query)
          if (pattern.isNullOrEmpty()) {
            ByteInputPreview(
              concreteBytes = null,
              wildcardPattern = null,
              byteCount = 0,
              hasWildcards = false,
              hexPreview = "",
              asciiPreview = "",
              isValid = false,
              errorMessage = "Enter hex byte pairs (e.g. 48 65 6C or 48 ?? 6C)",
            )
          } else {
            val hasWild = pattern.any { it == null }
            val concrete = if (hasWild) null else ByteArray(pattern.size) { idx -> pattern[idx]!!.toByte() }
            val hexPreview = pattern.take(10).joinToString(" ") { b ->
              if (b == null) "??" else "%02X".format(Locale.US, b)
            } + if (pattern.size > 10) " …" else ""
            val asciiPreview = buildString {
              pattern.take(16).forEach { b ->
                when {
                  b == null -> append('?')
                  b in 32..126 -> append(b.toInt().toChar())
                  else -> append('.')
                }
              }
              if (pattern.size > 16) append('…')
            }
            ByteInputPreview(
              concreteBytes = concrete,
              wildcardPattern = pattern,
              byteCount = pattern.size,
              hasWildcards = hasWild,
              hexPreview = hexPreview,
              asciiPreview = asciiPreview,
              isValid = true,
            )
          }
        } else {
          val bytes = parseHexExact(query)
          if (bytes == null || bytes.isEmpty()) {
            ByteInputPreview(
              concreteBytes = null,
              wildcardPattern = null,
              byteCount = 0,
              hasWildcards = false,
              hexPreview = "",
              asciiPreview = "",
              isValid = false,
              errorMessage = "Enter concrete hex bytes (e.g. 4E 4F 50, no wildcards)",
            )
          } else {
            ByteInputPreview(
              concreteBytes = bytes,
              wildcardPattern = bytes.map { it.toInt() and 0xFF },
              byteCount = bytes.size,
              hasWildcards = false,
              hexPreview = formatHex(bytes),
              asciiPreview = formatAscii(bytes),
              isValid = true,
            )
          }
        }
      }

      BinarySearchKind.ASCII_CASE_INSENSITIVE,
      BinarySearchKind.ASCII_EXACT -> {
        val bytes = query.toByteArray(Charsets.UTF_8)
        ByteInputPreview(
          concreteBytes = bytes,
          wildcardPattern = bytes.map { it.toInt() and 0xFF },
          byteCount = bytes.size,
          hasWildcards = false,
          hexPreview = formatHex(bytes),
          asciiPreview = formatAscii(bytes),
          isValid = bytes.isNotEmpty(),
          errorMessage = if (bytes.isEmpty()) "Enter ASCII text" else null,
        )
      }

      BinarySearchKind.BYTE_VALUE -> {
        val b = parseByteValue(query)
        if (b == null) {
          ByteInputPreview(
            concreteBytes = null,
            wildcardPattern = null,
            byteCount = 0,
            hasWildcards = false,
            hexPreview = "",
            asciiPreview = "",
            isValid = false,
            errorMessage = "Enter byte value 0-255 (or 0x00-0xFF)",
          )
        } else {
          val arr = byteArrayOf(b)
          ByteInputPreview(
            concreteBytes = arr,
            wildcardPattern = listOf(b.toInt() and 0xFF),
            byteCount = 1,
            hasWildcards = false,
            hexPreview = formatHex(arr),
            asciiPreview = formatAscii(arr),
            isValid = true,
          )
        }
      }
    }
  }

  fun findMatches(
    data: ByteArray,
    query: String,
    kind: BinarySearchKind,
  ): List<BinarySearchMatch> {
    if (query.isBlank() || data.isEmpty()) return emptyList()
    val matches = mutableListOf<BinarySearchMatch>()

    when (kind) {
      BinarySearchKind.HEX_PATTERN -> {
        val pattern = parseHexWithWildcards(query) ?: return emptyList()
        if (pattern.isEmpty() || pattern.size > data.size) return emptyList()
        val patternLen = pattern.size
        val maxIndex = data.size - patternLen
        for (i in 0..maxIndex) {
          var matched = true
          for (j in 0 until patternLen) {
            val expected = pattern[j]
            if (expected != null && (data[i + j].toInt() and 0xFF) != expected) {
              matched = false
              break
            }
          }
          if (matched) {
            matches.add(createMatchItem(data, i, patternLen))
          }
        }
      }

      BinarySearchKind.ASCII_CASE_INSENSITIVE -> {
        val targetBytes = query.toByteArray(Charsets.UTF_8)
        if (targetBytes.isEmpty() || targetBytes.size > data.size) return emptyList()
        val lowerChars = query.lowercase(Locale.US)
        // Use byte matching for pure ASCII or UTF-8 lowered bytes when lengths align
        if (lowerChars.length == targetBytes.size) {
          val qLen = lowerChars.length
          val maxIndex = data.size - qLen
          for (i in 0..maxIndex) {
            var matched = true
            for (j in 0 until qLen) {
              val actualChar = (data[i + j].toInt() and 0xFF).toChar().lowercaseChar()
              if (actualChar != lowerChars[j]) {
                matched = false
                break
              }
            }
            if (matched) {
              matches.add(createMatchItem(data, i, qLen))
            }
          }
        } else {
          val lowerBytes = lowerChars.toByteArray(Charsets.UTF_8)
          val qLen = lowerBytes.size
          if (qLen <= data.size) {
            val maxIndex = data.size - qLen
            for (i in 0..maxIndex) {
              var matched = true
              for (j in 0 until qLen) {
                if (data[i + j] != lowerBytes[j]) {
                  matched = false
                  break
                }
              }
              if (matched) matches.add(createMatchItem(data, i, qLen))
            }
          }
        }
      }

      BinarySearchKind.ASCII_EXACT -> {
        val targetBytes = query.toByteArray(Charsets.UTF_8)
        if (targetBytes.isEmpty() || targetBytes.size > data.size) return emptyList()
        val qLen = targetBytes.size
        val maxIndex = data.size - qLen
        for (i in 0..maxIndex) {
          var matched = true
          for (j in 0 until qLen) {
            if (data[i + j] != targetBytes[j]) {
              matched = false
              break
            }
          }
          if (matched) {
            matches.add(createMatchItem(data, i, qLen))
          }
        }
      }

      BinarySearchKind.BYTE_VALUE -> {
        val b = parseByteValue(query) ?: return emptyList()
        for (i in data.indices) {
          if (data[i] == b) {
            matches.add(createMatchItem(data, i, 1))
          }
        }
      }
    }

    return matches
  }

  fun nonOverlappingMatches(matches: List<BinarySearchMatch>): List<BinarySearchMatch> {
    if (matches.size <= 1) return matches
    val sorted = matches.sortedBy { it.offset }
    val filtered = mutableListOf<BinarySearchMatch>()
    var cursor = 0
    for (m in sorted) {
      if (m.offset >= cursor && m.length > 0) {
        filtered.add(m)
        cursor = m.offset + m.length
      }
    }
    return filtered
  }

  fun replaceSingle(
    data: ByteArray,
    match: BinarySearchMatch,
    replacementBytes: ByteArray,
  ): BinaryReplaceResult {
    val safeStart = match.offset.coerceIn(0, data.size)
    val safeEnd = (match.offset + match.length).coerceIn(safeStart, data.size)
    val out = ByteArrayOutputStream(data.size - (safeEnd - safeStart) + replacementBytes.size)
    out.write(data, 0, safeStart)
    out.write(replacementBytes)
    if (safeEnd < data.size) {
      out.write(data, safeEnd, data.size - safeEnd)
    }
    return BinaryReplaceResult(
      updatedData = out.toByteArray(),
      replacedCount = 1,
      firstReplacedOffset = safeStart,
      nextCursorOffset = safeStart + replacementBytes.size,
    )
  }

  fun replaceAll(
    data: ByteArray,
    matches: List<BinarySearchMatch>,
    replacementBytes: ByteArray,
  ): BinaryReplaceResult {
    val cleanMatches = nonOverlappingMatches(matches)
    if (cleanMatches.isEmpty()) {
      return BinaryReplaceResult(
        updatedData = data,
        replacedCount = 0,
        firstReplacedOffset = 0,
        nextCursorOffset = 0,
      )
    }

    val out = ByteArrayOutputStream(data.size)
    var cursor = 0
    for (m in cleanMatches) {
      val start = m.offset.coerceIn(cursor, data.size)
      val end = (m.offset + m.length).coerceIn(start, data.size)
      if (start > cursor) {
        out.write(data, cursor, start - cursor)
      }
      out.write(replacementBytes)
      cursor = end
    }
    if (cursor < data.size) {
      out.write(data, cursor, data.size - cursor)
    }
    val firstOffset = cleanMatches.first().offset
    return BinaryReplaceResult(
      updatedData = out.toByteArray(),
      replacedCount = cleanMatches.size,
      firstReplacedOffset = firstOffset,
      nextCursorOffset = firstOffset + replacementBytes.size,
    )
  }

  fun createMatchItem(data: ByteArray, offset: Int, length: Int): BinarySearchMatch {
    val previewEnd = minOf(offset + length, minOf(offset + 8, data.size))
    val hexTokens = mutableListOf<String>()
    val asciiChars = StringBuilder()
    for (idx in offset until previewEnd) {
      val u = data[idx].toInt() and 0xFF
      hexTokens.add("%02X".format(Locale.US, u))
      asciiChars.append(if (u in 32..126) u.toChar() else '.')
    }
    val hexPreview = hexTokens.joinToString(" ") + if (length > 8) "…" else ""
    val asciiPreview = asciiChars.toString() + if (length > 8) "…" else ""
    return BinarySearchMatch(
      offset = offset,
      length = length,
      hexPreview = hexPreview,
      asciiPreview = asciiPreview,
    )
  }

  fun formatHex(bytes: ByteArray, maxBytes: Int = 10): String {
    val limit = minOf(bytes.size, maxBytes)
    val hex = (0 until limit).joinToString(" ") { idx ->
      "%02X".format(Locale.US, bytes[idx].toInt() and 0xFF)
    }
    return if (bytes.size > maxBytes) "$hex …" else hex
  }

  fun formatAscii(bytes: ByteArray, maxBytes: Int = 16): String {
    val limit = minOf(bytes.size, maxBytes)
    return buildString {
      for (idx in 0 until limit) {
        val u = bytes[idx].toInt() and 0xFF
        append(if (u in 32..126) u.toChar() else '.')
      }
      if (bytes.size > maxBytes) append('…')
    }
  }
}
