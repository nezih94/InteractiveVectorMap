package com.nezihyilmaz.interactivevectormap.data.usa

import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.core.provider.Maps

private object UsaMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.usa
}

val Maps.Usa: VectorMap
    get() = UsaMap
