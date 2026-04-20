package com.nezihyilmaz.interactivevectormap.data.world2

import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.core.provider.Maps

private object World2Map : VectorMap {
    override val resourceId: Int
        get() = R.raw.world2
}

val Maps.World2: VectorMap
    get() = World2Map
