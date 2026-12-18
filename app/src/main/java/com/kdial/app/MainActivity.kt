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
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val PERM_REQ = 1001
    private val FILE_CHOOSER_REQ = 3003
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val REALME_TS_REGEX = Regex("-(\\d{2})(\\d{2})(\\d{2})(\\d{2})(\\d{2})(?:\\D|$)")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        webView.setBackgroundColor(Color.parseColor("#F5F7FA"))
        webView.overScrollMode = View.OVER_SCROLL_NEVER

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
        @Suppress("DEPRECATION")
        ws.setRenderPriority(WebSettings.RenderPriority.HIGH)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                try {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = callback
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                    }
                    @Suppress("DEPRECATION")
                    startActivityForResult(Intent.createChooser(intent, "Choose Photo"), FILE_CHOOSER_REQ)
                    return true
                } catch (_: Throwable) {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = null
                    return false
                }
            }
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectNativePolish()
            }
        }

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

    private fun injectNativePolish() {
        val js = """
            (function(){
              try {
                document.querySelectorAll('.toast, #toast').forEach(function(t){
                  t.classList.remove('show');
                  t.textContent = '';
                  t.style.opacity = '0';
                  t.style.pointerEvents = 'none';
                });
                var old = document.getElementById('kdial-native-polish');
                if (old) old.remove();
                var st = document.createElement('style');
                st.id = 'kdial-native-polish';
                st.textContent = [
                  '.glass-header-wrap { padding-top: 38px !important; backdrop-filter: blur(10px) saturate(165%) !important; -webkit-backdrop-filter: blur(10px) saturate(165%) !important; }',
                  '.dock, .dock.glass-strong { backdrop-filter: none !important; -webkit-backdrop-filter: none !important; }',
                  '.v-viewport { overscroll-behavior-y: contain; -webkit-overflow-scrolling: touch; transform: translateZ(0); }',
                  '.v-row, .row-wrap { contain: layout style; }'
                ].join('\n');
                document.head.appendChild(st);

                function syncHeaderPads() {
                  document.querySelectorAll('.view').forEach(function(v){
                    var h = v.querySelector('.glass-header-wrap');
                    if (!h) return;
                    var hh = h.offsetHeight;
                    if (!hh || hh < 40) return;
                    var targets = v.querySelectorAll('.v-viewport, .stats-scroll, .stats-body, .scroll-area, .scroll-body');
                    targets.forEach(function(el){
                      var cur = parseFloat(getComputedStyle(el).paddingTop) || 0;
                      var want = hh + 14;
                      if (cur < want) el.style.paddingTop = want + 'px';
                    });
                  });
                }
                setTimeout(syncHeaderPads, 80);
                setTimeout(syncHeaderPads, 400);
                document.addEventListener('click', function(){
                  setTimeout(syncHeaderPads, 60);
                }, true);
                window.addEventListener('resize', syncHeaderPads);
              } catch (e) {}
            })();
        """.trimIndent()
        try { webView.evaluateJavascript(js, null) } catch (_: Throwable) {}
    }

    private fun requestHighRefreshRate() {
        try {
            @Suppress("DEPRECATION")
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
            val bestMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                val lp = window.attributes
                lp.preferredDisplayModeId = bestMode.modeId
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    lp.preferredRefreshRate = bestMode.refreshRate
                }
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

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_CHOOSER_REQ) {
            val cb = filePathCallback ?: return
            filePathCallback = null
            val results: Array<Uri>? = if (resultCode == RESULT_OK && data != null) {
                val clip = data.clipData
                if (clip != null && clip.itemCount > 0) {
                    Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
                } else {
                    data.data?.let { arrayOf(it) }
                }
            } else null
            cb.onReceiveValue(results)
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
        val js = """
            (function(){
              try {
                if (window.GP && typeof window.GP.closeTopModal === 'function' && window.GP.closeTopModal()) {
                  return 'handled';
                }
                var sels = [
                  '.back-btn', '.btn-back', '.close-btn', '.modal-close', '.sheet-close',
                  '[id*="back"]', '[id*="close"]', '[aria-label="Back"]', '[aria-label="Close"]'
                ];
                var cands = [];
                document.querySelectorAll(sels.join(',')).forEach(function(el){
                  var r = el.getBoundingClientRect();
                  if (r.width > 0 && r.height > 0 && getComputedStyle(el).visibility !== 'hidden' && getComputedStyle(el).opacity !== '0') {
                    var inOverlay = el.closest('.modal, .sheet, .drawer, .overlay, .subview, .page, [class*="modal"], [class*="sheet"], [class*="settings"], [class*="detail"], [class*="builder"]');
                    if (inOverlay) cands.push({ el: el, z: parseInt(getComputedStyle(inOverlay).zIndex, 10) || 1 });
                  }
                });
                if (cands.length > 0) {
                  cands.sort(function(a, b){ return b.z - a.z; });
                  cands[0].el.click();
                  return 'handled';
                }
                var dp = document.querySelector('.dialpad-wrap.open, .dialpad.open, #dialpad.open');
                if (dp) {
                  dp.classList.remove('open');
                  return 'handled';
                }
                var overlays = document.querySelectorAll('.modal.open, .modal.show, .sheet.open, .sheet.show, .overlay.open, .overlay.show, .drawer.open');
                if (overlays.length > 0) {
                  var top = overlays[overlays.length - 1];
                  top.classList.remove('open', 'show', 'active');
                  return 'handled';
                }
                var activeTab = document.querySelector('.view.active');
                if (activeTab && activeTab.id && activeTab.id !== 'view-phone') {
                  var phoneTab = document.querySelector('[data-tab="phone"], [data-view="phone"], .dock button:first-child');
                  if (phoneTab) { phoneTab.click(); return 'handled'; }
                }
                return 'exit';
              } catch (e) {
                return 'exit';
              }
            })();
        """.trimIndent()
        try {
            webView.evaluateJavascript(js) { res ->
                if (res == null || !res.contains("handled")) {
                    if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
                }
            }
        } catch (_: Throwable) {
            super.onBackPressed()
        }
    }

    private fun parseRealmeTimestamp(fileName: String, fallbackMs: Long): Long {
        val m = REALME_TS_REGEX.find(fileName) ?: return fallbackMs
        return try {
            val yy = m.groupValues[1].toInt()
            val mm = m.groupValues[2].toInt() - 1
            val dd = m.groupValues[3].toInt()
            val hh = m.groupValues[4].toInt()
            val min = m.groupValues[5].toInt()
            val cal = Calendar.getInstance()
            cal.set(2000 + yy, mm, dd, hh, min, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } catch (_: Throwable) {
            fallbackMs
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
                val hasRelPath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                val proj = if (hasRelPath) {
                    arrayOf(
                        MediaStore.Audio.Media._ID,
                        MediaStore.Audio.Media.DISPLAY_NAME,
                        MediaStore.Audio.Media.DATE_MODIFIED,
                        MediaStore.Audio.Media.DURATION,
                        MediaStore.Audio.Media.RELATIVE_PATH
                    )
                } else {
                    arrayOf(
                        MediaStore.Audio.Media._ID,
                        MediaStore.Audio.Media.DISPLAY_NAME,
                        MediaStore.Audio.Media.DATE_MODIFIED,
                        MediaStore.Audio.Media.DURATION
                    )
                }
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
                        val durMs = c.getLong(3)
                        val relPath = if (hasRelPath) (c.getString(4) ?: "").lowercase() else ""
                        val lower = name.lowercase()
                        val isCallRec = relPath.contains("record") ||
                            REALME_TS_REGEX.containsMatchIn(name) ||
                            lower.contains("call") ||
                            lower.contains("rec")
                        if (!isCallRec) continue
                        count++
                        val tsMs = parseRealmeTimestamp(name, dateSec * 1000L)
                        val uri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString())
                        val obj = JSONObject()
                        obj.put("name", name)
                        obj.put("uri", uri.toString())
                        obj.put("date", tsMs)
                        obj.put("timestamp", tsMs)
                        obj.put("duration", durMs / 1000L)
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
