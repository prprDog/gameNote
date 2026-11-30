package com.gamescheck.app.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.io.File

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val path = intent.getStringExtra(UpdateDownloadService.EXTRA_PATH) ?: return
        val file = File(path)
        if (!file.exists()) return
        Installer.install(context.applicationContext, file)
    }
}
