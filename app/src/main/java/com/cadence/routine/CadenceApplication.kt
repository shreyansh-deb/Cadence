package com.cadence.routine

import android.app.Application
import com.cadence.routine.core.alarm.NotificationChannels
import com.cadence.routine.di.AppContainer

class CadenceApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        container = AppContainer(this)
    }
}
