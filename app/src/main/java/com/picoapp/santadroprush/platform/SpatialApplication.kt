package com.picoapp.santadroprush.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.picoapp.santadroprush.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
