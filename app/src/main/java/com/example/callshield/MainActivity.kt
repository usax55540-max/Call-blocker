package com.example.callshield

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    val ACCENT = Color.parseColor("#0A0A0A")
    val BG = Color.parseColor("#FFFFFF")
    val CARD = Color.parseColor("#F5F5F7")
    val DIM = Color.parseColor("#6B6B6B")
    val ON_COLOR = Color.parseColor("#34D399")
    val OFF_COLOR = Color.parseColor("#F87171")

    lateinit var p: SharedPreferences
    lateinit var statusTv: TextView
    lateinit var toggleSwitch: Switch

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    fun box(c: Int, r: Int = 16) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    fun tv(t: String, s: Float = 14f, c: Int = Color.BLACK, b: Boolean = false) = TextView(this).apply {
        text = t; textSize = s; setTextColor(c); if (b) setTypeface(null, Typeface.BOLD)
    }
    fun btn(t: String, f: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; background = box(ACCENT, 12); setTextColor(Color.WHITE)
        setOnClickListener { f() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = getSharedPreferences("cfg", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(60), dp(24), dp(24))
            setBackgroundColor(BG)
        }
        root.addView(tv("CALL SHIELD", 26f, ACCENT, true))
        root.addView(tv("Blocks unknown calls automatically", 13f, DIM).apply {
            setPadding(0, dp(4), 0, dp(28))
        })

        // --- Toggle card ---
        val toggleCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(CARD)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val toggleLabel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        toggleLabel.addView(tv("BLOCK UNKNOWN CALLS", 12f, DIM))
        val toggleStateTv = tv("OFF", 20f, OFF_COLOR, true)
        toggleLabel.addView(toggleStateTv)
        toggleCard.addView(toggleLabel, LinearLayout.LayoutParams(0, -2, 1f))

        toggleSwitch = Switch(this)
        toggleCard.addView(toggleSwitch)
        root.addView(toggleCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        // --- Status card ---
        statusTv = tv("Status: checking...", 13f, Color.BLACK)
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(CARD)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(statusTv)
        }
        root.addView(statusCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        setContentView(root)

        // Load saved toggle state
        val savedOn = p.getBoolean("blocking_on", false)
        toggleSwitch.isChecked = savedOn
        updateToggleLabel(toggleStateTv, savedOn)

        toggleSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                p.edit().putBoolean("blocking_on", true).apply()
                updateToggleLabel(toggleStateTv, true)
                ensurePermissionsAndRole()
            } else {
                p.edit().putBoolean("blocking_on", false).apply()
                updateToggleLabel(toggleStateTv, false)
                statusTv.text = "Status: OFF\nAll calls will ring normally."
            }
        }

        if (savedOn) ensurePermissionsAndRole()
        else statusTv.text = "Status: OFF\nAll calls will ring normally."
    }

    fun updateToggleLabel(label: TextView, on: Boolean) {
        label.text = if (on) "ON" else "OFF"
        label.setTextColor(if (on) ON_COLOR else OFF_COLOR)
    }

    fun ensurePermissionsAndRole() {
        val perms = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.READ_PHONE_STATE
        )
        val toAsk = perms.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (toAsk.isNotEmpty()) {
            requestPermissions(toAsk.toTypedArray(), 1)
        } else {
            requestScreeningRole()
        }
    }

    override fun onRequestPermissionsResult(rc: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(rc, perms, res)
        requestScreeningRole()
    }

    fun requestScreeningRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                    val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                    startActivityForResult(intent, 2)
                } else {
                    statusTv.text = "Status: ACTIVE\nUnknown calls will be blocked and their logs removed automatically."
                }
            } else {
                statusTv.text = "Status: Call screening not supported on this device."
            }
        } else {
            statusTv.text = "Status: Requires Android 10 or higher."
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2) requestScreeningRole()
    }
}
