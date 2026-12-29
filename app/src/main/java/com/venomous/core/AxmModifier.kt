package com.venomous.core


import java.io.File
import java.io.DataInputStream

class AxmModifier {

    data class Chunk(
        val type: Int,
        val headerSize: Int,
        val size: Long,
        val offset: Long
    )

    companion object {
        private const val RES_XML_TYPE = 0x0003
        private const val RES_STRING_POOL_TYPE = 0x0001
        private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    }

    fun inspect(file: File): List<Chunk> {
        require(file.isFile)

        val chunks = mutableListOf<Chunk>()

        file.inputStream().buffered().use { stream ->
            val input = DataInputStream(stream)

            val header = ByteArray(8)
            input.readFully(header)

            val type = u16(header, 0)
            val headerSize = u16(header, 2)
            val totalSize = u32(header, 4)

            require(type == RES_XML_TYPE) {
                "Not binary Android XML"
            }

            require(headerSize >= 8)
            require(totalSize >= headerSize)

            var offset = headerSize.toLong()

            while (offset + 8 <= totalSize) {
                val chunkHeader = ByteArray(8)
                input.readFully(chunkHeader)

                val chunkType = u16(chunkHeader, 0)
                val chunkHeaderSize = u16(chunkHeader, 2)
                val chunkSize = u32(chunkHeader, 4)

                require(chunkHeaderSize >= 8)
                require(chunkSize >= chunkHeaderSize)
                require(offset + chunkSize <= totalSize)

                chunks.add(
                    Chunk(
                        chunkType,
                        chunkHeaderSize,
                        chunkSize,
                        offset
                    )
                )

                val remaining = chunkSize - 8
                input.skipFully(remaining)

                offset += chunkSize
            }

            require(offset == totalSize) {
                "AXML chunk boundary mismatch"
            }
        }

        return chunks
    }

    private fun u16(b: ByteArray, i: Int): Int =
        (b[i].toInt() and 255) or
        ((b[i + 1].toInt() and 255) shl 8)

    private fun u32(b: ByteArray, i: Int): Long =
        (u16(b, i).toLong()) or
        (u16(b, i + 2).toLong() shl 16)

    private fun DataInputStream.skipFully(count: Long) {
        var remaining = count

        while (remaining > 0) {
            val skipped = skipBytes(
                minOf(remaining, Int.MAX_VALUE.toLong()).toInt()
            )

            require(skipped > 0) {
                "Unexpected end of AXML"
            }

            remaining -= skipped
        }
    }
}
