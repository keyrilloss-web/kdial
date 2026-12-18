package com.kdial.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.role.RoleManager
import android.content.ClipboardManager
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.util.Base64
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Locale
import java.util.regex.Pattern

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var lastBackPressTime = 0L
    private var hasResumedOnce = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var callLogObserver: ContentObserver? = null
    private var pendingRefreshRunnable: Runnable? = null

    companion object {
        private const val PERM_REQ = 1001
        private const val FILE_CHOOSER_REQ = 1002
        private const val SCREENING_ROLE_REQ = 1003
    }

    private fun hasPerm(perm: String): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        webView.post {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    window.setDecorFitsSystemWindows(false)
                } else {
                    @Suppress("DEPRECATION")
                    window.decorView.systemUiVisibility = (
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        )
                }
                window.statusBarColor = Color.TRANSPARENT
                window.navigationBarColor = Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                requestHighRefreshRate()
            } catch (_: Throwable) {
            }
        }

        webView.setBackgroundColor(Color.parseColor("#F4F7FC"))
        webView.overScrollMode = View.OVER_SCROLL_NEVER

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url == null) return false
                if (url.startsWith("file://")) return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    true
                } catch (_: Throwable) {
                    false
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                return try {
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                    }
                    startActivityForResult(
                        Intent.createChooser(intent, "Select Photo"),
                        FILE_CHOOSER_REQ
                    )
                    true
                } catch (_: Throwable) {
                    fileUploadCallback = null
                    false
                }
            }
        }

        requestRequiredPermissions()
        webView.loadUrl("file:///android_asset/www/index.html")
    }

    private fun requestHighRefreshRate() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val modes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    display?.supportedModes
                } else {
                    @Suppress("DEPRECATION")
                    windowManager.defaultDisplay?.supportedModes
                }
                val best = modes?.maxByOrNull { it.refreshRate }
                if (best != null) {
                    window.attributes = window.attributes.apply {
                        preferredDisplayModeId = best.modeId
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            preferredRefreshRate = best.refreshRate
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun requestRequiredPermissions() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val perms = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val missing = perms.filter { !hasPerm(it) }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), PERM_REQ)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_REQ && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
            webView.post { webView.reload() }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_CHOOSER_REQ) {
            val cb = fileUploadCallback
            fileUploadCallback = null
            if (cb != null) {
                val result = if (resultCode == RESULT_OK && data?.data != null) {
                    arrayOf(data.data!!)
                } else {
                    null
                }
                cb.onReceiveValue(result)
            }
        }
    }

    private fun triggerWebCallLogRefresh(delayMs: Long = 200L) {
        if (!::webView.isInitialized) return
        pendingRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (!isFinishing && ::webView.isInitialized) {
                val js = "(function(){ if(window.KdialPro && window.KdialPro.refreshCallLog) window.KdialPro.refreshCallLog(); })()"
                try { webView.evaluateJavascript(js, null) } catch (_: Throwable) {}
            }
        }
        pendingRefreshRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun registerCallLogObserver() {
        if (callLogObserver != null) return
        if (!hasPerm(Manifest.permission.READ_CALL_LOG)) return
        val obs = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                super.onChange(selfChange)
                triggerWebCallLogRefresh(220L)
            }
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                triggerWebCallLogRefresh(220L)
            }
        }
        try {
            contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, obs)
            callLogObserver = obs
        } catch (_: Throwable) {}
    }

    override fun onResume() {
        super.onResume()
        registerCallLogObserver()
        if (hasResumedOnce && ::webView.isInitialized) {
            val js = "(function(){ if(window.KdialPro && window.KdialPro.refreshCallLog) window.KdialPro.refreshCallLog(); })()"
            mainHandler.postDelayed({ try { webView.evaluateJavascript(js, null) } catch (_: Throwable) {} }, 350L)
            mainHandler.postDelayed({ try { webView.evaluateJavascript(js, null) } catch (_: Throwable) {} }, 1400L)
            mainHandler.postDelayed({ try { webView.evaluateJavascript(js, null) } catch (_: Throwable) {} }, 3200L)
        }
        hasResumedOnce = true
    }

    override fun onDestroy() {
        pendingRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        callLogObserver?.let {
            try { contentResolver.unregisterContentObserver(it) } catch (_: Throwable) {}
        }
        callLogObserver = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        webView.evaluateJavascript(
            "(function(){ return (window.KdialPro && window.KdialPro.closeConfirm) ? window.KdialPro.closeConfirm() : false; })()"
        ) { result ->
            if (result == "true") return@evaluateJavascript
            val now = System.currentTimeMillis()
            if (now - lastBackPressTime < 2000L) {
                finish()
            } else {
                lastBackPressTime = now
                val isAr = Locale.getDefault().language.startsWith("ar")
                Toast.makeText(
                    this,
                    if (isAr) "اضغط رجوع مرة أخرى للخروج" else "Press back again to exit",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun parseRealmeTimestamp(fileName: String): Long {
        return try {
            val matcher = Pattern.compile("(\\d{10,12})").matcher(fileName)
            var found = ""
            while (matcher.find()) {
                found = matcher.group(1) ?: ""
            }
            if (found.length >= 10) {
                val fmt = if (found.length >= 12) {
                    SimpleDateFormat("yyMMddHHmmss", Locale.US)
                } else {
                    SimpleDateFormat("yyMMddHHmm", Locale.US)
                }
                fmt.parse(found.substring(0, if (found.length >= 12) 12 else 10))?.time ?: 0L
            } else {
                0L
            }
        } catch (_: Throwable) {
            0L
        }
    }

    inner class AndroidBridge {

        @JavascriptInterface
        fun getDeviceLanguage(): String {
            return try {
                Locale.getDefault().language ?: "en"
            } catch (_: Throwable) {
                "en"
            }
        }

        @JavascriptInterface
        fun haptic(style: String) {
            runOnUiThread {
                try {
                    val code = when (style) {
                        "tap" -> HapticFeedbackConstants.KEYBOARD_TAP
                        "medium" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            HapticFeedbackConstants.CONTEXT_CLICK
                        } else {
                            HapticFeedbackConstants.VIRTUAL_KEY
                        }
                        "heavy", "confirm" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            HapticFeedbackConstants.CONFIRM
                        } else {
                            HapticFeedbackConstants.LONG_PRESS
                        }
                        else -> HapticFeedbackConstants.CLOCK_TICK
                    }
                    @Suppress("DEPRECATION")
                    val flags = HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or
                        HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
                    webView.performHapticFeedback(code, flags)
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun setLightStatusBars(isLight: Boolean) {
            runOnUiThread {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val ctrl = window.insetsController
                        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                        ctrl?.setSystemBarsAppearance(if (isLight) mask else 0, mask)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        @Suppress("DEPRECATION")
                        var flags = window.decorView.systemUiVisibility
                        @Suppress("DEPRECATION")
                        flags = if (isLight) {
                            flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        } else {
                            flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
                        }
                        @Suppress("DEPRECATION")
                        window.decorView.systemUiVisibility = flags
                    }
                    webView.setBackgroundColor(
                        Color.parseColor(if (isLight) "#F4F7FC" else "#070A10")
                    )
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun shareText(title: String, text: String) {
            runOnUiThread {
                try {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    startActivity(Intent.createChooser(intent, title))
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun getClipboardText(): String {
            return try {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val item = cm?.primaryClip?.getItemAt(0)
                item?.coerceToText(this@MainActivity)?.toString() ?: ""
            } catch (_: Throwable) {
                ""
            }
        }

        @JavascriptInterface
        fun getContactsJson(): String {
            if (!hasPerm(Manifest.permission.READ_CONTACTS)) return "[]"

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
                )?.use { cur ->
                    val iId = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                    val iName = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val iNum = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val iStar = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)
                    while (cur.moveToNext()) {
                        val num = cur.getString(iNum)?.trim() ?: continue
                        val norm = num.replace(Regex("[^0-9+]"), "")
                        if (norm.isEmpty() || !seen.add(norm)) continue
                        val obj = JSONObject()
                        obj.put("id", cur.getString(iId) ?: norm)
                        obj.put("name", cur.getString(iName)?.trim() ?: num)
                        obj.put("phone", num)
                        obj.put("starred", cur.getInt(iStar) == 1)
                        arr.put(obj)
                    }
                }
            } catch (_: Throwable) {
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun saveContactToSystem(name: String, phone: String): String {
            val res = JSONObject()
            if (!hasPerm(Manifest.permission.WRITE_CONTACTS)) {
                runOnUiThread {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        requestPermissions(arrayOf(Manifest.permission.WRITE_CONTACTS), PERM_REQ)
                    }
                }
                return res.put("ok", false).put("reason", "permission").toString()
            }
            return try {
                val ops = ArrayList<ContentProviderOperation>()
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                        .build()
                )
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                        )
                        .withValue(
                            ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME,
                            name
                        )
                        .build()
                )
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                        )
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone)
                        .withValue(
                            ContactsContract.CommonDataKinds.Phone.TYPE,
                            ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                        )
                        .build()
                )
                val results = contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
                val rawId = results.firstOrNull()?.uri?.lastPathSegment ?: ""
                var contactId = rawId
                if (rawId.isNotEmpty()) {
                    contentResolver.query(
                        ContactsContract.RawContacts.CONTENT_URI,
                        arrayOf(ContactsContract.RawContacts.CONTACT_ID),
                        "${ContactsContract.RawContacts._ID}=?",
                        arrayOf(rawId),
                        null
                    )?.use { c ->
                        if (c.moveToFirst()) {
                            contactId = c.getString(0) ?: rawId
                        }
                    }
                }
                res.put("ok", true).put("id", contactId).toString()
            } catch (e: Throwable) {
                res.put("ok", false).put("error", e.message ?: "failed").toString()
            }
        }

        @JavascriptInterface
        fun getCallLogJson(): String {
            if (!hasPerm(Manifest.permission.READ_CALL_LOG)) return "[]"

            val arr = JSONArray()
            try {
                val cursor = try {
                    contentResolver.query(
                        CallLog.Calls.CONTENT_URI,
                        null,
                        null,
                        null,
                        CallLog.Calls.DATE + " DESC"
                    )
                } catch (_: Throwable) {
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
                    )
                }
                cursor?.use { cur ->
                    val iId = cur.getColumnIndex(CallLog.Calls._ID)
                    val iName = cur.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    val iNum = cur.getColumnIndex(CallLog.Calls.NUMBER)
                    val iType = cur.getColumnIndex(CallLog.Calls.TYPE)
                    val iDate = cur.getColumnIndex(CallLog.Calls.DATE)
                    val iDur = cur.getColumnIndex(CallLog.Calls.DURATION)
                    val iAcc = cur.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)
                    val ringCandidates = arrayOf("ring_time", "ring_times", "ring_duration", "ring_sec")
                    var iRing = -1
                    for (col in ringCandidates) {
                        val idx = cur.getColumnIndex(col)
                        if (idx >= 0) {
                            iRing = idx
                            break
                        }
                    }
                    var count = 0
                    while (cur.moveToNext() && count < 5000) {
                        val obj = JSONObject()
                        obj.put("id", if (iId >= 0) (cur.getString(iId) ?: count.toString()) else count.toString())
                        obj.put("name", if (iName >= 0) (cur.getString(iName) ?: "") else "")
                        obj.put("phone", if (iNum >= 0) (cur.getString(iNum) ?: "") else "")
                        val rawType = if (iType >= 0) cur.getInt(iType) else CallLog.Calls.INCOMING_TYPE
                        val typeStr = when (rawType) {
                            CallLog.Calls.INCOMING_TYPE -> "incoming"
                            CallLog.Calls.OUTGOING_TYPE -> "outgoing"
                            CallLog.Calls.MISSED_TYPE -> "missed"
                            CallLog.Calls.REJECTED_TYPE -> "declined"
                            else -> "incoming"
                        }
                        val durSec = if (iDur >= 0) cur.getInt(iDur) else 0
                        var ringSec = 0
                        if (iRing >= 0) {
                            val rawRing = try { cur.getLong(iRing) } catch (_: Throwable) { 0L }
                            ringSec = if (rawRing > 1000L) (rawRing / 1000L).toInt() else rawRing.toInt()
                        }
                        if (typeStr == "missed" && ringSec <= 0 && durSec > 0) {
                            ringSec = durSec
                        }
                        obj.put("type", typeStr)
                        obj.put("date", if (iDate >= 0) cur.getLong(iDate) else 0L)
                        obj.put("duration", if (typeStr == "missed" || typeStr == "declined") 0 else durSec)
                        obj.put("ringTime", if (ringSec > 0) ringSec else 0)
                        val acc = if (iAcc >= 0) (cur.getString(iAcc) ?: "") else ""
                        obj.put("sim", if (acc.endsWith("2")) 2 else 1)
                        arr.put(obj)
                        count++
                    }
                }
            } catch (_: Throwable) {
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun getRecordingsJson(): String {
            val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            if (!hasPerm(perm)) return "[]"

            val arr = JSONArray()
            try {
                val proj = mutableListOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.DURATION
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    proj.add(MediaStore.Audio.Media.RELATIVE_PATH)
                }
                contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    proj.toTypedArray(),
                    null,
                    null,
                    MediaStore.Audio.Media.DATE_ADDED + " DESC"
                )?.use { cur ->
                    val iId = cur.getColumnIndex(MediaStore.Audio.Media._ID)
                    val iName = cur.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                    val iDate = cur.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                    val iDur = cur.getColumnIndex(MediaStore.Audio.Media.DURATION)
                    val iPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cur.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                    } else -1

                    var count = 0
                    while (cur.moveToNext() && count < 1500) {
                        val name = cur.getString(iName) ?: continue
                        val rel = if (iPath >= 0) (cur.getString(iPath) ?: "") else ""
                        val lowerPath = (rel + "/" + name).lowercase(Locale.US)
                        val isCallRec = lowerPath.contains("call") ||
                            lowerPath.contains("record") ||
                            lowerPath.contains("acr") ||
                            lowerPath.contains("sound_recorder")
                        if (!isCallRec) continue

                        val id = cur.getLong(iId)
                        val uri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            id
                        )
                        val parsedTs = parseRealmeTimestamp(name)
                        val fallbackTs = cur.getLong(iDate) * 1000L
                        val obj = JSONObject()
                        obj.put("uri", uri.toString())
                        obj.put("name", name)
                        obj.put("date", if (parsedTs > 0L) parsedTs else fallbackTs)
                        obj.put("duration", (cur.getLong(iDur) / 1000L).toInt())
                        arr.put(obj)
                        count++
                    }
                }
            } catch (_: Throwable) {
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun getRecordingBase64(uriStr: String): String {
            return try {
                val uri = Uri.parse(uriStr)
                contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readBytes()
                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                } ?: ""
            } catch (_: Throwable) {
                ""
            }
        }

        @JavascriptInterface
        fun placeCall(number: String) {
            runOnUiThread {
                try {
                    val uri = Uri.parse("tel:" + Uri.encode(number))
                    val intent = Intent(
                        if (hasPerm(Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL,
                        uri
                    )
                    startActivity(intent)
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun openExternalUrl(url: String) {
            runOnUiThread {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun openNativeAddContact(number: String) {
            runOnUiThread {
                try {
                    val intent = Intent(Intent.ACTION_INSERT).apply {
                        type = ContactsContract.Contacts.CONTENT_TYPE
                        putExtra(ContactsContract.Intents.Insert.PHONE, number)
                    }
                    startActivity(intent)
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun syncBlocklist(jsonStr: String) {
            try {
                getSharedPreferences("kdial_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putString("blocklist_json", jsonStr)
                    .apply()
            } catch (_: Throwable) {
            }
        }

        @JavascriptInterface
        fun requestCallScreeningRole() {
            runOnUiThread {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val rm = getSystemService(RoleManager::class.java)
                        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                            !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
                        ) {
                            startActivityForResult(
                                rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                                SCREENING_ROLE_REQ
                            )
                        }
                    }
                } catch (_: Throwable) {
                }
            }
        }
    }
}