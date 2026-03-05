package com.nezih.map.data.turkey

import com.nezih.map.core.provider.VectorMap
import com.nezih.map.core.provider.Maps

private object TurkeyMap : VectorMap {
    override val resourceId: Int
        get() = R.raw.turkey
}

val Maps.Turkey: VectorMap
    get() = TurkeyMap
