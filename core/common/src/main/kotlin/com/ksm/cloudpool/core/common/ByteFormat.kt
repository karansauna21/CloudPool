package com.ksm.cloudpool.core.common

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object ByteFormat {
    private val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

    fun format(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val digitGroups = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun ratio(usedBytes: Long, totalBytes: Long): Float {
        if (totalBytes <= 0L || usedBytes <= 0L) return 0f
        return (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
    }
}
