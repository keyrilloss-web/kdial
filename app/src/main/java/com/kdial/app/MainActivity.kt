package com.kdial.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.role.RoleManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestHighRefreshRate()
        requestAppPermissions()

        webView = WebView(this)
        setContentView(webView)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        webView.webViewClient = WebViewClient()
        webView.addJavascriptInterface(NativeBridge(this), "AndroidBridge")
        webView.loadUrl("file:///android_asset/www/index.html")
    }

    private fun requestHighRefreshRate() {
        try {
            val disp = if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val bestMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                val lp = window.attributes
                lp.preferredDisplayModeId = bestMode.modeId
                window.attributes = lp
            }
        } catch (_: Exception) {}
    }

    private fun requestAppPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.READ_MEDIA_AUDIO)
        else perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        val missing = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 101)
    }

    override fun onRequestPermissionsResult(reqCode: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(reqCode, perms, res)
        webView.post { webView.evaluateJavascript("window.GP && window.GP.loadData();", null) }
    }

    override fun onBackPressed() {
        webView.evaluateJavascript(
            "(function(){var o=document.querySelector('.overlay.open');if(o){o.classList.remove('open');return '1';}return '0';})()"
        ) { res -> if (res != "\"1\"") super.onBackPressed() }
    }

    class NativeBridge(private val act: Activity) {
        @JavascriptInterface
        fun getClipboardText(): String {
            return try {
                val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.primaryClip?.getItemAt(0)?.coerceToText(act)?.toString() ?: ""
            } catch (_: Exception) { "" }
        }

        @JavascriptInterface
        fun getContactsJson(): String {
            val arr = JSONArray()
            if (act.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return "[]"
            val seen = HashSet<String>()
            val c = act.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.STARRED
                ), null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )
            c?.use {
                while (it.moveToNext()) {
                    val id = it.getString(0) ?: ""
                    val name = it.getString(1) ?: ""
                    val num = it.getString(2) ?: ""
                    val fav = it.getInt(3) == 1
                    val key = name + "|" + num.replace(Regex("[^\\d+]"), "")
                    if (seen.add(key)) {
                        arr.put(JSONObject().apply {
                            put("id", id); put("name", name); put("number", num); put("fav", fav); put("saveLoc", "Phone / Google")
                        })
                    }
                }
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun getCallLogJson(): String {
            val arr = JSONArray()
            if (act.checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return "[]"
            val c = act.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls._ID, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
                null, null, CallLog.Calls.DATE + " DESC"
            )
            c?.use {
                var count = 0
                while (it.moveToNext() && count < 500) {
                    val typeStr = when (it.getInt(3)) {
                        CallLog.Calls.INCOMING_TYPE -> "incoming"
                        CallLog.Calls.OUTGOING_TYPE -> "outgoing"
                        else -> "missed"
                    }
                    arr.put(JSONObject().apply {
                        put("id", it.getString(0) ?: count.toString())
                        put("name", it.getString(1) ?: "")
                        put("number", it.getString(2) ?: "")
                        put("type", typeStr)
                        put("date", it.getLong(4))
                        put("duration", it.getLong(5))
                        put("sim", 1)
                    })
                    count++
                }
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun getRecordingsJson(): String {
            val arr = JSONArray()
            val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
            if (act.checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) return "[]"
            val proj = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.RELATIVE_PATH)
            val c = act.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, null, null, MediaStore.Audio.Media.DATE_ADDED + " DESC")
            c?.use {
                var count = 0
                while (it.moveToNext() && count < 400) {
                    val path = (it.getString(4) ?: "").lowercase()
                    val fn = it.getString(1) ?: ""
                    if (path.contains("record") || path.contains("call") || Regex("-\\d{10}").containsMatchIn(fn)) {
                        val id = it.getLong(0)
                        val uri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString()).toString()
                        arr.put(JSONObject().apply {
                            put("id", id.toString()); put("fileName", fn); put("duration", it.getLong(2) / 1000L); put("timestamp", it.getLong(3) * 1000L); put("uri", uri)
                        })
                        count++
                    }
                }
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun getRecordingBase64(uriStr: String): String {
            return try {
                val bytes = act.contentResolver.openInputStream(Uri.parse(uriStr))?.use { it.readBytes() } ?: return ""
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            } catch (_: Exception) { "" }
        }

        @JavascriptInterface
        fun placeCall(number: String) {
            val uri = Uri.parse("tel:" + Uri.encode(number))
            val action = if (act.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED)
                Intent.ACTION_CALL else Intent.ACTION_DIAL
            act.startActivity(Intent(action, uri))
        }

        @JavascriptInterface
        fun openExternalUrl(url: String) { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

        @JavascriptInterface
        fun openNativeAddContact(number: String) {
            val i = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                type = ContactsContract.RawContacts.CONTENT_TYPE
                if (number.isNotEmpty()) putExtra(ContactsContract.Intents.Insert.PHONE, number)
            }
            act.startActivity(i)
        }

        @JavascriptInterface
        fun syncBlocklist(jsonStr: String) {
            act.getSharedPreferences("glassphone_block", Context.MODE_PRIVATE).edit().putString("config", jsonStr).apply()
        }

        @JavascriptInterface
        fun requestCallScreeningRole() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = act.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                    act.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 202)
                }
            }
        }
    }
}