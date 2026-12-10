package com.dpjha.slidingnumbersplus

import android.app.Application
import com.dpjha.slidingnumbersplus.services.PlayGamesService
import com.dpjha.slidingnumbersplus.services.Telemetry

class SlidingNumbersApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PlayGamesService.start(this)
        Telemetry.start(this)
    }
}
