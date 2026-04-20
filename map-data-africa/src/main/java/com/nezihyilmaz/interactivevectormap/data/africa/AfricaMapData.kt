package com.nezihyilmaz.interactivevectormap.data.africa

import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.core.provider.Maps

private object AfricaMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.africa
}

val Maps.Africa: VectorMap
    get() = AfricaMap
