package com.nezihyilmaz.interactivevectormap.data.uk

import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.core.provider.Maps

private object UkMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.uk
}

val Maps.Uk: VectorMap
    get() = UkMap
