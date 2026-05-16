package com.nezihyilmaz.interactivevectormap.data.russia

import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.core.provider.Maps

private object RussiaMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.russia
}

val Maps.Russia: VectorMap
    get() = RussiaMap
