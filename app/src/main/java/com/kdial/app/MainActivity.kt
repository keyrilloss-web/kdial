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
import android.graphics.Outline
import android.view.ViewOutlineProvider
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
import android.view.animation.OvershootInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.SeekBar
import android.media.PlaybackParams
import android.graphics.drawable.LayerDrawable
import android.app.role.RoleManager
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
        val parsedTs: Long,
        val modTs: Long,
        val addTs: Long,
        val durMs: Long,
        val normDigits: String
    ) {
        val date: Long get() = if (parsedTs > 0L) parsedTs else modTs
    }

    data class PhoneRow(
        val isHeader: Boolean,
        val headerLabel: String = "",
        val call: CallItem? = null,
        var dayCount: Int = 1,
        val timeLabel: String = "",
        val subLabel: String = ""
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
        bg = Color.parseColor("#F3F6FA"),
        surface = Color.parseColor("#EBFDFEFF"),
        surfaceAlt = Color.parseColor("#E9EFF7"),
        headerBg = Color.parseColor("#D9F4F7FC"),
        dockBg = Color.parseColor("#DBFFFFFF"),
        border = Color.parseColor("#120F172A"),
        divider = Color.parseColor("#0D0F172A"),
        text = Color.parseColor("#111827"),
        textSub = Color.parseColor("#64748B"),
        textMuted = Color.parseColor("#94A3B8"),
        accent = Color.parseColor("#1D6FE8"),
        accentSoft = Color.parseColor("#171D6FE8"),
        green = Color.parseColor("#1E9E5A"),
        greenSoft = Color.parseColor("#181E9E5A"),
        red = Color.parseColor("#D64545"),
        redSoft = Color.parseColor("#18D64545"),
        amber = Color.parseColor("#D99026"),
        wa = Color.parseColor("#22B55A"),
        chipBg = Color.parseColor("#E6FFFFFF"),
        chipActiveBg = Color.parseColor("#182234"),
        chipActiveText = Color.parseColor("#FFFFFF"),
        avTop = Color.parseColor("#E8EEF6"),
        avBot = Color.parseColor("#DCE4F0"),
        avFg = Color.parseColor("#7D8EA6"),
        heroTop = Color.parseColor("#28374D"),
        heroBot = Color.parseColor("#141C2B")
    )

    private val darkTheme = ThemeColors(
        bg = Color.parseColor("#0B0F17"),
        surface = Color.parseColor("#E0151D2B"),
        surfaceAlt = Color.parseColor("#1C2536"),
        headerBg = Color.parseColor("#D6101622"),
        dockBg = Color.parseColor("#DC141C2A"),
        border = Color.parseColor("#1FFFFFFF"),
        divider = Color.parseColor("#11FFFFFF"),
        text = Color.parseColor("#F1F5F9"),
        textSub = Color.parseColor("#94A3B8"),
        textMuted = Color.parseColor("#64748B"),
        accent = Color.parseColor("#3B82F6"),
        accentSoft = Color.parseColor("#243B82F6"),
        green = Color.parseColor("#2EB86C"),
        greenSoft = Color.parseColor("#202EB86C"),
        red = Color.parseColor("#E05656"),
        redSoft = Color.parseColor("#22E05656"),
        amber = Color.parseColor("#E5A93B"),
        wa = Color.parseColor("#28C264"),
        chipBg = Color.parseColor("#18FFFFFF"),
        chipActiveBg = Color.parseColor("#E2E8F0"),
        chipActiveText = Color.parseColor("#0B0F17"),
        avTop = Color.parseColor("#253042"),
        avBot = Color.parseColor("#1A2332"),
        avFg = Color.parseColor("#8B9BB2"),
        heroTop = Color.parseColor("#1F2B3F"),
        heroBot = Color.parseColor("#0C121D")
    )

    private val prefs by lazy { getSharedPreferences("kdial_native_v1", Context.MODE_PRIVATE) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val photoCache = LruCache<String, Bitmap>(120)

    private var isDark = false
    private var langMode = "auto" // auto, ar, en
    private var avatarSquircle = true
    private var tapAction = "detail" // detail, call
    private var confirmDirectCall = false
    private var hapticsEnabled = true
    private var showDividers = true
    private var compactMode = false
    private var groupCalls = true
    private var showSimBadge = true
    private var clipBannerEnabled = true
    private var countryCode = "+20"
    private var blockUnknown = false
    private val blockedNumbers = LinkedHashSet<String>()
    private val blockPrefs by lazy { getSharedPreferences("kdial_blocklist", Context.MODE_PRIVATE) }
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
    private lateinit var phoneView: FrameLayout
    private lateinit var contactsView: FrameLayout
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
    private var editOverlay: FrameLayout? = null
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
    private var playingRecTitle: String = ""
    private var playbackSpeed: Float = 1.0f
    private var audioBarOverlay: FrameLayout? = null
    private var audioSeekBar: SeekBar? = null
    private var audioTimeTv: TextView? = null
    private var audioPlayIcon: VectorIconView? = null
    private var audioTicker: Runnable? = null
    private var clipBannerBox: LinearLayout? = null
    private var dismissedClipNum: String = ""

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
        if (!hapticsEnabled) return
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
            tapAction = prefs.getString("tap_action", "detail") ?: "detail"
            confirmDirectCall = prefs.getBoolean("confirm_call", false)
            hapticsEnabled = prefs.getBoolean("haptics", true)
            showDividers = prefs.getBoolean("show_dividers", true)
            compactMode = prefs.getBoolean("compact_mode", false)
            groupCalls = prefs.getBoolean("group_calls", true)
            showSimBadge = prefs.getBoolean("show_sim", true)
            clipBannerEnabled = prefs.getBoolean("clip_banner", true)
            countryCode = prefs.getString("cc", "+20") ?: "+20"
            blockUnknown = blockPrefs.getBoolean("block_unknown", false)
            blockedNumbers.clear()
            blockedNumbers.addAll(blockPrefs.getStringSet("blocked_numbers", emptySet()) ?: emptySet())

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
        mainHandler.postDelayed({ checkClipboardBanner() }, 260L)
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
        if (editOverlay != null) {
            closeEditSheet()
            return
        }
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
            val cols = ArrayList<String>().apply {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                add(MediaStore.Audio.Media.DATE_MODIFIED)
                add(MediaStore.Audio.Media.DATE_ADDED)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.DATA)
                if (Build.VERSION.SDK_INT >= 29) add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                cols.toTypedArray(), null, null,
                MediaStore.Audio.Media.DATE_MODIFIED + " DESC"
            )?.use { cur ->
                val iId = cur.getColumnIndex(MediaStore.Audio.Media._ID)
                val iName = cur.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val iMod = cur.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val iAdd = cur.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val iDur = cur.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val iData = cur.getColumnIndex(MediaStore.Audio.Media.DATA)
                val iRel = if (Build.VERSION.SDK_INT >= 29) cur.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH) else -1
                while (cur.moveToNext()) {
                    val path = (if (iData >= 0) cur.getString(iData) else "") ?: ""
                    val rel = (if (iRel >= 0) cur.getString(iRel) else "") ?: ""
                    val name = (if (iName >= 0) cur.getString(iName) else "") ?: ""
                    val low = (path + "/" + rel + "/" + name).lowercase(Locale.US)
                    val isRecFolder = low.contains("record") || low.contains("call") || low.contains("odialer") || low.contains("voice") || low.contains("sound_recorder") || low.contains("miui") || low.contains("التسجيل") || low.contains("مكالم")
                    if (!isRecFolder) continue
                    val id = if (iId >= 0) cur.getLong(iId) else continue
                    val uri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString()).toString()
                    val modTs = (if (iMod >= 0) cur.getLong(iMod) else 0L) * 1000L
                    val addTs = (if (iAdd >= 0) cur.getLong(iAdd) else 0L) * 1000L
                    val durMs = if (iDur >= 0) cur.getLong(iDur) else 0L
                    val parsedTs = parseRealmeTimestamp(name)
                    val normDigits = name.replace(Regex("[^0-9]"), "")
                    list.add(RecItem(name, uri, parsedTs, modTs, addTs, durMs, normDigits))
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    private fun parseRealmeTimestamp(fileName: String): Long {
        try {
            // Pattern 1: yyyyMMdd_HHmmss or yyyyMMdd-HHmmss or yyyyMMddHHmmss (ColorOS / ODialer / Realme)
            val m4 = Pattern.compile("(20\\d{2})[-_ ]?(\\d{2})[-_ ]?(\\d{2})[-_ ]?(\\d{2})[-_:]?(\\d{2})[-_:]?(\\d{2})").matcher(fileName)
            if (m4.find()) {
                val fmt = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
                val d = fmt.parse("${m4.group(1)}${m4.group(2)}${m4.group(3)}${m4.group(4)}${m4.group(5)}${m4.group(6)}")
                if (d != null) return d.time
            }
            // Pattern 2: yyMMdd_HHmmss or yyMMddHHmmss
            val m2 = Pattern.compile("(?<!\\d)(\\d{2})(\\d{2})(\\d{2})[-_ ](\\d{2})(\\d{2})(\\d{2})(?!\\d)").matcher(fileName)
            if (m2.find()) {
                val fmt = SimpleDateFormat("yyMMddHHmmss", Locale.US)
                val d = fmt.parse("${m2.group(1)}${m2.group(2)}${m2.group(3)}${m2.group(4)}${m2.group(5)}${m2.group(6)}")
                if (d != null) return d.time
            }
        } catch (_: Throwable) {}
        return 0L
    }

    private fun queryCallLog(maxRows: Int, byKey: Map<String, ContactItem>, recs: List<RecItem>): List<CallItem> {
        if (!hasPerm(Manifest.permission.READ_CALL_LOG)) return emptyList()
        val recBuckets = HashMap<Long, MutableList<RecItem>>()
        for (r in recs) {
            val d1 = r.date / 86400000L
            recBuckets.getOrPut(d1) { ArrayList() }.add(r)
            if (r.modTs > 0L) {
                val d2 = r.modTs / 86400000L
                if (d2 != d1) recBuckets.getOrPut(d2) { ArrayList() }.add(r)
            }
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
                        val callStart = date
                        val callEnd = date + finalDur * 1000L
                        val day = callStart / 86400000L
                        var bestScore = Long.MAX_VALUE
                        val lowName = name.lowercase(Locale.getDefault())
                        val numDigits = num.replace(Regex("[^0-9]"), "")
                        val last8 = if (numDigits.length >= 8) numDigits.takeLast(8) else pk
                        for (d in (day - 1)..(day + 1)) {
                            val arr = recBuckets[d] ?: continue
                            for (r in arr) {
                                var minDiff = Long.MAX_VALUE
                                if (r.parsedTs > 0L) {
                                    minDiff = min(minDiff, abs(r.parsedTs - callStart))
                                    minDiff = min(minDiff, abs(r.parsedTs - callEnd))
                                }
                                if (r.modTs > 0L) {
                                    minDiff = min(minDiff, abs(r.modTs - callStart))
                                    minDiff = min(minDiff, abs(r.modTs - callEnd))
                                }
                                if (r.addTs > 0L) {
                                    minDiff = min(minDiff, abs(r.addTs - callStart))
                                    minDiff = min(minDiff, abs(r.addTs - callEnd))
                                }
                                if (minDiff > 240000L) continue
                                val rn = r.name.lowercase(Locale.getDefault())
                                val hasPhone = last8.length >= 6 && r.normDigits.contains(last8)
                                val hasName = lowName.length >= 2 && rn.contains(lowName)
                                val durClose = r.durMs > 0L && abs((r.durMs / 1000L) - finalDur) <= max(12L, finalDur / 8L)
                                val valid = minDiff <= 90000L || ((hasPhone || hasName || durClose) && minDiff <= 240000L)
                                if (valid) {
                                    val bonus = (if (hasPhone) 60000L else 0L) + (if (hasName) 35000L else 0L) + (if (durClose) 25000L else 0L)
                                    val score = max(0L, minDiff - bonus)
                                    if (score < bestScore) {
                                        bestScore = score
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

    private fun appBgDrawable(): GradientDrawable {
        val colors = if (isDark) {
            intArrayOf(Color.parseColor("#121A28"), Color.parseColor("#0B0F17"), Color.parseColor("#090C13"))
        } else {
            intArrayOf(Color.parseColor("#EBF1F9"), Color.parseColor("#F4F7FB"), Color.parseColor("#EEF2F8"))
        }
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, colors)
    }

    private fun glassHeaderBg(): GradientDrawable {
        val colors = if (isDark) {
            intArrayOf(Color.parseColor("#E3101622"), Color.parseColor("#C80D131E"))
        } else {
            intArrayOf(Color.parseColor("#E6F4F7FC"), Color.parseColor("#CCF0F4FA"))
        }
        val stroke = if (isDark) Color.parseColor("#1AFFFFFF") else Color.parseColor("#B8FFFFFF")
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply {
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dpF(24f), dpF(24f), dpF(24f), dpF(24f))
            setStroke(dp(1), stroke)
        }
    }

    private fun glassCardBg(radiusDp: Float = 22f): GradientDrawable {
        val colors = if (isDark) {
            intArrayOf(Color.parseColor("#E6161F2E"), Color.parseColor("#DB121926"))
        } else {
            intArrayOf(Color.parseColor("#F0FFFFFF"), Color.parseColor("#E3F8FAFD"))
        }
        val stroke = if (isDark) Color.parseColor("#20FFFFFF") else Color.parseColor("#D9FFFFFF")
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply {
            cornerRadius = dpF(radiusDp)
            setStroke(dp(1), stroke)
        }
    }

    private fun glassSheetBg(radiusDp: Float = 32f): GradientDrawable {
        val colors = if (isDark) {
            intArrayOf(Color.parseColor("#F0161F2E"), Color.parseColor("#EC0E141F"))
        } else {
            intArrayOf(Color.parseColor("#F2FFFFFF"), Color.parseColor("#EBF3F6FB"))
        }
        val stroke = if (isDark) Color.parseColor("#24FFFFFF") else Color.parseColor("#EBFFFFFF")
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply {
            cornerRadii = floatArrayOf(dpF(radiusDp), dpF(radiusDp), dpF(radiusDp), dpF(radiusDp), 0f, 0f, 0f, 0f)
            setStroke(dp(1), stroke)
        }
    }

    private fun glassKeyBg(radiusDp: Float = 31f): GradientDrawable {
        val colors = if (isDark) {
            intArrayOf(Color.parseColor("#1FFFFFFF"), Color.parseColor("#14FFFFFF"))
        } else {
            intArrayOf(Color.parseColor("#EBFFFFFF"), Color.parseColor("#DCEEF2F8"))
        }
        val stroke = if (isDark) Color.parseColor("#1CFFFFFF") else Color.parseColor("#100F172A")
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply {
            cornerRadius = dpF(radiusDp)
            setStroke(dp(1), stroke)
        }
    }

    private fun glassDockBg(): GradientDrawable {
        val colors = if (isDark) {
            intArrayOf(Color.parseColor("#DF151E2D"), Color.parseColor("#D6101724"))
        } else {
            intArrayOf(Color.parseColor("#E3FFFFFF"), Color.parseColor("#D4F4F7FC"))
        }
        val stroke = if (isDark) Color.parseColor("#24FFFFFF") else Color.parseColor("#D9FFFFFF")
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply {
            cornerRadius = dpF(32f)
            setStroke(dp(1), stroke)
        }
    }

    private fun attachPressScale(v: View, scale: Float = 0.94f) {
        v.setOnTouchListener { view, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(scale).scaleY(scale).setDuration(80L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f).setDuration(140L).setInterpolator(OvershootInterpolator(1.6f)).start()
            }
            false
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
                "whatsapp" -> {
                    r.set(ox + s * 0.14f, oy + s * 0.14f, ox + s * 0.86f, oy + s * 0.86f)
                    canvas.drawArc(r, -220f, 315f, false, p)
                    path.reset()
                    path.moveTo(ox + s * 0.24f, oy + s * 0.74f)
                    path.lineTo(ox + s * 0.14f, oy + s * 0.88f)
                    path.lineTo(ox + s * 0.32f, oy + s * 0.82f)
                    canvas.drawPath(path, p)
                    path.reset()
                    path.moveTo(ox + s * 0.37f, oy + s * 0.35f)
                    path.quadTo(ox + s * 0.36f, oy + s * 0.54f, ox + s * 0.62f, oy + s * 0.63f)
                    canvas.drawPath(path, p)
                }
                "telegram" -> {
                    path.reset()
                    path.moveTo(ox + s * 0.86f, oy + s * 0.18f)
                    path.lineTo(ox + s * 0.14f, oy + s * 0.48f)
                    path.lineTo(ox + s * 0.44f, oy + s * 0.58f)
                    path.lineTo(ox + s * 0.76f, oy + s * 0.28f)
                    path.moveTo(ox + s * 0.44f, oy + s * 0.58f)
                    path.lineTo(ox + s * 0.72f, oy + s * 0.82f)
                    path.lineTo(ox + s * 0.86f, oy + s * 0.18f)
                    canvas.drawPath(path, p)
                }
                "sms" -> {
                    r.set(ox + s * 0.14f, oy + s * 0.20f, ox + s * 0.86f, oy + s * 0.72f)
                    canvas.drawRoundRect(r, s * 0.16f, s * 0.16f, p)
                    path.reset()
                    path.moveTo(ox + s * 0.28f, oy + s * 0.72f)
                    path.lineTo(ox + s * 0.20f, oy + s * 0.86f)
                    path.lineTo(ox + s * 0.42f, oy + s * 0.72f)
                    canvas.drawPath(path, p)
                    canvas.drawLine(ox + s * 0.32f, oy + s * 0.40f, ox + s * 0.68f, oy + s * 0.40f, p)
                    canvas.drawLine(ox + s * 0.32f, oy + s * 0.54f, ox + s * 0.56f, oy + s * 0.54f, p)
                }
                "add_person" -> {
                    canvas.drawCircle(ox + s * 0.38f, oy + s * 0.32f, s * 0.15f, p)
                    r.set(ox + s * 0.14f, oy + s * 0.54f, ox + s * 0.62f, oy + s * 0.94f)
                    canvas.drawArc(r, 180f, 180f, false, p)
                    canvas.drawLine(ox + s * 0.78f, oy + s * 0.34f, ox + s * 0.78f, oy + s * 0.62f, p)
                    canvas.drawLine(ox + s * 0.64f, oy + s * 0.48f, ox + s * 0.92f, oy + s * 0.48f, p)
                }
                "backspace" -> {
                    path.reset()
                    path.moveTo(ox + s * 0.36f, oy + s * 0.24f)
                    path.lineTo(ox + s * 0.86f, oy + s * 0.24f)
                    path.lineTo(ox + s * 0.86f, oy + s * 0.76f)
                    path.lineTo(ox + s * 0.36f, oy + s * 0.76f)
                    path.lineTo(ox + s * 0.14f, oy + s * 0.50f)
                    path.close()
                    canvas.drawPath(path, p)
                    canvas.drawLine(ox + s * 0.50f, oy + s * 0.39f, ox + s * 0.70f, oy + s * 0.61f, p)
                    canvas.drawLine(ox + s * 0.70f, oy + s * 0.39f, ox + s * 0.50f, oy + s * 0.61f, p)
                }
                "chevron_down" -> {
                    path.reset()
                    path.moveTo(ox + s * 0.24f, oy + s * 0.38f)
                    path.lineTo(ox + s * 0.50f, oy + s * 0.64f)
                    path.lineTo(ox + s * 0.76f, oy + s * 0.38f)
                    canvas.drawPath(path, p)
                }
                "close" -> {
                    canvas.drawLine(ox + s * 0.26f, oy + s * 0.26f, ox + s * 0.74f, oy + s * 0.74f, p)
                    canvas.drawLine(ox + s * 0.74f, oy + s * 0.26f, ox + s * 0.26f, oy + s * 0.74f, p)
                }
                "play" -> {
                    path.reset()
                    path.moveTo(ox + s * 0.32f, oy + s * 0.22f)
                    path.lineTo(ox + s * 0.80f, oy + s * 0.50f)
                    path.lineTo(ox + s * 0.32f, oy + s * 0.78f)
                    path.close()
                    canvas.drawPath(path, fillP)
                }
                "pause" -> {
                    r.set(ox + s * 0.26f, oy + s * 0.22f, ox + s * 0.42f, oy + s * 0.78f)
                    canvas.drawRoundRect(r, s * 0.06f, s * 0.06f, fillP)
                    r.set(ox + s * 0.58f, oy + s * 0.22f, ox + s * 0.74f, oy + s * 0.78f)
                    canvas.drawRoundRect(r, s * 0.06f, s * 0.06f, fillP)
                }
                "star", "star_filled" -> {
                    path.reset()
                    val cx = ox + s * 0.5f; val cy = oy + s * 0.52f
                    val outer = s * 0.36f; val inner = s * 0.16f
                    for (i in 0 until 10) {
                        val rad = if (i % 2 == 0) outer else inner
                        val ang = Math.toRadians((i * 36.0) - 90.0)
                        val px = cx + (rad * kotlin.math.cos(ang)).toFloat()
                        val py = cy + (rad * kotlin.math.sin(ang)).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    if (kind == "star_filled") canvas.drawPath(path, fillP) else canvas.drawPath(path, p)
                }
                "edit" -> {
                    path.reset()
                    path.moveTo(ox + s * 0.22f, oy + s * 0.78f)
                    path.lineTo(ox + s * 0.28f, oy + s * 0.56f)
                    path.lineTo(ox + s * 0.68f, oy + s * 0.16f)
                    path.lineTo(ox + s * 0.84f, oy + s * 0.32f)
                    path.lineTo(ox + s * 0.44f, oy + s * 0.72f)
                    path.close()
                    canvas.drawPath(path, p)
                }
                "share" -> {
                    canvas.drawCircle(ox + s * 0.74f, oy + s * 0.24f, s * 0.10f, p)
                    canvas.drawCircle(ox + s * 0.26f, oy + s * 0.50f, s * 0.10f, p)
                    canvas.drawCircle(ox + s * 0.74f, oy + s * 0.76f, s * 0.10f, p)
                    canvas.drawLine(ox + s * 0.35f, oy + s * 0.45f, ox + s * 0.65f, oy + s * 0.29f, p)
                    canvas.drawLine(ox + s * 0.35f, oy + s * 0.55f, ox + s * 0.65f, oy + s * 0.71f, p)
                }
                "block" -> {
                    canvas.drawCircle(ox + s * 0.50f, oy + s * 0.50f, s * 0.34f, p)
                    canvas.drawLine(ox + s * 0.26f, oy + s * 0.26f, ox + s * 0.74f, oy + s * 0.74f, p)
                }
                "shield" -> {
                    path.reset()
                    path.moveTo(ox + s * 0.50f, oy + s * 0.14f)
                    path.lineTo(ox + s * 0.82f, oy + s * 0.26f)
                    path.lineTo(ox + s * 0.82f, oy + s * 0.52f)
                    path.quadTo(ox + s * 0.82f, oy + s * 0.76f, ox + s * 0.50f, oy + s * 0.88f)
                    path.quadTo(ox + s * 0.18f, oy + s * 0.76f, ox + s * 0.18f, oy + s * 0.52f)
                    path.lineTo(ox + s * 0.18f, oy + s * 0.26f)
                    path.close()
                    canvas.drawPath(path, p)
                }
                "export" -> {
                    canvas.drawLine(ox + s * 0.50f, oy + s * 0.18f, ox + s * 0.50f, oy + s * 0.64f, p)
                    path.reset()
                    path.moveTo(ox + s * 0.32f, oy + s * 0.36f)
                    path.lineTo(ox + s * 0.50f, oy + s * 0.18f)
                    path.lineTo(ox + s * 0.68f, oy + s * 0.36f)
                    canvas.drawPath(path, p)
                    path.reset()
                    path.moveTo(ox + s * 0.20f, oy + s * 0.62f)
                    path.lineTo(ox + s * 0.20f, oy + s * 0.82f)
                    path.lineTo(ox + s * 0.80f, oy + s * 0.82f)
                    path.lineTo(ox + s * 0.80f, oy + s * 0.62f)
                    canvas.drawPath(path, p)
                }
                "search" -> {
                    canvas.drawCircle(ox + s * 0.44f, oy + s * 0.44f, s * 0.26f, p)
                    canvas.drawLine(ox + s * 0.63f, oy + s * 0.63f, ox + s * 0.84f, oy + s * 0.84f, p)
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
                    fgLayer.setBackgroundColor(if (isDark) Color.parseColor("#243147") else Color.parseColor("#E3ECF8"))
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = ev.x - sx
                    val my = ev.y - sy
                    if (!dragging) {
                        if (abs(mx) > dpF(14f) && abs(mx) > abs(my) * 1.4f) {
                            dragging = true
                            fgLayer.setBackgroundColor(th().surface)
                            parent?.requestDisallowInterceptTouchEvent(true)
                        } else if (abs(my) > dpF(12f)) {
                            fgLayer.setBackgroundColor(th().surface)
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
                    fgLayer.setBackgroundColor(th().surface)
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
            background = appBgDrawable()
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
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#24D366"), Color.parseColor("#16A34A"))).apply {
                cornerRadius = dpF(29f)
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            elevation = dpF(10f)
            addView(VectorIconView(this@MainActivity, "dialpad", Color.WHITE), FrameLayout.LayoutParams(dp(25), dp(25), Gravity.CENTER))
            attachPressScale(this, 0.91f)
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
            background = glassHeaderBg()
            setPadding(dp(16), statusBarHeight() + dp(10), dp(16), dp(10))
            elevation = dpF(4f)
        }
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tvTitle = TextView(this).apply {
            text = title
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
            textDirection = View.TEXT_DIRECTION_LTR
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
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
        val hsv = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(9), 0, dp(2))
        }
        val tight = items.size >= 5
        for ((idx, pair) in items.withIndex()) {
            val (k, lbl) = pair
            val active = k == selectedKey
            val chip = TextView(this).apply {
                text = lbl
                textSize = if (tight) 11.8f else 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(if (active) t.chipActiveText else t.textSub)
                background = roundBg(if (active) t.chipActiveBg else t.chipBg, 16f, if (active) 0 else t.border, if (active) 0f else 1f)
                setPadding(dp(if (tight) 9 else 15), dp(7), dp(if (tight) 9 else 15), dp(7))
                setOnClickListener {
                    haptic("light")
                    onSelect(k)
                }
            }
            val lp = if (tight) {
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < items.lastIndex) marginEnd = dp(5)
                }
            } else {
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    if (idx < items.lastIndex) marginEnd = dp(8)
                }
            }
            row.addView(chip, lp)
        }
        hsv.addView(row, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        return hsv
    }

    private fun buildPhoneView(): FrameLayout {
        val t = th()
        val frame = FrameLayout(this)

        phoneAdapter = PhoneListAdapter()
        phoneListView = ListView(this).apply {
            adapter = phoneAdapter
            divider = null
            dividerHeight = 0
            setBackgroundColor(Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, statusBarHeight() + dp(122), 0, navBarHeight() + dp(96))
        }
        frame.addView(phoneListView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // Floating Frosted Glass Header ON TOP of ListView (rows glide smoothly underneath!)
        val topOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dpF(8f)
        }
        val hdr = buildHeaderBar(tr("Phone", "الهاتف"))
        val chips = buildChipsRow(
            listOf(
                "all" to tr("All", "الكل"),
                "missed" to tr("Missed", "فائتة"),
                "recorded" to tr("Recorded", "مسجّلة"),
                "outgoing" to tr("Outgoing", "صادرة"),
                "incoming" to tr("Incoming", "واردة")
            ),
            phoneFilter
        ) { k ->
            phoneFilter = k
            recreateUI()
        }
        hdr.addView(chips)
        topOverlay.addView(hdr)

        val clipBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(14), dp(10), dp(10), dp(10))
            background = glassCardBg(18f)
            elevation = dpF(4f)
        }
        clipBannerBox = clipBox
        topOverlay.addView(clipBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(14), dp(8), dp(14), dp(2))
        })

        frame.addView(topOverlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        return frame
    }

    private fun buildContactsView(): FrameLayout {
        val t = th()
        val frame = FrameLayout(this)

        contactsAdapter = ContactsListAdapter()
        contactsListView = ListView(this).apply {
            adapter = contactsAdapter
            divider = null
            dividerHeight = 0
            setBackgroundColor(Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, statusBarHeight() + dp(126), 0, navBarHeight() + dp(96))
        }
        frame.addView(contactsListView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val addBtn = FrameLayout(this).apply {
            background = glassKeyBg(20f)
            addView(VectorIconView(this@MainActivity, "add_person", t.accent), FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
            attachPressScale(this, 0.90f)
            setOnClickListener {
                haptic("light")
                openAddEditDialog(null, "")
            }
        }
        val hdr = buildHeaderBar(tr("Contacts", "جهات الاتصال"), "${allContacts.size}", addBtn)
        val searchBox = EditText(this).apply {
            hint = tr("Search contacts...", "ابحث في جهات الاتصال...")
            setText(contactSearchQuery)
            textSize = 14.5f
            setTextColor(t.text)
            setHintTextColor(t.textMuted)
            background = glassKeyBg(18f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                    contactSearchQuery = s?.toString() ?: ""
                    rebuildContactsRows()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        hdr.addView(searchBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply { topMargin = dp(8) })
        hdr.elevation = dpF(8f)
        frame.addView(hdr, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        return frame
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
            setBackgroundColor(Color.TRANSPARENT)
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
            if (phoneFilter == "recorded") {
                if (c.recUri.isNullOrEmpty()) continue
            } else if (phoneFilter != "all" && c.type != phoneFilter) continue
            cal.timeInMillis = c.date
            val dk = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
            if (dk != curDayKey) {
                curDayKey = dk
                dayMap = HashMap()
                rows.add(PhoneRow(true, fmtDayLabel(c.date, todayStart, yestStart)))
            }
            val pk = phoneKey(c.phone).ifEmpty { c.name }
            val existing = if (groupCalls) dayMap?.get(pk) else null
            if (existing != null) {
                existing.dayCount++
            } else {
                val durStr = fmtDur(c.duration)
                val ringStr = fmtDur(c.ringTime)
                val subStr = when {
                    durStr.isNotEmpty() -> "${c.phone}  •  $durStr"
                    c.type == "missed" && ringStr.isNotEmpty() -> "${c.phone}  •  ${tr("Rang", "رنّت")} $ringStr"
                    else -> c.phone
                }
                val r = PhoneRow(false, "", c, 1, fmtClock(c.date), subStr)
                if (groupCalls) dayMap?.put(pk, r)
                rows.add(r)
            }
        }
        phoneAdapter.update(rows)
    }

    inner class PhoneListAdapter : BaseAdapter() {
        private var items: List<PhoneRow> = emptyList()
        private var cachedSimBg: GradientDrawable? = null
        private var cachedSimDark: Boolean? = null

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
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(dp(20), dp(12), dp(20), dp(6))
                }
                tv.setTextColor(t.textSub)
                tv.text = row.headerLabel
                return tv
            }

            val rowH = dp(if (compactMode) 64 else 78)
            val avSz = dp(if (compactMode) 44 else 52)
            val holder: PhoneVH
            val view: SwipeRowFrame
            if (convertView is SwipeRowFrame && convertView.tag is PhoneVH) {
                view = convertView
                holder = convertView.tag as PhoneVH
                if (view.layoutParams?.height != rowH) {
                    view.layoutParams = android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowH)
                }
            } else {
                view = SwipeRowFrame(this@MainActivity)
                view.layoutParams = android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowH)
                holder = PhoneVH(view)
                view.tag = holder
            }
            if (holder.avatar.layoutParams.width != avSz) {
                holder.avatar.layoutParams = LinearLayout.LayoutParams(avSz, avSz).apply { marginEnd = dp(13) }
            }

            if (cachedSimBg == null || cachedSimDark != isDark) {
                cachedSimBg = roundBg(t.surfaceAlt, 6f)
                cachedSimDark = isDark
            }

            val c = row.call!!
            view.fgLayer.setBackgroundColor(t.surface)
            view.updateLabels()
            holder.avatar.setPhoto(getContactPhoto(c.phone))
            holder.nameTv.text = if (row.dayCount > 1) "${c.name} (${row.dayCount})" else c.name
            holder.nameTv.setTextColor(if (c.type == "missed") t.red else t.text)
            if (showSimBadge) {
                holder.simTv.visibility = View.VISIBLE
                holder.simTv.text = c.sim.toString()
                holder.simTv.setTextColor(t.textSub)
                holder.simTv.background = cachedSimBg
            } else {
                holder.simTv.visibility = View.GONE
            }
            holder.subTv.text = row.subLabel
            holder.subTv.setTextColor(t.textSub)
            holder.timeTv.text = row.timeLabel
            holder.timeTv.setTextColor(t.textMuted)
            holder.dirBadge.setCallType(c.type)
            holder.divider.visibility = if (showDividers) View.VISIBLE else View.GONE
            if (showDividers) holder.divider.setBackgroundColor(t.divider)

            view.onSwipeCall = { placeCall(c.phone) }
            view.onSwipeWa = { openWhatsApp(c.phone) }
            view.onRowTap = {
                if (tapAction == "call") {
                    if (confirmDirectCall) showConfirmCallSheet(c.name, c.phone)
                    else placeCall(c.phone)
                } else {
                    val pk = phoneKey(c.phone)
                    val ct = contactsByKey[pk] ?: ContactItem("p_$pk", c.name, c.phone, false)
                    openContactDetail(ct, false)
                }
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
                gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
                textDirection = View.TEXT_DIRECTION_LTR
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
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
                gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
                textDirection = View.TEXT_DIRECTION_LTR
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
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

            val rowH = dp(if (compactMode) 62 else 76)
            val avSz = dp(if (compactMode) 44 else 52)
            val holder: ContactVH
            val view: SwipeRowFrame
            if (convertView is SwipeRowFrame && convertView.tag is ContactVH) {
                view = convertView
                holder = convertView.tag as ContactVH
                if (view.layoutParams?.height != rowH) {
                    view.layoutParams = android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowH)
                }
            } else {
                view = SwipeRowFrame(this@MainActivity)
                view.layoutParams = android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowH)
                holder = ContactVH(view)
                view.tag = holder
            }
            if (holder.avatar.layoutParams.width != avSz) {
                holder.avatar.layoutParams = LinearLayout.LayoutParams(avSz, avSz).apply { marginEnd = dp(13) }
            }

            val c = row.contact!!
            view.fgLayer.setBackgroundColor(t.surface)
            view.updateLabels()
            holder.avatar.setPhoto(getContactPhoto(c.phone))
            holder.nameTv.text = if (c.starred) "${c.name} ★" else c.name
            holder.nameTv.setTextColor(t.text)
            holder.phoneTv.text = c.phone
            holder.phoneTv.setTextColor(t.textSub)
            holder.divider.visibility = if (showDividers) View.VISIBLE else View.GONE
            if (showDividers) holder.divider.setBackgroundColor(t.divider)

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
                gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
                textDirection = View.TEXT_DIRECTION_LTR
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }
            phoneTv.apply {
                textSize = 13f
                maxLines = 1
                gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
                textDirection = View.TEXT_DIRECTION_LTR
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }
            col.addView(nameTv)
            col.addView(phoneTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) })
            frame.fgLayer.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            frame.addView(divider, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(1), Gravity.BOTTOM).apply {
                marginStart = dp(76)
            })
        }
    }

    // ==================== NATIVE DIALPAD SHEET (BALANCED LIQUID GLASS + PILL CALL) ====================
    private fun openDialpad(prefill: String? = null) {
        if (prefill != null) dialInput = cleanPhone(prefill)
        closeDialpad(immediate = true)
        val t = th()
        val overlay = FrameLayout(this).apply {
            elevation = dpF(28f)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }

        val scrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#5C090D16"))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic("light")
                closeDialpad()
            }
        }
        overlay.addView(scrim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSheetBg(34f)
            setPadding(dp(16), dp(10), dp(16), navBarHeight() + dp(18))
            elevation = dpF(20f)
            isClickable = true
            isFocusable = true
        }

        val handle = View(this).apply {
            background = roundBg(if (isDark) Color.parseColor("#38FFFFFF") else Color.parseColor("#240F172A"), 3f)
        }
        sheet.addView(handle, LinearLayout.LayoutParams(dp(40), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(8)
        })

        val t9Box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        dialT9Box = t9Box
        sheet.addView(t9Box)

        // Header Row: Add Contact | Centered Number Display | Fixed Backspace
        val headRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(12))
        }

        val addBtn = FrameLayout(this).apply {
            background = glassKeyBg(20f)
            addView(VectorIconView(this@MainActivity, "add_person", t.accent), FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
            attachPressScale(this, 0.90f)
            setOnClickListener {
                haptic("light")
                val n = dialInput
                closeDialpad()
                openAddEditDialog(null, n)
            }
        }
        headRow.addView(addBtn, LinearLayout.LayoutParams(dp(42), dp(42)))

        val dispTv = TextView(this).apply {
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.START
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(10), 0, dp(10), 0)
        }
        dialDisplayTv = dispTv
        headRow.addView(dispTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        // Fixed Backspace: consumes ACTION_DOWN/UP properly so it NEVER gets stuck deleting all digits
        val backBtn = FrameLayout(this).apply {
            background = glassKeyBg(20f)
            isClickable = true
            isFocusable = true
            addView(VectorIconView(this@MainActivity, "backspace", t.textSub), FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
            var holding = false
            var repeated = false
            val delRunnable = object : Runnable {
                override fun run() {
                    if (!holding) return
                    repeated = true
                    if (dialInput.isNotEmpty()) {
                        haptic("light")
                        dialInput = dialInput.dropLast(1)
                        refreshDialpadUI()
                        mainHandler.postDelayed(this, 75L)
                    } else {
                        holding = false
                    }
                }
            }
            setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(0.90f).scaleY(0.90f).setDuration(80L).start()
                        holding = true
                        repeated = false
                        mainHandler.removeCallbacks(delRunnable)
                        mainHandler.postDelayed(delRunnable, 420L)
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100L).start()
                        val wasRepeat = repeated
                        holding = false
                        repeated = false
                        mainHandler.removeCallbacks(delRunnable)
                        if (!wasRepeat && dialInput.isNotEmpty()) {
                            haptic("light")
                            dialInput = dialInput.dropLast(1)
                            refreshDialpadUI()
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100L).start()
                        holding = false
                        repeated = false
                        mainHandler.removeCallbacks(delRunnable)
                        true
                    }
                    else -> false
                }
            }
        }
        headRow.addView(backBtn, LinearLayout.LayoutParams(dp(42), dp(42)))
        sheet.addView(headRow)

        // Uniform, Balanced Frosted Glass Squircle Keypad (3 equal columns, clean margins)
        val keys = listOf(
            listOf("1" to "", "2" to "ABC", "3" to "DEF"),
            listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
            listOf("*" to "", "0" to "+", "#" to "")
        )
        for (rowKeys in keys) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(4), dp(2), dp(4))
            }
            for ((idx, pair) in rowKeys.withIndex()) {
                val (num, sub) = pair
                val keyBtn = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = glassKeyBg(20f)
                    elevation = dpF(2f)
                    attachPressScale(this, 0.93f)
                    setOnClickListener {
                        haptic("light")
                        if (dialInput.length < 24) {
                            dialInput += num
                            refreshDialpadUI()
                        }
                    }
                    if (num == "0") {
                        setOnLongClickListener {
                            haptic("medium")
                            if (dialInput.length < 24) {
                                dialInput += "+"
                                refreshDialpadUI()
                            }
                            true
                        }
                    }
                }
                keyBtn.addView(TextView(this).apply {
                    text = num
                    textSize = if (num == "*" || num == "#") 25f else 24f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.text)
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                })
                if (sub.isNotEmpty()) {
                    keyBtn.addView(TextView(this).apply {
                        text = sub
                        textSize = 9.5f
                        typeface = Typeface.DEFAULT_BOLD
                        letterSpacing = 0.08f
                        setTextColor(t.textSub)
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                        setPadding(0, dp(2), 0, 0)
                    })
                }
                row.addView(keyBtn, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                    marginStart = dp(if (idx == 0) 0 else 5)
                    marginEnd = dp(if (idx == 2) 0 else 5)
                })
            }
            sheet.addView(row)
        }

        // Balanced Bottom Action Row: Paste | WhatsApp | Sleek Rounded-Pill Call | Close
        val actRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(14), dp(2), dp(2))
        }
        fun sideIconBtn(icon: String, tint: Int, onClick: () -> Unit): FrameLayout {
            return FrameLayout(this).apply {
                background = glassKeyBg(22f)
                elevation = dpF(2f)
                addView(VectorIconView(this@MainActivity, icon, tint), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
                attachPressScale(this, 0.91f)
                setOnClickListener { haptic("light"); onClick() }
            }
        }

        actRow.addView(sideIconBtn("copy", t.accent) {
            try {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
                val cleaned = cleanPhone(clip)
                if (cleaned.isNotEmpty()) {
                    dialInput = cleaned
                    refreshDialpadUI()
                } else {
                    Toast.makeText(this, tr("No number in clipboard", "لا يوجد رقم في الحافظة"), Toast.LENGTH_SHORT).show()
                }
            } catch (_: Throwable) {}
        }, LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(8) })

        actRow.addView(sideIconBtn("whatsapp", t.wa) {
            if (dialInput.isNotEmpty()) openWhatsApp(dialInput)
        }, LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(10) })

        val callBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(t.green, Color.parseColor("#167E47"))).apply {
                cornerRadius = dpF(26f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            elevation = dpF(6f)
            addView(VectorIconView(this@MainActivity, "phone", Color.WHITE), LinearLayout.LayoutParams(dp(21), dp(21)))
            addView(TextView(this@MainActivity).apply {
                text = tr("Call", "اتصال")
                textSize = 15.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(dp(8), 0, 0, 0)
            })
            attachPressScale(this, 0.94f)
            setOnClickListener {
                haptic("medium")
                if (dialInput.isNotEmpty()) {
                    val n = dialInput
                    closeDialpad()
                    placeCall(n)
                } else if (allCalls.isNotEmpty()) {
                    dialInput = allCalls[0].phone
                    refreshDialpadUI()
                }
            }
        }
        actRow.addView(callBtn, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(10) })

        actRow.addView(sideIconBtn("chevron_down", t.textSub) {
            closeDialpad()
        }, LinearLayout.LayoutParams(dp(50), dp(50)))

        sheet.addView(actRow)
        overlay.addView(sheet, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        dialpadOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        refreshDialpadUI()

        scrim.alpha = 0f
        scrim.animate().alpha(1f).setDuration(190L).start()
        sheet.translationY = dpF(280f)
        sheet.animate().translationY(0f).setDuration(230L).setInterpolator(DecelerateInterpolator(2.0f)).start()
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

    private fun closeDialpad(immediate: Boolean = false) {
        val ov = dialpadOverlay ?: return
        dialpadOverlay = null
        dialDisplayTv = null
        dialT9Box = null
        if (immediate || ov.childCount < 2) {
            rootFrame.removeView(ov)
            return
        }
        ov.getChildAt(0).animate().alpha(0f).setDuration(150L).start()
        ov.getChildAt(1).animate().translationY(dpF(260f)).setDuration(170L).withEndAction {
            try { rootFrame.removeView(ov) } catch (_: Throwable) {}
        }.start()
    }

    // ==================== NATIVE CONTACT DETAIL SCREEN (FULL-BLEED HERO + STICKY GLASS) ====================
    private fun openContactDetail(contact: ContactItem, keepLogs: Boolean = false) {
        openContactDetail(contact.name, contact.phone)
    }

    private fun openContactDetail(name: String, phone: String) {
        closeContactDetail(immediate = true)
        val t = th()
        val pk = phoneKey(phone)
        val matched = contactsByKey[pk]
        val displayName = matched?.name ?: name.ifBlank { phone }
        detailContact = matched ?: ContactItem("", displayName, phone, false)
        detailLogsShown = 20

        val overlay = FrameLayout(this).apply {
            background = appBgDrawable()
            elevation = dpF(28f)
            isClickable = true
            isFocusable = true
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }

        val mainCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Sticky Top Container: Hero (Full-Bleed Photo Poster if photo exists) + 4 Overlapping Frosted Glass Action Cards
        val stickyTop = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }

        val contactPhoto = getContactPhoto(pk)
        val heroWrap = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(t.heroTop, t.heroBot)).apply {
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dpF(26f), dpF(26f), dpF(26f), dpF(26f))
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) {
                    o.setRoundRect(0, -dp(26), v.width, v.height, dpF(26f))
                }
            }
        }

        if (contactPhoto != null) {
            val coverIv = ImageView(this).apply {
                setImageBitmap(contactPhoto)
                scaleType = ImageView.ScaleType.CENTER_CROP
                setOnClickListener { haptic("light"); showFullPhotoPreview(contactPhoto, displayName) }
            }
            heroWrap.addView(coverIv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            val scrimGrad = View(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#440B0F17"), Color.parseColor("#220B0F17"), Color.parseColor("#D80B0F17"))
                )
            }
            heroWrap.addView(scrimGrad, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), statusBarHeight() + dp(10), dp(16), dp(58))
        }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun heroIconBtn(icon: String, onClick: () -> Unit): FrameLayout {
            return FrameLayout(this).apply {
                background = roundBg(Color.parseColor("#380B0F17"), 20f, Color.parseColor("#38FFFFFF"), 1f)
                addView(VectorIconView(this@MainActivity, icon, Color.WHITE), FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
                attachPressScale(this, 0.90f)
                setOnClickListener { haptic("light"); onClick() }
            }
        }
        topBar.addView(heroIconBtn("back") { closeContactDetail() }, LinearLayout.LayoutParams(dp(40), dp(40)))
        topBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(heroIconBtn("copy") { copyText(phone) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        hero.addView(topBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        if (contactPhoto != null) {
            // Spacious poster view showing the full-bleed photo cleanly above Name & Phone
            val spacer = View(this).apply {
                setOnClickListener { haptic("light"); showFullPhotoPreview(contactPhoto, displayName) }
            }
            hero.addView(spacer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(108)))
        } else {
            val av = AvatarView(this).apply {
                setPhoto(null)
                elevation = dpF(8f)
            }
            hero.addView(av, LinearLayout.LayoutParams(dp(94), dp(94)).apply { topMargin = dp(4); bottomMargin = dp(10) })
        }

        hero.addView(TextView(this).apply {
            text = displayName
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setShadowLayer(6f, 0f, 2f, Color.parseColor("#66000000"))
        })
        if (cleanPhone(displayName) != cleanPhone(phone)) {
            hero.addView(TextView(this).apply {
                text = phone
                textSize = 14f
                setTextColor(Color.parseColor("#E2E8F0"))
                gravity = Gravity.CENTER
                textDirection = View.TEXT_DIRECTION_LTR
                setPadding(0, dp(3), 0, 0)
                setShadowLayer(4f, 0f, 1f, Color.parseColor("#66000000"))
            })
        }
        heroWrap.addView(hero, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        stickyTop.addView(heroWrap, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(42)
        })

        // 4 Overlapping Frosted Glass Squircle Action Cards
        val actRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), 0, dp(10), 0)
            clipChildren = false
            clipToPadding = false
        }
        fun actionGlassCard(icon: String, lbl: String, badgeBg: Int, onClick: () -> Unit) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = glassCardBg(20f)
                elevation = dpF(6f)
                setPadding(dp(4), dp(11), dp(4), dp(10))
                attachPressScale(this, 0.93f)
                setOnClickListener { haptic("light"); onClick() }
            }
            val iconTile = FrameLayout(this).apply {
                background = roundBg(badgeBg, 12f)
                addView(VectorIconView(this@MainActivity, icon, Color.WHITE), FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
            }
            card.addView(iconTile, LinearLayout.LayoutParams(dp(38), dp(38)))
            card.addView(TextView(this).apply {
                text = lbl
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.text)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, dp(6), 0, 0)
            })
            actRow.addView(card, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(4), 0, dp(4), dp(4))
            })
        }
        actionGlassCard("phone", tr("Call", "اتصال"), t.green) { placeCall(phone) }
        actionGlassCard("whatsapp", tr("WhatsApp", "واتساب"), t.wa) { openWhatsApp(phone) }
        actionGlassCard("telegram", tr("Telegram", "تليجرام"), Color.parseColor("#289FD9")) { openTelegram(phone) }
        actionGlassCard("sms", tr("SMS", "رسالة"), Color.parseColor("#5B5FC7")) { openSms(phone) }

        stickyTop.addView(actRow, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        mainCol.addView(stickyTop, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Scrollable Body: Insights Card + Call Logs Card
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, navBarHeight() + dp(104))
        }

        val personCalls = allCalls.filter { phoneKey(it.phone) == pk }
        val connectedCalls = personCalls.count { it.duration >= 1 }
        val attemptCalls = personCalls.count { it.type == "outgoing" && it.duration == 0 }
        val missedCalls = personCalls.count { it.type == "missed" }
        val totalSec = personCalls.filter { it.duration >= 1 }.sumOf { it.duration }
        val ansRate = if (personCalls.isNotEmpty()) ((connectedCalls * 100f) / personCalls.size).roundToInt() else 0

        // Contact Insights Glass Card (NO duplicate count; distinguishes Connected >= 1s vs Attempts vs Missed)
        val insCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(22f)
            elevation = dpF(3f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val insHdr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(10))
        }
        insHdr.addView(TextView(this).apply {
            text = tr("Contact Insights", "إحصائيات جهة الاتصال")
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.textSub)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (personCalls.isNotEmpty()) {
            insHdr.addView(TextView(this).apply {
                text = if (isAr()) "نسبة الرد $ansRate%" else "$ansRate% answered"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (ansRate >= 50) t.green else t.textMuted)
            })
        }
        insCard.addView(insHdr)

        val insRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun insTile(valStr: String, lbl: String, col: Int, marginEndDp: Int) {
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = roundBg(t.surfaceAlt, 16f, t.border, 1f)
                setPadding(dp(6), dp(11), dp(6), dp(11))
            }
            tile.addView(TextView(this).apply {
                text = valStr
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(col)
                gravity = Gravity.CENTER
                maxLines = 1
            })
            tile.addView(TextView(this).apply {
                text = lbl
                textSize = 11f
                setTextColor(t.textSub)
                gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, 0)
            })
            insRow.addView(tile, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(marginEndDp)
            })
        }
        insTile(
            connectedCalls.toString(),
            tr("Connected", "مكتملة"),
            if (connectedCalls > 0) t.text else t.textMuted,
            7
        )
        insTile(
            if (totalSec > 0) fmtDur(totalSec) else tr("0s", "0 ث"),
            tr("Talk Time", "مدة الحديث"),
            if (totalSec > 0) t.accent else t.textMuted,
            7
        )
        if (missedCalls > 0) {
            insTile(missedCalls.toString(), tr("Missed", "فائتة"), t.red, 0)
        } else {
            insTile(attemptCalls.toString(), tr("Attempts", "محاولات"), t.textMuted, 0)
        }
        insCard.addView(insRow)
        if (attemptCalls > 0 && missedCalls > 0) {
            insCard.addView(TextView(this).apply {
                text = if (isAr()) "محاولات صادرة بدون رد: $attemptCalls" else "Unanswered outgoing attempts: $attemptCalls"
                textSize = 11.5f
                setTextColor(t.textMuted)
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            })
        }
        body.addView(insCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(14), dp(4), dp(14), dp(10))
        })

        // Call Logs Card with Fixed Arabic BiDi + Recording Play Buttons
        val logsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(22f)
            elevation = dpF(3f)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val logsHdr = TextView(this).apply {
            text = "${tr("CALL LOGS", "سجل المكالمات")} (${personCalls.size})"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.textSub)
            setPadding(0, 0, 0, dp(8))
        }
        logsCard.addView(logsHdr)

        val logsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        logsCard.addView(logsContainer)

        fun renderDetailLogs() {
            logsContainer.removeAllViews()
            val shown = personCalls.take(detailLogsShown)
            if (shown.isEmpty()) {
                logsContainer.addView(TextView(this).apply {
                    text = tr("No call history yet", "لا يوجد سجل مكالمات بعد")
                    textSize = 13.5f; setTextColor(t.textMuted); setPadding(0, dp(8), 0, dp(8))
                })
                return
            }
            val ar = isAr()
            for ((idx, call) in shown.withIndex()) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(10), 0, dp(10))
                }
                val badge = CallDirBadge(this).apply { setCallType(call.type) }
                row.addView(badge, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(12) })

                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val typeLbl = when (call.type) {
                    "outgoing" -> tr("Outgoing", "صادرة")
                    "incoming" -> tr("Incoming", "واردة")
                    "missed" -> tr("Missed", "فائتة")
                    else -> tr("Declined", "مرفوضة")
                }
                val detailStr = when {
                    call.type == "missed" && call.ringTime > 0 -> "$typeLbl (${tr("Rang", "رنّت")} ${fmtDur(call.ringTime)})"
                    call.duration > 0 -> "$typeLbl  •  ${fmtDur(call.duration)}"
                    call.type == "outgoing" -> "$typeLbl (${tr("No answer", "لم يتم الرد")})"
                    else -> typeLbl
                }
                info.addView(TextView(this).apply {
                    text = detailStr
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(if (call.type == "missed") t.red else t.text)
                    textDirection = if (ar) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
                    gravity = Gravity.START
                })
                info.addView(TextView(this).apply {
                    text = fmtFullDateTime(call.date)
                    textSize = 12f
                    setTextColor(t.textSub)
                    textDirection = if (ar) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
                    gravity = Gravity.START
                    setPadding(0, dp(2), 0, 0)
                })
                row.addView(info, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                val recUri = call.recUri
                if (recUri != null && recUri.isNotEmpty()) {
                    val isPlaying = playingRecUri == recUri && mediaPlayer?.isPlaying == true
                    val playBtn = FrameLayout(this).apply {
                        background = roundBg(if (isPlaying) t.accent else t.accentSoft, 20f)
                        addView(VectorIconView(this@MainActivity, if (isPlaying) "pause" else "play", if (isPlaying) Color.WHITE else t.accent), FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
                        attachPressScale(this, 0.88f)
                        setOnClickListener {
                            haptic("light")
                            togglePlayRec(recUri, "$displayName • ${fmtFullDateTime(call.date)}")
                            renderDetailLogs()
                        }
                    }
                    row.addView(playBtn, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginStart = dp(8) })
                }
                logsContainer.addView(row)
                if (idx < shown.lastIndex && showDividers) {
                    logsContainer.addView(View(this).apply { setBackgroundColor(t.divider) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
                }
            }
            if (personCalls.size > detailLogsShown) {
                val moreBtn = TextView(this).apply {
                    text = tr("Show all (${personCalls.size})", "عرض الكل (${personCalls.size})")
                    textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
                    gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(4))
                    setOnClickListener {
                        haptic("light")
                        detailLogsShown = personCalls.size
                        renderDetailLogs()
                    }
                }
                logsContainer.addView(moreBtn)
            }
        }
        renderDetailLogs()
        body.addView(logsCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(14), dp(2), dp(14), dp(14))
        })

        scroll.addView(body)
        mainCol.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        overlay.addView(mainCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // Floating Bottom 4-Action Glass Pill: Favorite | Edit | Share | Block
        val bottomPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassDockBg()
            elevation = dpF(12f)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        fun pillAction(icon: String, iconTint: Int, label: String, textTint: Int, onClick: () -> Unit) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(6), dp(4), dp(6))
                attachPressScale(this, 0.92f)
                setOnClickListener { haptic("light"); onClick() }
            }
            item.addView(VectorIconView(this@MainActivity, icon, iconTint), LinearLayout.LayoutParams(dp(20), dp(20)))
            item.addView(TextView(this).apply {
                text = label
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textTint)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, dp(4), 0, 0)
            })
            bottomPill.addView(item, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }

        val isStarred = matched?.starred == true
        if (matched != null && matched.id.isNotEmpty()) {
            pillAction(
                if (isStarred) "star_filled" else "star",
                if (isStarred) t.amber else t.textSub,
                tr("Favorite", "المفضلة"),
                if (isStarred) t.amber else t.text
            ) {
                toggleContactStarred(matched)
                openContactDetail(displayName, phone)
            }
        }
        pillAction("edit", t.accent, if (matched != null) tr("Edit", "تعديل") else tr("Save", "حفظ"), t.text) {
            openAddEditDialog(matched, phone)
        }
        pillAction("share", t.textSub, tr("Share", "مشاركة"), t.text) {
            try {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "$displayName\n$phone")
                }
                startActivity(Intent.createChooser(share, tr("Share Contact", "مشاركة")))
            } catch (_: Throwable) {}
        }
        val isBlocked = blockedNumbers.any { phoneKey(it) == pk }
        pillAction(
            "block",
            if (isBlocked) t.accent else t.red,
            if (isBlocked) tr("Unblock", "فك الحظر") else tr("Block", "حظر"),
            if (isBlocked) t.accent else t.red
        ) {
            showConfirmBlockSheet(displayName, phone, isBlocked)
        }

        overlay.addView(bottomPill, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            setMargins(dp(16), 0, dp(16), navBarHeight() + dp(12))
        })

        detailOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // Keep floating audio bar on top if recording is currently playing
        audioBarOverlay?.bringToFront()

        overlay.translationY = dpF(40f)
        overlay.alpha = 0f
        overlay.animate().translationY(0f).alpha(1f).setDuration(200L).setInterpolator(DecelerateInterpolator(1.8f)).start()
    }

    private fun showConfirmBlockSheet(displayName: String, phone: String, currentlyBlocked: Boolean) {
        closeEditSheet(immediate = true)
        val t = th()
        val pk = phoneKey(phone)
        val overlay = FrameLayout(this).apply {
            elevation = dpF(35f)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val scrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#66090D16"))
            isClickable = true
            isFocusable = true
            setOnClickListener { haptic("light"); closeEditSheet() }
        }
        overlay.addView(scrim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = glassSheetBg(30f)
            elevation = dpF(20f)
            setPadding(dp(22), dp(14), dp(22), navBarHeight() + dp(22))
            isClickable = true
            isFocusable = true
        }
        sheet.addView(View(this).apply {
            background = roundBg(if (isDark) Color.parseColor("#38FFFFFF") else Color.parseColor("#240F172A"), 3f)
        }, LinearLayout.LayoutParams(dp(40), dp(4)).apply { bottomMargin = dp(16) })

        val iconCircle = FrameLayout(this).apply {
            background = roundBg(if (currentlyBlocked) t.accentSoft else t.redSoft, 28f)
            addView(VectorIconView(this@MainActivity, "block", if (currentlyBlocked) t.accent else t.red), FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
        }
        sheet.addView(iconCircle, LinearLayout.LayoutParams(dp(56), dp(56)).apply { bottomMargin = dp(12) })

        sheet.addView(TextView(this).apply {
            text = if (currentlyBlocked) {
                tr("Unblock $displayName?", "إلغاء حظر $displayName؟")
            } else {
                tr("Block $displayName?", "هل متأكد من حظر $displayName؟")
            }
            textSize = 18.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
        })
        sheet.addView(TextView(this).apply {
            text = if (currentlyBlocked) {
                tr("Calls from $phone will ring normally again.", "سيتم السماح للرقم $phone بالاتصال بك مجدداً.")
            } else {
                tr("Incoming calls from $phone will be rejected automatically.", "سيتم رفض المكالمات الواردة من $phone تلقائياً.")
            }
            textSize = 13.5f
            setTextColor(t.textSub)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(20))
        })

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cancelBtn = TextView(this).apply {
            text = tr("Cancel", "إلغاء")
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            background = roundBg(t.surfaceAlt, 20f, t.border, 1f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this, 0.94f)
            setOnClickListener { haptic("light"); closeEditSheet() }
        }
        btnRow.addView(cancelBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) })

        val confirmBtn = TextView(this).apply {
            text = if (currentlyBlocked) tr("Unblock", "فك الحظر") else tr("Block Number", "حظر الرقم")
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = roundBg(if (currentlyBlocked) t.accent else t.red, 20f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this, 0.94f)
            setOnClickListener {
                haptic("medium")
                closeEditSheet()
                if (currentlyBlocked) {
                    blockedNumbers.removeAll { phoneKey(it) == pk }
                    Toast.makeText(this@MainActivity, tr("Number unblocked", "تم إلغاء الحظر"), Toast.LENGTH_SHORT).show()
                } else {
                    blockedNumbers.add(cleanPhone(phone))
                    Toast.makeText(this@MainActivity, tr("Number blocked", "تم حظر الرقم"), Toast.LENGTH_SHORT).show()
                }
                saveBlocklistPrefs()
                openContactDetail(displayName, phone)
            }
        }
        btnRow.addView(confirmBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        sheet.addView(btnRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        overlay.addView(sheet, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        editOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        scrim.alpha = 0f
        scrim.animate().alpha(1f).setDuration(160L).start()
        sheet.translationY = dpF(200f)
        sheet.animate().translationY(0f).setDuration(200L).setInterpolator(DecelerateInterpolator(2.0f)).start()
    }

    private fun showFullPhotoPreview(bmp: Bitmap, title: String) {
        closeEditSheet(immediate = true)
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#E6070A10"))
            elevation = dpF(35f)
            isClickable = true
            isFocusable = true
            setOnClickListener { haptic("light"); closeEditSheet() }
        }
        val iv = ImageView(this).apply {
            setImageBitmap(bmp)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        overlay.addView(iv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
            setMargins(dp(16), statusBarHeight() + dp(56), dp(16), navBarHeight() + dp(56))
        })
        overlay.addView(TextView(this).apply {
            text = title
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply {
            topMargin = statusBarHeight() + dp(16)
        })
        editOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        overlay.alpha = 0f
        overlay.animate().alpha(1f).setDuration(180L).start()
    }

    private fun closeContactDetail(immediate: Boolean = false) {
        // Note: Do NOT stopAudio() here so recordings continue playing smoothly across screens & background!
        val ov = detailOverlay ?: return
        detailOverlay = null
        detailContact = null
        if (immediate) {
            rootFrame.removeView(ov)
            return
        }
        ov.animate().translationY(dpF(36f)).alpha(0f).setDuration(150L).withEndAction {
            try { rootFrame.removeView(ov) } catch (_: Throwable) {}
        }.start()
    }

    private fun toggleContactStarred(c: ContactItem) {
        if (!hasPerm(Manifest.permission.WRITE_CONTACTS) || c.id.isEmpty()) return
        val newVal = !c.starred
        c.starred = newVal
        ioExec.execute {
            try {
                val cv = android.content.ContentValues().apply { put(ContactsContract.Contacts.STARRED, if (newVal) 1 else 0) }
                contentResolver.update(ContactsContract.Contacts.CONTENT_URI, cv, "${ContactsContract.Contacts._ID}=?", arrayOf(c.id))
            } catch (_: Throwable) {}
        }
    }

    private fun togglePlayRec(uriStr: String, title: String = "") {
        if (playingRecUri == uriStr && mediaPlayer != null) {
            val mp = mediaPlayer!!
            if (mp.isPlaying) {
                mp.pause()
                audioPlayIcon?.let { /* refreshed below */ }
                updateAudioBarPlayState()
            } else {
                mp.start()
                updateAudioBarPlayState()
            }
            return
        }
        stopAudio()
        try {
            val mp = MediaPlayer()
            mp.setDataSource(this, Uri.parse(uriStr))
            mp.prepare()
            if (Build.VERSION.SDK_INT >= 23 && playbackSpeed != 1.0f) {
                try { mp.playbackParams = PlaybackParams().setSpeed(playbackSpeed) } catch (_: Throwable) {}
            }
            mp.setOnCompletionListener {
                updateAudioBarPlayState()
                audioSeekBar?.progress = audioSeekBar?.max ?: 0
            }
            mp.start()
            mediaPlayer = mp
            playingRecUri = uriStr
            playingRecTitle = title.ifBlank { tr("Call Recording", "تسجيل المكالمة") }
            showFloatingAudioPlayer()
        } catch (_: Throwable) {
            Toast.makeText(this, tr("Cannot play recording", "تعذر تشغيل التسجيل"), Toast.LENGTH_SHORT).show()
            stopAudio()
        }
    }

    private fun showFloatingAudioPlayer() {
        audioBarOverlay?.let { try { rootFrame.removeView(it) } catch (_: Throwable) {} }
        val mp = mediaPlayer ?: return
        val t = th()
        val barWrap = FrameLayout(this).apply {
            elevation = dpF(36f)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(24f)
            elevation = dpF(12f)
            setPadding(dp(16), dp(12), dp(14), dp(12))
            isClickable = true
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = playingRecTitle
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        topRow.addView(titleTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val speedTv = TextView(this).apply {
            text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.accent)
            background = roundBg(t.accentSoft, 12f)
            setPadding(dp(9), dp(4), dp(9), dp(4))
            setOnClickListener {
                haptic("light")
                playbackSpeed = when {
                    playbackSpeed < 1.25f -> 1.5f
                    playbackSpeed < 1.75f -> 2.0f
                    else -> 1.0f
                }
                text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x"
                if (Build.VERSION.SDK_INT >= 23) {
                    try { mediaPlayer?.playbackParams = PlaybackParams().setSpeed(playbackSpeed) } catch (_: Throwable) {}
                }
            }
        }
        topRow.addView(speedTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) })

        val closeBtn = FrameLayout(this).apply {
            background = roundBg(t.surfaceAlt, 14f)
            addView(VectorIconView(this@MainActivity, "close", t.textSub), FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER))
            setOnClickListener { haptic("light"); stopAudio() }
        }
        topRow.addView(closeBtn, LinearLayout.LayoutParams(dp(28), dp(28)))
        card.addView(topRow)

        val ctrlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        val playWrap = FrameLayout(this).apply {
            background = roundBg(t.accent, 20f)
            setOnClickListener {
                haptic("light")
                val m = mediaPlayer ?: return@setOnClickListener
                if (m.isPlaying) m.pause() else m.start()
                updateAudioBarPlayState()
            }
        }
        val playIco = VectorIconView(this, "pause", Color.WHITE)
        audioPlayIcon = playIco
        playWrap.addView(playIco, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
        ctrlRow.addView(playWrap, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) })

        val seek = SeekBar(this).apply {
            max = kotlin.math.max(1, mp.duration)
            progress = mp.currentPosition
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) try { mediaPlayer?.seekTo(p) } catch (_: Throwable) {}
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        audioSeekBar = seek
        ctrlRow.addView(seek, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val timeTv = TextView(this).apply {
            text = "0:00 / ${fmtClockMs(mp.duration)}"
            textSize = 11.5f
            setTextColor(t.textSub)
            setPadding(dp(8), 0, 0, 0)
        }
        audioTimeTv = timeTv
        ctrlRow.addView(timeTv)
        card.addView(ctrlRow)

        barWrap.addView(card, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            leftMargin = dp(14)
            rightMargin = dp(14)
            bottomMargin = navBarHeight() + dp(14)
        })
        audioBarOverlay = barWrap
        rootFrame.addView(barWrap, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        card.translationY = dpF(120f)
        card.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator(2.0f)).start()

        startAudioTicker()
    }

    private fun updateAudioBarPlayState() {
        val m = mediaPlayer
        val parent = audioPlayIcon?.parent as? FrameLayout ?: return
        parent.removeAllViews()
        val ico = VectorIconView(this, if (m?.isPlaying == true) "pause" else "play", Color.WHITE)
        audioPlayIcon = ico
        parent.addView(ico, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
    }

    private fun startAudioTicker() {
        audioTicker?.let { mainHandler.removeCallbacks(it) }
        val r = object : Runnable {
            override fun run() {
                val m = mediaPlayer ?: return
                try {
                    val pos = m.currentPosition
                    val dur = max(1, m.duration)
                    audioSeekBar?.max = dur
                    audioSeekBar?.progress = pos
                    audioTimeTv?.text = "${fmtClockMs(pos)} / ${fmtClockMs(dur)}"
                } catch (_: Throwable) {}
                mainHandler.postDelayed(this, 250L)
            }
        }
        audioTicker = r
        mainHandler.post(r)
    }

    private fun fmtClockMs(ms: Int): String {
        val sec = max(0, ms / 1000)
        val m = sec / 60
        val s = sec % 60
        return String.format(Locale.US, "%d:%02d", m, s)
    }

    private fun stopAudio() {
        audioTicker?.let { mainHandler.removeCallbacks(it) }
        audioTicker = null
        try { mediaPlayer?.stop() } catch (_: Throwable) {}
        try { mediaPlayer?.release() } catch (_: Throwable) {}
        mediaPlayer = null
        playingRecUri = null
        audioBarOverlay?.let { try { rootFrame.removeView(it) } catch (_: Throwable) {} }
        audioBarOverlay = null
        audioSeekBar = null
        audioTimeTv = null
        audioPlayIcon = null
    }

    // ==================== LIQUID GLASS NEW / EDIT CONTACT SHEET ====================
    private fun openAddEditDialog(contact: ContactItem?, prefillPhone: String) {
        closeEditSheet(immediate = true)
        val t = th()
        val overlay = FrameLayout(this).apply {
            elevation = dpF(34f)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }

        val scrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#66090D16"))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic("light")
                closeEditSheet()
            }
        }
        overlay.addView(scrim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSheetBg(32f)
            elevation = dpF(20f)
            setPadding(dp(20), dp(10), dp(20), navBarHeight() + dp(24))
            isClickable = true
            isFocusable = true
        }

        // Handle
        val handle = View(this).apply {
            background = roundBg(if (isDark) Color.parseColor("#38FFFFFF") else Color.parseColor("#240F172A"), 3f)
        }
        sheet.addView(handle, LinearLayout.LayoutParams(dp(40), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(12)
        })

        // Top Bar: Cancel | Title | Save Pill
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }
        val cancelBtn = TextView(this).apply {
            text = tr("Cancel", "إلغاء")
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.textSub)
            setPadding(dp(4), dp(8), dp(12), dp(8))
            setOnClickListener { haptic("light"); closeEditSheet() }
        }
        topRow.addView(cancelBtn)

        topRow.addView(TextView(this).apply {
            text = if (contact == null) tr("New Contact", "جهة اتصال جديدة") else tr("Edit Contact", "تعديل جهة الاتصال")
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val nameEt = EditText(this).apply {
            hint = tr("Full name", "الاسم بالكامل")
            setText(contact?.name ?: "")
            textSize = 15.5f
            setTextColor(t.text)
            setHintTextColor(t.textMuted)
            background = roundBg(t.surfaceAlt, 16f, t.border, 1f)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            isSingleLine = true
        }
        val phoneEt = EditText(this).apply {
            hint = tr("Phone number", "رقم الهاتف")
            inputType = InputType.TYPE_CLASS_PHONE
            setText(contact?.phone ?: prefillPhone)
            textSize = 15.5f
            setTextColor(t.text)
            setHintTextColor(t.textMuted)
            textDirection = View.TEXT_DIRECTION_LTR
            background = roundBg(t.surfaceAlt, 16f, t.border, 1f)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            isSingleLine = true
        }

        val saveBtn = TextView(this).apply {
            text = tr("Save", "حفظ")
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = roundBg(t.accent, 18f)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            attachPressScale(this, 0.92f)
            setOnClickListener {
                val n = nameEt.text.toString().trim()
                val p = cleanPhone(phoneEt.text.toString())
                if (p.isEmpty()) {
                    Toast.makeText(this@MainActivity, tr("Enter a phone number", "أدخل رقم الهاتف أولاً"), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                haptic("confirm")
                val finalName = n.ifEmpty { p }
                closeEditSheet()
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
                Toast.makeText(this@MainActivity, tr("Saved", "تم الحفظ"), Toast.LENGTH_SHORT).show()
            }
        }
        topRow.addView(saveBtn)
        sheet.addView(topRow)

        // Centered Live Avatar Preview + Photo Pill Actions
        val curPhone = contact?.phone ?: prefillPhone
        val pk = phoneKey(curPhone)
        val previewAv = AvatarView(this).apply {
            setPhoto(if (pk.isNotEmpty()) getContactPhoto(curPhone) else null)
            elevation = dpF(4f)
        }
        sheet.addView(previewAv, LinearLayout.LayoutParams(dp(78), dp(78)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(10)
        })

        val photoBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        }
        val pickBtn = TextView(this).apply {
            text = tr("Choose Photo", "اختيار صورة")
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.accent)
            background = roundBg(t.accentSoft, 16f)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            attachPressScale(this, 0.93f)
            setOnClickListener {
                val targetPk = phoneKey(phoneEt.text.toString()).ifEmpty { pk }
                if (targetPk.isEmpty()) {
                    Toast.makeText(this@MainActivity, tr("Enter phone number first", "أدخل رقم الهاتف أولاً"), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                photoPickTargetKey = targetPk
                photoPickCallback = {
                    previewAv.setPhoto(getContactPhoto(targetPk))
                    detailContact?.let { openContactDetail(it, true) }
                }
                val i = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                try { startActivityForResult(i, PHOTO_PICK_REQ) } catch (_: Throwable) {}
            }
        }
        photoBtnRow.addView(pickBtn)

        val hasPhoto = pk.isNotEmpty() && getContactPhoto(curPhone) != null
        if (hasPhoto) {
            val remBtn = TextView(this).apply {
                text = tr("Remove", "حذف الصورة")
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.red)
                background = roundBg(t.redSoft, 16f)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                attachPressScale(this, 0.93f)
                setOnClickListener {
                    haptic("light")
                    removeContactPhoto(curPhone)
                    previewAv.setPhoto(null)
                    phoneAdapter.notifyDataSetChanged()
                    contactsAdapter.notifyDataSetChanged()
                    detailContact?.let { openContactDetail(it, true) }
                    Toast.makeText(this@MainActivity, tr("Photo removed", "تم حذف الصورة"), Toast.LENGTH_SHORT).show()
                }
            }
            photoBtnRow.addView(remBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(10) })
        }
        sheet.addView(photoBtnRow)

        // Form Fields with Calm Labels
        fun fieldLabel(txt: String) {
            sheet.addView(TextView(this).apply {
                text = txt
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.textSub)
                setPadding(dp(4), dp(4), dp(4), dp(6))
            })
        }
        fieldLabel(tr("Name", "الاسم"))
        sheet.addView(nameEt, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        })
        fieldLabel(tr("Phone Number", "رقم الهاتف"))
        sheet.addView(phoneEt, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(6)
        })

        overlay.addView(sheet, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        editOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        scrim.alpha = 0f
        scrim.animate().alpha(1f).setDuration(180L).start()
        sheet.translationY = dpF(260f)
        sheet.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator(2.0f)).start()
    }

    private fun showConfirmCallSheet(name: String, phone: String) {
        closeEditSheet(immediate = true)
        val t = th()
        val overlay = FrameLayout(this).apply {
            elevation = dpF(34f)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val scrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#66090D16"))
            isClickable = true
            isFocusable = true
            setOnClickListener { haptic("light"); closeEditSheet() }
        }
        overlay.addView(scrim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = glassSheetBg(30f)
            elevation = dpF(20f)
            setPadding(dp(22), dp(14), dp(22), navBarHeight() + dp(22))
            isClickable = true
            isFocusable = true
        }
        val handle = View(this).apply {
            background = roundBg(if (isDark) Color.parseColor("#38FFFFFF") else Color.parseColor("#240F172A"), 3f)
        }
        sheet.addView(handle, LinearLayout.LayoutParams(dp(40), dp(4)).apply { bottomMargin = dp(16) })

        sheet.addView(TextView(this).apply {
            text = tr("Confirm Call", "تأكيد الاتصال")
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.textSub)
            gravity = Gravity.CENTER
        })
        sheet.addView(TextView(this).apply {
            text = name.ifBlank { phone }
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(2))
        })
        if (cleanPhone(name) != cleanPhone(phone)) {
            sheet.addView(TextView(this).apply {
                text = phone
                textSize = 14f
                setTextColor(t.textSub)
                gravity = Gravity.CENTER
                textDirection = View.TEXT_DIRECTION_LTR
            })
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(20), 0, 0)
        }
        val cancelBtn = TextView(this).apply {
            text = tr("Cancel", "إلغاء")
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            background = roundBg(t.surfaceAlt, 20f, t.border, 1f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this, 0.94f)
            setOnClickListener { haptic("light"); closeEditSheet() }
        }
        btnRow.addView(cancelBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) })

        val callBtn = TextView(this).apply {
            text = tr("Call Now", "اتصال الآن")
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = roundBg(t.green, 20f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this, 0.94f)
            setOnClickListener {
                haptic("medium")
                closeEditSheet()
                placeCall(phone)
            }
        }
        btnRow.addView(callBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        sheet.addView(btnRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        overlay.addView(sheet, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        editOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        scrim.alpha = 0f
        scrim.animate().alpha(1f).setDuration(160L).start()
        sheet.translationY = dpF(200f)
        sheet.animate().translationY(0f).setDuration(200L).setInterpolator(DecelerateInterpolator(2.0f)).start()
    }

    private fun closeEditSheet(immediate: Boolean = false) {
        val ov = editOverlay ?: return
        editOverlay = null
        if (immediate) {
            try { rootFrame.removeView(ov) } catch (_: Throwable) {}
            return
        }
        ov.animate().alpha(0f).setDuration(150L).withEndAction {
            try { rootFrame.removeView(ov) } catch (_: Throwable) {}
        }.start()
    }

    // ==================== NATIVE ANALYTICS DASHBOARD (CALLS >= 1s ONLY) ====================
    private fun renderStatsUI() {
        val t = th()
        val ar = isAr()
        statsContent.removeAllViews()
        statsContent.layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        val now = Calendar.getInstance()
        now.set(Calendar.HOUR_OF_DAY, 0); now.set(Calendar.MINUTE, 0); now.set(Calendar.SECOND, 0); now.set(Calendar.MILLISECOND, 0)
        val todayStart = now.timeInMillis
        val cutoff = if (statsPeriod == "all") 0L else todayStart - (max(1, statsPeriod.toIntOrNull() ?: 1) - 1) * 86400000L

        val allPeriod = if (cutoff > 0L) allCalls.filter { it.date >= cutoff } else allCalls
        val list = allPeriod.filter { it.duration >= 1 } // Connected calls (>= 1 second)
        val outAttempts = allPeriod.count { it.type == "outgoing" && it.duration == 0 }
        val missedCnt = allPeriod.count { it.type == "missed" }

        statsSubTv?.text = if (ar) {
            "${list.size} مكالمة مكتملة  •  $outAttempts محاولة صادرة  •  $missedCnt فائتة"
        } else {
            "${list.size} connected  •  $outAttempts attempts  •  $missedCnt missed"
        }

        var totalSec = 0
        var outSec = 0
        var inSec = 0
        var outC = 0
        var inC = 0
        var recC = 0
        var longest: CallItem? = null
        var minTs = Long.MAX_VALUE
        var maxTs = 0L
        val byPerson = HashMap<String, Triple<String, String, IntArray>>() // name, phone, [sec, calls]
        val byDay = HashMap<String, Pair<Int, Long>>() // count, ts
        val hours = IntArray(24)
        val cal = Calendar.getInstance()

        for (c in list) {
            totalSec += c.duration
            if (c.type == "outgoing") { outC++; outSec += c.duration } else { inC++; inSec += c.duration }
            if (c.recUri != null) recC++
            if (longest == null || c.duration > longest.duration) longest = c
            if (c.date > 0L) {
                if (c.date < minTs) minTs = c.date
                if (c.date > maxTs) maxTs = c.date
                cal.timeInMillis = c.date
                hours[cal.get(Calendar.HOUR_OF_DAY)]++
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
            background = glassCardBg(22f)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        // 1. Hero Talk Time Card
        val heroCard = makeCard()
        heroCard.addView(TextView(this).apply {
            text = tr("Total Talk Time", "إجمالي وقت المكالمات"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub)
            gravity = Gravity.START
        })
        heroCard.addView(TextView(this).apply {
            text = fmtDur(totalSec).ifEmpty { tr("0s", "0 ث") }; textSize = 30f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
            gravity = Gravity.START
            setPadding(0, dp(4), 0, dp(6))
        })
        val equivTxt = fmtTalkEquiv(totalSec)
        heroCard.addView(TextView(this).apply {
            text = equivTxt; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
            background = roundBg(t.accentSoft, 14f)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) })

        val subGrid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun subCol(v: String, l: String): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            addView(TextView(this@MainActivity).apply { text = v; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text); gravity = Gravity.START })
            addView(TextView(this@MainActivity).apply { text = l; textSize = 11f; setTextColor(t.textSub); gravity = Gravity.START; setPadding(0, dp(2), 0, 0) })
        }
        subGrid.addView(subCol(fmtDur(avgCall).ifEmpty { tr("0s", "0 ث") }, tr("Avg Call", "متوسط المكالمة")), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        subGrid.addView(subCol(fmtDur(avgDay).ifEmpty { tr("0s", "0 ث") }, tr("Daily Avg", "المتوسط اليومي")), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        subGrid.addView(subCol("${byDay.size}", tr("Active Days", "أيام النشاط")), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        heroCard.addView(subGrid)
        statsContent.addView(heroCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

        // 2. KPI 2x2 Grid (Strictly separating Connected >= 1s vs Outgoing Attempts & Missed)
        fun kpiPair(v1: String, l1: String, s1: String, c1: Int, v2: String, l2: String, s2: String, c2: Int, onClick1: (() -> Unit)? = null) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val card1 = makeCard().apply {
                addView(TextView(this@MainActivity).apply { text = v1; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(c1); gravity = Gravity.START })
                addView(TextView(this@MainActivity).apply { text = l1; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub); gravity = Gravity.START; setPadding(0, dp(2), 0, 0) })
                if (s1.isNotEmpty()) addView(TextView(this@MainActivity).apply { text = s1; textSize = 11.5f; setTextColor(t.textMuted); maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.START; setPadding(0, dp(2), 0, 0) })
                if (onClick1 != null) setOnClickListener { haptic("light"); onClick1() }
            }
            val card2 = makeCard().apply {
                addView(TextView(this@MainActivity).apply { text = v2; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(c2); gravity = Gravity.START })
                addView(TextView(this@MainActivity).apply { text = l2; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub); gravity = Gravity.START; setPadding(0, dp(2), 0, 0) })
                if (s2.isNotEmpty()) addView(TextView(this@MainActivity).apply { text = s2; textSize = 11.5f; setTextColor(t.textMuted); maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.START; setPadding(0, dp(2), 0, 0) })
            }
            row.addView(card1, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
            row.addView(card2, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(6) })
            statsContent.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })
        }

        kpiPair(
            list.size.toString(), tr("Connected Calls", "مكالمات مكتملة (≥1ث)"), tr("Answer rate $rate%", "نسبة الرد $rate%"), t.text,
            outAttempts.toString(), tr("Outgoing Attempts", "محاولات بدون رد"), tr("Missed: $missedCnt", "فائتة: $missedCnt"), if (outAttempts > 0) t.amber else t.textMuted
        )

        val bestLongest = longest
        val busiest = byDay.values.maxByOrNull { it.first }
        val busiestDate = if (busiest != null) SimpleDateFormat(if (ar) "d MMM" else "MMM d", if (ar) Locale("ar", "EG") else Locale.US).format(Date(busiest.second)) else "-"
        kpiPair(
            if (bestLongest != null) fmtDur(bestLongest.duration) else tr("0s", "0 ث"), tr("Longest Call", "أطول مكالمة"), bestLongest?.name ?: "-", t.accent,
            if (busiest != null) "${busiest.first}" else "0", tr("Busiest Day", "أكثر يوم مزدحم"), busiestDate, t.green,
            onClick1 = if (bestLongest != null) {
                {
                    val pk = phoneKey(bestLongest.phone)
                    openContactDetail(contactsByKey[pk] ?: ContactItem("p_$pk", bestLongest.name, bestLongest.phone, false), false)
                }
            } else null
        )

        // 3. Call Breakdown Donut + Outgoing vs Incoming Talk Time Split
        val donutCard = makeCard()
        donutCard.addView(TextView(this).apply {
            text = tr("CONNECTED BREAKDOWN", "توزيع المكالمات المكتملة"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub)
            gravity = Gravity.START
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
            text = "●  ${tr("Outgoing", "صادرة")}: $outC (${((outC / tot) * 100).roundToInt()}%) • ${fmtDur(outSec).ifEmpty { tr("0s", "0 ث") }}"
            textSize = 13.2f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.green); gravity = Gravity.START
        })
        leg.addView(TextView(this).apply {
            text = "●  ${tr("Incoming", "واردة")}: $inC (${((inC / tot) * 100).roundToInt()}%) • ${fmtDur(inSec).ifEmpty { tr("0s", "0 ث") }}"
            textSize = 13.2f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent); gravity = Gravity.START
            setPadding(0, dp(8), 0, dp(8))
        })
        leg.addView(TextView(this).apply {
            text = "●  ${tr("Recorded", "مسجّلة")}: $recC  •  ${tr("People", "أشخاص")}: ${byPerson.size}"
            textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub); gravity = Gravity.START
        })
        dRow.addView(leg, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        donutCard.addView(dRow)
        statsContent.addView(donutCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

        // 4. Top 5 People
        val topCard = makeCard()
        val topHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topHdr.addView(TextView(this).apply {
            text = tr("TOP 5 PEOPLE", "أكثر 5 أشخاص"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub); gravity = Gravity.START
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
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.START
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

        // 5. Peak Activity 24h Chart with Clear AM/PM Axis + Human-Readable Peak Window
        val peakCard = makeCard()
        val maxH = hours.maxOrNull() ?: 0
        val bestHr = if (maxH > 0) hours.indexOf(maxH) else -1
        fun fmtHr12(h: Int): String {
            val h12 = if (h % 12 == 0) 12 else h % 12
            return if (ar) "$h12 ${if (h >= 12) "م" else "ص"}" else "$h12 ${if (h >= 12) "PM" else "AM"}"
        }
        val periodName = when (bestHr) {
            in 5..11 -> tr("Morning", "الصباح")
            in 12..16 -> tr("Afternoon", "الظهيرة")
            in 17..21 -> tr("Evening", "المساء")
            else -> tr("Late Night", "آخر الليل")
        }
        val hrTxt = if (bestHr >= 0) {
            if (ar) "الذروة: $periodName (${fmtHr12(bestHr)})" else "Peak: $periodName (${fmtHr12(bestHr)})"
        } else ""
        val pkHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        pkHdr.addView(TextView(this).apply {
            text = tr("PEAK HOURS (24H)", "أوقات الذروة (24 ساعة)"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textSub); gravity = Gravity.START
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        pkHdr.addView(TextView(this).apply { text = hrTxt; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent) })
        peakCard.addView(pkHdr, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

        val chart = MiniBarChartView(this).apply { values = hours; hotIndex = bestHr }
        peakCard.addView(chart, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(74)))
        val axis = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(0, dp(6), 0, 0)
        }
        val axisLbls = if (ar) arrayOf("12 ص", "6 ص", "12 م", "6 م", "11 م") else arrayOf("12 AM", "6 AM", "12 PM", "6 PM", "11 PM")
        for (al in axisLbls) {
            axis.addView(TextView(this).apply { text = al; textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.textMuted); gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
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
    private fun saveBlocklistPrefs() {
        blockPrefs.edit()
            .putBoolean("block_unknown", blockUnknown)
            .putStringSet("blocked_numbers", HashSet(blockedNumbers))
            .apply()
    }

    private fun checkClipboardBanner() {
        val box = clipBannerBox ?: return
        if (!clipBannerEnabled || activeTab != "phone") { box.visibility = View.GONE; return }
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim() ?: ""
            val cleaned = cleanPhone(clip)
            val digits = cleaned.replace(Regex("[^0-9]"), "")
            if (digits.length in 7..16 && cleaned != dismissedClipNum) {
                val t = th()
                box.removeAllViews()
                box.background = glassCardBg(18f)
                box.addView(VectorIconView(this, "copy", t.accent), LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(10) })
                val txtCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                txtCol.addView(TextView(this).apply {
                    text = tr("Copied number", "رقم من الحافظة"); textSize = 11f; setTextColor(t.textSub)
                })
                txtCol.addView(TextView(this).apply {
                    text = cleaned; textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text); textDirection = View.TEXT_DIRECTION_LTR
                })
                box.addView(txtCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                val callPill = TextView(this).apply {
                    text = tr("Call", "اتصال"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
                    background = roundBg(t.green, 14f); setPadding(dp(12), dp(6), dp(12), dp(6))
                    setOnClickListener { haptic("light"); placeCall(cleaned) }
                }
                box.addView(callPill, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) })

                val xBtn = FrameLayout(this).apply {
                    addView(VectorIconView(this@MainActivity, "close", t.textMuted), FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER))
                    setOnClickListener { dismissedClipNum = cleaned; box.visibility = View.GONE }
                }
                box.addView(xBtn, LinearLayout.LayoutParams(dp(28), dp(28)))
                box.setOnClickListener { openDialpad(cleaned) }
                box.visibility = View.VISIBLE
            } else {
                box.visibility = View.GONE
            }
        } catch (_: Throwable) {
            box.visibility = View.GONE
        }
    }

    private fun exportContactsVcf() {
        if (allContacts.isEmpty()) {
            Toast.makeText(this, tr("No contacts to export", "لا توجد جهات اتصال للتصدير"), Toast.LENGTH_SHORT).show()
            return
        }
        ioExec.execute {
            try {
                val sb = StringBuilder()
                for (c in allContacts) {
                    sb.append("BEGIN:VCARD\r\nVERSION:3.0\r\n")
                    sb.append("FN:").append(c.name).append("\r\n")
                    sb.append("TEL;TYPE=CELL:").append(c.phone).append("\r\n")
                    sb.append("END:VCARD\r\n")
                }
                mainHandler.post {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/x-vcard"
                        putExtra(Intent.EXTRA_SUBJECT, "Kdial Contacts Backup.vcf")
                        putExtra(Intent.EXTRA_TEXT, sb.toString())
                    }
                    startActivity(Intent.createChooser(intent, tr("Export Contacts (.vcf)", "تصدير جهات الاتصال")))
                }
            } catch (_: Throwable) {
                mainHandler.post { Toast.makeText(this, tr("Export failed", "تعذر التصدير"), Toast.LENGTH_SHORT).show() }
            }
        }
    }

    private fun requestCallScreeningRole() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val rm = getSystemService(Context.ROLE_SERVICE) as? RoleManager
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                    if (rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                        Toast.makeText(this, tr("Call Blocker is already active", "حظر المكالمات مفعّل بالفعل"), Toast.LENGTH_SHORT).show()
                    } else {
                        startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 2003)
                    }
                    return
                }
            }
            Toast.makeText(this, tr("Not supported on this Android version", "غير مدعوم على هذا الإصدار"), Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
            Toast.makeText(this, tr("Could not open Call Blocker settings", "تعذر فتح إعدادات حظر المكالمات"), Toast.LENGTH_SHORT).show()
        }
    }

    // ==================== FULL-SCREEN LIQUID GLASS SETTINGS ====================
    private fun openSettings() {
        closeSettings(immediate = true)
        val t = th()
        val overlay = FrameLayout(this).apply {
            background = appBgDrawable()
            elevation = dpF(28f)
            isClickable = true
            isFocusable = true
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }

        val rootCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Glass Top Header
        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassHeaderBg()
            setPadding(dp(14), statusBarHeight() + dp(10), dp(14), dp(12))
            elevation = dpF(4f)
        }
        val backBtn = FrameLayout(this).apply {
            background = glassKeyBg(20f)
            addView(VectorIconView(this@MainActivity, "back", t.text), FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
            attachPressScale(this, 0.90f)
            setOnClickListener { haptic("light"); closeSettings() }
        }
        hdr.addView(backBtn, LinearLayout.LayoutParams(dp(40), dp(40)))
        hdr.addView(TextView(this).apply {
            text = tr("Settings", "الإعدادات")
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        hdr.addView(View(this), LinearLayout.LayoutParams(dp(40), dp(40)))
        rootCol.addView(hdr)

        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), navBarHeight() + dp(30))
        }

        fun groupTitle(txt: String) {
            body.addView(TextView(this).apply {
                text = txt.uppercase(Locale.getDefault())
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.06f
                setTextColor(t.textSub)
                setPadding(dp(6), dp(12), dp(6), dp(6))
            })
        }

        fun glassCard(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(22f)
            elevation = dpF(3f)
            setPadding(dp(16), dp(6), dp(16), dp(6))
        }

        fun segControl(options: List<Pair<String, String>>, current: String, onSelect: (String) -> Unit): LinearLayout {
            val seg = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = roundBg(t.surfaceAlt, 14f, t.border, 1f)
                setPadding(dp(3), dp(3), dp(3), dp(3))
            }
            for ((value, label) in options) {
                val active = value == current
                val btn = TextView(this).apply {
                    text = label
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(if (active) t.chipActiveText else t.textSub)
                    background = if (active) roundBg(t.chipActiveBg, 11f) else null
                    setPadding(dp(8), dp(9), dp(8), dp(9))
                    setOnClickListener {
                        if (value != current) {
                            haptic("light")
                            onSelect(value)
                        }
                    }
                }
                seg.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            }
            return seg
        }

        fun glassSwitch(checked: Boolean, onToggle: (Boolean) -> Unit): FrameLayout {
            var state = checked
            val track = FrameLayout(this).apply {
                background = roundBg(if (state) t.green else t.surfaceAlt, 16f, t.border, 1f)
                setPadding(dp(3), dp(3), dp(3), dp(3))
            }
            val thumb = View(this).apply {
                background = roundBg(Color.WHITE, 13f)
                elevation = dpF(3f)
            }
            val lp = FrameLayout.LayoutParams(dp(24), dp(24), if (state) Gravity.END or Gravity.CENTER_VERTICAL else Gravity.START or Gravity.CENTER_VERTICAL)
            track.addView(thumb, lp)
            track.setOnClickListener {
                haptic("light")
                state = !state
                track.background = roundBg(if (state) t.green else t.surfaceAlt, 16f, t.border, 1f)
                (thumb.layoutParams as FrameLayout.LayoutParams).gravity = (if (state) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
                thumb.requestLayout()
                onToggle(state)
            }
            return track
        }

        fun addDiv(card: LinearLayout) {
            card.addView(View(this).apply { setBackgroundColor(t.divider) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        }

        // ---- 1. Appearance & Language ----
        groupTitle(tr("Appearance & Language", "المظهر واللغة"))
        val appCard = glassCard()

        // Language
        val langBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(12)) }
        langBox.addView(TextView(this).apply { text = tr("Language", "اللغة"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text); setPadding(0, 0, 0, dp(8)) })
        langBox.addView(segControl(listOf("auto" to tr("Auto", "تلقائي"), "ar" to "العربية", "en" to "English"), langMode) {
            langMode = it
            prefs.edit().putString("lang", langMode).apply()
            closeSettings(immediate = true)
            recreateUI()
            openSettings()
        })
        appCard.addView(langBox)
        addDiv(appCard)

        // Avatar Shape
        val shapeBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(12)) }
        shapeBox.addView(TextView(this).apply { text = tr("Avatar Shape", "شكل الصور"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text); setPadding(0, 0, 0, dp(8)) })
        shapeBox.addView(segControl(listOf("squircle" to tr("Squircle", "مربع دائري"), "circle" to tr("Circle", "دائرة")), if (avatarSquircle) "squircle" else "circle") {
            avatarSquircle = (it == "squircle")
            prefs.edit().putBoolean("squircle", avatarSquircle).apply()
            closeSettings(immediate = true)
            recreateUI()
            openSettings()
        })
        appCard.addView(shapeBox)
        addDiv(appCard)

        // Dark Mode
        val darkRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val darkLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        darkLbls.addView(TextView(this).apply { text = tr("Dark Mode", "الوضع الليلي"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        darkLbls.addView(TextView(this).apply { text = tr("Obsidian Liquid Glass theme", "ثيم الزجاج السائل الداكن"); textSize = 12f; setTextColor(t.textSub) })
        darkRow.addView(darkLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        darkRow.addView(glassSwitch(isDark) {
            isDark = it
            prefs.edit().putBoolean("dark", isDark).apply()
            closeSettings(immediate = true)
            recreateUI()
            openSettings()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        appCard.addView(darkRow)
        addDiv(appCard)

        // Show Row Dividers
        val divRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val divLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        divLbls.addView(TextView(this).apply { text = tr("Show Row Dividers", "الخطوط الفاصلة بين الصفوف"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        divLbls.addView(TextView(this).apply { text = tr("Hide for a cleaner floating list look", "إخفاؤها يعطي شكلاً أنظف للقوائم"); textSize = 12f; setTextColor(t.textSub) })
        divRow.addView(divLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        divRow.addView(glassSwitch(showDividers) {
            showDividers = it
            prefs.edit().putBoolean("show_dividers", showDividers).apply()
            phoneAdapter.notifyDataSetChanged()
            contactsAdapter.notifyDataSetChanged()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        appCard.addView(divRow)
        addDiv(appCard)

        // Compact Mode
        val cmpRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val cmpLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cmpLbls.addView(TextView(this).apply { text = tr("Compact Rows", "الوضع المدمج"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        cmpLbls.addView(TextView(this).apply { text = tr("Show more calls and contacts per screen", "عرض مكالمات وجهات اتصال أكثر في الشاشة"); textSize = 12f; setTextColor(t.textSub) })
        cmpRow.addView(cmpLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        cmpRow.addView(glassSwitch(compactMode) {
            compactMode = it
            prefs.edit().putBoolean("compact_mode", compactMode).apply()
            phoneAdapter.notifyDataSetChanged()
            contactsAdapter.notifyDataSetChanged()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        appCard.addView(cmpRow)
        body.addView(appCard)

        // ---- 2. Calling & Behavior ----
        groupTitle(tr("Calling & Behavior", "المكالمات والسلوك"))
        val callCard = glassCard()

        val tapBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(12)) }
        tapBox.addView(TextView(this).apply { text = tr("Tap Row Action", "الضغط على المكالمة"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text); setPadding(0, 0, 0, dp(8)) })
        tapBox.addView(segControl(listOf("detail" to tr("Open Contact", "فتح التفاصيل"), "call" to tr("Call Directly", "اتصال مباشر")), tapAction) {
            tapAction = it
            prefs.edit().putString("tap_action", tapAction).apply()
            openSettings()
        })
        callCard.addView(tapBox)
        addDiv(callCard)

        val confirmRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val confirmLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        confirmLbls.addView(TextView(this).apply { text = tr("Confirm Before Calling", "تأكيد قبل الاتصال"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        confirmLbls.addView(TextView(this).apply { text = tr("Prevent accidental taps in direct-call mode", "تجنب الاتصال بالغلط عند الضغط المباشر"); textSize = 12f; setTextColor(t.textSub) })
        confirmRow.addView(confirmLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        confirmRow.addView(glassSwitch(confirmDirectCall) {
            confirmDirectCall = it
            prefs.edit().putBoolean("confirm_call", confirmDirectCall).apply()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        callCard.addView(confirmRow)
        addDiv(callCard)

        val hapRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val hapLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        hapLbls.addView(TextView(this).apply { text = tr("Haptic Feedback", "الاهتزاز الخفيف"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        hapLbls.addView(TextView(this).apply { text = tr("Subtle tactile response on buttons", "اهتزاز ناعم عند الضغط على الأزرار"); textSize = 12f; setTextColor(t.textSub) })
        hapRow.addView(hapLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        hapRow.addView(glassSwitch(hapticsEnabled) {
            hapticsEnabled = it
            prefs.edit().putBoolean("haptics", hapticsEnabled).apply()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        callCard.addView(hapRow)
        addDiv(callCard)

        // Group Repeated Calls
        val grpRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val grpLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        grpLbls.addView(TextView(this).apply { text = tr("Group Repeated Calls", "تجميع المكالمات المتكررة"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        grpLbls.addView(TextView(this).apply { text = tr("Collapse same-day calls per contact", "دمج مكالمات نفس الشخص في نفس اليوم"); textSize = 12f; setTextColor(t.textSub) })
        grpRow.addView(grpLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        grpRow.addView(glassSwitch(groupCalls) {
            groupCalls = it
            prefs.edit().putBoolean("group_calls", groupCalls).apply()
            rebuildPhoneRows()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        callCard.addView(grpRow)
        addDiv(callCard)

        // Show SIM Badge
        val simRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val simLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        simLbls.addView(TextView(this).apply { text = tr("Show SIM Badge", "إظهار شارة الشريحة (SIM)"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        simLbls.addView(TextView(this).apply { text = tr("Display SIM 1 / SIM 2 tag on call rows", "عرض رقم الشريحة بجانب كل مكالمة"); textSize = 12f; setTextColor(t.textSub) })
        simRow.addView(simLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        simRow.addView(glassSwitch(showSimBadge) {
            showSimBadge = it
            prefs.edit().putBoolean("show_sim", showSimBadge).apply()
            phoneAdapter.notifyDataSetChanged()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        callCard.addView(simRow)
        addDiv(callCard)

        // Clipboard Number Banner
        val clpRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val clpLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        clpLbls.addView(TextView(this).apply { text = tr("Clipboard Number Detection", "كشف الأرقام المنسوخة"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        clpLbls.addView(TextView(this).apply { text = tr("Quick-call banner when you copy a number", "إظهار شريط اتصال سريع عند نسخ أي رقم"); textSize = 12f; setTextColor(t.textSub) })
        clpRow.addView(clpLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        clpRow.addView(glassSwitch(clipBannerEnabled) {
            clipBannerEnabled = it
            prefs.edit().putBoolean("clip_banner", clipBannerEnabled).apply()
            checkClipboardBanner()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        callCard.addView(clpRow)
        addDiv(callCard)

        val ccRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val ccLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ccLbls.addView(TextView(this).apply { text = tr("Default Country Code", "كود الدولة الافتراضي"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        ccLbls.addView(TextView(this).apply { text = tr("Used for WhatsApp & Telegram", "يُستخدم لواتساب وتليجرام"); textSize = 12f; setTextColor(t.textSub) })
        ccRow.addView(ccLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val ccInput = EditText(this).apply {
            setText(countryCode)
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            background = roundBg(t.surfaceAlt, 12f, t.border, 1f)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            inputType = InputType.TYPE_CLASS_PHONE
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val v = s?.toString()?.trim() ?: ""
                    if (v.isNotEmpty()) {
                        countryCode = v
                        prefs.edit().putString("cc", countryCode).apply()
                    }
                }
            })
        }
        ccRow.addView(ccInput, LinearLayout.LayoutParams(dp(76), dp(38)))
        callCard.addView(ccRow)
        body.addView(callCard)

        // ---- 3. Call Blocking ----
        groupTitle(tr("Call Blocking", "حظر المكالمات"))
        val blockCard = glassCard()

        val roleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val roleLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        roleLbls.addView(TextView(this).apply { text = tr("Enable Call Blocker Role", "تفعيل حظر المكالمات"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        roleLbls.addView(TextView(this).apply { text = tr("Block calls natively while keeping ODialer", "حظر تلقائي مع بقاء ODialer"); textSize = 12f; setTextColor(t.textSub) })
        roleRow.addView(roleLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val roleBtn = TextView(this).apply {
            text = tr("Enable", "تفعيل"); textSize = 13f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            background = roundBg(t.accent, 16f); setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { haptic("light"); requestCallScreeningRole() }
        }
        roleRow.addView(roleBtn)
        blockCard.addView(roleRow)
        addDiv(blockCard)

        val unkRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
        val unkLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        unkLbls.addView(TextView(this).apply { text = tr("Block Hidden / Unknown", "حظر الأرقام المخفية"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        unkLbls.addView(TextView(this).apply { text = tr("Auto-reject private callers", "رفض تلقائي للأرقام الخاصة"); textSize = 12f; setTextColor(t.textSub) })
        unkRow.addView(unkLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        unkRow.addView(glassSwitch(blockUnknown) {
            blockUnknown = it
            saveBlocklistPrefs()
        }, LinearLayout.LayoutParams(dp(52), dp(30)))
        blockCard.addView(unkRow)
        addDiv(blockCard)

        // Blocked Numbers List (Unblock-only; blocking is done cleanly from Contact Detail)
        val blkBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(12)) }
        blkBox.addView(TextView(this).apply {
            text = "${tr("Blocked Numbers", "الأرقام المحظورة")} (${blockedNumbers.size})"
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text); setPadding(0, 0, 0, dp(6))
        })
        if (blockedNumbers.isEmpty()) {
            blkBox.addView(TextView(this).apply {
                text = tr("No blocked numbers. You can block any caller directly from their contact page.", "لا توجد أرقام محظورة. يمكنك حظر أي رقم مباشرة من صفحة تفاصيله.")
                textSize = 12.5f; setTextColor(t.textMuted); setPadding(0, dp(2), 0, dp(4))
            })
        } else {
            for (bn in blockedNumbers.toList()) {
                val itemRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(8), dp(2), dp(6))
                }
                itemRow.addView(TextView(this).apply { text = bn; textSize = 14f; setTextColor(t.text); textDirection = View.TEXT_DIRECTION_LTR }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                itemRow.addView(TextView(this).apply {
                    text = tr("Unblock", "فك الحظر"); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.accent)
                    background = roundBg(t.accentSoft, 12f); setPadding(dp(12), dp(5), dp(12), dp(5))
                    setOnClickListener {
                        haptic("light")
                        blockedNumbers.remove(bn)
                        saveBlocklistPrefs()
                        openSettings()
                    }
                })
                blkBox.addView(itemRow)
            }
        }
        blockCard.addView(blkBox)
        body.addView(blockCard)

        // ---- 4. Data & Backup ----
        groupTitle(tr("Data & Backup", "النسخ الاحتياطي"))
        val dataCard = glassCard()
        val expRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener { haptic("light"); exportContactsVcf() }
        }
        expRow.addView(VectorIconView(this, "export", t.accent), LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(12) })
        val expLbls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        expLbls.addView(TextView(this).apply { text = tr("Export Contacts (.vcf)", "تصدير جهات الاتصال (.vcf)"); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text) })
        expLbls.addView(TextView(this).apply { text = tr("Share a full backup of your contacts", "مشاركة نسخة احتياطية كاملة"); textSize = 12f; setTextColor(t.textSub) })
        expRow.addView(expLbls, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        dataCard.addView(expRow)
        body.addView(dataCard)

        scroll.addView(body)
        rootCol.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        overlay.addView(rootCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        settingsOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        overlay.translationY = dpF(40f)
        overlay.alpha = 0f
        overlay.animate().translationY(0f).alpha(1f).setDuration(200L).setInterpolator(DecelerateInterpolator(1.8f)).start()
    }

    private fun closeSettings(immediate: Boolean = false) {
        val ov = settingsOverlay ?: return
        settingsOverlay = null
        if (immediate) {
            rootFrame.removeView(ov)
            return
        }
        ov.animate().translationY(dpF(36f)).alpha(0f).setDuration(150L).withEndAction {
            try { rootFrame.removeView(ov) } catch (_: Throwable) {}
        }.start()
    }
}