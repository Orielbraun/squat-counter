package com.squats.counter

import android.app.Application
import com.squats.counter.reminders.MidnightWorker
import com.squats.counter.reminders.Notifier

class SquatApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannel(this)
        MidnightWorker.schedule(this)
    }
}
