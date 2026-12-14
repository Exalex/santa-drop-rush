package com.picoapp.santadroprush

import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultStage
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.picoapp.santadroprush.ui.SantaDropRushStage

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultStage {
            PicoTheme {
                SantaDropRushStage()
            }
        }
    }
