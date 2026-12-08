package com.example.task18

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        when (action) {
            "ACTION_ACKNOWLEDGE" -> {
                Toast.makeText(context, "Сповіщення підтверджено користувачем", Toast.LENGTH_SHORT).show()
            }
            "ACTION_SNOOZE" -> {
                Toast.makeText(context, "Сповіщення відкладено на 10 хвилин", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
