package com.nezih.map.data.europe

import com.nezih.map.core.provider.VectorMap
import com.nezih.map.core.provider.Maps

private object EuropeMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.europe
}

val Maps.Europe: VectorMap
    get() = EuropeMap
