package com.nezihyilmaz.interactivevectormap.core.parser

import android.graphics.Path
import androidx.core.graphics.PathParser

object SvgPathParser {
    /**
     * Converts an SVG path string to an android.graphics.Path.
     * Uses androidx.core.graphics.PathParser which is available in core-ktx.
     */
    fun parse(pathData: String): Path? {
        return try {
            PathParser.createPathFromPathData(pathData)
        } catch (e: Exception) {
            null
        }
    }
}
