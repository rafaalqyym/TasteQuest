package com.example.tastequest

import android.app.Application
import com.example.tastequest.data.TasteServiceLocator
import com.example.tastequest.util.NotificationHelper

class TasteQuestApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TasteServiceLocator.getSessionManager(this).applySavedNightMode()
        NotificationHelper.createChannel(this)
    }
}
