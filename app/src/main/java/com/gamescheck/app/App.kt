package com.gamescheck.app

import android.app.Application
import com.gamescheck.app.data.Store
import com.gamescheck.app.notify.Notifier
import com.gamescheck.app.notify.ReminderScheduler
import com.gamescheck.app.notify.Work
import com.gamescheck.app.update.UpdateCache

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        runCatching {
            Store.init(this)
            Notifier.ensureChannel(this)
            Work.ensure(this)
            ReminderScheduler.schedule(this)
            UpdateCache.clean(this, BuildConfig.VERSION_NAME)
        }
    }

    companion object {
        lateinit var instance: App
            private set
    }
}
