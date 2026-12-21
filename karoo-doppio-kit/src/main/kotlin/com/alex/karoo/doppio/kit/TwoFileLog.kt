package com.alex.karoo.doppio.kit

import java.io.File
import java.io.FileOutputStream

/**
 * A text log that stays small: [current] takes the lines, and once it holds [fullBytes] it
 * becomes [older], in place of the one before, and a new [current] starts. So the two together
 * hold at least the last [fullBytes] of lines and never much more than twice that.
 *
 * The file is opened for each write: it may be read, copied or deleted at any time. One thread.
 */
class TwoFileLog(
    private val current: File,
    private val older: File,
    private val fullBytes: Long,
) {
    /** Adds [line] and a line break. */
    fun add(line: String) {
        if (current.length() >= fullBytes) {
            older.delete()
            // Never past its size: a file that cannot be put aside is given up.
            if (!current.renameTo(older)) current.delete()
        }
        FileOutputStream(current, true).use { it.write((line + "\n").toByteArray()) }
    }
}
