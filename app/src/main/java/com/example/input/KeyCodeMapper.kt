package com.example.input

import android.view.KeyEvent

object KeyCodeMapper {

    fun toKeyLabel(keyCode: Int): String? {
        return when (keyCode) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> {
                ('A' + (keyCode - KeyEvent.KEYCODE_A)).toString()
            }
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                ('0' + (keyCode - KeyEvent.KEYCODE_0)).toString()
            }
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> {
                "F${keyCode - KeyEvent.KEYCODE_F1 + 1}"
            }
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "ENTER"
            KeyEvent.KEYCODE_TAB -> "TAB"
            KeyEvent.KEYCODE_ESCAPE -> "ESC"
            KeyEvent.KEYCODE_DEL -> "BS"
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "SHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> "CTRL"
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> "ALT"
            KeyEvent.KEYCODE_GRAVE -> "`"
            KeyEvent.KEYCODE_DPAD_UP -> "UP"
            KeyEvent.KEYCODE_DPAD_DOWN -> "DOWN"
            KeyEvent.KEYCODE_DPAD_LEFT -> "LEFT"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "RIGHT"
            KeyEvent.KEYCODE_BUTTON_A -> "PAD_A"
            KeyEvent.KEYCODE_BUTTON_B -> "PAD_B"
            KeyEvent.KEYCODE_BUTTON_X -> "PAD_X"
            KeyEvent.KEYCODE_BUTTON_Y -> "PAD_Y"
            KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
            KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
            KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
            KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "SELECT"
            KeyEvent.KEYCODE_BUTTON_START -> "START"
            else -> null
        }
    }

    val letterKeys = listOf(
        "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P",
        "A", "S", "D", "F", "G", "H", "J", "K", "L",
        "Z", "X", "C", "V", "B", "N", "M"
    )

    val numberAndFunctionKeys = listOf(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
        "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12"
    )

    val modifierAndNavKeys = listOf(
        "SPACE", "SHIFT", "CTRL", "ALT", "TAB", "ESC", "ENTER", "BS", "`",
        "UP", "DOWN", "LEFT", "RIGHT"
    )

    val mouseKeys = listOf("LMB", "RMB", "MMB", "MWHEEL", "M4", "M5")

    val gamepadKeys = listOf(
        "PAD_A", "PAD_B", "PAD_X", "PAD_Y",
        "L1", "R1", "L2", "R2", "L3", "R3",
        "SELECT", "START"
    )
}
