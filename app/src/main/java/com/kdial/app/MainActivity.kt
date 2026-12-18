package com.kdial.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.ContentProviderOperation
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.LruCache
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : Activity() {

    // ==================== DATA MODELS ====================
    data class ContactItem(
        val id: String,
        var name: String,
        var phone: String,
        var starred: Boolean = false
    )

    data class CallItem(
        val id: String,
        var name: String,
        val phone: String,
        val type: String, // outgoing, incoming, missed, declined
        val date: Long,
        val duration: Int,
        val ringTime: Int,
        val sim: Int,
        var recUri: String? = null,
        var recName: String? = null
    )

    data class RecItem(
        val name: String,
        val uri: String,
        val date: Long
    )

    data class PhoneRow(
        val isHeader: Boolean,
        val headerLabel: String = "",
        val call: CallItem? = null,
        var dayCount: Int = 1,
        val timeLabel: String = ""
    )

    data class ContactRow(
        val isHeader: Boolean,
        val headerLabel: String = "",
        val contact: ContactItem? = null
    )

    // ==================== THEME PALETTE ====================
    data class ThemeColors(
        val bg: Int,
        val surface: Int,
        val surfaceAlt: Int,
        val headerBg: Int,
        val dockBg: Int,
        val border: Int,
        val divider: Int,
        val text: Int,
        val textSub: Int,
        val textMuted: Int,
        val accent: Int,
        val accentSoft: Int,
        val green: Int,
        val greenSoft: Int,
        val red: Int,
        val redSoft: Int,
        val amber: Int,
        val wa: Int,
        val chipBg: Int,
        val chipActiveBg: Int,
        val chipActiveText: Int,
        val avTop: Int,
        val avBot: Int,
        val avFg: Int,
        val heroTop: Int,
        val heroBot: Int
    )

    private val lightTheme = ThemeColors(
        bg = Color.parseColor("#F3F6FB"),
        surface = Color.parseColor("#FFFFFF"),
        surfaceAlt = Color.parseColor("#EEF3FA"),
        headerBg = Color.parseColor("#F7F9FE"),
        dockBg = Color.parseColor("#FAFCFF"),
        border = Color.parseColor("#140F172A"),
        divider = Color.parseColor("#0F0F172A"),
        text = Color.parseColor("#0F172A"),
        textSub = Color.parseColor("#64748B"),
        textMuted = Color.parseColor("#94A3B8"),
        accent = Color.parseColor("#007AFF"),
        accentSoft = Color.parseColor("#1E007AFF"),
        green = Color.parseColor("#16A34A"),
        greenSoft = Color.parseColor("#1E22C55E"),
        red = Color.parseColor("#FF3B30"),
        redSoft = Color.parseColor("#1EFF3B30"),
        amber = Color.parseColor("#F59E0B"),
        wa = Color.parseColor("#25D366"),
        chipBg = Color.parseColor("#FFFFFF"),
        chipActiveBg = Color.parseColor("#0F172A"),
        chipActiveText = Color.parseColor("#FFFFFF"),
        avTop = Color.parseColor("#E8EEF6"),
        avBot = Color.parseColor("#D8E2EF"),
        avFg = Color.parseColor("#7A8BA3"),
        heroTop = Color.parseColor("#334155"),
        heroBot = Color.parseColor("#0F172A")
    )

    private val darkTheme = ThemeColors(
        bg = Color.parseColor("#0B0F17"),
        surface = Color.parseColor("#141B27"),
        surfaceAlt = Color.parseColor("#1B2433"),
        headerBg = Color.parseColor("#101622"),
        dockBg = Color.parseColor("#141B27"),
        border = Color.parseColor("#18FFFFFF"),
        divider = Color.parseColor("#12FFFFFF"),
        text = Color.parseColor("#F8FAFC"),
        textSub = Color.parseColor("#94A3B8"),
        textMuted = Color.parseColor("#64748B"),
        accent = Color.parseColor("#0A84FF"),
        accentSoft = Color.parseColor("#2B0A84FF"),
        green = Color.parseColor("#30D158"),
        greenSoft = Color.parseColor("#2430D158"),
        red = Color.parseColor("#FF453A"),
        redSoft = Color.parseColor("#26FF453A"),
        amber = Color.parseColor("#FFD60A"),
        wa = Color.parseColor("#25D366"),
        chipBg = Color.parseColor("#1C2536"),
        chipActiveBg = Color.parseColor("#F8FAFC"),
        chipActiveText = Color.parseColor("#0B0F17"),
        avTop = Color.parseColor("#273244"),
        avBot = Color.parseColor("#1C2534"),
        avFg = Color.parseColor("#8B9BB2"),
        heroTop = Color.parseColor("#243044"),
        heroBot = Color.parseColor("#0B0F17")
    )

    private val prefs by lazy { getSharedPreferences("kdial_native_v1", Context.MODE_PRIVATE) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val photoCache = LruCache<String, Bitmap>(120)

    private var isDark = false
    private var langMode = "auto" // auto, ar, en
    private var avatarSquircle = true
    private var countryCode = "+20"
    private var activeTab = "phone" // phone, contacts, stats
    private var phoneFilter = "all" // all, missed, outgoing, incoming
    private var statsPeriod = "all" // all, 1, 7, 30
    private var topMode = "time" // time, calls

    private var allContacts: List<ContactItem> = emptyList()
    private var contactsByKey: Map<String, ContactItem> = emptyMap()
    private var allCalls: MutableList<CallItem> = ArrayList()
    private var allRecs: List<RecItem> = emptyList()
    private var pendingCall: CallItem? = null
    @Volatile private var pendingCallReturn = false

    private var callLogObserver: ContentObserver? = null
    private var pendingObserverRunnable: Runnable? = null
    private var lastBackPress = 0L

    // UI References
    private lateinit var rootFrame: FrameLayout
    private lateinit var phoneView: LinearLayout
    private lateinit var contactsView: LinearLayout
    private lateinit var statsView: LinearLayout
    private lateinit var phoneListView: ListView
    private lateinit var contactsListView: ListView
    private lateinit var statsContent: LinearLayout
    private lateinit var dockContainer: LinearLayout
    private lateinit var fabDialpad: FrameLayout

    // Overlays
    private var dialpadOverlay: FrameLayout? = null
    private var detailOverlay: FrameLayout? = null
    private var settingsOverlay: FrameLayout? = null
    private var dialInput = ""
    private var dialDisplayTv: TextView? = null
    private var dialT9Box: LinearLayout? = null
    private var detailContact: ContactItem? = null
    private var detailLogsShown = 25

    // Photo Picker State
    private var photoPickTargetKey: String? = null
    private var photoPickCallback: (() -> Unit)? = null

    // Audio Player
    private var mediaPlayer: MediaPlayer? = null
    private var playingRecUri: String? = null

    private lateinit var phoneAdapter: PhoneListAdapter
    private lateinit var contactsAdapter: ContactsListAdapter
    private var contactSearchQuery = ""
    private var contactsCountTv: TextView? = null
    private var statsSubTv: TextView? = null

    companion object {
        private const val PERM_REQ = 2001
        private const val PHOTO_PICK_REQ = 2002
    }

    private fun th(): ThemeColors = if (isDark) darkTheme else lightTheme

    private fun isAr(): Boolean {
        return when (langMode) {
            "ar" -> true
            "en" -> false
            else -> Locale.getDefault().language.startsWith("ar")
        }
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).roundToInt()

    private fun dpF(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics
    )

    private fun tr(en: String, ar: String): String = if (isAr()) ar else en

    private fun cleanPhone(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        return raw.replace(Regex("[^\\d+*#]"), "")
    }

    private fun phoneKey(raw: String?): String {
        val d = (raw ?: "").replace(Regex("\\D"), "")
        return if (d.length >= 9) d.substring(d.length - 9) else d
    }

    private fun haptic(style: String = "light") {
        try {
            val code = when (style) {
                "tap" -> if (Build.VERSION.SDK_INT >= 27) HapticFeedbackConstants.KEYBOARD_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
                "medium" -> HapticFeedbackConstants.LONG_PRESS
                "confirm" -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
                else -> if (Build.VERSION.SDK_INT >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else HapticFeedbackConstants.CLOCK_TICK
            }
            val flags = HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            rootFrame.performHapticFeedback(code, flags)
        } catch (_: Throwable) {}
    }

    private fun hasPerm(p: String): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(32)
    }

    private fun navBarHeight(): Int {
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(18)
    }

    private fun applySystemBars() {
        try {
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false)
                val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                window.decorView.post {
                    try {
                        window.insetsController?.setSystemBarsAppearance(if (!isDark) mask else 0, mask)
                    } catch (_: Throwable) {}
                }
            } else {
                @Suppress("DEPRECATION")
                var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                if (!isDark && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    @Suppress("DEPRECATION")
                    flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                }
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = flags
            }
        } catch (_: Throwable) {}
    }

    // ==================== LIFECYCLE ====================
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            isDark = prefs.getBoolean("dark", false)
            langMode = prefs.getString("lang", "auto") ?: "auto"
            avatarSquircle = prefs.getBoolean("squircle", true)
            countryCode = prefs.getString("cc", "+20") ?: "+20"

            buildRootUI()
            applySystemBars()
            requestPermsIfNeeded()
            loadAllDataAsync()
            registerCallLogObserver()
        } catch (e: Throwable) {
            val sv = ScrollView(this)
            val tv = TextView(this).apply {
                setPadding(dp(20), statusBarHeight() + dp(20), dp(20), dp(40))
                setTextColor(Color.BLACK)
                setBackgroundColor(Color.WHITE)
                textSize = 13f
                text = "Kdial Error:\n" + e.toString() + "\n\n" + e.stackTraceToString()
            }
            sv.addView(tv)
            setContentView(sv)
        }
    }

    override fun onResume() {
        super.onResume()
        registerCallLogObserver()
        if (pendingCallReturn) {
            pendingCallReturn = false
            refreshRecentCallsAsync(550L)
        }
    }

    override fun onDestroy() {
        pendingObserverRunnable?.let { mainHandler.removeCallbacks(it) }
        callLogObserver?.let {
            try { contentResolver.unregisterContentObserver(it) } catch (_: Throwable) {}
        }
        stopAudio()
        super.onDestroy()
    }

    private fun requestPermsIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val needed = ArrayList<String>()
        val list = arrayOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.CALL_PHONE,
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        )
        for (p in list) {
            if (!hasPerm(p)) needed.add(p)
        }
        if (needed.isNotEmpty()) {
            requestPermissions(needed.toTypedArray(), PERM_REQ)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_REQ) {
            registerCallLogObserver()
            loadAllDataAsync()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PHOTO_PICK_REQ && resultCode == RESULT_OK && data?.data != null) {
            val uri = data.data!!
            val key = photoPickTargetKey ?: return
            ioExec.execute {
                val bmp = decodeAndSavePhoto(uri, key)
                mainHandler.post {
                    if (bmp != null) {
                        photoCache.put(key, bmp)
                        phoneAdapter.notifyDataSetChanged()
                        contactsAdapter.notifyDataSetChanged()
                        photoPickCallback?.invoke()
                    }
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (settingsOverlay != null) {
            closeSettings()
            return
        }
        if (detailOverlay != null) {
            closeContactDetail()
            return
        }
        if (dialpadOverlay != null) {
            closeDialpad()
            return
        }
        if (activeTab != "phone") {
            switchTab("phone")
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastBackPress < 2000L) {
            finish()
        } else {
            lastBackPress = now
            Toast.makeText(this, tr("Press back again to exit", "اضغط رجوع مرة أخرى للخروج"), Toast.LENGTH_SHORT).show()
        }
    }

    // ==================== CALL LOG CONTENT OBSERVER ====================
    private fun registerCallLogObserver() {
        if (callLogObserver != null || !hasPerm(Manifest.permission.READ_CALL_LOG)) return
        val obs = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                super.onChange(selfChange)
                refreshRecentCallsAsync(220L)
            }
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                refreshRecentCallsAsync(220L)
            }
        }
        try {
            contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, obs)
            callLogObserver = obs
        } catch (_: Throwable) {}
    }

    // ==================== BACKGROUND DATA LOADING ====================
    private fun loadAllDataAsync() {
        ioExec.execute {
            val contacts = queryContacts()
            val byKey = HashMap<String, ContactItem>(contacts.size * 2)
            for (c in contacts) {
                val pk = phoneKey(c.phone)
                if (pk.isNotEmpty() && !byKey.containsKey(pk)) byKey[pk] = c
            }
            val recs = queryRecordings()
            val calls = queryCallLog(5000, byKey, recs)

            mainHandler.post {
                if (isFinishing) return@post
                allContacts = contacts
                contactsByKey = byKey
                allRecs = recs
                allCalls = calls.toMutableList()
                rebuildPhoneRows()
                rebuildContactsRows()
                if (activeTab == "stats") renderStatsUI()
                detailContact?.let { openContactDetail(it, true) }
            }
        }
    }

    private fun refreshRecentCallsAsync(delayMs: Long) {
        pendingObserverRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            ioExec.execute {
                val recent = queryCallLog(40, contactsByKey, allRecs)
                mainHandler.post {
                    if (isFinishing) return@post
                    mergeRecentCalls(recent)
                }
            }
        }
        pendingObserverRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun mergeRecentCalls(recent: List<CallItem>) {
        if (recent.isEmpty()) return
        val incomingIds = HashSet<String>(recent.size * 2)
        for (c in recent) incomingIds.add(c.id)

        val merged = ArrayList<CallItem>(allCalls.size + recent.size)
        merged.addAll(recent)
        for (c in allCalls) {
            if (c.id.startsWith("pending_")) continue
            if (!incomingIds.contains(c.id)) merged.add(c)
        }
        merged.sortByDescending { it.date }

        val pc = pendingCall
        if (pc != null && (System.currentTimeMillis() - pc.date) < 25000L) {
            val pPk = phoneKey(pc.phone)
            val committed = merged.take(8).any { phoneKey(it.phone) == pPk && it.date >= pc.date - 8000L }
            if (committed) pendingCall = null else merged.add(0, pc)
        } else {
            pendingCall = null
        }

        allCalls = merged
        rebuildPhoneRows()
        if (activeTab == "stats") renderStatsUI()
        detailContact?.let { openContactDetail(it, true) }
    }

    private fun queryContacts(): List<ContactItem> {
        if (!hasPerm(Manifest.permission.READ_CONTACTS)) return emptyList()
        val list = ArrayList<ContactItem>()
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
                proj, null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )?.use { cur ->
                val iId = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val iName = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val iNum = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val iStar = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)
                while (cur.moveToNext()) {
                    val id = if (iId >= 0) (cur.getString(iId) ?: "") else ""
                    val num = cleanPhone(if (iNum >= 0) cur.getString(iNum) else "")
                    if (num.isEmpty()) continue
                    val pk = phoneKey(num)
                    if (pk.isNotEmpty() && !seen.add(pk)) continue
                    val name = (if (iName >= 0) cur.getString(iName) else null)?.takeIf { it.isNotBlank() } ?: num
                    val starred = (if (iStar >= 0) cur.getInt(iStar) else 0) == 1
                    list.add(ContactItem(id.ifEmpty { "p_$pk" }, name, num, starred))
                }
            }
        } catch (_: Throwable) {}
        list.sortWith { a, b -> a.name.lowercase(Locale.getDefault()).compareTo(b.name.lowercase(Locale.getDefault())) }
        return list
    }

    private fun queryRecordings(): List<RecItem> {
        val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (!hasPerm(perm)) return emptyList()
        val list = ArrayList<RecItem>()
        try {
            val proj = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.DATE_MODIFIED,
                MediaStore.Audio.Media.DATA
            )
            contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                proj, null, null,
                MediaStore.Audio.Media.DATE_MODIFIED + " DESC"
            )?.use { cur ->
                val iId = cur.getColumnIndex(MediaStore.Audio.Media._ID)
                val iName = cur.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val iDate = cur.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val iData = cur.getColumnIndex(MediaStore.Audio.Media.DATA)
                while (cur.moveToNext()) {
                    val path = (if (iData >= 0) cur.getString(iData) else "") ?: ""
                    val name = (if (iName >= 0) cur.getString(iName) else "") ?: ""
                    val low = (path + "/" + name).lowercase(Locale.US)
                    if (!low.contains("record") && !low.contains("call")) continue
                    val id = if (iId >= 0) cur.getLong(iId) else continue
                    val uri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString()).toString()
                    val parsed = parseRealmeTimestamp(name)
                    val ts = if (parsed > 0L) parsed else ((if (iDate >= 0) cur.getLong(iDate) else 0L) * 1000L)
                    list.add(RecItem(name, uri, ts))
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    private fun parseRealmeTimestamp(fileName: String): Long {
        try {
            val m = Pattern.compile("(\\d{2})(\\d{2})(\\d{2})_(\\d{2})(\\d{2})(\\d{2})").matcher(fileName)
            if (m.find()) {
                val fmt = SimpleDateFormat("yyMMddHHmmss", Locale.US)
                val d = fmt.parse("${m.group(1)}${m.group(2)}${m.group(3)}${m.group(4)}${m.group(5)}${m.group(6)}")
                if (d != null) return d.time
            }
        } catch (_: Throwable) {}
        return 0L
    }

    private fun queryCallLog(maxRows: Int, byKey: Map<String, ContactItem>, recs: List<RecItem>): List<CallItem> {
        if (!hasPerm(Manifest.permission.READ_CALL_LOG)) return emptyList()
        val recBuckets = HashMap<Long, MutableList<RecItem>>()
        for (r in recs) {
            val day = r.date / 86400000L
            recBuckets.getOrPut(day) { ArrayList() }.add(r)
        }
        val list = ArrayList<CallItem>()
        try {
            val cursor = try {
                contentResolver.query(CallLog.Calls.CONTENT_URI, null, null, null, CallLog.Calls.DATE + " DESC")
            } catch (_: Throwable) {
                val proj = arrayOf(
                    CallLog.Calls._ID, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.PHONE_ACCOUNT_ID
                )
                contentResolver.query(CallLog.Calls.CONTENT_URI, proj, null, null, CallLog.Calls.DATE + " DESC")
            }
            cursor?.use { cur ->
                val iId = cur.getColumnIndex(CallLog.Calls._ID)
                val iName = cur.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val iNum = cur.getColumnIndex(CallLog.Calls.NUMBER)
                val iType = cur.getColumnIndex(CallLog.Calls.TYPE)
                val iDate = cur.getColumnIndex(CallLog.Calls.DATE)
                val iDur = cur.getColumnIndex(CallLog.Calls.DURATION)
                val iAcc = cur.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)
                var iRing = -1
                for (col in arrayOf("ring_time", "ring_times", "ring_duration", "ring_sec")) {
                    val idx = cur.getColumnIndex(col)
                    if (idx >= 0) { iRing = idx; break }
                }
                var count = 0
                while (cur.moveToNext() && count < maxRows) {
                    val id = if (iId >= 0) (cur.getString(iId) ?: count.toString()) else count.toString()
                    val num = cleanPhone(if (iNum >= 0) cur.getString(iNum) else "")
                    val pk = phoneKey(num)
                    val matched = if (pk.isNotEmpty()) byKey[pk] else null
                    val rawName = if (iName >= 0) (cur.getString(iName) ?: "") else ""
                    val name = matched?.name ?: rawName.ifBlank { num }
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
                    if (typeStr == "missed" && ringSec <= 0 && durSec > 0) ringSec = durSec
                    val date = if (iDate >= 0) cur.getLong(iDate) else 0L
                    val finalDur = if (typeStr == "missed" || typeStr == "declined") 0 else durSec
                    val acc = if (iAcc >= 0) (cur.getString(iAcc) ?: "") else ""
                    val sim = if (acc.endsWith("2")) 2 else 1

                    var bestRec: RecItem? = null
                    if (finalDur > 0 && recBuckets.isNotEmpty()) {
                        val day = date / 86400000L
                        var bestDiff = 180000L
                        val lowName = name.lowercase(Locale.getDefault())
                        for (d in (day - 1)..(day + 1)) {
                            val arr = recBuckets[d] ?: continue
                            for (r in arr) {
                                val diff = abs(r.date - date)
                                if (diff < bestDiff) {
                                    val rn = r.name.lowercase(Locale.getDefault())
                                    if (diff < 75000L || (lowName.length >= 2 && rn.contains(lowName)) || (pk.isNotEmpty() && rn.contains(pk))) {
                                        bestDiff = diff
                                        bestRec = r
                                    }
                                }
                            }
                        }
                    }

                    list.add(CallItem(id, name, num, typeStr, date, finalDur, max(0, ringSec), sim, bestRec?.uri, bestRec?.name))
                    count++
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    // ==================== CONTACT PHOTOS (LOCAL CACHE) ====================
    private fun photoFile(key: String): File {
        val dir = File(filesDir, "photos")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "p_${key.replace(Regex("[^a-zA-Z0-9_]"), "")}.jpg")
    }

    private fun getContactPhoto(phone: String): Bitmap? {
        val pk = phoneKey(phone)
        if (pk.isEmpty()) return null
        photoCache.get(pk)?.let { return it }
        val f = photoFile(pk)
        if (!f.exists()) return null
        val bmp = try { BitmapFactory.decodeFile(f.absolutePath) } catch (_: Throwable) { null }
        if (bmp != null) photoCache.put(pk, bmp)
        return bmp
    }

    private fun decodeAndSavePhoto(uri: Uri, key: String): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            val maxDim = max(opts.outWidth, opts.outHeight)
            val sample = if (maxDim > 720) maxDim / 720 else 1
            val dec = BitmapFactory.Options().apply { inSampleSize = max(1, sample) }
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, dec) } ?: return null
            val f = photoFile(key)
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            bmp
        } catch (_: Throwable) { null }
    }

    private fun removeContactPhoto(phone: String) {
        val pk = phoneKey(phone)
        if (pk.isEmpty()) return
        photoCache.remove(pk)
        val f = photoFile(pk)
        if (f.exists()) f.delete()
    }

    // ==================== NATIVE ACTIONS ====================
    private fun placeCall(number: String) {
        val clean = cleanPhone(number)
        if (clean.isEmpty()) return
        haptic("medium")
        pendingCallReturn = true

        // Optimistic instant top insert
        val pk = phoneKey(clean)
        val matched = contactsByKey[pk]
        val opt = CallItem(
            id = "pending_${System.currentTimeMillis()}",
            name = matched?.name ?: clean,
            phone = clean,
            type = "outgoing",
            date = System.currentTimeMillis(),
            duration = 0,
            ringTime = 0,
            sim = 1
        )
        pendingCall = opt
        allCalls.add(0, opt)
        rebuildPhoneRows()

        try {
            val uri = Uri.parse("tel:" + Uri.encode(clean))
            val action = if (hasPerm(Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL
            startActivity(Intent(action, uri))
        } catch (_: Throwable) {}
    }

    private fun toIntl(number: String): String {
        val c = cleanPhone(number)
        if (c.startsWith("+")) return c.substring(1)
        if (c.startsWith("00")) return c.substring(2)
        val cc = countryCode.replace(Regex("\\D"), "").ifEmpty { "20" }
        return if (c.startsWith("0")) cc + c.substring(1) else cc + c
    }

    private fun openWhatsApp(number: String) {
        val intl = toIntl(number)
        if (intl.isEmpty()) return
        haptic("medium")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$intl")))
        } catch (_: Throwable) {}
    }

    private fun openTelegram(number: String) {
        val intl = toIntl(number)
        if (intl.isEmpty()) return
        haptic("light")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/+$intl")))
        } catch (_: Throwable) {}
    }

    private fun openSms(number: String) {
        val clean = cleanPhone(number)
        if (clean.isEmpty()) return
        haptic("light")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("sms:$clean")))
        } catch (_: Throwable) {}
    }

    private fun copyText(text: String) {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("phone", text))
            haptic("light")
            Toast.makeText(this, tr("Number copied", "تم نسخ الرقم"), Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {}
    }

    private fun saveContactToSystem(name: String, phone: String): Boolean {
        if (!hasPerm(Manifest.permission.WRITE_CONTACTS)) return false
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
                    .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone)
                    .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                    .build()
            )
            contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        } catch (_: Throwable) { false }
    }

    // ==================== FORMATTERS ====================
    private fun fmtDur(sec: Int): String {
        if (sec <= 0) return ""
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val r = sec % 60
        return if (isAr()) {
            val out = when {
                h > 0 -> "$h س" + if (m > 0) " $m د" else ""
                m > 0 -> "$m د" + if (r > 0) " $r ث" else ""
                else -> "$r ث"
            }
            "\u2067$out\u2069"
        } else {
            when {
                h > 0 -> "$h h" + if (m > 0) " $m min" else ""
                m > 0 -> "$m min" + if (r > 0) " $r s" else ""
                else -> "$r s"
            }
        }
    }

    private fun fmtClock(ts: Long): String {
        if (ts <= 0L) return ""
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val pm = h24 >= 12
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return if (isAr()) "\u2067$h12:$m ${if (pm) "م" else "ص"}\u2069" else "$h12:$m ${if (pm) "PM" else "AM"}"
    }

    private fun fmtDayLabel(ts: Long, todayStart: Long, yestStart: Long): String {
        if (ts <= 0L) return tr("Earlier", "سابقًا")
        if (ts >= todayStart) return tr("Today", "اليوم")
        if (ts >= yestStart) return tr("Yesterday", "أمس")
        val loc = if (isAr()) Locale("ar", "EG") else Locale.US
        return SimpleDateFormat(if (isAr()) "d MMM yyyy" else "MMM d, yyyy", loc).format(Date(ts))
    }

    private fun fmtFullDateTime(ts: Long): String {
        val now = Calendar.getInstance()
        now.set(Calendar.HOUR_OF_DAY, 0); now.set(Calendar.MINUTE, 0); now.set(Calendar.SECOND, 0); now.set(Calendar.MILLISECOND, 0)
        val todayStart = now.timeInMillis
        val yestStart = todayStart - 86400000L
        val day = fmtDayLabel(ts, todayStart, yestStart)
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val s = cal.get(Calendar.SECOND).toString().padStart(2, '0')
        val pm = h24 >= 12
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        val tm = if (isAr()) "$h12:$m:$s ${if (pm) "م" else "ص"}" else "$h12:$m:$s ${if (pm) "PM" else "AM"}"
        return "$day  •  $tm"
    }

    private fun roundBg(color: Int, radiusDp: Float, strokeColor: Int = 0, strokeDp: Float = 0f): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dpF(radiusDp)
            if (strokeDp > 0f) setStroke(dpF(strokeDp).roundToInt(), strokeColor)
        }
    }

    inner class VectorIconView(ctx: Context, private val kind: String, private var tint: Int) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val r = RectF()
        private val path = Path()

        fun setTint(c: Int) {
            if (tint == c) return
            tint = c
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val s = min(w, h)
            val ox = (w - s) / 2f
            val oy = (h - s) / 2f
            p.color = tint
            p.strokeWidth = s * 0.085f
            fillP.color = tint

            when (kind) {
                "phone" -> {
                    path.reset()
                    path.moveTo(ox + s * 0.27f, oy + s * 0.16f)
                    path.lineTo(ox + s * 0.38f, oy + s * 0.16f)
                    path.lineTo(ox + s * 0.43f, oy + s * 0.34f)
                    path.lineTo(ox + s * 0.34f, oy + s * 0.42f)
                    path.quadTo(ox + s * 0.42f, oy + s * 0.58f, ox + s * 0.58f, oy + s * 0.66f)
                    path.lineTo(ox + s * 0.66f, oy + s * 0.57f)
                    path.lineTo(ox + s * 0.84f, oy + s * 0.62f)
                    path.lineTo(ox + s * 0.84f, oy + s * 0.74f)
                    path.quadTo(ox + s * 0.84f, oy + s * 0.86f, ox + s * 0.70f, oy + s * 0.84f)
                    path.quadTo(ox + s * 0.24f, oy + s * 0.76f, ox + s * 0.16f, oy + s * 0.30f)
                    path.quadTo(ox + s * 0.14f, oy + s * 0.16f, ox + s * 0.27f, oy + s * 0.16f)
                    canvas.drawPath(path, p)
                }
                "contacts" -> {
                    canvas.drawCircle(ox + s * 0.40f, oy + s * 0.34f, s * 0.14f, p)
                    r.set(ox + s * 0.15f, oy + s * 0.56f, ox + s * 0.65f, oy + s * 0.96f)
                    canvas.drawArc(r, 190f, 160f, false, p)
                    canvas.drawCircle(ox + s * 0.68f, oy + s * 0.38f, s * 0.10f, p)
                    r.set(ox + s * 0.52f, oy + s * 0.58f, ox + s * 0.88f, oy + s * 0.94f)
                    canvas.drawArc(r, 230f, 110f, false, p)
                }
                "stats" -> {
                    canvas.drawLine(ox + s * 0.24f, oy + s * 0.80f, ox + s * 0.24f, oy + s * 0.52f, p)
                    canvas.drawLine(ox + s * 0.50f, oy + s * 0.80f, ox + s * 0.50f, oy + s * 0.22f, p)
                    canvas.drawLine(ox + s * 0.76f, oy + s * 0.80f, ox + s * 0.76f, oy + s * 0.40f, p)
                }
                "copy" -> {
                    r.set(ox + s * 0.34f, oy + s * 0.34f, ox + s * 0.82f, oy + s * 0.82f)
                    canvas.drawRoundRect(r, s * 0.10f, s * 0.10f, p)
                    path.reset()
                    path.moveTo(ox + s * 0.24f, oy + s * 0.64f)
                    path.lineTo(ox + s * 0.20f, oy + s * 0.64f)
                    path.quadTo(ox + s * 0.16f, oy + s * 0.64f, ox + s * 0.16f, oy + s * 0.56f)
                    path.lineTo(ox + s * 0.16f, oy + s * 0.24f)
                    path.quadTo(ox + s * 0.16f, oy + s * 0.16f, ox + s * 0.24f, oy + s * 0.16f)
                    path.lineTo(ox + s * 0.56f, oy + s * 0.16f)
                    path.quadTo(ox + s * 0.64f, oy + s * 0.16f, ox + s * 0.64f, oy + s * 0.22f)
                    canvas.drawPath(path, p)
                }
                "back" -> {
                    path.reset()
                    path.moveTo(ox + s * 0.60f, oy + s * 0.22f)
                    path.lineTo(ox + s * 0.32f, oy + s * 0.50f)
                    path.lineTo(ox + s * 0.60f, oy + s * 0.78f)
                    canvas.drawPath(path, p)
                }
                "dialpad" -> {
                    val rad = s * 0.075f
                    val coords = floatArrayOf(0.28f, 0.50f, 0.72f)
                    for (cy in coords) for (cx in coords) {
                        canvas.drawCircle(ox + s * cx, oy + s * cy, rad, fillP)
                    }
                }
                "moon" -> {
                    path.reset()
                    r.set(ox + s * 0.20f, oy + s * 0.20f, ox + s * 0.80f, oy + s * 0.80f)
                    canvas.drawArc(r, 35f, 235f, false, p)
                    path.moveTo(ox + s * 0.50f, oy + s * 0.20f)
                    path.quadTo(ox + s * 0.42f, oy + s * 0.54f, ox + s * 0.74f, oy + s * 0.67f)
                    canvas.drawPath(path, p)
                }
                "sun" -> {
                    canvas.drawCircle(ox + s * 0.50f, oy + s * 0.50f, s * 0.18f, p)
                    val angles = intArrayOf(0, 45, 90, 135, 180, 225, 270, 315)
                    for (a in angles) {
                        val rad = Math.toRadians(a.toDouble())
                        val x1 = ox + s * (0.50f + 0.28f * Math.cos(rad).toFloat())
                        val y1 = oy + s * (0.50f + 0.28f * Math.sin(rad).toFloat())
                        val x2 = ox + s * (0.50f + 0.38f * Math.cos(rad).toFloat())
                        val y2 = oy + s * (0.50f + 0.38f * Math.sin(rad).toFloat())
                        canvas.drawLine(x1, y1, x2, y2, p)
                    }
                }
                "dots" -> {
                    val rad = s * 0.075f
                    canvas.drawCircle(ox + s * 0.50f, oy + s * 0.24f, rad, fillP)
                    canvas.drawCircle(ox + s * 0.50f, oy + s * 0.50f, rad, fillP)
                    canvas.drawCircle(ox + s * 0.50f, oy + s * 0.76f, rad, fillP)
                }
            }
        }
    }

    // ==================== CUSTOM NATIVE VIEWS (AVATAR, CALL DIR ICON, CHARTS) ====================
    inner class AvatarView(ctx: Context) : View(ctx) {
        private var bitmap: Bitmap? = null
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val clipPath = Path()
        private val rect = RectF()
        private val srcRect = android.graphics.Rect()
        private val dstRect = RectF()

        fun setPhoto(bmp: Bitmap?) {
            if (bitmap === bmp) return
            bitmap = bmp
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val t = th()
            val rad = if (avatarSquircle) w * 0.31f else w * 0.5f
            rect.set(0f, 0f, w, h)
            clipPath.reset()
            clipPath.addRoundRect(rect, rad, rad, Path.Direction.CW)

            val save = canvas.save()
            canvas.clipPath(clipPath)
            val bmp = bitmap
            if (bmp != null && !bmp.isRecycled) {
                val bw = bmp.width.toFloat()
                val bh = bmp.height.toFloat()
                val scale = max(w / bw, h / bh)
                val sw = w / scale
                val sh = h / scale
                val left = ((bw - sw) / 2f).roundToInt().coerceAtLeast(0)
                val top = ((bh - sh) * 0.22f).roundToInt().coerceAtLeast(0) // face-centered
                srcRect.set(left, top, min(bmp.width, (left + sw).roundToInt()), min(bmp.height, (top + sh).roundToInt()))
                dstRect.set(0f, 0f, w, h)
                canvas.drawBitmap(bmp, srcRect, dstRect, bmpPaint)
            } else {
                paint.shader = LinearGradient(0f, 0f, 0f, h, t.avTop, t.avBot, Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.color = t.avFg
                // Sleek iOS-style minimalist person silhouette
                val cx = w * 0.5f
                val headR = w * 0.165f
                val headCy = h * 0.365f
                canvas.drawCircle(cx, headCy, headR, paint)
                val shW = w * 0.31f
                val shTop = h * 0.58f
                val shBot = h * 0.87f
                dstRect.set(cx - shW, shTop, cx + shW, shBot + shW * 0.45f)
                canvas.drawArc(dstRect, 180f, 180f, true, paint)
            }
            canvas.restoreToCount(save)

            borderPaint.color = t.border
            borderPaint.strokeWidth = dpF(1f)
            canvas.drawRoundRect(rect, rad, rad, borderPaint)
        }
    }

    inner class CallDirBadge(ctx: Context) : View(ctx) {
        private var callType = "incoming"
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        fun setCallType(type: String) {
            if (callType == type) return
            callType = type
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val t = th()
            val (bg, fg) = when (callType) {
                "outgoing" -> t.greenSoft to t.green
                "missed" -> t.redSoft to t.red
                "declined" -> t.redSoft to t.amber
                else -> t.accentSoft to t.accent
            }
            bgPaint.color = bg
            canvas.drawCircle(w / 2f, h / 2f, min(w, h) / 2f, bgPaint)

            strokePaint.color = fg
            strokePaint.strokeWidth = dpF(1.9f)
            val m = w * 0.31f
            val n = w * 0.69f
            when (callType) {
                "outgoing" -> {
                    canvas.drawLine(m, n, n, m, strokePaint)
                    canvas.drawLine(w * 0.42f, m, n, m, strokePaint)
                    canvas.drawLine(n, m, n, h * 0.58f, strokePaint)
                }
                "declined" -> {
                    canvas.drawCircle(w / 2f, h / 2f, w * 0.24f, strokePaint)
                    canvas.drawLine(m + 2f, m + 2f, n - 2f, n - 2f, strokePaint)
                }
                else -> {
                    canvas.drawLine(m, m, n, n, strokePaint)
                    canvas.drawLine(n, h * 0.42f, n, n, strokePaint)
                    canvas.drawLine(w * 0.42f, n, n, n, strokePaint)
                }
            }
        }
    }

    inner class DonutChartView(ctx: Context) : View(ctx) {
        var outRatio = 0.5f
        var inRatio = 0.5f
        var centerText = "0"
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT }
        private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
        private val rect = RectF()

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val t = th()
            val stroke = dpF(9.5f)
            arcPaint.strokeWidth = stroke
            rect.set(stroke / 2f, stroke / 2f, w - stroke / 2f, h - stroke / 2f)

            arcPaint.color = t.divider
            canvas.drawArc(rect, 0f, 360f, false, arcPaint)

            val outDeg = outRatio * 360f
            val inDeg = inRatio * 360f
            if (outDeg > 0f) {
                arcPaint.color = t.green
                canvas.drawArc(rect, -90f, outDeg, false, arcPaint)
            }
            if (inDeg > 0f) {
                arcPaint.color = t.accent
                canvas.drawArc(rect, -90f + outDeg, inDeg, false, arcPaint)
            }

            txtPaint.color = t.text
            txtPaint.textSize = dpF(16f)
            val fm = txtPaint.fontMetrics
            canvas.drawText(centerText, w / 2f, h / 2f - (fm.ascent + fm.descent) / 2f, txtPaint)
        }
    }

    inner class MiniBarChartView(ctx: Context) : View(ctx) {
        var values: IntArray = IntArray(24)
        var hotIndex: Int = -1
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()

        override fun onDraw(canvas: Canvas) {
            if (values.isEmpty()) return
            val w = width.toFloat()
            val h = height.toFloat()
            val t = th()
            val maxV = max(1, values.maxOrNull() ?: 1)
            val gap = dpF(3f)
            val barW = (w - gap * (values.size - 1)) / values.size
            for (i in values.indices) {
                val frac = values[i].toFloat() / maxV.toFloat()
                val bh = max(dpF(4f), frac * (h - dpF(6f)))
                val left = i * (barW + gap)
                rect.set(left, h - bh, left + barW, h)
                paint.color = if (i == hotIndex && values[i] > 0) t.accent else t.accentSoft
                canvas.drawRoundRect(rect, dpF(4f), dpF(4f), paint)
            }
        }
    }

    // ==================== SWIPE ROW WRAPPER (120Hz NATIVE TOUCH) ====================
    inner class SwipeRowFrame(ctx: Context) : FrameLayout(ctx) {
        var onSwipeCall: (() -> Unit)? = null
        var onSwipeWa: (() -> Unit)? = null
        var onRowTap: (() -> Unit)? = null
        var swipeEnabled = true

        val bgLayer: FrameLayout = FrameLayout(ctx)
        val fgLayer: LinearLayout = LinearLayout(ctx)
        private val callLbl = TextView(ctx)
        private val waLbl = TextView(ctx)

        private var sx = 0f
        private var sy = 0f
        private var dx = 0f
        private var dragging = false
        private var buzzed = false

        init {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            bgLayer.layoutDirection = View.LAYOUT_DIRECTION_LTR
            bgLayer.alpha = 0f

            callLbl.apply {
                setTextColor(Color.WHITE)
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(22), 0, dp(22), 0)
            }
            waLbl.apply {
                setTextColor(Color.WHITE)
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                setPadding(dp(22), 0, dp(22), 0)
            }
            bgLayer.addView(callLbl, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.START))
            bgLayer.addView(waLbl, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.END))
            addView(bgLayer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

            fgLayer.orientation = LinearLayout.HORIZONTAL
            fgLayer.gravity = Gravity.CENTER_VERTICAL
            fgLayer.setPadding(dp(16), dp(10), dp(16), dp(10))
            addView(fgLayer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        fun updateLabels() {
            callLbl.text = tr("Call", "اتصال")
            waLbl.text = tr("WhatsApp", "واتساب")
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (!swipeEnabled) return false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = ev.x
                    sy = ev.y
                    dx = 0f
                    dragging = false
                    buzzed = false
                    fgLayer.animate().cancel()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = ev.x - sx
                    val my = ev.y - sy
                    if (!dragging) {
                        if (abs(mx) > dpF(14f) && abs(mx) > abs(my) * 1.4f) {
                            dragging = true
                            parent?.requestDisallowInterceptTouchEvent(true)
                        } else if (abs(my) > dpF(12f)) {
                            return false
                        }
                    }
                    if (dragging) {
                        val limit = dpF(130f)
                        dx = mx.coerceIn(-limit, limit)
                        fgLayer.translationX = dx
                        bgLayer.alpha = 1f
                        val t = th()
                        if (dx > 0f) {
                            bgLayer.setBackgroundColor(t.green)
                            callLbl.visibility = View.VISIBLE
                            waLbl.visibility = View.GONE
                        } else {
                            bgLayer.setBackgroundColor(t.wa)
                            callLbl.visibility = View.GONE
                            waLbl.visibility = View.VISIBLE
                        }
                        val thresh = dpF(74f)
                        if (!buzzed && abs(dx) >= thresh) {
                            buzzed = true
                            haptic("medium")
                        } else if (buzzed && abs(dx) < thresh - dpF(12f)) {
                            buzzed = false
                        }
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val wasDrag = dragging
                    val finalDx = dx
                    dragging = false
                    dx = 0f
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (wasDrag) {
                        fgLayer.animate().translationX(0f).setDuration(180L).withEndAction {
                            bgLayer.alpha = 0f
                        }.start()
                        if (ev.actionMasked == MotionEvent.ACTION_UP && abs(finalDx) >= dpF(74f)) {
                            if (finalDx > 0f) onSwipeCall?.invoke() else onSwipeWa?.invoke()
                        }
                        return true
                    } else if (ev.actionMasked == MotionEvent.ACTION_UP) {
                        haptic("light")
                        onRowTap?.invoke()
                        return true
                    }
                }
            }
            return super.onTouchEvent(ev)
        }
    }

    // ==================== BUILD ROOT NATIVE UI ====================
    private fun buildRootUI() {
        val t = th()
        rootFrame = FrameLayout(this).apply {
            setBackgroundColor(t.bg)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }

        phoneView = buildPhoneView()
        contactsView = buildContactsView()
        statsView = buildStatsView()

        contactsView.visibility = View.GONE
        statsView.visibility = View.GONE

        rootFrame.addView(phoneView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        rootFrame.addView(contactsView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        rootFrame.addView(statsView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // Floating Dialpad FAB
        fabDialpad = FrameLayout(this).apply {
            background = roundBg(t.green, 29f)
            elevation = dpF(8f)
            addView(VectorIconView(this@MainActivity, "dialpad", Color.WHITE), FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
            setOnClickListener {
                haptic("light")
                openDialpad()
            }
        }
        val fabLp = FrameLayout.LayoutParams(dp(58), dp(58), Gravity.BOTTOM or Gravity.END).apply {
            marginEnd = dp(18)
            bottomMargin = navBarHeight() + dp(84)
        }
        rootFrame.addView(fabDialpad, fabLp)

        // Floating Bottom Dock
        dockContainer = buildBottomDock()
        val dockLp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(64), Gravity.BOTTOM).apply {
            leftMargin = dp(16)
            rightMargin = dp(16)
            bottomMargin = navBarHeight() + dp(10)
        }
        rootFrame.addView(dockContainer, dockLp)

        setContentView(rootFrame)
    }

    private fun buildHeaderBar(title: String, sub: String? = null, extraRight: View? = null): LinearLayout {
        val t = th()
        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(t.headerBg)
            setPadding(dp(16), statusBarHeight() + dp(8), dp(16), dp(10))
            elevation = dpF(2f)
        }
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tvTitle = TextView(this).apply {
            text = title
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
        }
        titleCol.addView(tvTitle)
        if (sub != null) {
            val tvSub = TextView(this).apply {
                text = sub
                textSize = 12.5f
                setTextColor(t.textSub)
            }
            if (title == tr("Contacts", "جهات الاتصال")) contactsCountTv = tvSub
            if (title == tr("Analytics", "الإحصائيات")) statsSubTv = tvSub
            titleCol.addView(tvSub)
        }
        topRow.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        if (extraRight != null) {
            topRow.addView(extraRight, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(8) })
        }

        val themeBtn = FrameLayout(this).apply {
            background = roundBg(t.surface, 20f, t.border, 1f)
            addView(VectorIconView(this@MainActivity, if (isDark) "sun" else "moon", t.text), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            setOnClickListener {
                haptic("light")
                isDark = !isDark
                prefs.edit().putBoolean("dark", isDark).apply()
                recreateUI()
            }
        }
        topRow.addView(themeBtn, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(8) })

        val menuBtn = FrameLayout(this).apply {
            background = roundBg(t.surface, 20f, t.border, 1f)
            addView(VectorIconView(this@MainActivity, "dots", t.text), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            setOnClickListener {
                haptic("light")
                openSettings()
            }
        }
        topRow.addView(menuBtn, LinearLayout.LayoutParams(dp(40), dp(40)))
        hdr.addView(topRow)
        return hdr
    }

    private fun buildChipsRow(items: List<Pair<String, String>>, selectedKey: String, onSelect: (String) -> Unit): HorizontalScrollView {
        val t = th()
        val hsv = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(2))
        }
        for ((k, lbl) in items) {
            val active = k == selectedKey
            val chip = TextView(this).apply {
                text = lbl
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (active) t.chipActiveText else t.textSub)
                background = roundBg(if (active) t.chipActiveBg else t.chipBg, 18f, if (active) 0 else t.border, if (active) 0f else 1f)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setOnClickListener {
                    haptic("light")
                    onSelect(k)
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            })
        }
        hsv.addView(row)
        return hsv
    }

    private fun buildPhoneView(): LinearLayout {
        val t = th()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val hdr = buildHeaderBar(tr("Phone", "الهاتف"))
        val chips = buildChipsRow(
            listOf(
                "all" to tr("All", "الكل"),
                "missed" to tr("Missed", "فائتة"),
                "outgoing" to tr("Outgoing", "صادرة"),
                "incoming" to tr("Incoming", "واردة")
            ),
            phoneFilter
        ) { k ->
            phoneFilter = k
            recreateUI()
        }
        hdr.addView(chips)
        root.addView(hdr)

        phoneAdapter = PhoneListAdapter()
        phoneListView = ListView(this).apply {
            adapter = phoneAdapter
            divider = null
            dividerHeight = 0
            setBackgroundColor(t.bg)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, dp(4), 0, navBarHeight() + dp(96))
        }
        root.addView(phoneListView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    private fun buildContactsView(): LinearLayout {
        val t = th()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val addBtn = TextView(this).apply {
            text = "+"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.accent)
            gravity = Gravity.CENTER
            background = roundBg(t.surface, 20f, t.border, 1f)
            setOnClickListener {
                haptic("light")
                openAddEditDialog(null, "")
            }
        }
        val hdr = buildHeaderBar(tr("Contacts", "جهات الاتصال"), "${allContacts.size}", addBtn)

        val searchBox = EditText(this).apply {
            hint = tr("Search contacts...", "بحث في جهات الاتصال...")
            setHintTextColor(t.textMuted)
            setTextColor(t.text)
            textSize = 14.5f
            isSingleLine = true
            background = roundBg(t.surface, 16f, t.border, 1f)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setText(contactSearchQuery)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    contactSearchQuery = s?.toString() ?: ""
                    rebuildContactsRows()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        hdr.addView(searchBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(10) })
        root.addView(hdr)

        contactsAdapter = ContactsListAdapter()
        contactsListView = ListView(this).apply {
            adapter = contactsAdapter
            divider = null
            dividerHeight = 0
            setBackgroundColor(t.bg)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, dp(4), 0, navBarHeight() + dp(96))
        }
        root.addView(contactsListView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    private fun buildStatsView(): LinearLayout {
        val t = th()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val hdr = buildHeaderBar(tr("Analytics", "الإحصائيات"), "")
        val chips = buildChipsRow(
            listOf(
                "all" to tr("All Time", "كل الوقت"),
                "1" to tr("Today", "اليوم"),
                "7" to tr("7 Days", "7 أيام"),
                "30" to tr("30 Days", "30 يوم")
            ),
            statsPeriod
        ) { k ->
            statsPeriod = k
            recreateUI()
        }
        hdr.addView(chips)
        root.addView(hdr)

        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            setBackgroundColor(t.bg)
        }
        statsContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), navBarHeight() + dp(96))
        }
        sv.addView(statsContent)
        root.addView(sv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    private fun buildBottomDock(): LinearLayout {
        val t = th()
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = roundBg(t.dockBg, 30f, t.border, 1f)
            elevation = dpF(10f)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val tabs = listOf(
            Triple("phone", "phone", tr("Phone", "الهاتف")),
            Triple("contacts", "contacts", tr("Contacts", "جهات الاتصال")),
            Triple("stats", "stats", tr("Stats", "الإحصائيات"))
        )
        for ((key, icoKind, lbl) in tabs) {
            val active = activeTab == key
            val tint = if (active) t.accent else t.textSub
            val btn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = if (active) roundBg(t.accentSoft, 22f) else null
                setPadding(dp(8), dp(5), dp(8), dp(4))
                setOnClickListener { switchTab(key) }
            }
            val icoView = VectorIconView(this, icoKind, tint)
            val tvLbl = TextView(this).apply {
                text = lbl
                textSize = 11f
                typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(tint)
                gravity = Gravity.CENTER
            }
            btn.addView(icoView, LinearLayout.LayoutParams(dp(22), dp(22)))
            btn.addView(tvLbl, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) })
            dock.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        }
        return dock
    }

    private fun switchTab(tab: String) {
        if (activeTab == tab) return
        haptic("light")
        activeTab = tab
        phoneView.visibility = if (tab == "phone") View.VISIBLE else View.GONE
        contactsView.visibility = if (tab == "contacts") View.VISIBLE else View.GONE
        statsView.visibility = if (tab == "stats") View.VISIBLE else View.GONE
        fabDialpad.visibility = if (tab == "phone") View.VISIBLE else View.GONE

        rootFrame.removeView(dockContainer)
        dockContainer = buildBottomDock()
        val dockLp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(64), Gravity.BOTTOM).apply {
            leftMargin = dp(16); rightMargin = dp(16); bottomMargin = navBarHeight() + dp(10)
        }
        rootFrame.addView(dockContainer, dockLp)
        if (tab == "stats") renderStatsUI()
    }

    private fun recreateUI() {
        buildRootUI()
        applySystemBars()
        phoneView.visibility = if (activeTab == "phone") View.VISIBLE else View.GONE
        contactsView.visibility = if (activeTab == "contacts") View.VISIBLE else View.GONE
        statsView.visibility = if (activeTab == "stats") View.VISIBLE else View.GONE
        fabDialpad.visibility = if (activeTab == "phone") View.VISIBLE else View.GONE
        rebuildPhoneRows()
        rebuildContactsRows()
        if (activeTab == "stats") renderStatsUI()
    }

    // ==================== PHONE LIST ADAPTER (DAY-GROUPED + 120Hz RECYCLED) ====================
    private fun rebuildPhoneRows() {
        val now = Calendar.getInstance()
        now.set(Calendar.HOUR_OF_DAY, 0); now.set(Calendar.MINUTE, 0); now.set(Calendar.SECOND, 0); now.set(Calendar.MILLISECOND, 0)
        val todayStart = now.timeInMillis
        val yestStart = todayStart - 86400000L

        val rows = ArrayList<PhoneRow>()
        var curDayKey = ""
        var dayMap: HashMap<String, PhoneRow>? = null
        val cal = Calendar.getInstance()

        for (c in allCalls) {
            if (phoneFilter != "all" && c.type != phoneFilter) continue
            cal.timeInMillis = c.date
            val dk = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
            if (dk != curDayKey) {
                curDayKey = dk
                dayMap = HashMap()
                rows.add(PhoneRow(true, fmtDayLabel(c.date, todayStart, yestStart)))
            }
            val pk = phoneKey(c.phone).ifEmpty { c.name }
            val existing = dayMap?.get(pk)
            if (existing != null) {
                existing.dayCount++
            } else {
                val r = PhoneRow(false, "", c, 1, fmtClock(c.date))
                dayMap?.put(pk, r)
                rows.add(r)
            }
        }
        phoneAdapter.update(rows)
    }

    inner class PhoneListAdapter : BaseAdapter() {
        private var items: List<PhoneRow> = emptyList()

        fun update(newItems: List<PhoneRow>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getViewTypeCount(): Int = 2
        override fun getItemViewType(position: Int): Int = if (items[position].isHeader) 0 else 1

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val row = items[position]
            val t = th()
            if (row.isHeader) {
                val tv = (convertView as? TextView) ?: TextView(this@MainActivity).apply {
                    textSize = 13.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(dp(20), dp(14), dp(20), dp(6))
                }
                tv.setTextColor(t.textSub)
                tv.text = row.headerLabel
                return tv
            }

            val holder: PhoneVH
            val view: SwipeRowFrame
            if (convertView is SwipeRowFrame && convertView.tag is PhoneVH) {
                view = convertView
                holder = convertView.tag as PhoneVH
            } else {
                view = SwipeRowFrame(this@MainActivity)
                view.layoutParams = android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(74))
                holder = PhoneVH(view)
                view.tag = holder
            }

            val c = row.call!!
            view.fgLayer.setBackgroundColor(t.surface)
            view.updateLabels()
            holder.avatar.setPhoto(getContactPhoto(c.phone))
            holder.nameTv.text = if (row.dayCount > 1) "${c.name} (${row.dayCount})" else c.name
            holder.nameTv.setTextColor(if (c.type == "missed") t.red else t.text)
            holder.simTv.text = c.sim.toString()
            holder.simTv.setTextColor(t.textSub)
            holder.simTv.background = roundBg(t.surfaceAlt, 6f)

            val durStr = fmtDur(c.duration)
            val ringStr = fmtDur(c.ringTime)
            val sub = when {
                durStr.isNotEmpty() -> "${c.phone}  •  $durStr"
                c.type == "missed" && ringStr.isNotEmpty() -> "${c.phone}  •  ${tr("Rang", "رنّت")} $ringStr"
                else -> c.phone
            }
            holder.subTv.text = sub
            holder.subTv.setTextColor(t.textSub)
            holder.timeTv.text = row.timeLabel
            holder.timeTv.setTextColor(t.textMuted)
            holder.dirBadge.setCallType(c.type)
            holder.divider.setBackgroundColor(t.divider)

            view.onSwipeCall = { placeCall(c.phone) }
            view.onSwipeWa = { openWhatsApp(c.phone) }
            view.onRowTap = {
                val pk = phoneKey(c.phone)
                val ct = contactsByKey[pk] ?: ContactItem("p_$pk", c.name, c.phone, false)
                openContactDetail(ct, false)
            }
            return view
        }
    }

    inner class PhoneVH(frame: SwipeRowFrame) {
        val avatar = AvatarView(this@MainActivity)
        val nameTv = TextView(this@MainActivity)
        val simTv = TextView(this@MainActivity)
        val subTv = TextView(this@MainActivity)
        val timeTv = TextView(this@MainActivity)
        val dirBadge = CallDirBadge(this@MainActivity)
        val divider = View(this@MainActivity)

        init {
            frame.fgLayer.addView(avatar, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(13) })

            val mid = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            val topLine = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            nameTv.apply {
                textSize = 15.5f
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            simTv.apply {
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(1), dp(5), dp(1))
            }
            topLine.addView(nameTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            topLine.addView(simTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6) })

            subTv.apply {
                textSize = 13f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            mid.addView(topLine)
            mid.addView(subTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) })
            frame.fgLayer.addView(mid, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val endCol = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
            }
            timeTv.apply {
                textSize = 11.5f
                maxLines = 1
                isSingleLine = true
            }
            endCol.addView(timeTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            endCol.addView(dirBadge, LinearLayout.LayoutParams(dp(22), dp(22)).apply { topMargin = dp(4) })
            frame.fgLayer.addView(endCol, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(12) })

            frame.addView(divider, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(1), Gravity.BOTTOM).apply {
                marginStart = dp(76)
            })
        }
    }

    // ==================== CONTACTS LIST ADAPTER ====================
    private fun rebuildContactsRows() {
        val q = contactSearchQuery.trim().lowercase(Locale.getDefault())
        val filtered = if (q.isEmpty()) allContacts else allContacts.filter {
            it.name.lowercase(Locale.getDefault()).contains(q) || it.phone.contains(q)
        }
        contactsCountTv?.text = if (isAr()) "${allContacts.size} جهة اتصال" else "${allContacts.size} contacts"

        val rows = ArrayList<ContactRow>()
        val favs = filtered.filter { it.starred }
        if (favs.isNotEmpty() && q.isEmpty()) {
            rows.add(ContactRow(true, tr("Favorites", "المفضلة")))
            for (c in favs) rows.add(ContactRow(false, "", c))
        }
        var lastLetter = ""
        for (c in filtered) {
            val ch = c.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
            if (ch != lastLetter) {
                lastLetter = ch
                rows.add(ContactRow(true, ch))
            }
            rows.add(ContactRow(false, "", c))
        }
        contactsAdapter.update(rows)
    }

    inner class ContactsListAdapter : BaseAdapter() {
        private var items: List<ContactRow> = emptyList()

        fun update(newItems: List<ContactRow>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getViewTypeCount(): Int = 2
        override fun getItemViewType(position: Int): Int = if (items[position].isHeader) 0 else 1

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val row = items[position]
            val t = th()
            if (row.isHeader) {
                val tv = (convertView as? TextView) ?: TextView(this@MainActivity).apply {
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(dp(20), dp(12), dp(20), dp(4))
                }
                tv.setTextColor(t.accent)
                tv.text = row.headerLabel
                return tv
            }

            val holder: ContactVH
            val view: SwipeRowFrame
            if (convertView is SwipeRowFrame && convertView.tag is ContactVH) {
                view = convertView
                holder = convertView.tag as ContactVH
            } else {
                view = SwipeRowFrame(this@MainActivity)
                view.layoutParams = android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(72))
                holder = ContactVH(view)
                view.tag = holder
            }

            val c = row.contact!!
            view.fgLayer.setBackgroundColor(t.surface)
            view.updateLabels()
            holder.avatar.setPhoto(getContactPhoto(c.phone))
            holder.nameTv.text = if (c.starred) "${c.name} ★" else c.name
            holder.nameTv.setTextColor(t.text)
            holder.phoneTv.text = c.phone
            holder.phoneTv.setTextColor(t.textSub)
            holder.divider.setBackgroundColor(t.divider)

            view.onSwipeCall = { placeCall(c.phone) }
            view.onSwipeWa = { openWhatsApp(c.phone) }
            view.onRowTap = { openContactDetail(c, false) }
            return view
        }
    }

    inner class ContactVH(frame: SwipeRowFrame) {
        val avatar = AvatarView(this@MainActivity)
        val nameTv = TextView(this@MainActivity)
        val phoneTv = TextView(this@MainActivity)
        val divider = View(this@MainActivity)

        init {
            frame.fgLayer.addView(avatar, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(13) })
            val col = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            nameTv.apply {
                textSize = 15.5f
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            phoneTv.apply {
                textSize = 13f
                maxLines = 1
            }
            col.addView(nameTv)
            col.addView(phoneTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) })
            frame.fgLayer.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            frame.addView(divider, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(1), Gravity.BOTTOM).apply {
                marginStart = dp(76)
            })
        }
    }

    // ==================== NATIVE DIALPAD SHEET (T9 + HOLD DELETE) ====================
    private fun openDialpad(prefill: String? = null) {
        if (prefill != null) dialInput = cleanPhone(prefill)
        closeDialpad()
        val t = th()
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#66000000"))
            elevation = dpF(24f)
            setOnClickListener { closeDialpad() }
        }
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(t.surface, 28f, t.border, 1f)
            setPadding(dp(16), dp(14), dp(16), navBarHeight() + dp(14))
            isClickable = true
        }

        // T9 Results Box (above number display so backspace never shifts)
        val t9Box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        dialT9Box = t9Box
        sheet.addView(t9Box)

        // Number Display + Backspace Row
        val headRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(10))
        }
        val disp = TextView(this).apply {
            text = dialInput
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.START
        }
        dialDisplayTv = disp
        headRow.addView(disp, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val backBtn = TextView(this).apply {
            text = "⌫"
            textSize = 22f
            setTextColor(t.textSub)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        var holdRun: Runnable? = null
        val stopHold = { holdRun?.let { mainHandler.removeCallbacks(it) }; holdRun = null }
        backBtn.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (dialInput.isNotEmpty()) {
                        haptic("light")
                        dialInput = dialInput.dropLast(1)
                        refreshDialpadUI()
                    }
                    val repeat = object : Runnable {
                        override fun run() {
                            if (dialInput.isEmpty()) return
                            haptic("light")
                            dialInput = dialInput.dropLast(1)
                            refreshDialpadUI()
                            mainHandler.postDelayed(this, 60L)
                        }
                    }
                    holdRun = repeat
                    mainHandler.postDelayed(repeat, 320L)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    stopHold()
                    true
                }
                else -> false
            }
        }
        headRow.addView(backBtn)
        sheet.addView(headRow)

        // 3x4 Keypad Grid
        val keys = arrayOf(
            arrayOf("1" to "", "2" to "ABC", "3" to "DEF"),
            arrayOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            arrayOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
            arrayOf("*" to "", "0" to "+", "#" to "")
        )
        for (rowKeys in keys) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for ((digit, sub) in rowKeys) {
                val btn = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = roundBg(t.surfaceAlt, 18f)
                    setOnClickListener {
                        haptic("tap")
                        dialInput += digit
                        refreshDialpadUI()
                    }
                    if (digit == "0") {
                        setOnLongClickListener {
                            haptic("medium")
                            dialInput += "+"
                            refreshDialpadUI()
                            true
                        }
                    }
                }
                val dTv = TextView(this).apply {
                    text = digit
                    textSize = 24f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.text)
                }
                val sTv = TextView(this).apply {
                    text = sub
                    textSize = 10f
                    setTextColor(t.textMuted)
                }
                btn.addView(dTv)
                if (sub.isNotEmpty()) btn.addView(sTv)
                row.addView(btn, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                    setMargins(dp(5), dp(5), dp(5), dp(5))
                })
            }
            sheet.addView(row)
        }

        // Bottom Actions Row: Paste | Add | Call | WhatsApp
        val actRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }
        fun smallAct(lbl: String, bg: Int, fg: Int, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = lbl
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
                gravity = Gravity.CENTER
                background = roundBg(bg, 22f)
                setOnClickListener { haptic("light"); onClick() }
            }
        }
        actRow.addView(smallAct(tr("Paste", "لصق"), t.surfaceAlt, t.text) {
            try {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
                val cleaned = cleanPhone(clip)
                if (cleaned.isNotEmpty()) {
                    dialInput = cleaned
                    refreshDialpadUI()
                }
            } catch (_: Throwable) {}
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(10) })

        actRow.addView(smallAct("+", t.surfaceAlt, t.accent) {
            if (dialInput.isNotEmpty()) {
                val n = dialInput
                closeDialpad()
                openAddEditDialog(null, n)
            }
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) })

        actRow.addView(smallAct(tr("Call", "اتصال"), t.green, Color.WHITE) {
            if (dialInput.isNotEmpty()) {
                val n = dialInput
                closeDialpad()
                placeCall(n)
            } else if (allCalls.isNotEmpty()) {
                dialInput = allCalls[0].phone
                refreshDialpadUI()
            }
        }, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(12) })

        actRow.addView(smallAct("WA", t.wa, Color.WHITE) {
            if (dialInput.isNotEmpty()) openWhatsApp(dialInput)
        }, LinearLayout.LayoutParams(dp(52), dp(48)))

        sheet.addView(actRow)
        overlay.addView(sheet, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        dialpadOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        refreshDialpadUI()
    }

    private fun refreshDialpadUI() {
        dialDisplayTv?.text = dialInput
        val box = dialT9Box ?: return
        box.removeAllViews()
        val q = dialInput.replace(Regex("[^\\d]"), "")
        if (q.length < 2) return
        val hits = allContacts.filter { it.phone.contains(q) || toT9(it.name).contains(q) }.take(3)
        val t = th()
        for (c in hits) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundBg(t.surfaceAlt, 14f)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    closeDialpad()
                    placeCall(c.phone)
                }
            }
            val nTv = TextView(this).apply {
                text = c.name
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.text)
            }
            val pTv = TextView(this).apply {
                text = c.phone
                textSize = 12.5f
                setTextColor(t.accent)
            }
            row.addView(nTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(pTv)
            box.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })
        }
    }

    private fun toT9(name: String): String {
        val sb = StringBuilder()
        for (ch in name.lowercase(Locale.US)) {
            sb.append(when (ch) {
                'a','b','c' -> '2'; 'd','e','f' -> '3'; 'g','h','i' -> '4'
                'j','k','l' -> '5'; 'm','n','o' -> '6'; 'p','q','r','s' -> '7'
                't','u','v' -> '8'; 'w','x','y','z' -> '9'; else -> ch
            })
        }
        return sb.toString()
    }

    private fun closeDialpad() {
        dialpadOverlay?.let { rootFrame.removeView(it) }
        dialpadOverlay = null
        dialDisplayTv = null
        dialT9Box = null
    }

    // ==================== NATIVE CONTACT DETAIL SCREEN ====================
    private fun openContactDetail(contact: ContactItem, keepScroll: Boolean) {
        detailContact = contact
        if (!keepScroll) detailLogsShown = 25
        detailOverlay?.let { rootFrame.removeView(it) }

        val t = th()
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(t.bg)
            elevation = dpF(24f)
            isClickable = true
        }
        val sv = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, navBarHeight() + dp(32))
        }

        // Hero Header
        val hero = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(t.heroTop, t.heroBot))
        }
        val photo = getContactPhoto(contact.phone)
        if (photo != null) {
            val iv = ImageView(this).apply {
                setImageBitmap(photo)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            hero.addView(iv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            val scrim = View(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#44000000"), Color.parseColor("#11000000"), Color.parseColor("#CC000000")))
            }
            hero.addView(scrim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        } else {
            val av = AvatarView(this)
            hero.addView(av, FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER).apply { bottomMargin = dp(16) })
        }

        // Top Bar inside Hero
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), statusBarHeight() + dp(10), dp(16), 0)
        }
        fun heroBtn(lbl: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = lbl
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = roundBg(Color.parseColor("#55000000"), 20f)
                setOnClickListener { haptic("light"); onClick() }
            }
        }
        fun heroIconBtn(kind: String, onClick: () -> Unit): FrameLayout {
            return FrameLayout(this).apply {
                background = roundBg(Color.parseColor("#55000000"), 20f)
                addView(VectorIconView(this@MainActivity, kind, Color.WHITE), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
                setOnClickListener { haptic("light"); onClick() }
            }
        }
        topBar.addView(heroIconBtn("back") { closeContactDetail() }, LinearLayout.LayoutParams(dp(40), dp(40)))
        topBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(heroBtn(tr("Edit", "تعديل")) { openAddEditDialog(contact, contact.phone) }, LinearLayout.LayoutParams(dp(74), dp(38)).apply { marginEnd = dp(8) })
        topBar.addView(heroIconBtn("copy") { copyText(contact.phone) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        hero.addView(topBar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))

        // Name + Phone at bottom of Hero
        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(18))
        }
        infoCol.addView(TextView(this).apply {
            text = contact.name
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        infoCol.addView(TextView(this).apply {
            text = contact.phone
            textSize = 15f
            setTextColor(Color.parseColor("#CCFFFFFF"))
        })
        hero.addView(infoCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        col.addView(hero, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(250)))

        // 4 Quick Action Buttons
        val actGrid = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(14), dp(16), dp(10))
        }
        val acts = listOf(
            Triple(tr("Call", "اتصال"), t.green) { placeCall(contact.phone) },
            Triple(tr("WhatsApp", "واتساب"), t.wa) { openWhatsApp(contact.phone) },
            Triple(tr("Telegram", "تيليجرام"), Color.parseColor("#2AABEE")) { openTelegram(contact.phone) },
            Triple(tr("SMS", "رسالة"), Color.parseColor("#5856D6")) { openSms(contact.phone) }
        )
        for ((lbl, clr, fn) in acts) {
            val btn = TextView(this).apply {
                text = lbl
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = roundBg(clr, 16f)
                setPadding(dp(6), dp(12), dp(6), dp(12))
                setOnClickListener { fn() }
            }
            actGrid.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(4), 0, dp(4), 0)
            })
        }
        col.addView(actGrid)

        // Insights & Per-Contact Call History
        val pk = phoneKey(contact.phone)
        val logs = allCalls.filter { pk.isNotEmpty() && phoneKey(it.phone) == pk }
        val totalSec = logs.sumOf { it.duration }
        val missedCnt = logs.count { it.type == "missed" }

        val insCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBg(t.surface, 20f, t.border, 1f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        fun insCell(v: String, l: String, clr: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(TextView(this@MainActivity).apply {
                    text = v; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(clr)
                })
                addView(TextView(this@MainActivity).apply {
                    text = l; textSize = 11.5f; setTextColor(t.textSub)
                })
            }
        }
        insCard.addView(insCell(logs.size.toString(), tr("Calls", "المكالمات"), t.text), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        insCard.addView(insCell(if (totalSec > 0) fmtDur(totalSec) else "0", tr("Talk Time", "مدة المكالمات"), t.accent), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        insCard.addView(insCell(missedCnt.toString(), tr("Missed", "فائتة"), t.red), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(insCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(16), dp(4), dp(16), dp(12))
        })

        // Call Logs Card
        val logsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(t.surface, 20f, t.border, 1f)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        logsCard.addView(TextView(this).apply {
            text = "${tr("CALL LOGS", "سجل المكالمات")} (${logs.size})"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.textSub)
            setPadding(0, 0, 0, dp(10))
        })
        if (logs.isEmpty()) {
            logsCard.addView(TextView(this).apply {
                text = tr("No recent calls.", "لا توجد مكالمات حديثة.")
                textSize = 13.5f
                setTextColor(t.textSub)
            })
        } else {
            val slice = logs.take(detailLogsShown)
            for (c in slice) {
                val itemRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(9), 0, dp(9))
                }
                val ico = CallDirBadge(this).apply { setCallType(c.type) }
                itemRow.addView(ico, LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(12) })

                val txtCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val typeLbl = when (c.type) {
                    "outgoing" -> tr("Outgoing", "صادرة")
                    "incoming" -> tr("Incoming", "واردة")
                    "declined" -> tr("Declined", "مرفوضة")
                    else -> tr("Missed", "فائتة")
                }
                val durTxt = fmtDur(c.duration)
                val ringTxt = fmtDur(c.ringTime)
                val line1 = when {
                    c.type == "missed" && ringTxt.isNotEmpty() -> "$typeLbl (${tr("Rang for", "رنّت")} $ringTxt)"
                    durTxt.isNotEmpty() -> "$typeLbl  •  $durTxt"
                    c.type == "outgoing" || c.type == "declined" -> "$typeLbl (${tr("Not connected", "لم يتم الاتصال")})"
                    else -> typeLbl
                }
                txtCol.addView(TextView(this).apply {
                    text = line1
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(if (c.type == "missed") t.red else t.text)
                })
                txtCol.addView(TextView(this).apply {
                    text = fmtFullDateTime(c.date)
                    textSize = 12f
                    setTextColor(t.textSub)
                })
                itemRow.addView(txtCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                val recUri = c.recUri
                if (recUri != null) {
                    val isPlaying = playingRecUri == recUri && (mediaPlayer?.isPlaying == true)
                    val playBtn = TextView(this).apply {
                        text = if (isPlaying) "■" else "▶"
                        textSize = 13f
                        setTextColor(t.accent)
                        gravity = Gravity.CENTER
                        background = roundBg(t.accentSoft, 14f)
                        setPadding(dp(12), dp(6), dp(12), dp(6))
                        setOnClickListener {
                            haptic("light")
                            togglePlayRec(recUri)
                            openContactDetail(contact, true)
                        }
                    }
                    itemRow.addView(playBtn)
                }
                logsCard.addView(itemRow)
                logsCard.addView(View(this).apply { setBackgroundColor(t.divider) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
            }
            if (logs.size > detailLogsShown) {
                val rem = logs.size - detailLogsShown
                val moreBtn = TextView(this).apply {
                    text = if (isAr()) "عرض المزيد (متبقي $rem)" else "Show more ($rem left)"
                    textSize = 13.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.accent)
                    gravity = Gravity.CENTER
                    background = roundBg(t.accentSoft, 14f)
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    setOnClickListener {
                        haptic("light")
                        detailLogsShown += 30
                        openContactDetail(contact, true)
                    }
                }
                logsCard.addView(moreBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
            }
        }
        col.addView(logsCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(16), 0, dp(16), dp(16))
        })

        sv.addView(col)
        overlay.addView(sv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        detailOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun closeContactDetail() {
        stopAudio()
        detailOverlay?.let { rootFrame.removeView(it) }
        detailOverlay = null
        detailContact = null
    }

    private fun togglePlayRec(uriStr: String) {
        if (playingRecUri == uriStr && mediaPlayer?.isPlaying == true) {
            stopAudio()
            return
        }
        stopAudio()
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(this@MainActivity, Uri.parse(uriStr))
                prepare()
                start()
                setOnCompletionListener {
                    playingRecUri = null
                    detailContact?.let { openContactDetail(it, true) }
                }
            }
            playingRecUri = uriStr
        } catch (_: Throwable) {
            Toast.makeText(this, tr("Cannot play recording", "تعذر تشغيل التسجيل"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopAudio() {
        try { mediaPlayer?.stop(); mediaPlayer?.release() } catch (_: Throwable) {}
        mediaPlayer = null
        playingRecUri = null
    }

    // ==================== ADD / EDIT CONTACT & PHOTO PICKER ====================
    private fun openAddEditDialog(contact: ContactItem?, prefillPhone: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(6))
        }
        val nameEt = EditText(this).apply {
            hint = tr("Name", "الاسم")
            setText(contact?.name ?: "")
        }
        val phoneEt = EditText(this).apply {
            hint = tr("Phone Number", "رقم الهاتف")
            inputType = InputType.TYPE_CLASS_PHONE
            setText(contact?.phone ?: prefillPhone)
        }
        box.addView(nameEt)
        box.addView(phoneEt)

        val curPhone = contact?.phone ?: prefillPhone
        val pk = phoneKey(curPhone)
        val hasPhoto = pk.isNotEmpty() && getContactPhoto(curPhone) != null

        val photoBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        val t = th()
        val pickBtn = TextView(this).apply {
            text = tr("Choose Photo", "اختيار صورة")
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.accent)
            background = roundBg(t.accentSoft, 12f)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener {
                val targetPk = phoneKey(phoneEt.text.toString()).ifEmpty { pk }
                if (targetPk.isEmpty()) return@setOnClickListener
                photoPickTargetKey = targetPk
                photoPickCallback = { detailContact?.let { openContactDetail(it, true) } }
                val i = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                try { startActivityForResult(i, PHOTO_PICK_REQ) } catch (_: Throwable) {}
            }
        }
        photoBtnRow.addView(pickBtn)

        if (hasPhoto) {
            val remBtn = TextView(this).apply {
                text = tr("Remove Photo", "حذف الصورة")
                textSize = 13.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.red)
                background = roundBg(t.redSoft, 12f)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener {
                    removeContactPhoto(curPhone)
                    phoneAdapter.notifyDataSetChanged()
                    contactsAdapter.notifyDataSetChanged()
                    detailContact?.let { openContactDetail(it, true) }
                    Toast.makeText(this@MainActivity, tr("Photo removed", "تم حذف الصورة"), Toast.LENGTH_SHORT).show()
                }
            }
            photoBtnRow.addView(remBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(10) })
        }
        box.addView(photoBtnRow)

        AlertDialog.Builder(this)
            .setTitle(if (contact == null) tr("New Contact", "جهة اتصال جديدة") else tr("Edit Contact", "تعديل جهة الاتصال"))
            .setView(box)
            .setPositiveButton(tr("Save", "حفظ")) { _, _ ->
                val n = nameEt.text.toString().trim()
                val p = cleanPhone(phoneEt.text.toString())
                if (p.isEmpty()) return@setPositiveButton
                haptic("confirm")
                val finalName = n.ifEmpty { p }
                if (contact == null) {
                    ioExec.execute {
                        saveContactToSystem(finalName, p)
                        loadAllDataAsync()
                    }
                } else {
                    contact.name = finalName
                    contact.phone = p
                    phoneAdapter.notifyDataSetChanged()
                    contactsAdapter.notifyDataSetChanged()
                    detailContact?.let { openContactDetail(it, true) }
                }
                Toast.makeText(this, tr("Saved", "تم الحفظ"), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(tr("Cancel", "إلغاء"), null)
            .show()
    }

    // ==================== NATIVE ANALYTICS DASHBOARD (CALLS >= 1s ONLY) ====================
    private fun renderStatsUI() {
        val t = th()
        statsContent.removeAllViews()

        val now = Calendar.getInstance()
        now.set(Calendar.HOUR_OF_DAY, 0); now.set(Calendar.MINUTE, 0); now.set(Calendar.SECOND, 0); now.set(Calendar.MILLISECOND, 0)
        val todayStart = now.timeInMillis
        val cutoff = if (statsPeriod == "all") 0L else todayStart - (max(1, statsPeriod.toIntOrNull() ?: 1) - 1) * 86400000L

        val allPeriod = if (cutoff > 0L) allCalls.filter { it.date >= cutoff } else allCalls
        val list = allPeriod.filter { it.duration >= 1 } // Strictly >= 1 second!

        statsSubTv?.text = if (isAr()) "تم تحليل ${list.size} مكالمة مكتملة" else "${list.size} answered calls analyzed"

        var totalSec = 0
        var outC = 0
        var inC = 0
        var recC = 0
        var longest: CallItem? = null
        var minTs = Long.MAX_VALUE
        var maxTs = 0L
        val byPerson = HashMap<String, Triple<String, String, IntArray>>() // name, phone, [sec, calls]
        val byDay = HashMap<String, Pair<Int, Long>>() // count, ts
        val hours = IntArray(24)
        val weekdays = IntArray(7)
        val cal = Calendar.getInstance()

        for (c in list) {
            totalSec += c.duration
            if (c.type == "outgoing") outC++ else inC++
            if (c.recUri != null) recC++
            if (longest == null || c.duration > longest.duration) longest = c
            if (c.date > 0L) {
                if (c.date < minTs) minTs = c.date
                if (c.date > maxTs) maxTs = c.date
                cal.timeInMillis = c.date
                hours[cal.get(Calendar.HOUR_OF_DAY)]++
                weekdays[cal.get(Calendar.DAY_OF_WEEK) - 1]++
                val dk = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
                val cur = byDay[dk]
                byDay[dk] = Pair((cur?.first ?: 0) + 1, c.date)
            }
            val pk = phoneKey(c.phone).ifEmpty { c.name }
            val pEntry = byPerson.getOrPut(pk) { Triple(c.name, c.phone, intArrayOf(0, 0)) }
            pEntry.third[0] += c.duration
            pEntry.third[1]++
        }

        val spanDays = if (statsPeriod == "all") {
            if (minTs < Long.MAX_VALUE && maxTs >= minTs) max(1, ((maxTs - minTs) / 86400000L).toInt() + 1) else 1
        } else max(1, statsPeriod.toIntOrNull() ?: 1)

        val avgCall = if (list.isNotEmpty()) totalSec / list.size else 0
        val avgDay = totalSec / spanDays
        val rate = if (allPeriod.isNotEmpty()) ((list.size * 100f) / allPeriod.size).roundToInt() else 0

        fun makeCard(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(t.surface, 22f, t.border, 1f)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        // 1. Hero Talk Time Card
        val heroCard = makeCard()
        heroCard.addView(TextView(this).apply {
            text = tr("Total Talk Time", "إجمالي وقت المكالمات"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub)
        })
        heroCard.addView(TextView(this).apply {
            text = fmtDur(totalSec).ifEmpty { "0" }; textSize = 30f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
            setPadding(0, dp(4), 0, dp(6))
        })
        val equivTxt = fmtTalkEquiv(totalSec)
        heroCard.addView(TextView(this).apply {
            text = equivTxt; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
            background = roundBg(t.accentSoft, 14f)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

        val subGrid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun subCol(v: String, l: String): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply { text = v; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
            addView(TextView(this@MainActivity).apply { text = l; textSize = 11f; setTextColor(t.textSub) })
        }
        subGrid.addView(subCol(fmtDur(avgCall).ifEmpty { "0" }, tr("Avg Call", "متوسط المكالمة")), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        subGrid.addView(subCol(fmtDur(avgDay).ifEmpty { "0" }, tr("Daily Avg", "المتوسط اليومي")), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        subGrid.addView(subCol("${byDay.size}", tr("Active Days", "أيام النشاط")), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        heroCard.addView(subGrid)
        statsContent.addView(heroCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

        // 2. KPI 2x2 Grid
        fun kpiPair(v1: String, l1: String, s1: String, c1: Int, v2: String, l2: String, s2: String, c2: Int, onClick1: (() -> Unit)? = null) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val card1 = makeCard().apply {
                addView(TextView(this@MainActivity).apply { text = v1; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(c1) })
                addView(TextView(this@MainActivity).apply { text = l1; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub) })
                if (s1.isNotEmpty()) addView(TextView(this@MainActivity).apply { text = s1; textSize = 11.5f; setTextColor(t.textMuted); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                if (onClick1 != null) setOnClickListener { haptic("light"); onClick1() }
            }
            val card2 = makeCard().apply {
                addView(TextView(this@MainActivity).apply { text = v2; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(c2) })
                addView(TextView(this@MainActivity).apply { text = l2; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub) })
                if (s2.isNotEmpty()) addView(TextView(this@MainActivity).apply { text = s2; textSize = 11.5f; setTextColor(t.textMuted); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            }
            row.addView(card1, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
            row.addView(card2, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(6) })
            statsContent.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })
        }

        kpiPair(
            list.size.toString(), tr("Answered Calls", "المكالمات المكتملة"), tr("${allPeriod.size} attempts", "من ${allPeriod.size} محاولة"), t.text,
            "$rate%", tr("Answer Rate", "نسبة الرد"), "${list.size} / ${allPeriod.size}", t.green
        )

        val bestLongest = longest
        val busiest = byDay.values.maxByOrNull { it.first }
        val busiestDate = if (busiest != null) SimpleDateFormat(if (isAr()) "d MMM" else "MMM d", if (isAr()) Locale("ar", "EG") else Locale.US).format(Date(busiest.second)) else "-"
        kpiPair(
            if (bestLongest != null) fmtDur(bestLongest.duration) else "0", tr("Longest Call", "أطول مكالمة"), bestLongest?.name ?: "-", t.accent,
            if (busiest != null) "${busiest.first}" else "0", tr("Busiest Day", "أكثر يوم مزدحم"), busiestDate, t.green,
            onClick1 = if (bestLongest != null) {
                {
                    val pk = phoneKey(bestLongest.phone)
                    openContactDetail(contactsByKey[pk] ?: ContactItem("p_$pk", bestLongest.name, bestLongest.phone, false), false)
                }
            } else null
        )

        // 3. Call Breakdown Donut
        val donutCard = makeCard()
        donutCard.addView(TextView(this).apply {
            text = tr("CALL BREAKDOWN", "توزيع المكالمات"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub)
            setPadding(0, 0, 0, dp(12))
        })
        val dRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val tot = max(1, list.size).toFloat()
        val donut = DonutChartView(this).apply {
            outRatio = outC / tot
            inRatio = inC / tot
            centerText = list.size.toString()
        }
        dRow.addView(donut, LinearLayout.LayoutParams(dp(92), dp(92)).apply { marginEnd = dp(18) })
        val leg = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        leg.addView(TextView(this).apply {
            text = "●  ${tr("Outgoing", "صادرة")}: $outC (${((outC / tot) * 100).roundToInt()}%)"
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.green)
        })
        leg.addView(TextView(this).apply {
            text = "●  ${tr("Incoming", "واردة")}: $inC (${((inC / tot) * 100).roundToInt()}%)"
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
            setPadding(0, dp(8), 0, dp(8))
        })
        leg.addView(TextView(this).apply {
            text = "●  ${tr("Recorded", "مسجّلة")}: $recC  •  ${tr("Unique", "أشخاص")}: ${byPerson.size}"
            textSize = 13f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub)
        })
        dRow.addView(leg, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        donutCard.addView(dRow)
        statsContent.addView(donutCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

        // 4. Top 5 People
        val topCard = makeCard()
        val topHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topHdr.addView(TextView(this).apply {
            text = tr("TOP 5 PEOPLE", "أكثر 5 أشخاص"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val toggleBtn = TextView(this).apply {
            text = if (topMode == "time") tr("By Time ⇄", "بالوقت ⇄") else tr("By Calls ⇄", "بالمكالمات ⇄")
            textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
            background = roundBg(t.accentSoft, 10f)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            setOnClickListener {
                haptic("light")
                topMode = if (topMode == "time") "calls" else "time"
                renderStatsUI()
            }
        }
        topHdr.addView(toggleBtn)
        topCard.addView(topHdr, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

        val sortedPeople = byPerson.values.sortedByDescending { if (topMode == "time") it.third[0] else it.third[1] }.take(5)
        val maxP = max(1, sortedPeople.firstOrNull()?.let { if (topMode == "time") it.third[0] else it.third[1] } ?: 1)
        for ((idx, p) in sortedPeople.withIndex()) {
            val v = if (topMode == "time") p.third[0] else p.third[1]
            val valStr = if (topMode == "time") fmtDur(v) else "$v"
            val pRow = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                setOnClickListener {
                    haptic("light")
                    val pk = phoneKey(p.second)
                    openContactDetail(contactsByKey[pk] ?: ContactItem("p_$pk", p.first, p.second, false), false)
                }
            }
            val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(TextView(this).apply {
                text = "${idx + 1}. ${p.first}"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            head.addView(TextView(this).apply {
                text = valStr; textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
            })
            pRow.addView(head)

            val track = FrameLayout(this).apply { background = roundBg(t.divider, 4f) }
            val pct = max(0.06f, v.toFloat() / maxP.toFloat())
            val fill = View(this).apply { background = roundBg(t.accent, 4f) }
            track.addView(fill, FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT))
            track.post {
                fill.layoutParams = FrameLayout.LayoutParams((track.width * pct).roundToInt(), FrameLayout.LayoutParams.MATCH_PARENT)
            }
            pRow.addView(track, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(7)).apply { topMargin = dp(5) })
            topCard.addView(pRow)
        }
        statsContent.addView(topCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

        // 5. Peak Activity 24h Chart
        val peakCard = makeCard()
        val maxH = hours.maxOrNull() ?: 0
        val bestHr = if (maxH > 0) hours.indexOf(maxH) else -1
        val hrTxt = if (bestHr >= 0) {
            val h12 = if (bestHr % 12 == 0) 12 else bestHr % 12
            if (isAr()) "الذروة: $h12 ${if (bestHr >= 12) "م" else "ص"}" else "Peak: $h12${if (bestHr >= 12) "PM" else "AM"}"
        } else ""
        val pkHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pkHdr.addView(TextView(this).apply {
            text = tr("PEAK ACTIVITY", "ذروة النشاط"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        pkHdr.addView(TextView(this).apply { text = hrTxt; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent) })
        peakCard.addView(pkHdr, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

        val chart = MiniBarChartView(this).apply { values = hours; hotIndex = bestHr }
        peakCard.addView(chart, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(72)))
        val axis = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, 0) }
        val axisLbls = if (isAr()) arrayOf("12 ص", "6 ص", "12 م", "6 م", "11 م") else arrayOf("12A", "6A", "12P", "6P", "11P")
        for (al in axisLbls) {
            axis.addView(TextView(this).apply { text = al; textSize = 11f; setTextColor(t.textMuted); gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        peakCard.addView(axis)
        statsContent.addView(peakCard)
    }

    private fun fmtTalkEquiv(totalSec: Int): String {
        if (totalSec < 60) return tr("Under 1 minute", "أقل من دقيقة")
        val fullDays = totalSec / 86400
        val remH = (totalSec % 86400) / 3600
        if (fullDays >= 1) {
            val dec = String.format(Locale.US, "%.1f", totalSec / 86400.0)
            return if (isAr()) {
                val dTxt = when {
                    fullDays == 1 -> "يوم"
                    fullDays == 2 -> "يومين"
                    fullDays <= 10 -> "$fullDays أيام"
                    else -> "$fullDays يوم"
                }
                val hTxt = if (remH > 0) " و $remH س" else ""
                "تعادل $dTxt$hTxt متواصل ($dec يوم)"
            } else {
                "Equals $fullDays ${if (fullDays == 1) "day" else "days"}${if (remH > 0) ", $remH h" else ""} nonstop ($dec d)"
            }
        }
        if (totalSec >= 3600) {
            val pct = max(1, ((totalSec * 100f) / 86400f).roundToInt())
            return if (isAr()) "تعادل $pct% من يوم كامل (24 ساعة)" else "Equals $pct% of a full 24h day"
        }
        val m = totalSec / 60
        return if (isAr()) "حوالي $m دقيقة مكالمات" else "About $m minutes of talk time"
    }

    // ==================== SETTINGS OVERLAY ====================
    private fun openSettings() {
        closeSettings()
        val t = th()
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#66000000"))
            elevation = dpF(24f)
            setOnClickListener { closeSettings() }
        }
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(t.surface, 26f, t.border, 1f)
            setPadding(dp(20), dp(18), dp(20), navBarHeight() + dp(20))
            isClickable = true
        }
        sheet.addView(TextView(this).apply {
            text = tr("Settings", "الإعدادات"); textSize = 20f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text)
            setPadding(0, 0, 0, dp(14))
        })

        fun settingBtn(title: String, value: String, onClick: () -> Unit) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundBg(t.surfaceAlt, 16f)
                setPadding(dp(14), dp(14), dp(14), dp(14))
                setOnClickListener { haptic("light"); onClick() }
            }
            row.addView(TextView(this).apply { text = title; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(TextView(this).apply { text = value; textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent) })
            sheet.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
        }

        val langLbl = when (langMode) { "ar" -> "العربية"; "en" -> "English"; else -> tr("Auto", "تلقائي") }
        settingBtn(tr("Language", "اللغة"), langLbl) {
            langMode = when (langMode) { "auto" -> "ar"; "ar" -> "en"; else -> "auto" }
            prefs.edit().putString("lang", langMode).apply()
            closeSettings()
            recreateUI()
        }
        settingBtn(tr("Dark Mode", "الوضع الليلي"), if (isDark) tr("On", "مفعّل") else tr("Off", "متوقف")) {
            isDark = !isDark
            prefs.edit().putBoolean("dark", isDark).apply()
            closeSettings()
            recreateUI()
        }
        settingBtn(tr("Avatar Shape", "شكل الصور"), if (avatarSquircle) tr("Squircle", "مربع دائري") else tr("Circle", "دائرة")) {
            avatarSquircle = !avatarSquircle
            prefs.edit().putBoolean("squircle", avatarSquircle).apply()
            closeSettings()
            recreateUI()
        }

        overlay.addView(sheet, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        settingsOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun closeSettings() {
        settingsOverlay?.let { rootFrame.removeView(it) }
        settingsOverlay = null
    }
}