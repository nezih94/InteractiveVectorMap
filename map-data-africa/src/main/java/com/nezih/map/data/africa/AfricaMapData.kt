package com.nezih.map.data.africa

import com.nezih.map.core.provider.VectorMap
import com.nezih.map.core.provider.Maps

private object AfricaMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.africa
}

val Maps.Africa: VectorMap
    get() = AfricaMap
