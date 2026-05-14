package com.jamtime.smswithstyle.sms

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Required by the default-SMS-app contract: the system sends RESPOND_VIA_MESSAGE
 * here so other apps (dialer, etc.) can reply to calls with a quick text. v0.1
 * accepts the binding without doing further work.
 */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
