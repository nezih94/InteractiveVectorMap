package com.nezihyilmaz.interactivevectormap.data.turkey

import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.core.provider.Maps

private object TurkeyMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.turkey
}

val Maps.Turkey: VectorMap
    get() = TurkeyMap
