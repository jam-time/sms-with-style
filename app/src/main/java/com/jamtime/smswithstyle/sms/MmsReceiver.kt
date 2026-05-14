package com.jamtime.smswithstyle.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Required for the default-SMS-app role. We don't yet render MMS content;
 * the system still routes the broadcast here, and the role grant requires it.
 */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // No-op: full MMS parsing is out of scope for v0.1.
    }
}
