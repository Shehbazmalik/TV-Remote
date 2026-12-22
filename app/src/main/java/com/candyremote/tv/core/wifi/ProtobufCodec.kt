package com.candyremote.tv.core.wifi

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/**
 * Lightweight pure-Kotlin Protobuf wire-format encoder/decoder + varint framing
 * for Android TV Remote Protocol v2.
 */
class ProtoWriter {
    private val buffer = ByteArrayOutputStream()

    fun writeVarintField(fieldNumber: Int, value: Long) {
        writeTag(fieldNumber, 0)
        writeRawVarint(value)
    }

    fun writeIntField(fieldNumber: Int, value: Int) {
        writeVarintField(fieldNumber, value.toLong())
    }

    fun writeBoolField(fieldNumber: Int, value: Boolean) {
        writeVarintField(fieldNumber, if (value) 1L else 0L)
    }

    fun writeStringField(fieldNumber: Int, value: String) {
        writeBytesField(fieldNumber, value.toByteArray(Charsets.UTF_8))
    }

    fun writeBytesField(fieldNumber: Int, bytes: ByteArray) {
        writeTag(fieldNumber, 2)
        writeRawVarint(bytes.size.toLong())
        buffer.write(bytes)
    }

    fun writeMessageField(fieldNumber: Int, block: ProtoWriter.() -> Unit) {
        val child = ProtoWriter().apply(block).toByteArray()
        writeBytesField(fieldNumber, child)
    }

    fun toByteArray(): ByteArray = buffer.toByteArray()

    private fun writeTag(fieldNumber: Int, wireType: Int) {
        writeRawVarint(((fieldNumber shl 3) or wireType).toLong())
    }

    private fun writeRawVarint(value: Long) {
        var v = value
        while ((v and 0x7FL.inv()) != 0L) {
            buffer.write((v.toInt() and 0x7F) or 0x80)
            v = v ushr 7
        }
        buffer.write(v.toInt() and 0x7F)
    }
}

class ProtoField(
    val fieldNumber: Int,
    val wireType: Int,
    val varintValue: Long = 0L,
    val bytesValue: ByteArray = ByteArray(0)
) {
    fun asInt(): Int = varintValue.toInt()
    fun asString(): String = bytesValue.toString(Charsets.UTF_8)
    fun asMessage(): List<ProtoField> = ProtoReader.parse(bytesValue)
}

object ProtoReader {
    fun parse(data: ByteArray): List<ProtoField> {
        val fields = mutableListOf<ProtoField>()
        var pos = 0
        while (pos < data.size) {
            val (tag, nextPos) = readVarint(data, pos)
            pos = nextPos
            val fieldNumber = (tag ushr 3).toInt()
            val wireType = (tag and 0x07L).toInt()
            when (wireType) {
                0 -> {
                    val (v, p) = readVarint(data, pos)
                    pos = p
                    fields.add(ProtoField(fieldNumber, wireType, varintValue = v))
                }
                1 -> {
                    pos += 8
                    if (pos > data.size) break
                    fields.add(ProtoField(fieldNumber, wireType))
                }
                2 -> {
                    val (len, p) = readVarint(data, pos)
                    pos = p
                    val end = (pos + len.toInt()).coerceAtMost(data.size)
                    val slice = data.copyOfRange(pos, end)
                    pos = end
                    fields.add(ProtoField(fieldNumber, wireType, bytesValue = slice))
                }
                5 -> {
                    pos += 4
                    if (pos > data.size) break
                    fields.add(ProtoField(fieldNumber, wireType))
                }
                else -> break
            }
        }
        return fields
    }

    private fun readVarint(data: ByteArray, start: Int): Pair<Long, Int> {
        var pos = start
        var result = 0L
        var shift = 0
        while (pos < data.size) {
            val b = data[pos++].toInt() and 0xFF
            result = result or ((b and 0x7F).toLong() shl shift)
            if ((b and 0x80) == 0) return result to pos
            shift += 7
            if (shift >= 64) break
        }
        return result to pos
    }
}

object ProtoStreamFraming {
    fun writeFrame(output: OutputStream, payload: ByteArray) {
        val header = ByteArrayOutputStream()
        var v = payload.size
        while ((v and 0x7F.inv()) != 0) {
            header.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        header.write(v and 0x7F)
        output.write(header.toByteArray())
        output.write(payload)
        output.flush()
    }

    fun readFrame(input: InputStream): ByteArray {
        val length = readStreamVarint(input)
        if (length < 0 || length > 1_048_576) {
            throw EOFException("Invalid frame length: $length")
        }
        val data = ByteArray(length)
        var read = 0
        while (read < length) {
            val count = input.read(data, read, length - read)
            if (count == -1) throw EOFException("Stream closed")
            read += count
        }
        return data
    }

    private fun readStreamVarint(input: InputStream): Int {
        var result = 0
        var shift = 0
        while (shift < 35) {
            val b = input.read()
            if (b == -1) throw EOFException("Stream closed reading length")
            result = result or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) return result
            shift += 7
        }
        throw EOFException("Malformed varint length")
    }
}
