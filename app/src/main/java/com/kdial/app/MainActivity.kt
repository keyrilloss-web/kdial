package com.kdial.app

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val PERM_REQ = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        val ws = webView.settings
        ws.javaScriptEnabled = true
        ws.domStorageEnabled = true
        ws.allowFileAccess = true
        ws.allowContentAccess = true
        @Suppress("DEPRECATION")
        ws.allowFileAccessFromFileURLs = true
        @Suppress("DEPRECATION")
        ws.allowUniversalAccessFromFileURLs = true
        ws.mediaPlaybackRequiresUserGesture = false
        ws.cacheMode = WebSettings.LOAD_DEFAULT

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        // Apply Edge-to-Edge & 120Hz safely AFTER view attaches (ColorOS-safe)
        webView.post {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = window.attributes
                    lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    window.attributes = lp
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    window.setDecorFitsSystemWindows(false)
                    window.insetsController?.setSystemBarsAppearance(
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    )
                }
                window.statusBarColor = Color.TRANSPARENT
                window.navigationBarColor = Color.TRANSPARENT
                requestHighRefreshRate()
            } catch (_: Throwable) {}
        }

        try { requestAppPermissions() } catch (_: Throwable) {}
        webView.loadUrl("file:///android_asset/www/index.html")
    }

    private fun requestHighRefreshRate() {
        try {
            @Suppress("DEPRECATION")
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
            val bestMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                val lp = window.attributes
                lp.preferredDisplayModeId = bestMode.modeId
                window.attributes = lp
            }
        } catch (_: Throwable) {}
    }

    private fun requestAppPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val missing = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), PERM_REQ)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_REQ) {
            try { webView.reload() } catch (_: Throwable) {}
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        try {
            webView.evaluateJavascript(
                "(function(){ if(window.GP && window.GP.closeTopModal && window.GP.closeTopModal()) return 'handled'; return 'exit'; })()"
            ) { res ->
                if (res == null || !res.contains("handled")) {
                    if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
                }
            }
        } catch (_: Throwable) {
            super.onBackPressed()
        }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun getClipboardText(): String {
            return try {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip
                if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this@MainActivity).toString() else ""
            } catch (_: Throwable) { "" }
        }

        @JavascriptInterface
        fun getContactsJson(): String {
            if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return "[]"
            val arr = JSONArray()
            val seen = HashSet<String>()
            try {
                val proj = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.STARRED
                )
                contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    proj,
                    null,
                    null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
                )?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0) ?: continue
                        val name = c.getString(1) ?: ""
                        val phone = (c.getString(2) ?: "").replace("\\s+".toRegex(), "")
                        val starred = c.getInt(3) == 1
                        val key = "$id|$phone"
                        if (phone.isEmpty() || !seen.add(key)) continue
                        val obj = JSONObject()
                        obj.put("id", id)
                        obj.put("name", if (name.isNotEmpty()) name else phone)
                        obj.put("phone", phone)
                        obj.put("number", phone)
                        obj.put("starred", starred)
                        obj.put("favorite", starred)
                        arr.put(obj)
                    }
                }
            } catch (_: Throwable) {}
            return arr.toString()
        }

        @JavascriptInterface
        fun getCallLogJson(): String {
            if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return "[]"
            val arr = JSONArray()
            try {
                val proj = arrayOf(
                    CallLog.Calls._ID,
                    CallLog.Calls.CACHED_NAME,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION,
                    CallLog.Calls.PHONE_ACCOUNT_ID
                )
                contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    proj,
                    null,
                    null,
                    CallLog.Calls.DATE + " DESC"
                )?.use { c ->
                    var count = 0
                    while (c.moveToNext() && count < 1500) {
                        count++
                        val id = c.getString(0) ?: count.toString()
                        val name = c.getString(1) ?: ""
                        val number = (c.getString(2) ?: "").replace("\\s+".toRegex(), "")
                        val typeInt = c.getInt(3)
                        val date = c.getLong(4)
                        val duration = c.getLong(5)
                        val acct = c.getString(6) ?: ""
                        val typeStr = when (typeInt) {
                            CallLog.Calls.INCOMING_TYPE -> "incoming"
                            CallLog.Calls.OUTGOING_TYPE -> "outgoing"
                            CallLog.Calls.MISSED_TYPE -> "missed"
                            CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> "missed"
                            else -> "incoming"
                        }
                        val sim = if (acct.contains("2") || acct.endsWith("1")) 2 else 1
                        val obj = JSONObject()
                        obj.put("id", id)
                        obj.put("name", if (name.isNotEmpty()) name else number)
                        obj.put("number", number)
                        obj.put("phone", number)
                        obj.put("type", typeStr)
                        obj.put("date", date)
                        obj.put("duration", duration)
                        obj.put("sim", sim)
                        arr.put(obj)
                    }
                }
            } catch (_: Throwable) {}
            return arr.toString()
        }

        @JavascriptInterface
        fun getRecordingsJson(): String {
            val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
            if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) return "[]"
            val arr = JSONArray()
            try {
                val proj = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    MediaStore.Audio.Media.DURATION
                )
                contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    proj,
                    null,
                    null,
                    MediaStore.Audio.Media.DATE_MODIFIED + " DESC"
                )?.use { c ->
                    var count = 0
                    while (c.moveToNext() && count < 3000) {
                        val id = c.getLong(0)
                        val name = c.getString(1) ?: continue
                        val dateSec = c.getLong(2)
                        val dur = c.getLong(3)
                        if (!name.contains("-") && !name.lowercase().contains("call") && !name.lowercase().contains("rec")) continue
                        count++
                        val uri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString())
                        val obj = JSONObject()
                        obj.put("name", name)
                        obj.put("uri", uri.toString())
                        obj.put("date", dateSec * 1000L)
                        obj.put("duration", dur / 1000L)
                        arr.put(obj)
                    }
                }
            } catch (_: Throwable) {}
            return arr.toString()
        }

        @JavascriptInterface
        fun getRecordingBase64(uriStr: String): String {
            return try {
                contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                    val bytes = stream.readBytes()
                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                } ?: ""
            } catch (_: Throwable) { "" }
        }

        @JavascriptInterface
        fun placeCall(number: String) {
            try {
                val clean = number.replace("\\s+".toRegex(), "")
                val action = if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED)
                    Intent.ACTION_CALL else Intent.ACTION_DIAL
                val intent = Intent(action, Uri.parse("tel:" + Uri.encode(clean)))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
            } catch (_: Throwable) {}
        }

        @JavascriptInterface
        fun openExternalUrl(url: String) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
            } catch (_: Throwable) {}
        }

        @JavascriptInterface
        fun openNativeAddContact(number: String) {
            try {
                val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                    type = ContactsContract.RawContacts.CONTENT_TYPE
                    putExtra(ContactsContract.Intents.Insert.PHONE, number)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            } catch (_: Throwable) {}
        }

        @JavascriptInterface
        fun syncBlocklist(jsonStr: String) {
            try {
                getSharedPreferences("glass_phone_prefs", Context.MODE_PRIVATE)
                    .edit().putString("blocklist_json", jsonStr).apply()
            } catch (_: Throwable) {}
        }

        @JavascriptInterface
        fun requestCallScreeningRole() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val rm = getSystemService(Context.ROLE_SERVICE) as RoleManager
                    if (!rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                        @Suppress("DEPRECATION")
                        startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 2002)
                    }
                } catch (_: Throwable) {}
            }
        }
    }
}
