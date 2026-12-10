package com.escudocall.app

import android.app.Application
import com.escudocall.app.data.local.EscudoDatabase
import com.escudocall.app.data.preferences.ProtectionPreferences
import com.escudocall.app.data.repository.EscudoRepository
import com.escudocall.app.data.system.CallLogReader
import com.escudocall.app.data.system.ContactsReader
import com.escudocall.app.data.system.SmsReader
import com.escudocall.app.service.CallerIdOverlayManager
import com.escudocall.app.service.NotificationHelper

class EscudoCallApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.createChannels()
    }
}

class AppContainer(application: Application) {
    val database: EscudoDatabase = EscudoDatabase.getInstance(application)
    val preferences: ProtectionPreferences = ProtectionPreferences(application)
    val contactsReader: ContactsReader = ContactsReader(application)
    val callLogReader: CallLogReader = CallLogReader(application)
    val smsReader: SmsReader = SmsReader(application)

    val repository: EscudoRepository = EscudoRepository(
        database = database,
        preferences = preferences,
        contactsReader = contactsReader,
        callLogReader = callLogReader,
        smsReader = smsReader
    )

    val notificationHelper: NotificationHelper = NotificationHelper(application)
    val overlayManager: CallerIdOverlayManager = CallerIdOverlayManager(application, repository)
}
