package com.ivac.easyotp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val prefs = context.getSharedPreferences("ivac_easy_otp", Context.MODE_PRIVATE)
        val autoSend = prefs.getBoolean("auto_send", true)
        val phone = prefs.getString("phone", "") ?: ""
        val secret = prefs.getString("secret", "IVAC2026") ?: "IVAC2026"

        if (!autoSend || phone.isBlank()) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = messages.firstOrNull()?.displayOriginatingAddress ?: ""
        val fullBody = messages.joinToString("") { it.messageBody ?: "" }
        if (fullBody.isBlank()) return

        // STRICT LOCK: Ignore every SMS that does NOT contain "IVACBD"
        if (!OtpParser.isStrictIvacbdMessage(fullBody, sender)) return

        val otp = OtpParser.extractOtp(fullBody) ?: return

        val pendingResult = goAsync()
        Thread {
            try {
                val (_, msg) = OtpSender.sendOtp(phone, secret, otp, "AUTO_IVACBD_SMS")
                prefs.edit()
                    .putString("last_status", "IVACBD SMS Matched!\nDecoded OTP: $otp\n$msg")
                    .apply()
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
