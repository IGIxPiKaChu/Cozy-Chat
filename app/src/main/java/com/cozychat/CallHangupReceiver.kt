package com.cozychat
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
class CallHangupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = appHolder
        if (app != null) app.endCall("ended", showEndedPage = app.isAppVisible)
        else (context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).cancel(4201)
        context.stopService(Intent(context, FloatingCallPillService::class.java))
    }
}