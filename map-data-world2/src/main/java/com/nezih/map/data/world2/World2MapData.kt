package com.nezih.map.data.world2

import com.nezih.map.core.provider.VectorMap
import com.nezih.map.core.provider.Maps

private object World2Map : VectorMap {
    override val resourceId: Int
        get() = R.raw.world2
}

val Maps.World2: VectorMap
    get() = World2Map
