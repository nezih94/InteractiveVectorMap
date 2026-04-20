package com.nezihyilmaz.interactivevectormap.data.world

import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.core.provider.Maps
import com.nezihyilmaz.interactivevectormap.data.R

private object WorldMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.world
}

val Maps.World: VectorMap
    get() = WorldMap
