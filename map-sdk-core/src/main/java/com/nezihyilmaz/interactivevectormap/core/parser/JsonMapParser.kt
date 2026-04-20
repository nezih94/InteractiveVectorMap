package com.nezihyilmaz.interactivevectormap.core.parser

import android.graphics.PointF
import android.util.Log
import com.nezihyilmaz.interactivevectormap.core.model.MapData
import com.nezihyilmaz.interactivevectormap.core.model.MapRegion
import org.json.JSONObject

object JsonMapParser {
    private const val TAG = "JsonMapParser"

    fun parse(jsonString: String): MapData {
        val startTime = System.nanoTime()
        val root = JSONObject(jsonString)
        val viewport = root.getJSONObject("viewport")
        val width = viewport.getDouble("width").toFloat()
        val height = viewport.getDouble("height").toFloat()

        val countriesArray = root.getJSONArray("regions")
        val regions = mutableListOf<MapRegion>()

        for (i in 0 until countriesArray.length()) {
            val countryObj = countriesArray.getJSONObject(i)
            val id = countryObj.optString("id", countryObj.getString("name").take(2).lowercase())
            val name = countryObj.getString("name")
            val pathsArray = countryObj.getJSONArray("paths")
            val paths = mutableListOf<android.graphics.Path>()

            for (j in 0 until pathsArray.length()) {
                SvgPathParser.parse(pathsArray.getString(j))?.let {
                    paths.add(it)
                }
            }
            val centroid = countryObj.optJSONObject("centroid")?.let {
                PointF(it.getDouble("x").toFloat(), it.getDouble("y").toFloat())
            }
            regions.add(MapRegion(id, name, paths, centroid))
        }

        val elapsedMs = (System.nanoTime() - startTime) / 1_000_000.0
        Log.d(TAG, "parse completed in %.2f ms (%d regions)".format(elapsedMs, regions.size))

        return MapData(width, height, regions)
    }
}
