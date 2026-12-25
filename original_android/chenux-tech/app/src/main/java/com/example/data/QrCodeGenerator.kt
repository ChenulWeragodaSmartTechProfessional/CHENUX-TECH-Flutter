package com.example.data

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level L, Versions 1..6).
 * Generates genuinely scannable QR matrices with Reed-Solomon error correction and 0 external dependencies.
 */
object QrCodeGenerator {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocks: Int,
        val alignCenters: IntArray
    )

    private val versions = listOf(
        VersionSpec(1, 21, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 25, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 41, 136, 18, 2, intArrayOf(6, 34))
    )

    private val expTable = IntArray(512)
    private val logTable = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            expTable[i] = x
            logTable[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) expTable[i] = expTable[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return expTable[logTable[a] + logTable[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = expTable[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeEc(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGeneratorPoly(ecLen)
        val result = IntArray(ecLen)
        for (b in data) {
            val factor = b xor result[0]
            System.arraycopy(result, 1, result, 0, ecLen - 1)
            result[ecLen - 1] = 0
            for (i in 0 until ecLen) {
                result[i] = result[i] xor gfMul(gen[i + 1], factor)
            }
        }
        return result
    }

    fun encode(text: String): Array<BooleanArray> {
        val payload = text.ifEmpty { "https://chenux.tech" }.toByteArray(Charsets.UTF_8)
        val spec = versions.firstOrNull { payload.size <= it.dataCodewords - 2 } ?: versions.last()
        val trimmed = if (payload.size > spec.dataCodewords - 2) payload.copyOf(spec.dataCodewords - 2) else payload

        // Build bit stream: Byte mode (0100) + 8-bit length + UTF-8 bytes
        val bits = ArrayList<Boolean>(spec.dataCodewords * 8)
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add(((value shr i) and 1) == 1)
        }
        pushBits(0b0100, 4)
        pushBits(trimmed.size, 8)
        for (b in trimmed) pushBits(b.toInt() and 0xFF, 8)
        val maxBits = spec.dataCodewords * 8
        pushBits(0, minOf(4, maxBits - bits.size))
        while (bits.size % 8 != 0) bits.add(false)

        val dataCodewords = IntArray(spec.dataCodewords)
        val byteCount = bits.size / 8
        for (i in 0 until byteCount) {
            var v = 0
            for (j in 0 until 8) {
                v = (v shl 1) or if (bits[i * 8 + j]) 1 else 0
            }
            dataCodewords[i] = v
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        for (i in byteCount until spec.dataCodewords) {
            dataCodewords[i] = padBytes[(i - byteCount) % 2]
        }

        // Split blocks, compute EC, interleave
        val blockSize = spec.dataCodewords / spec.numBlocks
        val dataBlocks = Array(spec.numBlocks) { b ->
            dataCodewords.copyOfRange(b * blockSize, (b + 1) * blockSize)
        }
        val ecBlocks = Array(spec.numBlocks) { b -> rsComputeEc(dataBlocks[b], spec.ecCodewordsPerBlock) }
        val finalBytes = ArrayList<Int>()
        for (i in 0 until blockSize) for (b in 0 until spec.numBlocks) finalBytes.add(dataBlocks[b][i])
        for (i in 0 until spec.ecCodewordsPerBlock) for (b in 0 until spec.numBlocks) finalBytes.add(ecBlocks[b][i])

        val size = spec.size
        val matrix = Array(size) { BooleanArray(size) }
        val reserved = Array(size) { BooleanArray(size) }

        fun setModule(x: Int, y: Int, dark: Boolean, lock: Boolean = true) {
            if (x in 0 until size && y in 0 until size) {
                matrix[y][x] = dark
                if (lock) reserved[y][x] = true
            }
        }

        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val x = cx + dx
                    val y = cy + dy
                    if (x !in 0 until size || y !in 0 until size) continue
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setModule(x, y, dist != 2 && dist != 4)
                }
            }
        }

        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            setModule(i, 6, dark)
            setModule(6, i, dark)
        }

        // Alignment patterns
        for (ay in spec.alignCenters) {
            for (ax in spec.alignCenters) {
                if (reserved[ay][ax]) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setModule(ax + dx, ay + dy, dist != 1)
                    }
                }
            }
        }

        // Reserve format info + dark module
        for (i in 0..8) {
            if (i != 6) {
                reserved[8][i] = true
                reserved[i][8] = true
            }
        }
        for (i in 0 until 8) {
            reserved[8][size - 1 - i] = true
            reserved[size - 1 - i][8] = true
        }
        setModule(8, size - 8, true)

        // Place data bits in zig-zag columns
        val allBits = BooleanArray(finalBytes.size * 8)
        for (i in finalBytes.indices) {
            val v = finalBytes[i]
            for (b in 0..7) allBits[i * 8 + b] = ((v shr (7 - b)) and 1) == 1
        }

        var bitIdx = 0
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            val rows = if (upward) (size - 1 downTo 0) else (0 until size)
            for (row in rows) {
                for (c in intArrayOf(col, col - 1)) {
                    if (!reserved[row][c]) {
                        val raw = if (bitIdx < allBits.size) allBits[bitIdx++] else false
                        // Mask pattern 0: (row + col) % 2 == 0
                        matrix[row][c] = raw xor ((row + c) % 2 == 0)
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // Write format info for ECC Level L (01) + Mask 0 (000) -> BCH encoded
        val formatBits = formatInfoBits(0b01000)
        val topLeftCoords = arrayOf(
            8 to 0, 8 to 1, 8 to 2, 8 to 3, 8 to 4, 8 to 5, 8 to 7, 8 to 8,
            7 to 8, 5 to 8, 4 to 8, 3 to 8, 2 to 8, 1 to 8, 0 to 8
        )
        for (i in 0 until 15) {
            val dark = ((formatBits shr i) and 1) == 1
            val (x1, y1) = topLeftCoords[i]
            matrix[y1][x1] = dark
            if (i < 8) {
                matrix[8][size - 1 - i] = dark
            } else {
                matrix[size - 15 + i][8] = dark
            }
        }
        return matrix
    }

    private fun formatInfoBits(data: Int): Int {
        var rem = data shl 10
        val poly = 0b10100110111
        for (i in 14 downTo 10) {
            if ((rem and (1 shl i)) != 0) rem = rem xor (poly shl (i - 10))
        }
        return ((data shl 10) or rem) xor 0b101010000010010
    }

    fun renderBitmap(
        text: String,
        pixelSize: Int = 640,
        fgColor: Int = AndroidColor.BLACK,
        bgColor: Int = AndroidColor.WHITE
    ): Bitmap {
        val matrix = encode(text)
        val quiet = 4
        val total = matrix.size + quiet * 2
        val scale = maxOf(1, pixelSize / total)
        val outSize = total * scale
        val bmp = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(outSize * outSize) { bgColor }
        for (y in matrix.indices) {
            for (x in matrix.indices) {
                if (matrix[y][x]) {
                    val startX = (x + quiet) * scale
                    val startY = (y + quiet) * scale
                    for (py in 0 until scale) {
                        val rowOffset = (startY + py) * outSize
                        for (px in 0 until scale) {
                            pixels[rowOffset + startX + px] = fgColor
                        }
                    }
                }
            }
        }
        bmp.setPixels(pixels, 0, outSize, 0, 0, outSize, outSize)
        return bmp
    }
}
