package com.nezih.map.data.uk

import com.nezih.map.core.provider.VectorMap
import com.nezih.map.core.provider.Maps

private object UkMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.uk
}

val Maps.Uk: VectorMap
    get() = UkMap
