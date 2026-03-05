package com.nezih.map.data.usa

import com.nezih.map.core.provider.VectorMap
import com.nezih.map.core.provider.Maps

private object UsaMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.usa
}

val Maps.Usa: VectorMap
    get() = UsaMap
