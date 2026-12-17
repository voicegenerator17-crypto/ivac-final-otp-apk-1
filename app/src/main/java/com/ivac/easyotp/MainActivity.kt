package com.ivac.easyotp

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {

    private val SMS_PERMISSION_CODE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("ivac_easy_otp", Context.MODE_PRIVATE)

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 40, 44, 60)
            setBackgroundColor(Color.parseColor("#F7F9FC"))
        }

        fun addLabel(text: String, topMargin: Int = 24): TextView {
            val tv = TextView(this).apply {
                this.text = text
                textSize = 14f
                setTextColor(Color.parseColor("#334155"))
                setTypeface(null, Typeface.BOLD)
            }
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { this.topMargin = topMargin }
            root.addView(tv, lp)
            return tv
        }

        val header = TextView(this).apply {
            text = "IVAC Easy Auto OTP v3.1 (Strict IVACBD)"
            textSize = 20f
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(header)

        val subHeader = TextView(this).apply {
            text = "Supports (IVACBD) word OTP like Six_Eight_Three_Five_Six_Three -> 683563 automatically! No Google Script needed."
            textSize = 13f
            setTextColor(Color.parseColor("#64748B"))
            setPadding(0, 8, 0, 16)
        }
        root.addView(subHeader)

        addLabel("Your IVAC Phone Number (e.g. 01515617418):")
        val phoneInput = EditText(this).apply {
            hint = "01XXXXXXXXX"
            inputType = InputType.TYPE_CLASS_PHONE
            setText(prefs.getString("phone", ""))
        }
        root.addView(phoneInput)

        addLabel("Secret PIN (Must match PC Agent, default: IVAC2026):", 20)
        val secretInput = EditText(this).apply {
            hint = "IVAC2026"
            setText(prefs.getString("secret", "IVAC2026"))
        }
        root.addView(secretInput)

        val autoSwitch = Switch(this).apply {
            text = "Auto-Send Incoming IVACBD OTP SMS to PC"
            isChecked = prefs.getBoolean("auto_send", true)
            setPadding(0, 24, 0, 12)
        }
        root.addView(autoSwitch)

        val ivacOnlySwitch = Switch(this).apply {
            text = "STRICT: ONLY IVACBD SMS (Always Locked ON)"
            isChecked = prefs.getBoolean("only_ivac", true)
            setPadding(0, 12, 0, 24)
        }
        root.addView(ivacOnlySwitch)

        val saveBtn = Button(this).apply {
            text = "SAVE & ENABLE AUTO OTP"
            setBackgroundColor(Color.parseColor("#0F766E"))
            setTextColor(Color.WHITE)
        }
        root.addView(saveBtn)

        addLabel("Test with IVAC SMS Text or 6-Digit OTP:", 36)
        val manualTestInput = EditText(this).apply {
            hint = "Paste IVACBD SMS or 6-digit code"
            setText("(IVACBD) For security, type the following sequence when prompted Six_Eight_Three_Five_Six_Three .")
        }
        root.addView(manualTestInput)

        val testSendBtn = Button(this).apply {
            text = "DECODE & SEND TEST OTP TO PC"
            setBackgroundColor(Color.parseColor("#1D4ED8"))
            setTextColor(Color.WHITE)
        }
        val btnLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 16 }
        root.addView(testSendBtn, btnLp)

        val statusView = TextView(this).apply {
            text = prefs.getString("last_status", "Ready. Enter phone number & tap SAVE.")
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.parseColor("#E2E8F0"))
        }
        val statusLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 32 }
        root.addView(statusView, statusLp)

        scroll.addView(root)
        setContentView(scroll)

        fun requestSmsIfNeeded() {
            val needed = mutableListOf<String>()
            if (checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.RECEIVE_SMS)
            }
            if (checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_SMS)
            }
            if (needed.isNotEmpty()) {
                requestPermissions(needed.toTypedArray(), SMS_PERMISSION_CODE)
            }
        }

        requestSmsIfNeeded()

        saveBtn.setOnClickListener {
            val phone = phoneInput.text.toString().trim()
            val secret = secretInput.text.toString().trim().ifEmpty { "IVAC2026" }
            val clean = OtpSender.normalizePhone(phone)
            if (clean.length < 8) {
                statusView.text = "Error: Please enter a valid phone number!"
                return@setOnClickListener
            }
            prefs.edit()
                .putString("phone", clean)
                .putString("secret", secret)
                .putBoolean("auto_send", autoSwitch.isChecked)
                .putBoolean("only_ivac", ivacOnlySwitch.isChecked)
                .apply()

            requestSmsIfNeeded()
            val topic = OtpSender.buildTopic(clean, secret)
            statusView.text = "SAVED! Listening for IVACBD SMS...\nPhone: $clean\nAuto-Channel: $topic"
        }

        testSendBtn.setOnClickListener {
            val phone = phoneInput.text.toString().trim()
            val secret = secretInput.text.toString().trim().ifEmpty { "IVAC2026" }
            val rawInput = manualTestInput.text.toString().trim()
            val decodedOtp = OtpParser.extractOtp(rawInput)
            if (decodedOtp == null) {
                statusView.text = "Could not find a valid word or numeric OTP in the test box!"
                return@setOnClickListener
            }
            statusView.text = "Decoded OTP: $decodedOtp\nSending to PC..."
            Thread {
                val (_, msg) = OtpSender.sendOtp(phone, secret, decodedOtp, "MANUAL_TEST")
                runOnUiThread {
                    statusView.text = "Decoded OTP: $decodedOtp\n$msg"
                }
            }.start()
        }
    }
}
