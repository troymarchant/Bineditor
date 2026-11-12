package com.example.model

data class BinaryDiffItem(
  val offset: Int,
  val originalByte: Byte,
  val comparedByte: Byte,
  val delta: Int, // (compared - original)
)

data class ComparisonResult(
  val comparedFileName: String,
  val totalDifferences: Int,
  val totalBytesChecked: Int,
  val diffs: List<BinaryDiffItem>,
)

object CompareManager {

  fun compare(original: ByteArray, compared: ByteArray, comparedName: String): ComparisonResult {
    val maxLen = maxOf(original.size, compared.size)
    val diffList = mutableListOf<BinaryDiffItem>()

    for (i in 0 until maxLen) {
      val b1 = if (i < original.size) original[i] else 0.toByte()
      val b2 = if (i < compared.size) compared[i] else 0.toByte()

      if (b1 != b2 || i >= original.size || i >= compared.size) {
        val u1 = b1.toInt() and 0xFF
        val u2 = b2.toInt() and 0xFF
        diffList.add(
          BinaryDiffItem(
            offset = i,
            originalByte = b1,
            comparedByte = b2,
            delta = u2 - u1,
          )
        )
      }
    }

    return ComparisonResult(
      comparedFileName = comparedName,
      totalDifferences = diffList.size,
      totalBytesChecked = maxLen,
      diffs = diffList,
    )
  }
}
