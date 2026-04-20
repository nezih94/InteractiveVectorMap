package com.nezihyilmaz.interactivevectormap.data.europe

import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.core.provider.Maps

private object EuropeMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.europe
}

val Maps.Europe: VectorMap
    get() = EuropeMap
