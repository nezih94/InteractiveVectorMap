package com.nezih.map.core.provider

import android.content.Context
import androidx.annotation.RawRes
import com.nezih.map.core.model.MapData
import com.nezih.map.core.parser.JsonMapParser

interface VectorMap {
    @get:RawRes
    val resourceId: Int
}

object Maps

object MapProvider {
    fun loadMap(context: Context, mapData: VectorMap): MapData {
        val inputStream = context.resources.openRawResource(mapData.resourceId)
        val jsonString = inputStream.bufferedReader().use { it.readText() }
        return JsonMapParser.parse(jsonString)
    }
}
