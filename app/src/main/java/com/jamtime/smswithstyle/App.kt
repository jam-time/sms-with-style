package com.jamtime.smswithstyle

import android.app.Application
import androidx.room.Room
import com.jamtime.smswithstyle.data.MessageTransport
import com.jamtime.smswithstyle.data.local.AppDatabase
import com.jamtime.smswithstyle.data.sms.SmsTransport

class App : Application() {

    lateinit var db: AppDatabase
        private set

    lateinit var sms: MessageTransport
        private set

    override fun onCreate() {
        super.onCreate()
        db = Room.databaseBuilder(this, AppDatabase::class.java, "sws.db").build()
        sms = SmsTransport(this, db.replyLinks())
        instance = this
    }

    companion object {
        lateinit var instance: App
            private set
    }
}
