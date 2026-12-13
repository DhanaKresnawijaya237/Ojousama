package com.ojousama.ittgtb

import android.app.Application
import com.ojousama.ittgtb.tracking.NotificationHelper
import com.ojousama.ittgtb.tracking.TrackerHealthWorker

class OjousamaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        TrackerHealthWorker.schedule(this)
    }
}
