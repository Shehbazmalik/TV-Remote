package com.candyremote.tv.core.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import com.candyremote.tv.model.IrBrandProfile
import com.candyremote.tv.model.RemoteAction

class IrRemoteEngine(context: Context) {

    private val irManager: ConsumerIrManager? =
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    val hasIrBlaster: Boolean
        get() = irManager?.hasIrEmitter() == true

    fun sendAction(profile: IrBrandProfile, action: RemoteAction): Boolean {
        if (!hasIrBlaster) return false
        return when (profile) {
            IrBrandProfile.CANDY_HAIER_A -> sendNec16(0x1818, haierACode(action))
            IrBrandProfile.CANDY_HAIER_B -> sendNec8(0x00, haierBCode(action))
            IrBrandProfile.CANDY_HAIER_C -> sendNec8(0x08, haierACode(action))
            IrBrandProfile.TCL_ANDROID -> sendNec16(0x57E3, tclCode(action))
            IrBrandProfile.XIAOMI -> sendNec16(0x02FD, xiaomiCode(action))
            IrBrandProfile.SAMSUNG -> sendSamsung(0x07, 0x07, samsungCode(action))
            IrBrandProfile.LG -> sendNec8(0x04, lgCode(action))
            IrBrandProfile.SONY -> sendSony12(0x01, sonyCode(action))
        }
    }

    // Standard NEC with 8-bit address + inverted address + 8-bit cmd + inverted cmd
    private fun sendNec8(address: Int, command: Int?): Boolean {
        if (command == null) return false
        val addrLow = address and 0xFF
        val addrHigh = addrLow.inv() and 0xFF
        val cmdLow = command and 0xFF
        val cmdHigh = cmdLow.inv() and 0xFF
        val fullCode = (addrLow shl 24) or (addrHigh shl 16) or (cmdLow shl 8) or cmdHigh
        return transmitNecRaw(fullCode, leaderSpace = 4500)
    }

    // Extended NEC with 16-bit address (high byte, low byte) + 8-bit cmd + inverted cmd
    private fun sendNec16(address16: Int, command: Int?): Boolean {
        if (command == null) return false
        val addrHigh = (address16 shr 8) and 0xFF
        val addrLow = address16 and 0xFF
        val cmdLow = command and 0xFF
        val cmdHigh = cmdLow.inv() and 0xFF
        val fullCode = (addrHigh shl 24) or (addrLow shl 16) or (cmdLow shl 8) or cmdHigh
        return transmitNecRaw(fullCode, leaderSpace = 4500)
    }

    private fun sendSamsung(addr1: Int, addr2: Int, command: Int?): Boolean {
        if (command == null) return false
        val cmdLow = command and 0xFF
        val cmdHigh = cmdLow.inv() and 0xFF
        val fullCode = ((addr1 and 0xFF) shl 24) or ((addr2 and 0xFF) shl 16) or (cmdLow shl 8) or cmdHigh
        // Samsung uses 4500us mark / 4500us space leader
        val pattern = IntArray(67)
        pattern[0] = 4500
        pattern[1] = 4500
        var idx = 2
        for (byteShift in intArrayOf(24, 16, 8, 0)) {
            val b = (fullCode ushr byteShift) and 0xFF
            for (bit in 0 until 8) {
                pattern[idx++] = 560
                pattern[idx++] = if (((b ushr bit) and 1) == 1) 1690 else 560
            }
        }
        pattern[66] = 560
        return transmit(38000, pattern)
    }

    private fun transmitNecRaw(fullCode: Int, leaderSpace: Int): Boolean {
        val pattern = IntArray(67)
        pattern[0] = 9000
        pattern[1] = leaderSpace
        var idx = 2
        for (byteShift in intArrayOf(24, 16, 8, 0)) {
            val b = (fullCode ushr byteShift) and 0xFF
            for (bit in 0 until 8) {
                pattern[idx++] = 560
                pattern[idx++] = if (((b ushr bit) and 1) == 1) 1690 else 560
            }
        }
        pattern[66] = 560
        return transmit(38000, pattern)
    }

    private fun sendSony12(address: Int, command: Int?): Boolean {
        if (command == null) return false
        val data = ((address and 0x1F) shl 7) or (command and 0x7F)
        val singleFrame = mutableListOf(2400)
        for (i in 0 until 12) {
            singleFrame.add(600)
            singleFrame.add(if (((data ushr i) and 1) == 1) 1200 else 600)
        }
        // Sony TVs expect the 12-bit frame repeated 3 times
        val repeated = mutableListOf<Int>()
        repeat(3) { rep ->
            repeated.addAll(singleFrame)
            if (rep < 2) repeated.add(15000)
        }
        return transmit(40000, repeated.toIntArray())
    }

    private fun transmit(freq: Int, pattern: IntArray): Boolean {
        return try {
            irManager?.transmit(freq, pattern)
            true
        } catch (_: Exception) {
            false
        }
    }

    // Haier / Candy Android TV NEC command table (Primary)
    private fun haierACode(action: RemoteAction): Int? = when (action) {
        RemoteAction.POWER -> 0x0B
        RemoteAction.MUTE -> 0x00
        RemoteAction.VOL_UP -> 0x1A
        RemoteAction.VOL_DOWN -> 0x1B
        RemoteAction.CH_UP -> 0x1C
        RemoteAction.CH_DOWN -> 0x1D
        RemoteAction.DPAD_UP -> 0x64
        RemoteAction.DPAD_DOWN -> 0x65
        RemoteAction.DPAD_LEFT -> 0x66
        RemoteAction.DPAD_RIGHT -> 0x67
        RemoteAction.DPAD_CENTER -> 0x68
        RemoteAction.BACK -> 0x69
        RemoteAction.HOME -> 0x6A
        RemoteAction.MENU -> 0x18
        RemoteAction.SETTINGS -> 0x6B
        RemoteAction.INPUT -> 0x0C
        RemoteAction.PLAY_PAUSE -> 0x45
        RemoteAction.REWIND -> 0x46
        RemoteAction.FAST_FORWARD -> 0x47
        RemoteAction.ASSISTANT, RemoteAction.SEARCH -> 0x70
        RemoteAction.NUM_0 -> 0x01
        RemoteAction.NUM_1 -> 0x02
        RemoteAction.NUM_2 -> 0x03
        RemoteAction.NUM_3 -> 0x04
        RemoteAction.NUM_4 -> 0x05
        RemoteAction.NUM_5 -> 0x06
        RemoteAction.NUM_6 -> 0x07
        RemoteAction.NUM_7 -> 0x08
        RemoteAction.NUM_8 -> 0x09
        RemoteAction.NUM_9 -> 0x0A
        RemoteAction.YOUTUBE -> 0x72
        RemoteAction.NETFLIX -> 0x71
        RemoteAction.PRIME_VIDEO -> 0x73
    }

    // Haier / Candy Alternate OEM chassis table
    private fun haierBCode(action: RemoteAction): Int? = when (action) {
        RemoteAction.POWER -> 0x12
        RemoteAction.MUTE -> 0x10
        RemoteAction.VOL_UP -> 0x1E
        RemoteAction.VOL_DOWN -> 0x1F
        RemoteAction.CH_UP -> 0x1C
        RemoteAction.CH_DOWN -> 0x1D
        RemoteAction.DPAD_UP -> 0x09
        RemoteAction.DPAD_DOWN -> 0x0A
        RemoteAction.DPAD_LEFT -> 0x0B
        RemoteAction.DPAD_RIGHT -> 0x0C
        RemoteAction.DPAD_CENTER -> 0x0D
        RemoteAction.BACK -> 0x14
        RemoteAction.HOME -> 0x15
        RemoteAction.MENU -> 0x16
        RemoteAction.SETTINGS -> 0x4E
        RemoteAction.INPUT -> 0x11
        RemoteAction.PLAY_PAUSE -> 0x43
        RemoteAction.REWIND -> 0x41
        RemoteAction.FAST_FORWARD -> 0x42
        RemoteAction.ASSISTANT, RemoteAction.SEARCH -> 0x55
        RemoteAction.NUM_0 -> 0x00
        RemoteAction.NUM_1 -> 0x01
        RemoteAction.NUM_2 -> 0x02
        RemoteAction.NUM_3 -> 0x03
        RemoteAction.NUM_4 -> 0x04
        RemoteAction.NUM_5 -> 0x05
        RemoteAction.NUM_6 -> 0x06
        RemoteAction.NUM_7 -> 0x07
        RemoteAction.NUM_8 -> 0x08
        RemoteAction.NUM_9 -> 0x0E
        else -> null
    }

    private fun tclCode(action: RemoteAction): Int? = when (action) {
        RemoteAction.POWER -> 0xD5
        RemoteAction.MUTE -> 0xC0
        RemoteAction.VOL_UP -> 0xD0
        RemoteAction.VOL_DOWN -> 0xD1
        RemoteAction.CH_UP -> 0xD2
        RemoteAction.CH_DOWN -> 0xD3
        RemoteAction.DPAD_UP -> 0xA6
        RemoteAction.DPAD_DOWN -> 0xA7
        RemoteAction.DPAD_LEFT -> 0xA9
        RemoteAction.DPAD_RIGHT -> 0xA8
        RemoteAction.DPAD_CENTER -> 0x0B
        RemoteAction.BACK -> 0xD8
        RemoteAction.HOME -> 0xF7
        RemoteAction.MENU -> 0xF5
        RemoteAction.INPUT -> 0x5C
        else -> null
    }

    private fun xiaomiCode(action: RemoteAction): Int? = when (action) {
        RemoteAction.POWER -> 0x0A
        RemoteAction.VOL_UP -> 0x07
        RemoteAction.VOL_DOWN -> 0x08
        RemoteAction.DPAD_UP -> 0x01
        RemoteAction.DPAD_DOWN -> 0x02
        RemoteAction.DPAD_LEFT -> 0x03
        RemoteAction.DPAD_RIGHT -> 0x04
        RemoteAction.DPAD_CENTER -> 0x05
        RemoteAction.BACK -> 0x06
        RemoteAction.HOME -> 0x09
        RemoteAction.MENU -> 0x0B
        else -> null
    }

    private fun samsungCode(action: RemoteAction): Int? = when (action) {
        RemoteAction.POWER -> 0x02
        RemoteAction.MUTE -> 0x0F
        RemoteAction.VOL_UP -> 0x07
        RemoteAction.VOL_DOWN -> 0x0B
        RemoteAction.CH_UP -> 0x12
        RemoteAction.CH_DOWN -> 0x10
        RemoteAction.DPAD_UP -> 0x60
        RemoteAction.DPAD_DOWN -> 0x61
        RemoteAction.DPAD_LEFT -> 0x65
        RemoteAction.DPAD_RIGHT -> 0x62
        RemoteAction.DPAD_CENTER -> 0x68
        RemoteAction.BACK -> 0x58
        RemoteAction.HOME -> 0x79
        RemoteAction.MENU -> 0x1A
        RemoteAction.INPUT -> 0x01
        RemoteAction.PLAY_PAUSE -> 0x47
        RemoteAction.REWIND -> 0x45
        RemoteAction.FAST_FORWARD -> 0x48
        RemoteAction.NUM_0 -> 0x11
        RemoteAction.NUM_1 -> 0x04
        RemoteAction.NUM_2 -> 0x05
        RemoteAction.NUM_3 -> 0x06
        RemoteAction.NUM_4 -> 0x08
        RemoteAction.NUM_5 -> 0x09
        RemoteAction.NUM_6 -> 0x0A
        RemoteAction.NUM_7 -> 0x0C
        RemoteAction.NUM_8 -> 0x0D
        RemoteAction.NUM_9 -> 0x0E
        else -> null
    }

    private fun lgCode(action: RemoteAction): Int? = when (action) {
        RemoteAction.POWER -> 0x08
        RemoteAction.MUTE -> 0x09
        RemoteAction.VOL_UP -> 0x02
        RemoteAction.VOL_DOWN -> 0x03
        RemoteAction.CH_UP -> 0x00
        RemoteAction.CH_DOWN -> 0x01
        RemoteAction.DPAD_UP -> 0x40
        RemoteAction.DPAD_DOWN -> 0x41
        RemoteAction.DPAD_LEFT -> 0x07
        RemoteAction.DPAD_RIGHT -> 0x06
        RemoteAction.DPAD_CENTER -> 0x44
        RemoteAction.BACK -> 0x28
        RemoteAction.HOME -> 0x7C
        RemoteAction.MENU -> 0x43
        RemoteAction.INPUT -> 0x0B
        RemoteAction.NUM_0 -> 0x10
        RemoteAction.NUM_1 -> 0x11
        RemoteAction.NUM_2 -> 0x12
        RemoteAction.NUM_3 -> 0x13
        RemoteAction.NUM_4 -> 0x14
        RemoteAction.NUM_5 -> 0x15
        RemoteAction.NUM_6 -> 0x16
        RemoteAction.NUM_7 -> 0x17
        RemoteAction.NUM_8 -> 0x18
        RemoteAction.NUM_9 -> 0x19
        else -> null
    }

    private fun sonyCode(action: RemoteAction): Int? = when (action) {
        RemoteAction.POWER -> 0x15
        RemoteAction.MUTE -> 0x14
        RemoteAction.VOL_UP -> 0x12
        RemoteAction.VOL_DOWN -> 0x13
        RemoteAction.CH_UP -> 0x10
        RemoteAction.CH_DOWN -> 0x11
        RemoteAction.DPAD_UP -> 0x74
        RemoteAction.DPAD_DOWN -> 0x75
        RemoteAction.DPAD_LEFT -> 0x34
        RemoteAction.DPAD_RIGHT -> 0x33
        RemoteAction.DPAD_CENTER -> 0x65
        RemoteAction.BACK -> 0x63
        RemoteAction.HOME -> 0x60
        RemoteAction.MENU -> 0x60
        RemoteAction.INPUT -> 0x25
        RemoteAction.NUM_0 -> 0x09
        RemoteAction.NUM_1 -> 0x00
        RemoteAction.NUM_2 -> 0x01
        RemoteAction.NUM_3 -> 0x02
        RemoteAction.NUM_4 -> 0x03
        RemoteAction.NUM_5 -> 0x04
        RemoteAction.NUM_6 -> 0x05
        RemoteAction.NUM_7 -> 0x06
        RemoteAction.NUM_8 -> 0x07
        RemoteAction.NUM_9 -> 0x08
        else -> null
    }
}
