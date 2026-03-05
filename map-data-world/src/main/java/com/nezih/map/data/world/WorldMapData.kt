package com.nezih.map.data.world

import com.nezih.map.core.provider.VectorMap
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.R

private object WorldMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.world
}

val Maps.World: VectorMap
    get() = WorldMap
