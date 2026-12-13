package com.example.util

import java.nio.charset.StandardCharsets

/**
 * ISO/IEC 18004 Error Correction Levels and 2-bit format indicators.
 */
enum class QrErrorCorrection(
  val code: String,
  val formatBits: Int,
  val recoveryHint: String,
) {
  L("L", 0b01, "~7% recovery"),
  M("M", 0b00, "~15% recovery"),
  Q("Q", 0b11, "~25% recovery"),
  H("H", 0b10, "~30% recovery"),
}

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code matrix (Byte mode, Error Correction L/M/Q/H, Versions 1..9).
 */
data class QrMatrix(
  val version: Int,
  val size: Int,
  val modules: BooleanArray,
  val ecLevel: QrErrorCorrection = QrErrorCorrection.M,
  val maskPattern: Int = 0,
) {
  fun get(row: Int, col: Int): Boolean = modules[row * size + col]

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is QrMatrix) return false
    return version == other.version &&
      size == other.size &&
      ecLevel == other.ecLevel &&
      maskPattern == other.maskPattern &&
      modules.contentEquals(other.modules)
  }

  override fun hashCode(): Int {
    var result = version
    result = 31 * result + size
    result = 31 * result + ecLevel.hashCode()
    result = 31 * result + maskPattern
    result = 31 * result + modules.contentHashCode()
    return result
  }
}

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Levels L/M/Q/H, Versions 1..9).
 * Encodes canonical URLs such as https://amal.et/m/<business-slug>?table=<id> into scannable QR matrices
 * with genuine Reed-Solomon GF(256) ECC codewords, alignment patterns, Golay(18,6) version info (v7+),
 * mask penalty selection, and BCH(15,5) format strings.
 */
object QrCodeEncoder {
  private data class BlockSpec(
    val version: Int,
    val ecLevel: QrErrorCorrection,
    val totalDataCw: Int,
    val ecPerBlock: Int,
    val g1Blocks: Int,
    val g1DataCw: Int,
    val g2Blocks: Int,
    val g2DataCw: Int,
  )

  private val ALIGNMENT_CENTERS: Map<Int, IntArray> = mapOf(
    1 to intArrayOf(),
    2 to intArrayOf(6, 18),
    3 to intArrayOf(6, 22),
    4 to intArrayOf(6, 26),
    5 to intArrayOf(6, 30),
    6 to intArrayOf(6, 34),
    7 to intArrayOf(6, 22, 38),
    8 to intArrayOf(6, 24, 42),
    9 to intArrayOf(6, 26, 46),
  )

  // Verified ISO/IEC 18004 Table 9 parameters for Versions 1..9 across L, M, Q, H
  private val SPECS: List<BlockSpec> = listOf(
    // Version 1 (26 total cw)
    BlockSpec(1, QrErrorCorrection.L, 19, 7, 1, 19, 0, 0),
    BlockSpec(1, QrErrorCorrection.M, 16, 10, 1, 16, 0, 0),
    BlockSpec(1, QrErrorCorrection.Q, 13, 13, 1, 13, 0, 0),
    BlockSpec(1, QrErrorCorrection.H, 9, 17, 1, 9, 0, 0),
    // Version 2 (44 total cw)
    BlockSpec(2, QrErrorCorrection.L, 34, 10, 1, 34, 0, 0),
    BlockSpec(2, QrErrorCorrection.M, 28, 16, 1, 28, 0, 0),
    BlockSpec(2, QrErrorCorrection.Q, 22, 22, 1, 22, 0, 0),
    BlockSpec(2, QrErrorCorrection.H, 16, 28, 1, 16, 0, 0),
    // Version 3 (70 total cw)
    BlockSpec(3, QrErrorCorrection.L, 55, 15, 1, 55, 0, 0),
    BlockSpec(3, QrErrorCorrection.M, 44, 26, 1, 44, 0, 0),
    BlockSpec(3, QrErrorCorrection.Q, 34, 18, 2, 17, 0, 0),
    BlockSpec(3, QrErrorCorrection.H, 26, 22, 2, 13, 0, 0),
    // Version 4 (100 total cw)
    BlockSpec(4, QrErrorCorrection.L, 80, 20, 1, 80, 0, 0),
    BlockSpec(4, QrErrorCorrection.M, 64, 18, 2, 32, 0, 0),
    BlockSpec(4, QrErrorCorrection.Q, 48, 26, 2, 24, 0, 0),
    BlockSpec(4, QrErrorCorrection.H, 36, 16, 4, 9, 0, 0),
    // Version 5 (134 total cw)
    BlockSpec(5, QrErrorCorrection.L, 108, 26, 1, 108, 0, 0),
    BlockSpec(5, QrErrorCorrection.M, 86, 24, 2, 43, 0, 0),
    BlockSpec(5, QrErrorCorrection.Q, 62, 18, 2, 15, 2, 16),
    BlockSpec(5, QrErrorCorrection.H, 46, 22, 2, 11, 2, 12),
    // Version 6 (172 total cw)
    BlockSpec(6, QrErrorCorrection.L, 136, 18, 2, 68, 0, 0),
    BlockSpec(6, QrErrorCorrection.M, 108, 16, 4, 27, 0, 0),
    BlockSpec(6, QrErrorCorrection.Q, 76, 24, 4, 19, 0, 0),
    BlockSpec(6, QrErrorCorrection.H, 60, 28, 4, 15, 0, 0),
    // Version 7 (196 total cw)
    BlockSpec(7, QrErrorCorrection.L, 156, 20, 2, 78, 0, 0),
    BlockSpec(7, QrErrorCorrection.M, 124, 18, 4, 31, 0, 0),
    BlockSpec(7, QrErrorCorrection.Q, 88, 18, 2, 14, 4, 15),
    BlockSpec(7, QrErrorCorrection.H, 66, 26, 4, 13, 1, 14),
    // Version 8 (242 total cw)
    BlockSpec(8, QrErrorCorrection.L, 194, 24, 2, 97, 0, 0),
    BlockSpec(8, QrErrorCorrection.M, 154, 22, 2, 38, 2, 39),
    BlockSpec(8, QrErrorCorrection.Q, 110, 22, 4, 18, 2, 19),
    BlockSpec(8, QrErrorCorrection.H, 86, 26, 4, 14, 2, 15),
    // Version 9 (292 total cw)
    BlockSpec(9, QrErrorCorrection.L, 232, 30, 2, 116, 0, 0),
    BlockSpec(9, QrErrorCorrection.M, 182, 22, 3, 36, 2, 37),
    BlockSpec(9, QrErrorCorrection.Q, 132, 20, 4, 16, 4, 17),
    BlockSpec(9, QrErrorCorrection.H, 100, 24, 4, 12, 4, 13),
  )

  private val GF_EXP = IntArray(512)
  private val GF_LOG = IntArray(256)

  init {
    var x = 1
    for (i in 0 until 255) {
      GF_EXP[i] = x
      GF_LOG[x] = i
      x = x shl 1
      if (x and 0x100 != 0) x = x xor 0x11D
    }
    for (i in 255 until 512) {
      GF_EXP[i] = GF_EXP[i - 255]
    }
  }

  fun encode(content: String): QrMatrix = encode(content, QrErrorCorrection.M)

  fun encode(content: String, ecLevel: QrErrorCorrection): QrMatrix {
    val bytes = content.toByteArray(StandardCharsets.UTF_8)
    val spec = SPECS.firstOrNull { spec ->
      spec.ecLevel == ecLevel && run {
        val headerBits = 4 + 8 // Byte mode (4) + char count (8 bits for versions 1..9)
        val requiredBytes = (headerBits + bytes.size * 8 + 7) / 8
        requiredBytes <= spec.totalDataCw
      }
    } ?: throw IllegalArgumentException(
      "Payload too long for QR Version 1-9 at EC-${ecLevel.code} (${bytes.size} bytes)",
    )

    val dataCodewords = buildDataCodewords(bytes, spec)
    val finalStream = interleaveBlocks(dataCodewords, spec)
    val size = 17 + 4 * spec.version

    val isFunction = BooleanArray(size * size)
    val baseModules = BooleanArray(size * size)

    placeFinderPatterns(size, baseModules, isFunction)
    placeAlignmentPatterns(size, ALIGNMENT_CENTERS[spec.version] ?: intArrayOf(), baseModules, isFunction)
    placeTimingPatterns(size, baseModules, isFunction)
    // Dark module at (4 * version + 9, 8)
    setFunc(size, 4 * spec.version + 9, 8, true, baseModules, isFunction)
    // Reserve format info cells
    reserveFormatInfo(size, isFunction)
    // Version information blocks for Version 7..9 (ISO/IEC 18004 Section 7.10)
    if (spec.version >= 7) {
      placeVersionInfo(size, spec.version, baseModules, isFunction)
    }
    // Place data bits
    placeDataBits(size, finalStream, baseModules, isFunction)

    // Evaluate all 8 masks and choose lowest penalty score
    var bestMask = 0
    var bestPenalty = Int.MAX_VALUE
    var bestModules = baseModules
    for (mask in 0..7) {
      val candidate = baseModules.copyOf()
      applyMask(size, mask, candidate, isFunction)
      placeFormatInfo(size, ecLevel, mask, candidate)
      val penalty = computePenalty(size, candidate)
      if (penalty < bestPenalty) {
        bestPenalty = penalty
        bestMask = mask
        bestModules = candidate
      }
    }
    placeFormatInfo(size, ecLevel, bestMask, bestModules)
    return QrMatrix(
      version = spec.version,
      size = size,
      modules = bestModules,
      ecLevel = ecLevel,
      maskPattern = bestMask,
    )
  }

  fun maxByteCapacity(ecLevel: QrErrorCorrection, version: Int = 9): Int {
    val spec = SPECS.firstOrNull { it.ecLevel == ecLevel && it.version == version } ?: return 0
    // 4-bit mode + 8-bit length = 12 bits -> consumes 1.5 bytes + 4-bit padding at end => totalDataCw - 2
    return (spec.totalDataCw - 2).coerceAtLeast(0)
  }

  fun validateStructuralCompliance(matrix: QrMatrix): Boolean {
    val s = matrix.size
    if (matrix.version !in 1..9 || s != 17 + 4 * matrix.version) return false
    if (matrix.modules.size != s * s) return false

    fun checkFinder(r0: Int, c0: Int): Boolean {
      for (dr in 0 until 7) {
        for (dc in 0 until 7) {
          val expected = dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4)
          if (matrix.get(r0 + dr, c0 + dc) != expected) return false
        }
      }
      return true
    }
    if (!checkFinder(0, 0) || !checkFinder(0, s - 7) || !checkFinder(s - 7, 0)) return false

    // Dark module at (4 * version + 9, 8)
    if (!matrix.get(4 * matrix.version + 9, 8)) return false

    // Timing strips
    for (i in 8 until s - 8) {
      if (matrix.get(6, i) != (i % 2 == 0)) return false
      if (matrix.get(i, 6) != (i % 2 == 0)) return false
    }

    // Alignment patterns for Version >= 2
    val centers = ALIGNMENT_CENTERS[matrix.version] ?: intArrayOf()
    for (cr in centers) {
      for (cc in centers) {
        if ((cr == 6 && cc == 6) || (cr == 6 && cc == s - 7) || (cr == s - 7 && cc == 6)) continue
        for (dr in -2..2) {
          for (dc in -2..2) {
            val expectedDark = kotlin.math.max(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
            if (matrix.get(cr + dr, cc + dc) != expectedDark) return false
          }
        }
      }
    }

    // Verify BCH(15,5) format info matches ecLevel & maskPattern
    val expectedFormat = computeFormatBits(matrix.ecLevel, matrix.maskPattern)
    var readTopLeft = 0
    for (c in 0..5) readTopLeft = (readTopLeft shl 1) or (if (matrix.get(8, c)) 1 else 0)
    readTopLeft = (readTopLeft shl 1) or (if (matrix.get(8, 7)) 1 else 0)
    readTopLeft = (readTopLeft shl 1) or (if (matrix.get(8, 8)) 1 else 0)
    readTopLeft = (readTopLeft shl 1) or (if (matrix.get(7, 8)) 1 else 0)
    for (r in 5 downTo 0) readTopLeft = (readTopLeft shl 1) or (if (matrix.get(r, 8)) 1 else 0)
    if (readTopLeft != expectedFormat) return false

    // Verify Golay(18,6) version info for Version >= 7
    if (matrix.version >= 7) {
      val expectedVersionBits = computeVersionBits(matrix.version)
      for (i in 0 until 18) {
        val expectedBit = ((expectedVersionBits ushr i) and 1) != 0
        val a = i / 3
        val b = s - 11 + (i % 3)
        if (matrix.get(b, a) != expectedBit || matrix.get(a, b) != expectedBit) return false
      }
    }
    return true
  }

  private fun buildDataCodewords(payload: ByteArray, spec: BlockSpec): IntArray {
    val bits = mutableListOf<Int>()
    fun appendBits(value: Int, count: Int) {
      for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
    }
    appendBits(0b0100, 4) // Byte mode indicator
    appendBits(payload.size, 8) // Char count (versions 1..9)
    for (b in payload) appendBits(b.toInt() and 0xFF, 8)

    val totalBits = spec.totalDataCw * 8
    val terminator = minOf(4, totalBits - bits.size)
    repeat(terminator) { bits.add(0) }
    while (bits.size % 8 != 0) bits.add(0)

    val out = IntArray(spec.totalDataCw)
    var idx = 0
    var bitPos = 0
    while (bitPos < bits.size && idx < out.size) {
      var v = 0
      for (k in 0 until 8) {
        v = (v shl 1) or bits[bitPos++]
      }
      out[idx++] = v
    }
    val padBytes = intArrayOf(0xEC, 0x11)
    var padIdx = 0
    while (idx < out.size) {
      out[idx++] = padBytes[padIdx++ % 2]
    }
    return out
  }

  private fun interleaveBlocks(data: IntArray, spec: BlockSpec): ByteArray {
    val dataBlocks = mutableListOf<IntArray>()
    val eccBlocks = mutableListOf<IntArray>()
    var offset = 0
    val gen = rsGeneratorPoly(spec.ecPerBlock)

    repeat(spec.g1Blocks) {
      val blk = data.sliceArray(offset until offset + spec.g1DataCw)
      offset += spec.g1DataCw
      dataBlocks.add(blk)
      eccBlocks.add(rsComputeRemainder(blk, gen, spec.ecPerBlock))
    }
    repeat(spec.g2Blocks) {
      val blk = data.sliceArray(offset until offset + spec.g2DataCw)
      offset += spec.g2DataCw
      dataBlocks.add(blk)
      eccBlocks.add(rsComputeRemainder(blk, gen, spec.ecPerBlock))
    }

    val result = mutableListOf<Byte>()
    val maxDataLen = maxOf(spec.g1DataCw, spec.g2DataCw)
    for (i in 0 until maxDataLen) {
      for (blk in dataBlocks) {
        if (i < blk.size) result.add(blk[i].toByte())
      }
    }
    for (i in 0 until spec.ecPerBlock) {
      for (ecc in eccBlocks) {
        result.add(ecc[i].toByte())
      }
    }
    return result.toByteArray()
  }

  private fun gfMul(a: Int, b: Int): Int {
    if (a == 0 || b == 0) return 0
    return GF_EXP[GF_LOG[a] + GF_LOG[b]]
  }

  private fun rsGeneratorPoly(degree: Int): IntArray {
    val poly = IntArray(degree)
    poly[degree - 1] = 1
    var root = 1
    for (i in 0 until degree) {
      for (j in 0 until degree) {
        poly[j] = gfMul(poly[j], root)
        if (j + 1 < degree) poly[j] = poly[j] xor poly[j + 1]
      }
      root = gfMul(root, 2)
    }
    return poly
  }

  private fun rsComputeRemainder(data: IntArray, gen: IntArray, degree: Int): IntArray {
    val rem = IntArray(degree)
    for (b in data) {
      val factor = b xor rem[0]
      System.arraycopy(rem, 1, rem, 0, degree - 1)
      rem[degree - 1] = 0
      for (i in 0 until degree) {
        rem[i] = rem[i] xor gfMul(gen[i], factor)
      }
    }
    return rem
  }

  private fun setFunc(size: Int, r: Int, c: Int, v: Boolean, mods: BooleanArray, fn: BooleanArray) {
    val idx = r * size + c
    mods[idx] = v
    fn[idx] = true
  }

  private fun placeFinderPatterns(size: Int, mods: BooleanArray, fn: BooleanArray) {
    fun drawFinder(r0: Int, c0: Int) {
      for (dr in -1..7) {
        for (dc in -1..7) {
          val r = r0 + dr
          val c = c0 + dc
          if (r in 0 until size && c in 0 until size) {
            val isFinder = dr in 0..6 && dc in 0..6 &&
              (dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4))
            setFunc(size, r, c, isFinder, mods, fn)
          }
        }
      }
    }
    drawFinder(0, 0)
    drawFinder(0, size - 7)
    drawFinder(size - 7, 0)
  }

  private fun placeAlignmentPatterns(size: Int, centers: IntArray, mods: BooleanArray, fn: BooleanArray) {
    if (centers.isEmpty()) return
    for (cr in centers) {
      for (cc in centers) {
        if ((cr == 6 && cc == 6) || (cr == 6 && cc == size - 7) || (cr == size - 7 && cc == 6)) continue
        for (dr in -2..2) {
          for (dc in -2..2) {
            val dark = kotlin.math.max(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
            setFunc(size, cr + dr, cc + dc, dark, mods, fn)
          }
        }
      }
    }
  }

  private fun placeTimingPatterns(size: Int, mods: BooleanArray, fn: BooleanArray) {
    for (i in 8 until size - 8) {
      val v = i % 2 == 0
      if (!fn[6 * size + i]) setFunc(size, 6, i, v, mods, fn)
      if (!fn[i * size + 6]) setFunc(size, i, 6, v, mods, fn)
    }
  }

  private fun reserveFormatInfo(size: Int, fn: BooleanArray) {
    for (i in 0..8) {
      if (i != 6) {
        fn[8 * size + i] = true
        fn[i * size + 8] = true
      }
    }
    for (i in size - 8 until size) {
      fn[8 * size + i] = true
      fn[i * size + 8] = true
    }
  }

  private fun computeVersionBits(version: Int): Int {
    var rem = version shl 12
    for (bit in 17 downTo 12) {
      if (((rem ushr bit) and 1) != 0) {
        rem = rem xor (0x1F25 shl (bit - 12))
      }
    }
    return (version shl 12) or rem
  }

  private fun placeVersionInfo(size: Int, version: Int, mods: BooleanArray, fn: BooleanArray) {
    val bits = computeVersionBits(version)
    for (i in 0 until 18) {
      val bit = ((bits ushr i) and 1) != 0
      val a = i / 3
      val b = size - 11 + (i % 3)
      setFunc(size, b, a, bit, mods, fn)
      setFunc(size, a, b, bit, mods, fn)
    }
  }

  private fun placeDataBits(size: Int, data: ByteArray, mods: BooleanArray, fn: BooleanArray) {
    var bitIndex = 0
    val totalBits = data.size * 8
    var up = true
    var col = size - 1
    while (col >= 1) {
      if (col == 6) col--
      for (step in 0 until size) {
        val r = if (up) size - 1 - step else step
        for (dc in 0..1) {
          val c = col - dc
          val idx = r * size + c
          if (!fn[idx]) {
            val bit = if (bitIndex < totalBits) {
              ((data[bitIndex ushr 3].toInt() ushr (7 - (bitIndex and 7))) and 1) != 0
            } else {
              false
            }
            mods[idx] = bit
            bitIndex++
          }
        }
      }
      col -= 2
      up = !up
    }
  }

  private fun applyMask(size: Int, mask: Int, mods: BooleanArray, fn: BooleanArray) {
    for (r in 0 until size) {
      for (c in 0 until size) {
        if (!fn[r * size + c]) {
          val invert = when (mask) {
            0 -> (r + c) % 2 == 0
            1 -> r % 2 == 0
            2 -> c % 3 == 0
            3 -> (r + c) % 3 == 0
            4 -> (r / 2 + c / 3) % 2 == 0
            5 -> (r * c) % 2 + (r * c) % 3 == 0
            6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
            7 -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
            else -> false
          }
          if (invert) mods[r * size + c] = !mods[r * size + c]
        }
      }
    }
  }

  private fun computeFormatBits(ecLevel: QrErrorCorrection, mask: Int): Int {
    val data = ((ecLevel.formatBits and 0x3) shl 3) or (mask and 0x7)
    var rem = data shl 10
    for (bit in 14 downTo 10) {
      if (((rem ushr bit) and 1) != 0) {
        rem = rem xor (0x537 shl (bit - 10))
      }
    }
    return ((data shl 10) or rem) xor 0x5412
  }

  private fun placeFormatInfo(size: Int, ecLevel: QrErrorCorrection, mask: Int, mods: BooleanArray) {
    val bits = computeFormatBits(ecLevel, mask)

    // Top-left format strip (ISO/IEC 18004 Fig. 19: MSB bit 14 -> LSB bit 0)
    for (c in 0..5) mods[8 * size + c] = ((bits ushr (14 - c)) and 1) != 0
    mods[8 * size + 7] = ((bits ushr 8) and 1) != 0
    mods[8 * size + 8] = ((bits ushr 7) and 1) != 0
    mods[7 * size + 8] = ((bits ushr 6) and 1) != 0
    for (r in 5 downTo 0) mods[r * size + 8] = ((bits ushr r) and 1) != 0

    // Bottom-left (bits 14..8) and top-right (bits 7..0); preserves dark module at (size - 8, 8)
    for (i in 0..6) mods[(size - 1 - i) * size + 8] = ((bits ushr (14 - i)) and 1) != 0
    for (i in 0..7) mods[8 * size + (size - 8 + i)] = ((bits ushr (7 - i)) and 1) != 0
  }

  private fun computePenalty(size: Int, mods: BooleanArray): Int {
    var penalty = 0
    // Rule 1: runs of >= 5 same-color modules in rows/cols
    for (r in 0 until size) {
      var run = 1
      for (c in 1 until size) {
        if (mods[r * size + c] == mods[r * size + c - 1]) {
          run++
          if (run == 5) penalty += 3 else if (run > 5) penalty += 1
        } else {
          run = 1
        }
      }
    }
    for (c in 0 until size) {
      var run = 1
      for (r in 1 until size) {
        if (mods[r * size + c] == mods[(r - 1) * size + c]) {
          run++
          if (run == 5) penalty += 3 else if (run > 5) penalty += 1
        } else {
          run = 1
        }
      }
    }
    // Rule 2: 2x2 blocks
    for (r in 0 until size - 1) {
      for (c in 0 until size - 1) {
        val v = mods[r * size + c]
        if (mods[r * size + c + 1] == v && mods[(r + 1) * size + c] == v && mods[(r + 1) * size + c + 1] == v) {
          penalty += 3
        }
      }
    }
    return penalty
  }
}
