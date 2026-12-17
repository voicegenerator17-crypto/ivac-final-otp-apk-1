package com.ivac.easyotp

import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object OtpSender {

    fun normalizePhone(phone: String): String {
        val digits = phone.replace(Regex("[^0-9]"), "")
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    fun buildTopic(phone: String, secret: String): String {
        val cleanPhone = normalizePhone(phone)
        val cleanSecret = secret.trim().ifEmpty { "IVAC2026" }
        val raw = "IVAC_V5_OTP_${cleanPhone}_${cleanSecret}"
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "ivac_otp_" + hex.take(20)
    }

    fun sendOtp(phone: String, secret: String, otp: String, source: String = "SMS"): Pair<Boolean, String> {
        val cleanPhone = normalizePhone(phone)
        if (cleanPhone.length < 8) {
            return Pair(false, "Invalid phone number!")
        }
        val topic = buildTopic(cleanPhone, secret)
        val endpoint = "https://ntfy.sh/$topic"
        val ts = System.currentTimeMillis() / 1000L
        val payload = """{"otp":"$otp","phone":"$cleanPhone","source":"$source","ts":$ts}"""

        return try {
            val url = URL(endpoint)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Title", "IVAC_OTP_$cleanPhone")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }
            val code = conn.responseCode
            conn.disconnect()
            if (code in 200..299) {
                Pair(true, "SUCCESS (HTTP $code) -> OTP $otp sent for $cleanPhone")
            } else {
                Pair(false, "Server error HTTP $code")
            }
        } catch (e: Exception) {
            Pair(false, "Network error: ${e.message}")
        }
    }
}
