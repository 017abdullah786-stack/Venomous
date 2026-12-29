package com.venomous.core


import java.io.File
import java.io.RandomAccessFile

object ElfValidator {

    private const val EM_AARCH64 = 183
    private const val ET_DYN = 3
    private const val PT_LOAD = 1

    data class Result(
        val valid: Boolean,
        val message: String
    )

    fun validate(file: File): Result {
        if (!file.isFile) return Result(false, "File missing")

        RandomAccessFile(file, "r").use { raf ->
            if (raf.length() < 64)
                return Result(false, "ELF header truncated")

            val header = ByteArray(64)
            raf.readFully(header)

            if (header[0] != 0x7F.toByte() ||
                header[1] != 'E'.code.toByte() ||
                header[2] != 'L'.code.toByte() ||
                header[3] != 'F'.code.toByte()
            ) return Result(false, "Invalid ELF magic")

            if (header[4].toInt() != 2)
                return Result(false, "Not ELF64")

            val littleEndian = header[5].toInt() == 1
            if (!littleEndian)
                return Result(false, "Unsupported byte order")

            fun u16(offset: Int): Int =
                (header[offset].toInt() and 255) or
                ((header[offset + 1].toInt() and 255) shl 8)

            fun u64(offset: Int): Long {
                var value = 0L
                repeat(8) {
                    value = value or
                        ((header[offset + it].toLong() and 255)
                            shl (it * 8))
                }
                return value
            }

            if (u16(16) != ET_DYN)
                return Result(false, "Not ET_DYN")

            if (u16(18) != EM_AARCH64)
                return Result(false, "Not AArch64")

            val phoff = u64(32)
            val phentsize = u16(54)
            val phnum = u16(56)

            if (phentsize < 56 || phnum == 0)
                return Result(false, "Invalid program headers")

            if (phoff < 0 ||
                phoff > raf.length() ||
                phnum.toLong() > (raf.length() - phoff) / phentsize
            ) return Result(false, "Program headers out of bounds")

            val ph = ByteArray(phentsize)
            var loadFound = false

            repeat(phnum) {
                raf.seek(phoff + it * phentsize)
                raf.readFully(ph)

                val type = (ph[0].toInt() and 255) or
                    ((ph[1].toInt() and 255) shl 8)

                if (type == PT_LOAD) loadFound = true
            }

            return if (loadFound)
                Result(true, "Valid ARM64 ELF shared object")
            else
                Result(false, "Missing PT_LOAD")
        }
    }
}
