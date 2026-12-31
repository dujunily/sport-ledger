package com.dongzhang.app

import android.app.Application
import com.dongzhang.app.reminder.Notify
import com.dongzhang.app.reminder.ReminderScheduler

class DongzhangApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notify.createChannels(this)
        ReminderScheduler.reschedule(this)
    }
}
