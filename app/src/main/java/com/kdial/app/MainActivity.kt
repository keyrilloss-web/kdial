package com.kdial.app

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import java.util.concurrent.atomic.AtomicBoolean
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.DiffUtil
import android.view.inputmethod.InputMethodManager
import android.media.AudioManager
import android.os.VibratorManager
import android.media.AudioDeviceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import java.util.concurrent.ConcurrentHashMap
import java.util.Collections
import android.text.TextPaint
import android.animation.ValueAnimator
import android.text.TextWatcher
import android.util.LruCache
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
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
        val type: String, // outgoing, incoming, missed, rejected
        val date: Long,
        val duration: Int,
        val ringTime: Int,
        val sim: Int,
        var recUri: String? = null,
        var recName: String? = null
    )

    data class RecItem(
        val uri: String,
        val name: String,
        val parsedTs: Long,
        val modTs: Long,
        val addTs: Long,
        val durSec: Int
    )

    data class PhoneRow(
        val isHeader: Boolean,
        val headerLabel: String = "",
        val call: CallItem? = null,
        var dayCount: Int = 1,
        var displayName: String = "",
        val phoneKey: String = "",
        val simText: String = "",
        val isMissed: Boolean = false,
        val timeLabel: String = "",
        val subLabel: String = "",
        var recUri: String? = null,
        val stableId: Long = 0L
    )

    data class ContactRow(
        val isHeader: Boolean,
        val headerLabel: String = "",
        val contact: ContactItem? = null,
        val phoneKey: String = "",
        val stableId: Long = 0L
    )

    // ==================== QUIET-LUXURY LIQUID GLASS PALETTE ====================
    data class ThemeColors(
        val bg: Int,
        val bgBottom: Int,
        val surface: Int,
        val surfaceAlt: Int,
        val headerBg: Int,
        val dockBg: Int,
        val sheetBg: Int,
        val border: Int,
        val specular: Int,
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
        val fabBg: Int,
        val fabFg: Int,
        val chipBg: Int,
        val chipActiveBg: Int,
        val chipActiveText: Int,
        val avTop: Int,
        val avBot: Int,
        val avFg: Int,
        val heroTop: Int,
        val heroBot: Int,
        val pressTint: Int
    )

    private val lightTheme = ThemeColors(
        bg = Color.parseColor("#F2F5FA"),
        bgBottom = Color.parseColor("#E9EFF7"),
        surface = Color.parseColor("#F5FFFFFF"),
        surfaceAlt = Color.parseColor("#EBF0F7"),
        headerBg = Color.parseColor("#E6F4F7FC"),
        dockBg = Color.parseColor("#F2FFFFFF"),
        sheetBg = Color.parseColor("#F7F9FCFF"),
        border = Color.parseColor("#140F172A"),
        specular = Color.parseColor("#CCFFFFFF"),
        divider = Color.parseColor("#0D0F172A"),
        text = Color.parseColor("#111827"),
        textSub = Color.parseColor("#64748B"),
        textMuted = Color.parseColor("#94A3B8"),
        accent = Color.parseColor("#2563EB"),
        accentSoft = Color.parseColor("#182563EB"),
        green = Color.parseColor("#1D8F55"),
        greenSoft = Color.parseColor("#171D8F55"),
        red = Color.parseColor("#CF4646"),
        redSoft = Color.parseColor("#17CF4646"),
        amber = Color.parseColor("#D48B22"),
        wa = Color.parseColor("#1E9E5A"),
        fabBg = Color.parseColor("#182130"),
        fabFg = Color.parseColor("#FFFFFF"),
        chipBg = Color.parseColor("#E8FFFFFF"),
        chipActiveBg = Color.parseColor("#182130"),
        chipActiveText = Color.parseColor("#FFFFFF"),
        avTop = Color.parseColor("#E7EDF6"),
        avBot = Color.parseColor("#DCE4F0"),
        avFg = Color.parseColor("#7C8DA6"),
        heroTop = Color.parseColor("#E5ECF6"),
        heroBot = Color.parseColor("#D4DFEE"),
        pressTint = Color.parseColor("#E4ECF7")
    )

    private val darkTheme = ThemeColors(
        bg = Color.parseColor("#000000"),
        bgBottom = Color.parseColor("#000000"),
        surface = Color.parseColor("#D9121318"),
        surfaceAlt = Color.parseColor("#1B1D24"),
        headerBg = Color.parseColor("#D60A0B0F"),
        dockBg = Color.parseColor("#D4121319"),
        sheetBg = Color.parseColor("#EB101117"),
        border = Color.parseColor("#2AFFFFFF"),
        specular = Color.parseColor("#3EFFFFFF"),
        divider = Color.parseColor("#16FFFFFF"),
        text = Color.parseColor("#FFFFFF"),
        textSub = Color.parseColor("#A1A1AA"),
        textMuted = Color.parseColor("#71717A"),
        accent = Color.parseColor("#4F8DF5"),
        accentSoft = Color.parseColor("#264F8DF5"),
        green = Color.parseColor("#2BA867"),
        greenSoft = Color.parseColor("#222BA867"),
        red = Color.parseColor("#E55353"),
        redSoft = Color.parseColor("#24E55353"),
        amber = Color.parseColor("#E2A538"),
        wa = Color.parseColor("#27B362"),
        fabBg = Color.parseColor("#F4F4F6"),
        fabFg = Color.parseColor("#000000"),
        chipBg = Color.parseColor("#18FFFFFF"),
        chipActiveBg = Color.parseColor("#F4F4F6"),
        chipActiveText = Color.parseColor("#000000"),
        avTop = Color.parseColor("#1E1F26"),
        avBot = Color.parseColor("#121318"),
        avFg = Color.parseColor("#A1A1AA"),
        heroTop = Color.parseColor("#16171E"),
        heroBot = Color.parseColor("#000000"),
        pressTint = Color.parseColor("#1E2028")
    )

    // ==================== PREFERENCES & STATE ====================
    private val prefs by lazy { getSharedPreferences("kdial_native_v1", Context.MODE_PRIVATE) }
    private val blockPrefs by lazy { getSharedPreferences("kdial_blocklist", Context.MODE_PRIVATE) }
    private val vaultPrefs by lazy { getSharedPreferences("kdial_vault", Context.MODE_PRIVATE) }
    private val cachePrefs by lazy { getSharedPreferences("kdial_instant_cache", Context.MODE_PRIVATE) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val recExec = Executors.newSingleThreadExecutor()

    private var isDark = false
    private var langMode = "auto" // auto, ar, en
    private var themePreset = "ocean" // ocean, sage, lavender, sand, rose, mono
    private var avatarShape = "squircle" // squircle, circle, rounded
    private var avatarUnifiedColor = false
    private var fontSizeMode = "normal" // small, normal, large
    private var glassStyle = "soft" // soft, frosted, flat
    private var dockStyle = "floating" // floating, docked
    private var avatarSquircle = true
    private var lastPostCallBurstMs = 0L
    private var lastDetailSig = ""
    private var archivedCallsForStats: List<CallItem> = emptyList()
    private val statsArchiveLock = Any()
    private var statsArchiveMap: LinkedHashMap<String, CallItem>? = null
    private var cachedThemeKey = ""
    private var cachedThemeObj: ThemeColors? = null
    private var tapAction = "detail" // detail, call
    private var confirmDirectCall = false
    private var hapticsEnabled = true
    private var showDividers = true
    private var compactMode = false
    private var groupCalls = true
    private var showSimBadge = true
    private var showTimeSeconds = false
    private var use24HourTime = false
    private var hideUnansweredCalls = false
    private var recDefaultEarpiece = false
    private var missedNotifEnabled = true
    private var suppressOtherMissed = true
    private var countryCode = "+20"
    private val cachedRecByCallId = HashMap<String, String>()
    private var pendingRecRefreshRunnable: Runnable? = null
    private var blockUnknown = false
    private val blockedNumbers = LinkedHashSet<String>()

    // Stealth Vault State (Zero trace in Settings)
    private var vaultPin = ""
    private val hiddenKeys = LinkedHashSet<String>()
    private val localFavPhones = LinkedHashMap<String, String>()

    // Navigation & Filter State
    private var activeTab = "phone" // phone, contacts, stats
    private var phoneFilter = "all" // all, missed, recorded, outgoing, incoming
    private var statsPeriod = "all" // all, 1, 7, 30
    private var topMode = "time" // time, calls
    private var contactSearchQuery = ""

    // Data Collections
    private var allContacts: List<ContactItem> = emptyList()
    private var contactsByKey: Map<String, ContactItem> = emptyMap()
    private var callsByPhoneKey: Map<String, List<CallItem>> = emptyMap()
    private var latestRecByPhoneKey: Map<String, String> = emptyMap()
    @Volatile private var lastDialedOptimistic: CallItem? = null
    private var allCalls: MutableList<CallItem> = ArrayList()
    private var allRecs: List<RecItem> = emptyList()

    private val isSyncingData = AtomicBoolean(false)
    private val pendingResync = AtomicBoolean(false)
    private var lastSyncTimeMs = 0L
    @Volatile private var isPhoneFlinging = false
    @Volatile private var isContactsFlinging = false
    private var audioEarpiece = false

    // Multi-Select State (Long-Press Bulk Hide / Block / Delete)
    private var multiSelectMode: String? = null // null, "phone", "contacts"
    private val selectedKeys = LinkedHashSet<String>()
    private var multiSelectBar: LinearLayout? = null
    private var multiSelectCountTv: TextView? = null
    private var phoneChipsBar: HorizontalScrollView? = null
    private var phoneHeaderBox: LinearLayout? = null
    private var contactsSearchDebounce: Runnable? = null
    private var contactsSearchEt: EditText? = null
    private val monogramCache = LruCache<String, Bitmap>(160)

    private var callLogObserver: ContentObserver? = null
    private var pendingObserverRunnable: Runnable? = null
    private val postCallBurstRunnables = ArrayList<Runnable>()
    private var telephonyCbObj: Any? = null
    private var lastBackPress = 0L

    // UI References
    private lateinit var rootFrame: FrameLayout
    private lateinit var phoneView: FrameLayout
    private lateinit var contactsView: FrameLayout
    private lateinit var statsView: FrameLayout
    private lateinit var phoneListView: RecyclerView
    private lateinit var contactsListView: RecyclerView
    private lateinit var statsContent: LinearLayout
    private lateinit var dockContainer: LinearLayout
    private lateinit var fabDialpad: FrameLayout
    private lateinit var phoneAdapter: PhoneListAdapter
    private lateinit var contactsAdapter: ContactsListAdapter
    private var contactsCountTv: TextView? = null
    private var statsSubTv: TextView? = null

    // Overlays
    private var dialpadOverlay: FrameLayout? = null
    private var detailOverlay: FrameLayout? = null
    private var settingsOverlay: FrameLayout? = null
    private var editOverlay: FrameLayout? = null
    private var vaultOverlay: FrameLayout? = null
    private var pinOverlay: FrameLayout? = null
    private var cropOverlay: FrameLayout? = null
    private var photoPreviewOverlay: FrameLayout? = null

    private var dialInput = ""
    private var dialDisplayTv: TextView? = null
    private var dialT9Box: LinearLayout? = null
    private var detailContact: ContactItem? = null
    private var detailLogsShown = 25

    // Photo Picker State & 120Hz LruCache
    private var photoPickTargetKey: String? = null
    private var photoPickCallback: (() -> Unit)? = null
    private val photoMemCache = object : LruCache<String, Bitmap>(48) {}
    private val avatarThumbCache = object : LruCache<String, Bitmap>(256) {}
    private val thumbLoadingKeys: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private var defaultAvatarBmp: Bitmap? = null
    private var defaultAvatarSpec: String = ""

    // Dynamic Island Top Audio Player State
    private var mediaPlayer: MediaPlayer? = null
    private var playingRecUri: String? = null
    private var playingRecTitle: String = ""
    private var playbackSpeed: Float = 1.0f
    private var audioExpanded = false
    private var audioBarOverlay: FrameLayout? = null
    private var audioSeekBar: SeekBar? = null
    private var audioTimeTv: TextView? = null
    private var audioPlayIcon: VectorIconView? = null
    private var audioProgressLine: View? = null
    private var audioTicker: Runnable? = null
    private val detailPlaySyncCallbacks = ArrayList<() -> Unit>()

    companion object {
        private const val PERM_REQ = 2001
        private const val PHOTO_PICK_REQ = 2002
        private const val ROLE_REQ = 2003
    }

    // ==================== LIFECYCLE ====================
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadSettingsPrefs()
        restoreInstantCache()
        prewarmAvatarThumbsAsync()
        setupEdgeToEdge()
        buildRootUI()
        rebuildPhoneRows()
        rebuildContactRows()
        registerCallLogObserver()
        ensurePermissionsAndLoad()
        handleDialIntent(intent)
        mainHandler.postDelayed({ maybePromptNotificationSuppressor() }, 1500L)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) handleDialIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        clearMissedCallNotifications()
        if (hasPerm(Manifest.permission.READ_CALL_LOG)) {
            registerCallStateListener()
            if (allCalls.isNotEmpty()) schedulePostCallBurst()
            val now = System.currentTimeMillis()
            if (allCalls.isEmpty() || now - lastSyncTimeMs > 15_000L) {
                loadAllDataAsync(force = false)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && hasPerm(Manifest.permission.READ_CALL_LOG) && allCalls.isNotEmpty()) {
            schedulePostCallBurst()
        }
    }

    override fun onStop() {
        super.onStop()
        // Auto-lock Stealth Vault immediately when leaving the app (never left open in Recents)
        closeVault(immediate = true)
        closePinOverlay(immediate = true)
        // Audio keeps playing cleanly in background!
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAudio()
        callLogObserver?.let { try { contentResolver.unregisterContentObserver(it) } catch (_: Throwable) {} }
        unregisterCallStateListener()
        for (r in postCallBurstRunnables) mainHandler.removeCallbacks(r)
        postCallBurstRunnables.clear()
    }

    private fun gentleShake(v: View?) {
        if (v == null) return
        haptic("light")
        v.animate().cancel()
        v.animate().translationX(dpF(8f)).setDuration(45L).withEndAction {
            v.animate().translationX(dpF(-8f)).setDuration(45L).withEndAction {
                v.animate().translationX(dpF(5f)).setDuration(40L).withEndAction {
                    v.animate().translationX(0f).setDuration(40L).start()
                }.start()
            }.start()
        }.start()
    }

    override fun onBackPressed() {
        if (photoPreviewOverlay != null) { closePhotoPreview(); return }
        if (cropOverlay != null) { gentleShake(cropOverlay?.getChildAt(0)); return }
        if (pinOverlay != null) { closePinOverlay(); return }
        if (editOverlay != null) {
            if (editOverlay?.tag == "modal_locked") {
                gentleShake(editOverlay?.getChildAt(0))
                return
            }
            closeEditSheet()
            return
        }
        if (dialpadOverlay != null) { closeDialpad(); return }
        if (detailOverlay != null) { closeContactDetail(); return }
        if (vaultOverlay != null) { closeVault(); return }
        if (settingsOverlay != null) { closeSettings(); return }
        if (multiSelectMode != null) { exitMultiSelectMode(); return }
        if (activeTab == "contacts" && contactSearchQuery.isNotEmpty()) {
            contactsSearchEt?.setText("")
            contactsSearchEt?.clearFocus()
            return
        }
        if (activeTab != "phone") { switchTab("phone"); return }
        val now = System.currentTimeMillis()
        if (now - lastBackPress < 1800L) {
            super.onBackPressed()
        } else {
            lastBackPress = now
            Toast.makeText(this, tr("Press back again to exit", "اضغط رجوع مرة أخرى للخروج"), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PHOTO_PICK_REQ && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val targetKey = photoPickTargetKey ?: return
            ioExec.execute {
                val decoded = decodeSampledBitmapFromUri(uri, 1440)
                mainHandler.post {
                    if (decoded != null) {
                        openPhotoCropper(targetKey, decoded)
                    } else {
                        Toast.makeText(this, tr("Could not open image", "تعذر فتح الصورة"), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_REQ) loadAllDataAsync()
    }

    private fun clearMissedCallNotifications() {
        try {
            getSharedPreferences("kdial_missed_state", MODE_PRIVATE)
                .edit().putLong("last_cleared_ms", System.currentTimeMillis()).apply()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            nm.cancelAll()
        } catch (_: Throwable) {}
    }

    private fun handleDialIntent(i: Intent?) {
        if (i == null) return
        val openPhone = i.getStringExtra("open_contact_phone")
        if (!openPhone.isNullOrBlank()) {
            val openName = i.getStringExtra("open_contact_name").orEmpty().ifBlank { openPhone }
            i.removeExtra("open_contact_phone")
            i.removeExtra("open_contact_name")
            clearMissedCallNotifications()
            mainHandler.postDelayed({ openContactDetail(openName, openPhone) }, 240L)
            return
        }
        val data = i.data ?: return
        if (data.scheme == "tel") {
            val num = cleanPhone(Uri.decode(data.schemeSpecificPart ?: ""))
            if (num.isNotEmpty()) mainHandler.postDelayed({ openDialpad(num) }, 180L)
        }
    }

    private fun setupEdgeToEdge() {
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (!isDark) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = flags
        // Request highest native refresh rate (120Hz) so Realme/ColorOS never throttles scrolling to 60Hz
        try {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val best = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (best != null) {
                val lp = window.attributes
                lp.preferredDisplayModeId = best.modeId
                lp.preferredRefreshRate = best.refreshRate
                window.attributes = lp
            }
        } catch (_: Throwable) {}
    }

    private fun loadSettingsPrefs() {
        isDark = prefs.getBoolean("dark", false)
        langMode = prefs.getString("lang", "auto") ?: "auto"
        themePreset = prefs.getString("theme_preset", "ocean") ?: "ocean"
        avatarSquircle = prefs.getBoolean("squircle", true)
        avatarShape = prefs.getString("avatar_shape", if (avatarSquircle) "squircle" else "circle") ?: "squircle"
        avatarUnifiedColor = prefs.getBoolean("avatar_unified", false)
        fontSizeMode = prefs.getString("font_size", "normal") ?: "normal"
        glassStyle = prefs.getString("glass_style", "soft") ?: "soft"
        dockStyle = prefs.getString("dock_style", "floating") ?: "floating"
        cachedThemeKey = ""
        cachedThemeObj = null
        tapAction = prefs.getString("tap_action", "detail") ?: "detail"
        confirmDirectCall = prefs.getBoolean("confirm_call", false)
        hapticsEnabled = prefs.getBoolean("haptics", true)
        showDividers = prefs.getBoolean("show_dividers", true)
        compactMode = prefs.getBoolean("compact_mode", false)
        groupCalls = prefs.getBoolean("group_calls", true)
        showSimBadge = prefs.getBoolean("show_sim", true)
        showTimeSeconds = prefs.getBoolean("show_time_seconds", false)
        use24HourTime = prefs.getBoolean("use_24h", false)
        hideUnansweredCalls = prefs.getBoolean("hide_unanswered", false)
        recDefaultEarpiece = prefs.getBoolean("rec_earpiece", false)
        missedNotifEnabled = prefs.getBoolean("missed_notif", true)
        suppressOtherMissed = prefs.getBoolean("suppress_other_missed", true)
        localFavPhones.clear()
        try {
            val rawFav = prefs.getString("local_fav_phones", "") ?: ""
            if (rawFav.isNotEmpty()) {
                val obj = org.json.JSONObject(rawFav)
                val it = obj.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    val v = obj.optString(k, "")
                    if (k.isNotEmpty() && v.isNotEmpty()) localFavPhones[k] = v
                }
            }
        } catch (_: Throwable) {}
        audioEarpiece = recDefaultEarpiece
        countryCode = prefs.getString("cc", "+20") ?: "+20"

        blockUnknown = blockPrefs.getBoolean("block_unknown", false)
        blockedNumbers.clear()
        blockedNumbers.addAll(blockPrefs.getStringSet("blocked_numbers", emptySet()) ?: emptySet())

        vaultPin = vaultPrefs.getString("vault_pin", "") ?: ""
        hiddenKeys.clear()
        hiddenKeys.addAll(vaultPrefs.getStringSet("hidden_keys", emptySet()) ?: emptySet())
    }

    private fun saveBlocklistPrefs() {
        blockPrefs.edit()
            .putBoolean("block_unknown", blockUnknown)
            .putStringSet("blocked_numbers", HashSet(blockedNumbers))
            .apply()
    }

    private fun saveLocalFavs() {
        try {
            val obj = org.json.JSONObject()
            for ((k, v) in localFavPhones) obj.put(k, v)
            prefs.edit().putString("local_fav_phones", obj.toString()).apply()
        } catch (_: Throwable) {}
    }

    private fun isNumberFavorited(pk: String): Boolean {
        if (pk.isEmpty()) return false
        return contactsByKey[pk]?.starred == true || localFavPhones.containsKey(pk)
    }

    private fun saveVaultPrefs() {
        vaultPrefs.edit()
            .putString("vault_pin", vaultPin)
            .putStringSet("hidden_keys", HashSet(hiddenKeys))
            .apply()
    }

    private fun isHiddenPhone(phone: String): Boolean {
        if (hiddenKeys.isEmpty()) return false
        val pk = phoneKey(phone)
        return pk.isNotEmpty() && hiddenKeys.contains(pk)
    }

    // ==================== INSTANT 0ms DISK CACHE ====================
    private fun restoreInstantCache() {
        try {
            val cJson = cachePrefs.getString("contacts_v1", null)
            if (!cJson.isNullOrEmpty()) {
                val arr = JSONArray(cJson)
                val list = ArrayList<ContactItem>(arr.length())
                val map = HashMap<String, ContactItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val ci = ContactItem(o.optString("i"), o.optString("n"), o.optString("p"), o.optBoolean("s"))
                    list.add(ci)
                    val pk = phoneKey(ci.phone)
                    if (pk.isNotEmpty() && !map.containsKey(pk)) map[pk] = ci
                }
                allContacts = list
                contactsByKey = map
            }
            val lJson = cachePrefs.getString("calls_v1", null)
            if (!lJson.isNullOrEmpty()) {
                val arr = JSONArray(lJson)
                val list = ArrayList<CallItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        CallItem(
                            o.optString("i"), o.optString("n"), o.optString("p"),
                            o.optString("t"), o.optLong("d"), o.optInt("u"),
                            o.optInt("r"), o.optInt("s", 1),
                            o.optString("ru").ifEmpty { null }, null
                        )
                    )
                }
                allCalls = list
            }
            val rJson = cachePrefs.getString("rec_map_v1", null)
            if (!rJson.isNullOrEmpty()) {
                val obj = JSONObject(rJson)
                val keys = obj.keys()
                val tmp = HashMap<String, String>(obj.length())
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (v.isNotEmpty()) tmp[k] = v
                }
                synchronized(cachedRecByCallId) {
                    cachedRecByCallId.clear()
                    cachedRecByCallId.putAll(tmp)
                }
            }
        } catch (_: Throwable) {}
    }

    private fun persistInstantCache(contacts: List<ContactItem>, calls: List<CallItem>) {
        try {
            val cArr = JSONArray()
            for (c in contacts.take(200)) {
                cArr.put(JSONObject().put("i", c.id).put("n", c.name).put("p", c.phone).put("s", c.starred))
            }
            val lArr = JSONArray()
            for (c in calls.take(150)) {
                lArr.put(
                    JSONObject().put("i", c.id).put("n", c.name).put("p", c.phone)
                        .put("t", c.type).put("d", c.date).put("u", c.duration)
                        .put("r", c.ringTime).put("s", c.sim).put("ru", c.recUri ?: "")
                )
            }
            val recObj = JSONObject()
            for (c in calls) {
                val u = c.recUri
                if (!u.isNullOrEmpty() && c.id.isNotEmpty()) recObj.put(c.id, u)
            }
            val ed = cachePrefs.edit()
                .putString("contacts_v1", cArr.toString())
                .putString("calls_v1", lArr.toString())
            if (recObj.length() > 0) ed.putString("rec_map_v1", recObj.toString())
            ed.apply()
        } catch (_: Throwable) {}
    }

    // ==================== TWO-PHASE PROGRESSIVE DATA LOADER ====================
    private fun hasPerm(p: String): Boolean = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun isNotificationListenerEnabled(): Boolean {
        return try {
            val flat = android.provider.Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: ""
            flat.contains(packageName)
        } catch (_: Throwable) { false }
    }

    private fun openNotificationAccessSettings() {
        try {
            startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            Toast.makeText(
                this,
                tr("Enable Kdial to hide other dialers' missed call alerts", "فعّل Kdial لمنع إشعارات المكالمات الفائتة من التطبيقات الأخرى"),
                Toast.LENGTH_LONG
            ).show()
        } catch (_: Throwable) {
            try {
                startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } catch (_: Throwable) {}
        }
    }

    private fun maybePromptNotificationSuppressor() {
        if (isFinishing || isDestroyed) return
        if (!suppressOtherMissed || isNotificationListenerEnabled()) return
        if (prefs.getBoolean("asked_notif_listener", false)) return
        prefs.edit().putBoolean("asked_notif_listener", true).apply()
        val t = th()
        showGlassConfirmDialog(
            "phone",
            t.accentSoft,
            t.accent,
            tr("Hide Other Phone Alerts", "منع إشعارات تطبيقات الاتصال الأخرى"),
            tr(
                "Grant Notification Access once so Kdial automatically hides missed call notifications from other phone apps.",
                "فعّل صلاحية الوصول للإشعارات مرة واحدة عشان Kdial يمنع تلقائياً إشعارات المكالمات الفائتة من أي تطبيق اتصال تاني."
            ),
            tr("Enable Now", "تفعيل الآن"),
            t.accent
        ) {
            openNotificationAccessSettings()
        }
    }

    private fun ensurePermissionsAndLoad() {
        val needed = ArrayList<String>()
        val core = arrayOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE
        )
        for (p in core) if (!hasPerm(p)) needed.add(p)
        val audioPerm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (!hasPerm(audioPerm)) needed.add(audioPerm)
        if (Build.VERSION.SDK_INT >= 33 && !hasPerm(Manifest.permission.POST_NOTIFICATIONS)) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (needed.isNotEmpty()) {
            requestPermissions(needed.toTypedArray(), PERM_REQ)
        } else {
            loadAllDataAsync()
        }
    }

    private fun computeDetailSignature(dc: ContactItem): String {
        val pk = phoneKey(dc.phone)
        val list = callsByPhoneKey[pk] ?: emptyList()
        val top = list.firstOrNull()
        val rec = latestRecByPhoneKey[pk] ?: ""
        return "${list.size}_${top?.id ?: ""}_${top?.duration ?: 0}_${top?.date ?: 0L}_${rec}"
    }

    private fun refreshOpenContactDetailIfVisible() {
        val dc = detailContact ?: return
        if (detailOverlay != null) {
            val sig = computeDetailSignature(dc)
            if (sig != lastDetailSig) {
                lastDetailSig = sig
                openContactDetail(dc, true)
            }
        }
    }

    private fun schedulePostCallBurst() {
        val now = System.currentTimeMillis()
        if (now - lastPostCallBurstMs < 850L) return
        lastPostCallBurstMs = now
        for (r in postCallBurstRunnables) mainHandler.removeCallbacks(r)
        postCallBurstRunnables.clear()
        fastRefreshRecentCalls()
        val delays = longArrayOf(420L, 1300L)
        for (d in delays) {
            val r = Runnable { fastRefreshRecentCalls() }
            postCallBurstRunnables.add(r)
            mainHandler.postDelayed(r, d)
        }
    }

    @Suppress("DEPRECATION")
    private fun registerCallStateListener() {
        if (telephonyCbObj != null || !hasPerm(Manifest.permission.READ_PHONE_STATE)) return
        try {
            val tm = getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager ?: return
            if (Build.VERSION.SDK_INT >= 31) {
                val cb = object : android.telephony.TelephonyCallback(), android.telephony.TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        if (state == android.telephony.TelephonyManager.CALL_STATE_IDLE) {
                            mainHandler.post { schedulePostCallBurst() }
                        }
                    }
                }
                tm.registerTelephonyCallback(mainExecutor, cb)
                telephonyCbObj = cb
            } else {
                val listener = object : android.telephony.PhoneStateListener() {
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        if (state == android.telephony.TelephonyManager.CALL_STATE_IDLE) {
                            mainHandler.post { schedulePostCallBurst() }
                        }
                    }
                }
                tm.listen(listener, android.telephony.PhoneStateListener.LISTEN_CALL_STATE)
                telephonyCbObj = listener
            }
        } catch (_: Throwable) {}
    }

    @Suppress("DEPRECATION")
    private fun unregisterCallStateListener() {
        val obj = telephonyCbObj ?: return
        telephonyCbObj = null
        try {
            val tm = getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager ?: return
            if (Build.VERSION.SDK_INT >= 31 && obj is android.telephony.TelephonyCallback) {
                tm.unregisterTelephonyCallback(obj)
            } else if (obj is android.telephony.PhoneStateListener) {
                tm.listen(obj, android.telephony.PhoneStateListener.LISTEN_NONE)
            }
        } catch (_: Throwable) {}
    }

    private fun registerCallLogObserver() {
        if (callLogObserver != null) return
        callLogObserver = object : ContentObserver(mainHandler) {
            private fun trigger() {
                pendingObserverRunnable?.let { mainHandler.removeCallbacks(it) }
                val r = Runnable { fastRefreshRecentCalls() }
                pendingObserverRunnable = r
                mainHandler.postDelayed(r, 35L)
            }
            override fun onChange(selfChange: Boolean) { trigger() }
            override fun onChange(selfChange: Boolean, uri: Uri?) { trigger() }
        }
        try {
            contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, callLogObserver!!)
        } catch (_: Throwable) {}
        registerCallStateListener()
    }

    private fun fastRefreshRecentCalls() {
        if (!hasPerm(Manifest.permission.READ_CALL_LOG)) return
        ioExec.execute {
            try {
                val cMap = contactsByKey
                val recent = queryCallLogs(cMap, maxRows = 30)
                if (recent.isEmpty()) return@execute
                val existingSnapshot = ArrayList(allCalls)
                // Strip optimistic pending row before comparing so we NEVER flicker while waiting for Android CallLog!
                val existingReal = existingSnapshot.filter { !it.id.startsWith("pending_") }
                if (existingReal.size >= recent.size) {
                    var unchanged = true
                    for (i in recent.indices) {
                        val a = recent[i]; val b = existingReal[i]
                        if (a.id != b.id || a.date != b.date || a.duration != b.duration || a.type != b.type || a.ringTime != b.ringTime) {
                            unchanged = false; break
                        }
                    }
                    if (unchanged) return@execute
                }
                val existingById = HashMap<String, CallItem>(existingSnapshot.size)
                for (e in existingSnapshot) if (e.id.isNotEmpty()) existingById[e.id] = e

                val recentIds = HashSet<String>(recent.size * 2)
                var hasNewConnectedWithoutRec = false
                for (r in recent) {
                    if (r.id.isNotEmpty()) recentIds.add(r.id)
                    val prev = existingById[r.id]
                    if (prev?.recUri != null) {
                        r.recUri = prev.recUri
                        r.recName = prev.recName
                    } else {
                        val cachedU = synchronized(cachedRecByCallId) { cachedRecByCallId[r.id] }
                        if (!cachedU.isNullOrEmpty()) r.recUri = cachedU
                    }
                    if (r.duration > 0 && r.recUri == null) hasNewConnectedWithoutRec = true
                }

                val realMerged = ArrayList<CallItem>(existingSnapshot.size + recent.size)
                realMerged.addAll(recent)
                for (old in existingSnapshot) {
                    if (old.id.startsWith("pending_")) continue
                    if (old.id.isEmpty() || !recentIds.contains(old.id)) realMerged.add(old)
                }
                realMerged.sortByDescending { it.date }
                val merged = mergeWithOptimistic(realMerged)
                val byKey = buildCallsIndex(merged)
                val phoneRows = computePhoneRows(merged)
                val statsMerged = mergeAndPersistStatsArchive(realMerged)
                persistInstantCache(allContacts, merged)
                mainHandler.post {
                    archivedCallsForStats = statsMerged
                    allCalls = merged
                    callsByPhoneKey = byKey
                    applyPhoneRows(phoneRows)
                    if (activeTab == "stats") renderStatsUI()
                    refreshOpenContactDetailIfVisible()
                }
                if (hasNewConnectedWithoutRec) {
                    mainHandler.post {
                        pendingRecRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
                        val rr = Runnable { refreshRecordingsOnlyAsync() }
                        pendingRecRefreshRunnable = rr
                        mainHandler.postDelayed(rr, 250L)
                        mainHandler.postDelayed({ refreshRecordingsOnlyAsync() }, 1150L)
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    private fun refreshRecordingsOnlyAsync() {
        recExec.execute {
            try {
                val recs = queryRecordings()
                if (recs.isEmpty()) return@execute
                val snapshot = ArrayList<CallItem>(allCalls.size)
                for (c in allCalls) snapshot.add(c.copy())
                matchRecordingsToCalls(snapshot, recs)
                synchronized(cachedRecByCallId) {
                    for (c in snapshot) {
                        val u = c.recUri
                        if (!u.isNullOrEmpty() && c.id.isNotEmpty()) cachedRecByCallId[c.id] = u
                    }
                }
                val byKey = buildCallsIndex(snapshot)
                val rows = computePhoneRows(snapshot)
                persistInstantCache(allContacts, snapshot)
                mainHandler.post {
                    allRecs = recs
                    allCalls = snapshot
                    callsByPhoneKey = byKey
                    applyPhoneRows(rows)
                    if (activeTab == "stats") renderStatsUI()
                    refreshOpenContactDetailIfVisible()
                }
            } catch (_: Throwable) {}
        }
    }

    private fun buildCallsIndex(calls: List<CallItem>): Map<String, List<CallItem>> {
        val map = HashMap<String, ArrayList<CallItem>>(min(512, calls.size))
        val recMap = HashMap<String, String>(min(256, calls.size))
        for (c in calls) {
            val pk = phoneKey(c.phone)
            if (pk.isNotEmpty()) {
                var lst = map[pk]
                if (lst == null) {
                    lst = ArrayList(4)
                    map[pk] = lst
                }
                lst.add(c)
                val u = c.recUri
                if (!u.isNullOrEmpty() && !recMap.containsKey(pk)) {
                    recMap[pk] = u
                }
            }
        }
        latestRecByPhoneKey = recMap
        return map
    }

    private fun mergeAndPersistStatsArchive(liveCalls: List<CallItem>): List<CallItem> {
        synchronized(statsArchiveLock) {
            val file = File(filesDir, "kdial_stats_archive_v1.json")
            val map = statsArchiveMap ?: LinkedHashMap<String, CallItem>().also { loaded ->
                if (file.exists()) {
                    try {
                        val arr = org.json.JSONArray(file.readText())
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val phone = o.optString("p", "")
                            val date = o.optLong("d", 0L)
                            if (phone.isEmpty() || date <= 0L) continue
                            val key = "${phoneKey(phone)}_${date / 1000L}"
                            loaded[key] = CallItem(
                                id = o.optString("i", "arch_$i"),
                                name = o.optString("n", ""),
                                phone = phone,
                                type = o.optString("t", "outgoing"),
                                date = date,
                                duration = o.optInt("u", 0),
                                ringTime = o.optInt("r", 0),
                                sim = o.optInt("s", 1)
                            )
                        }
                    } catch (_: Throwable) {}
                }
                statsArchiveMap = loaded
            }

            var dirty = false
            for (c in liveCalls) {
                if (c.id.startsWith("pending_") || c.date <= 0L) continue
                val pk = phoneKey(c.phone)
                if (pk.isEmpty()) continue
                val key = "${pk}_${c.date / 1000L}"
                val prev = map[key]
                if (prev == null) {
                    map[key] = c.copy()
                    dirty = true
                } else if (c.duration > prev.duration || (c.name.isNotBlank() && prev.name.isBlank())) {
                    map[key] = prev.copy(
                        duration = max(prev.duration, c.duration),
                        name = if (c.name.isNotBlank()) c.name else prev.name
                    )
                    dirty = true
                }
            }

            val allList = map.values.sortedByDescending { it.date }
            val capped = if (allList.size > 15000) allList.subList(0, 15000) else allList
            if (dirty) {
                try {
                    val arr = org.json.JSONArray()
                    for (c in capped) {
                        val o = org.json.JSONObject()
                        o.put("i", c.id)
                        o.put("n", c.name)
                        o.put("p", c.phone)
                        o.put("t", c.type)
                        o.put("d", c.date)
                        o.put("u", c.duration)
                        o.put("r", c.ringTime)
                        o.put("s", c.sim)
                        arr.put(o)
                    }
                    file.writeText(arr.toString())
                } catch (_: Throwable) {}
            }
            return capped
        }
    }

    private fun mergeWithOptimistic(realCalls: List<CallItem>): MutableList<CallItem> {
        val out = ArrayList<CallItem>(realCalls.size + 1)
        val opt = lastDialedOptimistic
        if (opt != null) {
            val optPk = phoneKey(opt.phone)
            val realMatch = realCalls.any { phoneKey(it.phone) == optPk && it.date >= opt.date - 15_000L }
            val expired = (System.currentTimeMillis() - opt.date) > 90_000L
            val newerOtherCall = realCalls.firstOrNull()?.let { it.date > opt.date + 4_000L } == true
            if (realMatch || newerOtherCall || expired) {
                lastDialedOptimistic = null
            } else {
                out.add(opt)
            }
        }
        out.addAll(realCalls)
        return out
    }

    private fun loadAllDataAsync(force: Boolean = false) {
        if (!isSyncingData.compareAndSet(false, true)) {
            if (force) pendingResync.set(true)
            return
        }
        lastSyncTimeMs = System.currentTimeMillis()
        // Phase 1: Fast Contacts + CallLog off UI thread -> builds rows & index in background!
        ioExec.execute {
            try {
                val contacts = queryContacts()
                val cMap = HashMap<String, ContactItem>(contacts.size)
                for (c in contacts) {
                    val pk = phoneKey(c.phone)
                    if (pk.isNotEmpty() && !cMap.containsKey(pk)) cMap[pk] = c
                }
                val calls = queryCallLogs(cMap)
                if (allRecs.isNotEmpty()) {
                    matchRecordingsToCalls(calls, allRecs)
                } else {
                    synchronized(cachedRecByCallId) {
                        if (cachedRecByCallId.isNotEmpty()) {
                            for (c in calls) {
                                val u = cachedRecByCallId[c.id]
                                if (!u.isNullOrEmpty()) c.recUri = u
                            }
                        }
                    }
                }
                val mergedP1 = mergeWithOptimistic(calls)
                val statsMergedP1 = mergeAndPersistStatsArchive(calls)
                val byKey = buildCallsIndex(mergedP1)
                val phoneRows = computePhoneRows(mergedP1)
                val contactRows = computeContactRows(contacts)

                persistInstantCache(contacts, calls)
                mainHandler.post {
                    allContacts = contacts
                    contactsByKey = cMap
                    callsByPhoneKey = byKey
                    allCalls = mergedP1
                    archivedCallsForStats = statsMergedP1
                    applyPhoneRows(phoneRows)
                    applyContactRows(contactRows, contacts.count { !isHiddenPhone(it.phone) })
                    if (activeTab == "stats") renderStatsUI()
                }

                // Phase 2: Async MediaStore recordings scan — attaches to LIVE allCalls on ioExec so it NEVER overwrites newer calls!
                recExec.execute {
                    try {
                        val recs = queryRecordings()
                        if (recs.isNotEmpty()) {
                            ioExec.execute {
                                try {
                                    val liveSnapshot = ArrayList<CallItem>(allCalls.size)
                                    for (c in allCalls) liveSnapshot.add(c.copy())
                                    if (liveSnapshot.isEmpty()) return@execute
                                    matchRecordingsToCalls(liveSnapshot, recs)
                                    synchronized(cachedRecByCallId) {
                                        cachedRecByCallId.clear()
                                        for (c in liveSnapshot) {
                                            val u = c.recUri
                                            if (!u.isNullOrEmpty() && c.id.isNotEmpty() && !c.id.startsWith("pending_")) {
                                                cachedRecByCallId[c.id] = u
                                            }
                                        }
                                    }
                                    val matchedByKey = buildCallsIndex(liveSnapshot)
                                    val matchedRows = computePhoneRows(liveSnapshot)
                                    persistInstantCache(allContacts, liveSnapshot.filter { !it.id.startsWith("pending_") })
                                    mainHandler.post {
                                        allRecs = recs
                                        allCalls = liveSnapshot
                                        callsByPhoneKey = matchedByKey
                                        applyPhoneRows(matchedRows)
                                        if (activeTab == "stats") renderStatsUI()
                                    }
                                } catch (_: Throwable) {}
                            }
                        }
                    } finally {
                        isSyncingData.set(false)
                        if (pendingResync.getAndSet(false)) {
                            mainHandler.post { loadAllDataAsync(force = false) }
                        }
                    }
                }
            } catch (_: Throwable) {
                isSyncingData.set(false)
            }
        }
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
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: ""
                    val name = (c.getString(1) ?: "").trim()
                    val phone = cleanPhone(c.getString(2) ?: "")
                    val starred = c.getInt(3) == 1
                    val pk = phoneKey(phone)
                    if (pk.isEmpty() || !seen.add(pk)) continue
                    list.add(ContactItem(id, name.ifEmpty { phone }, phone, starred))
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    private fun queryCallLogs(cMap: Map<String, ContactItem>, maxRows: Int = 3500): MutableList<CallItem> {
        if (!hasPerm(Manifest.permission.READ_CALL_LOG)) return ArrayList()
        val list = ArrayList<CallItem>()
        try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI, null, null, null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { c ->
                val idxId = c.getColumnIndex(CallLog.Calls._ID)
                val idxName = c.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val idxNum = c.getColumnIndex(CallLog.Calls.NUMBER)
                val idxType = c.getColumnIndex(CallLog.Calls.TYPE)
                val idxDate = c.getColumnIndex(CallLog.Calls.DATE)
                val idxDur = c.getColumnIndex(CallLog.Calls.DURATION)
                val idxAcc = c.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)
                val idxRing = listOf("ring_time", "ring_duration", "oplus_ring_time", "missed_ring_time")
                    .map { c.getColumnIndex(it) }.firstOrNull { it >= 0 } ?: -1

                var count = 0
                while (c.moveToNext() && count < maxRows) {
                    count++
                    val id = if (idxId >= 0) (c.getString(idxId) ?: "") else ""
                    val rawName = if (idxName >= 0) (c.getString(idxName) ?: "").trim() else ""
                    val rawNum = if (idxNum >= 0) cleanPhone(c.getString(idxNum) ?: "") else ""
                    val typeInt = if (idxType >= 0) c.getInt(idxType) else CallLog.Calls.OUTGOING_TYPE
                    val date = if (idxDate >= 0) c.getLong(idxDate) else 0L
                    val dur = if (idxDur >= 0) c.getInt(idxDur) else 0
                    val accId = if (idxAcc >= 0) (c.getString(idxAcc) ?: "") else ""
                    val rawRing = if (idxRing >= 0) c.getInt(idxRing) else 0

                    val typeStr = when (typeInt) {
                        CallLog.Calls.OUTGOING_TYPE -> "outgoing"
                        CallLog.Calls.INCOMING_TYPE -> "incoming"
                        CallLog.Calls.MISSED_TYPE -> "missed"
                        else -> "rejected"
                    }
                    val pk = phoneKey(rawNum)
                    val resolvedName = cMap[pk]?.name ?: rawName.ifEmpty { rawNum.ifEmpty { tr("Private Number", "رقم خاص") } }
                    val simNum = if (accId.contains("1") && !accId.contains("0")) 2 else 1
                    val normalizedRing = when {
                        rawRing > 300 -> rawRing / 1000
                        rawRing > 0 -> rawRing
                        typeStr == "missed" && dur > 0 -> dur
                        else -> 0
                    }
                    val ringSec = if (typeStr == "missed") normalizedRing else 0
                    val finalDur = if (typeStr == "missed" || typeStr == "rejected") 0 else dur
                    list.add(CallItem(id, resolvedName, rawNum, typeStr, date, finalDur, ringSec, simNum))
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    private fun queryRecordings(): List<RecItem> {
        val audioPerm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (!hasPerm(audioPerm)) return emptyList()
        val list = ArrayList<RecItem>()
        val phoneDigitsRx = Regex("\\d{7,}")
        try {
            val proj = if (Build.VERSION.SDK_INT >= 29) {
                arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.RELATIVE_PATH
                )
            } else {
                arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.DURATION
                )
            }
            contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                proj, null, null,
                "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: ""
                    val modTs = c.getLong(2) * 1000L
                    val addTs = c.getLong(3) * 1000L
                    val durSec = (c.getLong(4) / 1000L).toInt()
                    val relPath = if (Build.VERSION.SDK_INT >= 29) (c.getString(5) ?: "").lowercase(Locale.US) else ""
                    val low = name.lowercase(Locale.US)
                    val parsed = parseRealmeTimestamp(name)
                    val inRecFolder = relPath.contains("record") || relPath.contains("call") ||
                        relPath.contains("sound") || relPath.contains("voice") ||
                        relPath.contains("مكالم") || relPath.contains("تسجيل")
                    val nameLooksRec = parsed > 0L || low.contains("call") || low.contains("rec") ||
                        low.contains("مكالم") || low.contains("تسجيل") ||
                        ((low.endsWith(".amr") || low.endsWith(".m4a") || low.endsWith(".3gp") || low.endsWith(".aac") || low.endsWith(".ogg") || low.endsWith(".wav")) && phoneDigitsRx.containsMatchIn(low))
                    if (inRecFolder || nameLooksRec) {
                        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                        list.add(RecItem(uri, name, parsed, modTs, addTs, durSec))
                    }
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    private fun parseRealmeTimestamp(fileName: String): Long {
        val rx4 = Regex("(20\\d{2})[-_]?(\\d{2})[-_]?(\\d{2})[-_ ]?(\\d{2})[-_]?(\\d{2})[-_]?(\\d{2})?")
        val m4 = rx4.find(fileName)
        if (m4 != null) {
            return try {
                val cal = Calendar.getInstance()
                val sec = m4.groupValues[6].toIntOrNull() ?: 0
                cal.set(
                    m4.groupValues[1].toInt(), m4.groupValues[2].toInt() - 1, m4.groupValues[3].toInt(),
                    m4.groupValues[4].toInt(), m4.groupValues[5].toInt(), sec
                )
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            } catch (_: Throwable) { 0L }
        }
        val rx2 = Regex("(?:^|[^\\d])(\\d{2})(\\d{2})(\\d{2})[-_ ]?(\\d{2})(\\d{2})(\\d{2})?(?:$|[^\\d])")
        val m2 = rx2.find(fileName)
        if (m2 != null) {
            return try {
                val yr = 2000 + m2.groupValues[1].toInt()
                val mo = m2.groupValues[2].toInt()
                val dy = m2.groupValues[3].toInt()
                val hr = m2.groupValues[4].toInt()
                val mn = m2.groupValues[5].toInt()
                val sc = m2.groupValues[6].toIntOrNull() ?: 0
                if (mo in 1..12 && dy in 1..31 && hr in 0..23 && mn in 0..59) {
                    val cal = Calendar.getInstance()
                    cal.set(yr, mo - 1, dy, hr, mn, sc)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                } else 0L
            } catch (_: Throwable) { 0L }
        }
        return 0L
    }

    private fun matchRecordingsToCalls(calls: List<CallItem>, recs: List<RecItem>) {
        if (recs.isEmpty()) return
        // Pre-extract any embedded phone number (7..15 digits, excluding 12-14 digit timestamps) from each recording filename
        val numRx = Regex("\\d{7,15}")
        val recPhoneNums = recs.map { r ->
            val base = r.name.substringBeforeLast('.')
            numRx.findAll(base).map { it.value }.filter { v ->
                // Ignore pure date-time stamps like 20261213102900 or 2612131029
                !(v.length >= 12 && (v.startsWith("20") || v.startsWith("19"))) &&
                !(v.length == 10 && v.startsWith("2") && !v.startsWith("201"))
            }.toList()
        }
        val recAllDigits = recs.map { cleanPhone(it.name) }

        // Build all valid (callIdx, recIdx, score) candidates and assign STRICTLY 1-to-1!
        val candidates = ArrayList<Triple<Int, Int, Long>>(calls.size)
        for (ci in calls.indices) {
            val call = calls[ci]
            call.recUri = null
            call.recName = null
            if (call.duration <= 0) continue
            val callStart = call.date
            val callEnd = call.date + call.duration * 1000L
            val pk = phoneKey(call.phone)
            val tail = if (pk.length >= 7) pk.takeLast(7) else pk

            for (ri in recs.indices) {
                val r = recs[ri]
                // 1. Duration sanity check: a 23s recording can NEVER belong to a 3m44s call!
                if (r.durSec > 0) {
                    val durDiff = abs(r.durSec - call.duration)
                    val maxDurTol = max(18, (call.duration * 0.30).toInt())
                    if (durDiff > maxDurTol) continue
                }
                // 2. Phone number & contact name verification
                val hasPhoneMatch = tail.length >= 7 && recAllDigits[ri].contains(tail)
                val callNameClean = call.name.trim().lowercase(Locale.getDefault())
                val hasNameMatch = callNameClean.length >= 3 && !callNameClean.all { it in '0'..'9' || it == '+' || it == ' ' } &&
                    r.name.lowercase(Locale.getDefault()).contains(callNameClean)
                if (!hasPhoneMatch && !hasNameMatch && tail.length >= 7 && recPhoneNums[ri].isNotEmpty()) {
                    // Filename has an explicit phone number, and it does NOT match this call -> wrong person!
                    val anyTailMatch = recPhoneNums[ri].any { it.endsWith(tail) || tail.endsWith(it.takeLast(min(7, it.length))) }
                    if (!anyTailMatch) continue
                }
                val strongIdMatch = hasPhoneMatch || hasNameMatch
                // 3. Timestamp proximity check
                val d1 = if (r.parsedTs > 0L) min(abs(r.parsedTs - callStart), abs(r.parsedTs - callEnd)) else Long.MAX_VALUE
                val d2 = min(abs(r.modTs - callStart), abs(r.modTs - callEnd))
                val d3 = min(abs(r.addTs - callStart), abs(r.addTs - callEnd))
                val diff = min(d1, min(d2, d3))
                val limit = if (strongIdMatch) 180_000L else 60_000L
                if (diff < limit) {
                    val durPenalty = if (r.durSec > 0) abs(r.durSec - call.duration) * 1500L else 0L
                    val score = (if (strongIdMatch) diff / 4L else diff + 15_000L) + durPenalty
                    candidates.add(Triple(ci, ri, score))
                }
            }
        }
        // Global greedy 1-to-1 assignment: one recording can NEVER be assigned to two different calls!
        candidates.sortBy { it.third }
        val usedCall = BooleanArray(calls.size)
        val usedRec = BooleanArray(recs.size)
        for ((ci, ri, _) in candidates) {
            if (usedCall[ci] || usedRec[ri]) continue
            usedCall[ci] = true
            usedRec[ri] = true
            calls[ci].recUri = recs[ri].uri
            calls[ci].recName = recs[ri].name
        }
    }

    // ==================== CONTACT CRUD & PHOTO CACHE ====================
    private data class ContactAccountOption(
        val label: String,
        val accountType: String?,
        val accountName: String?
    )

    private fun getAvailableContactAccounts(): List<ContactAccountOption> {
        val out = ArrayList<ContactAccountOption>()
        val seen = HashSet<String>()
        if (hasPerm(Manifest.permission.READ_CONTACTS)) {
            try {
                contentResolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    arrayOf(ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME),
                    "${ContactsContract.RawContacts.DELETED}=0",
                    null,
                    null
                )?.use { c ->
                    while (c.moveToNext()) {
                        val aType = c.getString(0)?.trim()
                        val aName = c.getString(1)?.trim()
                        if (aType.isNullOrEmpty() || aName.isNullOrEmpty()) continue
                        // Skip read-only third-party sync accounts (WhatsApp, Telegram, Signal, Viber)
                        val low = aType.lowercase(Locale.US)
                        if (low.contains("whatsapp") || low.contains("telegram") || low.contains("viber") || low.contains("signal") || low.contains("messenger")) continue
                        val k = "$aType|$aName"
                        if (!seen.add(k)) continue
                        val pretty = when {
                            low == "com.google" -> "Google • $aName"
                            low.contains("sim") -> "${tr("SIM", "الشريحة")} • $aName"
                            else -> aName
                        }
                        out.add(ContactAccountOption(pretty, aType, aName))
                    }
                }
            } catch (_: Throwable) {}
        }
        // Sort Google accounts first
        out.sortByDescending { it.accountType?.equals("com.google", ignoreCase = true) == true }
        // Always include Phone / Device local storage option
        out.add(ContactAccountOption(tr("Phone (Device)", "الهاتف (الجهاز)"), null, null))
        return out
    }

    private fun saveContactToSystem(
        name: String,
        phone: String,
        accountType: String? = null,
        accountName: String? = null
    ): String? {
        if (!hasPerm(Manifest.permission.WRITE_CONTACTS)) return null
        fun tryInsert(aType: String?, aName: String?): String? {
            return try {
                val ops = ArrayList<android.content.ContentProviderOperation>()
                ops.add(
                    android.content.ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, aType)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, aName)
                        .build()
                )
                ops.add(
                    android.content.ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, name)
                        .build()
                )
                ops.add(
                    android.content.ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone)
                        .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                        .build()
                )
                val res = contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
                val rawUri = res.firstOrNull()?.uri
                var contactId: String? = null
                if (rawUri != null) {
                    contentResolver.query(rawUri, arrayOf(ContactsContract.RawContacts.CONTACT_ID), null, null, null)?.use { cur ->
                        if (cur.moveToFirst()) contactId = cur.getString(0)
                    }
                }
                contactId?.takeIf { it.isNotBlank() } ?: "saved_${phoneKey(phone)}"
            } catch (_: Throwable) { null }
        }
        return tryInsert(accountType, accountName) ?: if (accountType != null) tryInsert(null, null) else null
    }

    private fun applyContactSavedLocally(savedId: String, name: String, phone: String, isStarred: Boolean = false) {
        val cleaned = cleanPhone(phone)
        val pk = phoneKey(cleaned)
        if (pk.isEmpty()) return
        val newItem = ContactItem(savedId, name, cleaned, isStarred)

        val updatedContacts = ArrayList<ContactItem>(allContacts.size + 1)
        var replaced = false
        for (c in allContacts) {
            if (phoneKey(c.phone) == pk || (savedId.isNotEmpty() && !savedId.startsWith("saved_") && !savedId.startsWith("tmp_") && c.id == savedId)) {
                updatedContacts.add(newItem)
                replaced = true
            } else {
                updatedContacts.add(c)
            }
        }
        if (!replaced) updatedContacts.add(newItem)
        updatedContacts.sortBy { it.name.lowercase(Locale.getDefault()) }

        val newCMap = HashMap<String, ContactItem>(updatedContacts.size)
        for (c in updatedContacts) {
            val k = phoneKey(c.phone)
            if (k.isNotEmpty() && !newCMap.containsKey(k)) newCMap[k] = c
        }

        val updatedCalls = ArrayList<CallItem>(allCalls.size)
        for (call in allCalls) {
            if (phoneKey(call.phone) == pk) {
                updatedCalls.add(call.copy(name = name))
            } else {
                updatedCalls.add(call)
            }
        }
        lastDialedOptimistic?.let { opt ->
            if (phoneKey(opt.phone) == pk) lastDialedOptimistic = opt.copy(name = name)
        }

        allContacts = updatedContacts
        contactsByKey = newCMap
        allCalls = updatedCalls
        callsByPhoneKey = buildCallsIndex(updatedCalls)
        monogramCache.evictAll()
        applyPhoneRows(computePhoneRows(updatedCalls))
        applyContactRows(computeContactRows(updatedContacts), updatedContacts.count { !isHiddenPhone(it.phone) })
        if (activeTab == "stats") renderStatsUI()
    }

    private fun deleteContactFromSystem(contactId: String): Boolean {
        if (!hasPerm(Manifest.permission.WRITE_CONTACTS) || contactId.isEmpty()) return false
        return try {
            val rows = contentResolver.delete(
                ContactsContract.RawContacts.CONTENT_URI,
                "${ContactsContract.RawContacts.CONTACT_ID}=?",
                arrayOf(contactId)
            )
            rows > 0
        } catch (_: Throwable) { false }
    }

    private var knownPhotoKeys: HashSet<String>? = null

    private fun ensurePhotoIndex(): HashSet<String> {
        knownPhotoKeys?.let { return it }
        val set = HashSet<String>()
        val dir = File(filesDir, "cphotos")
        dir.list()?.forEach { fn ->
            if (fn.endsWith(".jpg")) set.add(fn.removeSuffix(".jpg"))
        }
        knownPhotoKeys = set
        return set
    }

    private fun photoFileForKey(pk: String): File {
        val dir = File(filesDir, "cphotos")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$pk.jpg")
    }

    private fun rowAvatarSizePx(): Int = dp(if (compactMode) 36 else 46)

    private fun fontScaleMul(): Float = when (fontSizeMode) {
        "small" -> 0.90f
        "large" -> 1.12f
        else -> 1.0f
    }

    private fun avatarRadiusRatio(): Float = when (avatarShape) {
        "circle" -> 0.50f
        "rounded" -> 0.16f
        else -> 0.30f
    }

    private fun getDefaultAvatarBitmap(sizePx: Int): Bitmap {
        val spec = "${sizePx}_${isDark}_${themePreset}_${avatarShape}"
        val cached = defaultAvatarBmp
        if (cached != null && !cached.isRecycled && defaultAvatarSpec == spec) return cached
        val out = Bitmap.createBitmap(max(1, sizePx), max(1, sizePx), Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val w = sizePx.toFloat()
        val h = sizePx.toFloat()
        val rad = w * avatarRadiusRatio()
        val path = Path().apply { addRoundRect(RectF(0f, 0f, w, h), rad, rad, Path.Direction.CW) }
        val t = th()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        cv.save()
        cv.clipPath(path)
        p.shader = LinearGradient(0f, 0f, 0f, h, t.avTop, t.avBot, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h, p)
        p.shader = null
        p.color = t.avFg
        cv.drawCircle(w * 0.50f, h * 0.38f, w * 0.18f, p)
        cv.drawOval(RectF(w * 0.18f, h * 0.62f, w * 0.82f, h * 1.10f), p)
        cv.restore()
        defaultAvatarBmp = out
        defaultAvatarSpec = spec
        return out
    }

    private fun getMonogramAvatarBitmap(name: String, pk: String, sizePx: Int): Bitmap {
        val cleanName = name.trim()
        val isRawNum = cleanName.isEmpty() || cleanName.all { it in '0'..'9' || it == '+' || it == '-' || it == ' ' }
        val initials = if (isRawNum) {
            "#"
        } else {
            val parts = cleanName.split(Regex("\\s+")).filter { it.isNotEmpty() }
            val firstChar = parts.firstOrNull()?.firstOrNull { it.isLetter() }?.uppercaseChar()
            val secondChar = if (parts.size >= 2) parts[1].firstOrNull { it.isLetter() }?.uppercaseChar() else null
            when {
                firstChar != null && secondChar != null && firstChar.code < 0x0600 && secondChar.code < 0x0600 -> "$firstChar$secondChar"
                firstChar != null -> "$firstChar"
                else -> cleanName.take(1).uppercase(Locale.getDefault())
            }
        }
        val seed = (if (pk.isNotEmpty()) pk else cleanName).hashCode()
        val palIdx = (seed and 0x7FFFFFFF) % 8
        val cacheKey = "${initials}_${palIdx}_${sizePx}_${isDark}_${themePreset}_${avatarShape}_${avatarUnifiedColor}"
        monogramCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val lightTops = intArrayOf(
            Color.parseColor("#E0E7FF"), Color.parseColor("#D1FAE5"), Color.parseColor("#FFEDD5"),
            Color.parseColor("#E0F2FE"), Color.parseColor("#F3E8FF"), Color.parseColor("#FEF3C7"),
            Color.parseColor("#CCFBF1"), Color.parseColor("#FCE7F3")
        )
        val lightBots = intArrayOf(
            Color.parseColor("#C7D2FE"), Color.parseColor("#A7F3D0"), Color.parseColor("#FED7AA"),
            Color.parseColor("#BAE6FD"), Color.parseColor("#E9D5FF"), Color.parseColor("#FDE68A"),
            Color.parseColor("#99F6E4"), Color.parseColor("#FBCFE8")
        )
        val lightFgs = intArrayOf(
            Color.parseColor("#3730A3"), Color.parseColor("#065F46"), Color.parseColor("#9A3412"),
            Color.parseColor("#075985"), Color.parseColor("#6B21A8"), Color.parseColor("#92400E"),
            Color.parseColor("#115E59"), Color.parseColor("#9D174D")
        )
        val darkTops = intArrayOf(
            Color.parseColor("#242B49"), Color.parseColor("#14332B"), Color.parseColor("#3B251B"),
            Color.parseColor("#162D3E"), Color.parseColor("#2F1E42"), Color.parseColor("#382B16"),
            Color.parseColor("#133233"), Color.parseColor("#3D1E2E")
        )
        val darkBots = intArrayOf(
            Color.parseColor("#1B213A"), Color.parseColor("#0F2620"), Color.parseColor("#2B1B14"),
            Color.parseColor("#102230"), Color.parseColor("#231632"), Color.parseColor("#2A2010"),
            Color.parseColor("#0E2526"), Color.parseColor("#2E1622")
        )
        val darkFgs = intArrayOf(
            Color.parseColor("#A5B4FC"), Color.parseColor("#6EE7B7"), Color.parseColor("#FDBA74"),
            Color.parseColor("#7DD3FC"), Color.parseColor("#D8B4FE"), Color.parseColor("#FCD34D"),
            Color.parseColor("#5EEAD4"), Color.parseColor("#F9A8D4")
        )

        val s = max(1, sizePx)
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val w = s.toFloat()
        val rad = w * avatarRadiusRatio()
        val path = Path().apply { addRoundRect(RectF(0f, 0f, w, w), rad, rad, Path.Direction.CW) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        cv.save()
        cv.clipPath(path)
        val t = th()
        val topC = if (avatarUnifiedColor) t.accentSoft else if (isDark) darkTops[palIdx] else lightTops[palIdx]
        val botC = if (avatarUnifiedColor) (if (isDark) t.surfaceAlt else t.heroTop) else if (isDark) darkBots[palIdx] else lightBots[palIdx]
        val fgC = if (avatarUnifiedColor) t.accent else if (isDark) darkFgs[palIdx] else lightFgs[palIdx]
        p.shader = LinearGradient(0f, 0f, w, w, topC, botC, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, w, p)
        p.shader = null

        if (isRawNum) {
            // Sleek thin-line phone handset outline for unsaved numbers
            p.color = fgC
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.062f
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            val phPath = Path().apply {
                moveTo(w * 0.34f, w * 0.27f)
                lineTo(w * 0.41f, w * 0.27f)
                quadTo(w * 0.44f, w * 0.35f, w * 0.40f, w * 0.40f)
                quadTo(w * 0.46f, w * 0.54f, w * 0.60f, w * 0.60f)
                quadTo(w * 0.65f, w * 0.56f, w * 0.73f, w * 0.59f)
                lineTo(w * 0.73f, w * 0.66f)
                quadTo(w * 0.73f, w * 0.73f, w * 0.64f, w * 0.73f)
                cubicTo(w * 0.42f, w * 0.71f, w * 0.29f, w * 0.58f, w * 0.27f, w * 0.36f)
                quadTo(w * 0.27f, w * 0.27f, w * 0.34f, w * 0.27f)
                close()
            }
            cv.drawPath(phPath, p)
            p.style = Paint.Style.FILL
        } else {
            p.color = fgC
            p.textAlign = Paint.Align.CENTER
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            p.textSize = w * (if (initials.length > 1) 0.36f else 0.42f)
            val fm = p.fontMetrics
            val ty = w * 0.50f - (fm.ascent + fm.descent) * 0.5f
            cv.drawText(initials, w * 0.50f, ty, p)
        }
        cv.restore()
        monogramCache.put(cacheKey, out)
        return out
    }

    private fun makeClippedThumb(src: Bitmap, sizePx: Int, squircle: Boolean): Bitmap {
        val s = max(1, sizePx)
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val w = s.toFloat()
        val rad = w * avatarRadiusRatio()
        val path = Path().apply { addRoundRect(RectF(0f, 0f, w, w), rad, rad, Path.Direction.CW) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        cv.save()
        cv.clipPath(path)
        val scale = max(w / src.width.toFloat(), w / src.height.toFloat())
        val dw = src.width * scale
        val dh = src.height * scale
        cv.drawBitmap(src, null, RectF((w - dw) / 2f, (w - dh) / 2f, (w + dw) / 2f, (w + dh) / 2f), p)
        cv.restore()
        return out
    }

    private fun decodeThumbFromFile(f: File, sizePx: Int, squircle: Boolean): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, opts)
            var sample = 1
            val shortest = min(opts.outWidth, opts.outHeight)
            while (shortest > 0 && shortest / (sample * 2) >= sizePx) sample *= 2
            val decOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(f.absolutePath, decOpts) ?: return null
            val clipped = makeClippedThumb(raw, sizePx, squircle)
            if (raw !== clipped) raw.recycle()
            clipped
        } catch (_: Throwable) { null }
    }

    // 100% RAM-only lookup during 120Hz scroll: NEVER decodes or touches disk on UI thread!
    private fun getAvatarThumbFast(pk: String, sizePx: Int, onReady: (() -> Unit)? = null): Bitmap? {
        if (pk.isEmpty()) return null
        val cacheKey = "${pk}_${sizePx}_${avatarShape}"
        avatarThumbCache.get(cacheKey)?.let { return it }
        val idx = knownPhotoKeys ?: return null
        if (!idx.contains(pk)) return null
        if (thumbLoadingKeys.add(cacheKey)) {
            val sq = avatarSquircle
            ioExec.execute {
                try {
                    val f = photoFileForKey(pk)
                    if (f.exists()) {
                        val thumb = decodeThumbFromFile(f, sizePx, sq)
                        if (thumb != null) {
                            avatarThumbCache.put(cacheKey, thumb)
                            if (onReady != null) mainHandler.post(onReady)
                        }
                    } else {
                        knownPhotoKeys?.remove(pk)
                    }
                } finally {
                    thumbLoadingKeys.remove(cacheKey)
                }
            }
        }
        return null
    }

    private fun prewarmAvatarThumbsAsync() {
        val sizePx = rowAvatarSizePx()
        val sq = avatarSquircle
        ioExec.execute {
            try {
                val keys = ArrayList(ensurePhotoIndex())
                var loaded = 0
                for (pk in keys) {
                    if (loaded >= 160) break
                    val cacheKey = "${pk}_${sizePx}_${if (sq) 1 else 0}"
                    if (avatarThumbCache.get(cacheKey) != null) continue
                    val f = photoFileForKey(pk)
                    if (f.exists()) {
                        val thumb = decodeThumbFromFile(f, sizePx, sq)
                        if (thumb != null) {
                            avatarThumbCache.put(cacheKey, thumb)
                            loaded++
                        }
                    }
                }
                if (loaded > 0) {
                    mainHandler.post {
                        if (::phoneAdapter.isInitialized && !isPhoneFlinging) {
                            phoneAdapter.notifyItemRangeChanged(0, min(20, phoneAdapter.itemCount))
                        }
                        if (::contactsAdapter.isInitialized && !isContactsFlinging) {
                            contactsAdapter.notifyItemRangeChanged(0, min(20, contactsAdapter.itemCount))
                        }
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    private fun getContactPhoto(phoneOrKey: String): Bitmap? {
        val pk = phoneKey(phoneOrKey)
        if (pk.isEmpty()) return null
        photoMemCache.get(pk)?.let { return it }
        if (!ensurePhotoIndex().contains(pk)) return null
        val f = photoFileForKey(pk)
        if (!f.exists()) {
            ensurePhotoIndex().remove(pk)
            return null
        }
        return try {
            val bmp = BitmapFactory.decodeFile(f.absolutePath)
            if (bmp != null) photoMemCache.put(pk, bmp)
            bmp
        } catch (_: Throwable) { null }
    }

    private fun decodeSampledBitmapFromUri(uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            val longest = max(opts.outWidth, opts.outHeight)
            while (longest / sample > maxDim * 2) sample *= 2
            val decOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decOpts) } ?: return null
            val scale = min(1f, maxDim.toFloat() / max(raw.width, raw.height).toFloat())
            if (scale < 1f) {
                Bitmap.createScaledBitmap(raw, max(1, (raw.width * scale).roundToInt()), max(1, (raw.height * scale).roundToInt()), true)
            } else raw
        } catch (_: Throwable) { null }
    }

    private fun saveCroppedPhotoBitmap(pk: String, bmp: Bitmap): Boolean {
        return try {
            FileOutputStream(photoFileForKey(pk)).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            photoMemCache.put(pk, bmp)
            val sz = rowAvatarSizePx()
            avatarThumbCache.put("${pk}_${sz}_${avatarShape}", makeClippedThumb(bmp, sz, avatarSquircle))
            ensurePhotoIndex().add(pk)
            true
        } catch (_: Throwable) { false }
    }

    private fun saveContactPhotoFromUri(pk: String, uri: Uri): Boolean {
        return try {
            val stream = contentResolver.openInputStream(uri) ?: return false
            val raw = BitmapFactory.decodeStream(stream)
            stream.close()
            if (raw == null) return false
            val maxDim = 900f
            val scale = min(1f, maxDim / max(raw.width, raw.height).toFloat())
            val bmp = if (scale < 1f) {
                Bitmap.createScaledBitmap(raw, (raw.width * scale).roundToInt(), (raw.height * scale).roundToInt(), true)
            } else raw
            FileOutputStream(photoFileForKey(pk)).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            photoMemCache.put(pk, bmp)
            val sz = rowAvatarSizePx()
            avatarThumbCache.put("${pk}_${sz}_${avatarShape}", makeClippedThumb(bmp, sz, avatarSquircle))
            ensurePhotoIndex().add(pk)
            true
        } catch (_: Throwable) { false }
    }

    private fun removeContactPhoto(phoneOrKey: String) {
        val pk = phoneKey(phoneOrKey)
        if (pk.isEmpty()) return
        photoMemCache.remove(pk)
        avatarThumbCache.evictAll()
        ensurePhotoIndex().remove(pk)
        try { photoFileForKey(pk).delete() } catch (_: Throwable) {}
    }

    // ==================== HELPERS & FORMATTERS ====================
    private fun th(): ThemeColors {
        val key = "${isDark}_${themePreset}"
        val cached = cachedThemeObj
        if (cached != null && cachedThemeKey == key) return cached
        val base = if (isDark) darkTheme else lightTheme
        val built = when (themePreset) {
            "sage" -> if (isDark) base.copy(
                accent = Color.parseColor("#34D399"),
                accentSoft = Color.parseColor("#2434D399"),
                fabBg = Color.parseColor("#D1FAE5"),
                fabFg = Color.parseColor("#064E3B"),
                chipActiveBg = Color.parseColor("#D1FAE5"),
                chipActiveText = Color.parseColor("#064E3B")
            ) else base.copy(
                bg = Color.parseColor("#F2F7F4"),
                bgBottom = Color.parseColor("#E7F0EA"),
                headerBg = Color.parseColor("#E6F2F8F4"),
                surfaceAlt = Color.parseColor("#E6EFE9"),
                accent = Color.parseColor("#1E825A"),
                accentSoft = Color.parseColor("#1A1E825A"),
                fabBg = Color.parseColor("#16382B"),
                chipActiveBg = Color.parseColor("#16382B"),
                heroTop = Color.parseColor("#E1EFE7"),
                heroBot = Color.parseColor("#D0E5DA")
            )
            "lavender" -> if (isDark) base.copy(
                accent = Color.parseColor("#A78BFA"),
                accentSoft = Color.parseColor("#26A78BFA"),
                fabBg = Color.parseColor("#EDE9FE"),
                fabFg = Color.parseColor("#2E1065"),
                chipActiveBg = Color.parseColor("#EDE9FE"),
                chipActiveText = Color.parseColor("#2E1065")
            ) else base.copy(
                bg = Color.parseColor("#F5F3FA"),
                bgBottom = Color.parseColor("#ECE8F6"),
                headerBg = Color.parseColor("#E6F6F3FB"),
                surfaceAlt = Color.parseColor("#EBE6F5"),
                accent = Color.parseColor("#6D4AFF"),
                accentSoft = Color.parseColor("#186D4AFF"),
                fabBg = Color.parseColor("#241B42"),
                chipActiveBg = Color.parseColor("#241B42"),
                heroTop = Color.parseColor("#EAE4F7"),
                heroBot = Color.parseColor("#DDD4F2")
            )
            "sand" -> if (isDark) base.copy(
                accent = Color.parseColor("#E5A94C"),
                accentSoft = Color.parseColor("#26E5A94C"),
                fabBg = Color.parseColor("#FEF3C7"),
                fabFg = Color.parseColor("#451A03"),
                chipActiveBg = Color.parseColor("#FEF3C7"),
                chipActiveText = Color.parseColor("#451A03")
            ) else base.copy(
                bg = Color.parseColor("#F8F5EF"),
                bgBottom = Color.parseColor("#F1EBE0"),
                headerBg = Color.parseColor("#E6FAF7F2"),
                surfaceAlt = Color.parseColor("#EFE9DD"),
                accent = Color.parseColor("#B4691E"),
                accentSoft = Color.parseColor("#1AB4691E"),
                fabBg = Color.parseColor("#2C2217"),
                chipActiveBg = Color.parseColor("#2C2217"),
                heroTop = Color.parseColor("#EFE7D8"),
                heroBot = Color.parseColor("#E5D9C4")
            )
            "rose" -> if (isDark) base.copy(
                accent = Color.parseColor("#F472B6"),
                accentSoft = Color.parseColor("#26F472B6"),
                fabBg = Color.parseColor("#FCE7F3"),
                fabFg = Color.parseColor("#500724"),
                chipActiveBg = Color.parseColor("#FCE7F3"),
                chipActiveText = Color.parseColor("#500724")
            ) else base.copy(
                bg = Color.parseColor("#FAF3F6"),
                bgBottom = Color.parseColor("#F4E8EE"),
                headerBg = Color.parseColor("#E6FBF4F7"),
                surfaceAlt = Color.parseColor("#F2E6EC"),
                accent = Color.parseColor("#C4457A"),
                accentSoft = Color.parseColor("#18C4457A"),
                fabBg = Color.parseColor("#381826"),
                chipActiveBg = Color.parseColor("#381826"),
                heroTop = Color.parseColor("#F2E3EA"),
                heroBot = Color.parseColor("#E8D3DD")
            )
            "mono" -> if (isDark) base.copy(
                accent = Color.parseColor("#E4E4E7"),
                accentSoft = Color.parseColor("#22FFFFFF"),
                fabBg = Color.parseColor("#FFFFFF"),
                fabFg = Color.parseColor("#000000"),
                chipActiveBg = Color.parseColor("#FFFFFF"),
                chipActiveText = Color.parseColor("#000000")
            ) else base.copy(
                bg = Color.parseColor("#F4F4F5"),
                bgBottom = Color.parseColor("#EAEAEF"),
                headerBg = Color.parseColor("#E8F7F7F8"),
                surfaceAlt = Color.parseColor("#E6E6EA"),
                accent = Color.parseColor("#18181B"),
                accentSoft = Color.parseColor("#1618181B"),
                fabBg = Color.parseColor("#18181B"),
                chipActiveBg = Color.parseColor("#18181B"),
                heroTop = Color.parseColor("#E8E8EC"),
                heroBot = Color.parseColor("#DCDCE2")
            )
            else -> base
        }
        cachedThemeKey = key
        cachedThemeObj = built
        return built
    }

    private fun isAr(): Boolean = when (langMode) {
        "ar" -> true
        "en" -> false
        else -> Locale.getDefault().language.startsWith("ar")
    }

    private fun tr(en: String, ar: String): String = if (isAr()) ar else en

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()
    private fun dpF(v: Float): Float = v * resources.displayMetrics.density

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(28)
    }

    private fun navBarHeight(): Int {
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(24)
    }

    private fun haptic(style: String = "light") {
        if (!hapticsEnabled) return
        // Primary: native View O-Haptics (works on Realme/ColorOS even without VIBRATE permission!)
        try {
            val code = when (style) {
                "medium", "confirm" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
                "error" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
                else -> HapticFeedbackConstants.CLOCK_TICK
            }
            @Suppress("DEPRECATION")
            val flags = HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            window.decorView.performHapticFeedback(code, flags)
        } catch (_: Throwable) {}
        // Secondary: hardware VibratorManager / Vibrator with crisp predefined effects
        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val eff = when (style) {
                        "medium", "confirm" -> VibrationEffect.EFFECT_CLICK
                        "error" -> VibrationEffect.EFFECT_DOUBLE_CLICK
                        else -> VibrationEffect.EFFECT_TICK
                    }
                    vib.vibrate(VibrationEffect.createPredefined(eff))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val ms = when (style) { "medium", "confirm" -> 16L; "error" -> 30L; else -> 8L }
                    vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            }
        } catch (_: Throwable) {}
    }

    private fun cleanPhone(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        for (i in 0 until raw.length) {
            val ch = raw[i]
            if ((ch in '0'..'9') || ch == '+' || ch == '*' || ch == '#') sb.append(ch)
        }
        return sb.toString()
    }

    private fun phoneKey(raw: String): String {
        val d = raw.replace(Regex("[^0-9]"), "")
        return if (d.length > 9) d.takeLast(9) else d
    }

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

    private fun fmtClock(ts: Long): String = fmtClockWithCal(ts, Calendar.getInstance())

    private fun fmtClockWithCal(ts: Long, cal: Calendar): String {
        if (ts <= 0L) return ""
        cal.timeInMillis = ts
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val s = cal.get(Calendar.SECOND)
        val mStr = if (m < 10) "0$m" else "$m"
        val sPart = if (showTimeSeconds) (if (s < 10) ":0$s" else ":$s") else ""
        if (use24HourTime) {
            val hStr = if (h24 < 10) "0$h24" else "$h24"
            return if (isAr()) "\u2067$hStr:$mStr$sPart\u2069" else "$hStr:$mStr$sPart"
        }
        val pm = h24 >= 12
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return if (isAr()) "\u2067$h12:$mStr$sPart ${if (pm) "م" else "ص"}\u2069" else "$h12:$mStr$sPart ${if (pm) "PM" else "AM"}"
    }

    private fun fmtDayLabel(ts: Long, todayStart: Long, yestStart: Long): String {
        if (ts <= 0L) return tr("Earlier", "سابقًا")
        if (ts >= todayStart) return tr("Today", "اليوم")
        if (ts >= yestStart) return tr("Yesterday", "أمس")
        val loc = if (isAr()) Locale("ar", "EG") else Locale.US
        return SimpleDateFormat(if (isAr()) "d MMM yyyy" else "MMM d, yyyy", loc).format(Date(ts))
    }

    private fun fmtDayLabelWithCal(ts: Long, todayStart: Long, yestStart: Long, sdf: SimpleDateFormat, tmpDate: Date): String {
        if (ts <= 0L) return tr("Earlier", "سابقًا")
        if (ts >= todayStart) return tr("Today", "اليوم")
        if (ts >= yestStart) return tr("Yesterday", "أمس")
        tmpDate.time = ts
        return sdf.format(tmpDate)
    }

    private fun fmtFullDateTime(ts: Long): String {
        val now = Calendar.getInstance()
        now.set(Calendar.HOUR_OF_DAY, 0); now.set(Calendar.MINUTE, 0); now.set(Calendar.SECOND, 0); now.set(Calendar.MILLISECOND, 0)
        val todayStart = now.timeInMillis
        val yestStart = todayStart - 86400000L
        val day = fmtDayLabel(ts, todayStart, yestStart)
        val tm = fmtClock(ts)
        return "$day  •  $tm"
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

    // ==================== TRUE LIQUID GLASS DRAWABLE ENGINE ====================
    private fun appBgDrawable(): Drawable {
        val t = th()
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(t.bg, t.bgBottom))
    }

    private fun roundBg(color: Int, radiusDp: Float, strokeColor: Int = 0, strokeDp: Float = 0f): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dpF(radiusDp)
            if (strokeDp > 0f) setStroke(dpF(strokeDp).roundToInt(), strokeColor)
        }
    }

    private fun glassHeaderBg(): Drawable {
        val t = th()
        val colors = when {
            glassStyle == "flat" -> intArrayOf(t.bg, t.bg)
            isDark && glassStyle == "frosted" -> intArrayOf(Color.parseColor("#EB1C202B"), Color.parseColor("#D80D0F16"))
            isDark -> intArrayOf(Color.parseColor("#E614161D"), Color.parseColor("#CC0A0B0F"))
            glassStyle == "frosted" -> intArrayOf(Color.parseColor("#F5FFFFFF"), t.headerBg)
            else -> intArrayOf(t.headerBg, t.headerBg)
        }
        val base = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            colors
        ).apply {
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dpF(24f), dpF(24f), dpF(24f), dpF(24f))
            setStroke(dp(1), if (glassStyle == "flat") t.divider else t.border)
        }
        if (glassStyle == "flat" || !isDark) return base
        val topSheen = if (glassStyle == "frosted") "#36FFFFFF" else "#24FFFFFF"
        val sheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(topSheen), Color.TRANSPARENT, Color.parseColor("#14FFFFFF"))
        ).apply {
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dpF(24f), dpF(24f), dpF(24f), dpF(24f))
        }
        return LayerDrawable(arrayOf(base, sheen))
    }

    private fun glassCardBg(radiusDp: Float = 22f): Drawable {
        val t = th()
        val bodyColors = when {
            glassStyle == "flat" -> intArrayOf(if (isDark) Color.parseColor("#111217") else Color.parseColor("#FFFFFF"), if (isDark) Color.parseColor("#111217") else Color.parseColor("#FFFFFF"))
            isDark && glassStyle == "frosted" -> intArrayOf(Color.parseColor("#EB1D212C"), Color.parseColor("#DE0E1017"))
            isDark -> intArrayOf(Color.parseColor("#E6161820"), Color.parseColor("#D80C0D12"))
            else -> intArrayOf(t.surface, t.surface)
        }
        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            bodyColors
        ).apply {
            cornerRadius = dpF(radiusDp)
            setStroke(dp(1), if (glassStyle == "flat") t.divider else t.border)
        }
        if (glassStyle == "flat") return body
        val sheenTop = when {
            isDark && glassStyle == "frosted" -> Color.parseColor("#38FFFFFF")
            isDark -> Color.parseColor("#26FFFFFF")
            glassStyle == "frosted" -> Color.parseColor("#B5FFFFFF")
            else -> Color.parseColor("#88FFFFFF")
        }
        val sheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(sheenTop, Color.TRANSPARENT)
        ).apply {
            cornerRadius = dpF(radiusDp)
        }
        return LayerDrawable(arrayOf(body, sheen)).apply {
            setLayerInset(1, dp(1), dp(1), dp(1), dp(14))
        }
    }

    private fun glassDockedBottomBg(): Drawable {
        val t = th()
        val bodyColors = when {
            glassStyle == "flat" -> intArrayOf(if (isDark) Color.parseColor("#0D0E12") else Color.parseColor("#FFFFFF"), if (isDark) Color.parseColor("#0D0E12") else Color.parseColor("#FFFFFF"))
            isDark && glassStyle == "frosted" -> intArrayOf(Color.parseColor("#F51C202B"), Color.parseColor("#FA0A0B0F"))
            isDark -> intArrayOf(Color.parseColor("#F2161820"), Color.parseColor("#FA08090D"))
            else -> intArrayOf(Color.parseColor("#F8FFFFFF"), Color.parseColor("#FCFFFFFF"))
        }
        val radii = floatArrayOf(dpF(24f), dpF(24f), dpF(24f), dpF(24f), 0f, 0f, 0f, 0f)
        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            bodyColors
        ).apply {
            cornerRadii = radii
            setStroke(dp(1), if (glassStyle == "flat") t.divider else t.border)
        }
        if (glassStyle == "flat") return body
        val rim = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(if (isDark) Color.parseColor("#30FFFFFF") else Color.parseColor("#AAFFFFFF"), Color.TRANSPARENT)
        ).apply {
            cornerRadii = radii
        }
        return LayerDrawable(arrayOf(body, rim)).apply {
            setLayerInset(1, dp(1), dp(1), dp(1), dp(28))
        }
    }

    private fun glassSheetBg(radiusDp: Float = 32f): Drawable {
        val t = th()
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(t.sheetBg, t.sheetBg)
        ).apply {
            cornerRadii = floatArrayOf(dpF(radiusDp), dpF(radiusDp), dpF(radiusDp), dpF(radiusDp), 0f, 0f, 0f, 0f)
            setStroke(dp(1), t.specular)
        }
    }

    private fun glassKeyBg(radiusDp: Float = 20f): Drawable {
        val t = th()
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                if (isDark) Color.parseColor("#24FFFFFF") else Color.parseColor("#FAFFFFFF"),
                if (isDark) Color.parseColor("#16FFFFFF") else Color.parseColor("#EEF3FA")
            )
        ).apply {
            cornerRadius = dpF(radiusDp)
            setStroke(dp(1), t.border)
        }
    }

    private fun glassDockBg(): Drawable {
        val t = th()
        val bodyColors = if (isDark) {
            intArrayOf(Color.parseColor("#E01A1C26"), Color.parseColor("#D40D0E14"))
        } else {
            intArrayOf(t.dockBg, t.dockBg)
        }
        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            bodyColors
        ).apply {
            cornerRadius = dpF(30f)
            setStroke(dp(1), t.border)
        }
        val rim = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(t.specular, Color.TRANSPARENT)
        ).apply {
            cornerRadius = dpF(30f)
        }
        return LayerDrawable(arrayOf(body, rim)).apply {
            setLayerInset(1, dp(1), dp(1), dp(1), dp(20))
        }
    }

    private fun attachPressScale(v: View, scale: Float = 0.94f) {
        v.setOnTouchListener { view, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(scale).scaleY(scale).setDuration(80L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
            }
            false
        }
    }

    // ==================== SYSTEM ACTIONS ====================
    private fun placeCall(phone: String) {
        val cleaned = cleanPhone(phone)
        if (cleaned.isEmpty()) return
        // Instant 0ms optimistic call insertion so the dialed call jumps to the top immediately!
        try {
            val now = System.currentTimeMillis()
            val pk = phoneKey(cleaned)
            val name = contactsByKey[pk]?.name ?: cleaned
            val optimistic = CallItem(
                id = "pending_$now",
                name = name,
                phone = cleaned,
                type = "outgoing",
                date = now,
                duration = 0,
                ringTime = 0,
                sim = 1,
                recUri = latestRecByPhoneKey[pk]
            )
            lastDialedOptimistic = optimistic
            val updated = ArrayList<CallItem>(allCalls.size + 1)
            updated.add(optimistic)
            for (c in allCalls) if (!c.id.startsWith("pending_")) updated.add(c)
            allCalls = updated
            callsByPhoneKey = buildCallsIndex(updated)
            applyPhoneRows(computePhoneRows(updated))
            if (::phoneListView.isInitialized && activeTab == "phone") {
                phoneListView.scrollToPosition(0)
            }
        } catch (_: Throwable) {}
        try {
            val action = if (hasPerm(Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL
            startActivity(Intent(action, Uri.parse("tel:${Uri.encode(cleaned)}")))
        } catch (_: Throwable) {}
    }

    private fun shareRecording(uriStr: String, title: String = "") {
        try {
            val u = Uri.parse(uriStr)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, u)
                if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, tr("Share Recording", "مشاركة التسجيل")))
        } catch (_: Throwable) {
            Toast.makeText(this, tr("Unable to share recording", "تعذر مشاركة التسجيل"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun normalizeIntl(phone: String): String {
        val c = cleanPhone(phone)
        if (c.startsWith("+")) return c.substring(1)
        if (c.startsWith("00")) return c.substring(2)
        val cc = countryCode.replace(Regex("[^0-9]"), "")
        return if (c.startsWith("0") && cc.isNotEmpty()) cc + c.substring(1) else c
    }

    private fun openWhatsApp(phone: String) {
        val intl = normalizeIntl(phone)
        if (intl.isEmpty()) return
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$intl"))) } catch (_: Throwable) {}
    }

    private fun openTelegram(phone: String) {
        val intl = normalizeIntl(phone)
        if (intl.isEmpty()) return
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/+$intl"))) } catch (_: Throwable) {}
    }

    private fun openSms(phone: String) {
        val c = cleanPhone(phone)
        if (c.isEmpty()) return
        try { startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$c"))) } catch (_: Throwable) {}
    }

    private fun copyText(txt: String) {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Kdial", txt))
            Toast.makeText(this, tr("Copied", "تم النسخ"), Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {}
    }

    private fun requestCallScreeningRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val rm = getSystemService(Context.ROLE_SERVICE) as? RoleManager
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                    if (rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                        Toast.makeText(this, tr("Call Blocker is already active", "حظر المكالمات مفعّل بالفعل"), Toast.LENGTH_SHORT).show()
                    } else {
                        startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), ROLE_REQ)
                    }
                    return
                }
            } catch (_: Throwable) {}
        }
        Toast.makeText(this, tr("Not supported on this Android version", "غير مدعوم على هذا الإصدار"), Toast.LENGTH_SHORT).show()
    }

    private fun exportContactsVcf() {
        ioExec.execute {
            try {
                val sb = StringBuilder()
                for (c in allContacts) {
                    if (isHiddenPhone(c.phone)) continue
                    sb.append("BEGIN:VCARD\r\nVERSION:3.0\r\n")
                    sb.append("FN:").append(c.name).append("\r\n")
                    sb.append("TEL;TYPE=CELL:").append(c.phone).append("\r\n")
                    sb.append("END:VCARD\r\n")
                }
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/x-vcard"
                    putExtra(Intent.EXTRA_TEXT, sb.toString())
                }
                mainHandler.post {
                    try { startActivity(Intent.createChooser(share, tr("Export Contacts", "تصدير جهات الاتصال"))) } catch (_: Throwable) {}
                }
            } catch (_: Throwable) {}
        }
    }

    // ==================== VECTOR ICON ENGINE & CUSTOM VIEWS ====================
    inner class VectorIconView(ctx: Context, private val kind: String, private var tint: Int) : View(ctx) {
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        fun setTintColor(c: Int) {
            tint = c
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val s = min(w, h)
            if (s <= 0f) return
            val ox = (w - s) / 2f
            val oy = (h - s) / 2f
            strokePaint.color = tint
            strokePaint.strokeWidth = s * 0.095f
            fillPaint.color = tint

            fun x(f: Float) = ox + s * f
            fun y(f: Float) = oy + s * f

            when (kind) {
                "phone" -> {
                    val p = Path().apply {
                        moveTo(x(0.24f), y(0.18f))
                        lineTo(x(0.36f), y(0.18f))
                        lineTo(x(0.41f), y(0.34f))
                        lineTo(x(0.32f), y(0.41f))
                        quadTo(x(0.38f), y(0.57f), x(0.59f), y(0.68f))
                        lineTo(x(0.66f), y(0.59f))
                        lineTo(x(0.82f), y(0.64f))
                        lineTo(x(0.82f), y(0.76f))
                        quadTo(x(0.82f), y(0.84f), x(0.73f), y(0.84f))
                        cubicTo(x(0.38f), y(0.82f), x(0.18f), y(0.62f), x(0.16f), y(0.27f))
                        quadTo(x(0.16f), y(0.18f), x(0.24f), y(0.18f))
                        close()
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "contacts" -> {
                    canvas.drawCircle(x(0.44f), y(0.34f), s * 0.14f, strokePaint)
                    val p1 = Path().apply {
                        moveTo(x(0.16f), y(0.80f))
                        quadTo(x(0.16f), y(0.58f), x(0.44f), y(0.58f))
                        quadTo(x(0.72f), y(0.58f), x(0.72f), y(0.80f))
                    }
                    canvas.drawPath(p1, strokePaint)
                    val p2 = Path().apply {
                        moveTo(x(0.69f), y(0.27f))
                        quadTo(x(0.80f), y(0.31f), x(0.77f), y(0.44f))
                        moveTo(x(0.72f), y(0.58f))
                        quadTo(x(0.86f), y(0.61f), x(0.88f), y(0.78f))
                    }
                    canvas.drawPath(p2, strokePaint)
                }
                "stats" -> {
                    canvas.drawLine(x(0.24f), y(0.80f), x(0.24f), y(0.48f), strokePaint)
                    canvas.drawLine(x(0.50f), y(0.80f), x(0.50f), y(0.22f), strokePaint)
                    canvas.drawLine(x(0.76f), y(0.80f), x(0.76f), y(0.38f), strokePaint)
                }
                "copy" -> {
                    canvas.drawRoundRect(RectF(x(0.34f), y(0.34f), x(0.82f), y(0.82f)), s * 0.10f, s * 0.10f, strokePaint)
                    val p = Path().apply {
                        moveTo(x(0.66f), y(0.34f))
                        lineTo(x(0.66f), y(0.22f))
                        quadTo(x(0.66f), y(0.18f), x(0.60f), y(0.18f))
                        lineTo(x(0.22f), y(0.18f))
                        quadTo(x(0.18f), y(0.18f), x(0.18f), y(0.22f))
                        lineTo(x(0.18f), y(0.60f))
                        quadTo(x(0.18f), y(0.66f), x(0.24f), y(0.66f))
                        lineTo(x(0.34f), y(0.66f))
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "back" -> {
                    val p = Path().apply {
                        moveTo(x(0.62f), y(0.20f))
                        lineTo(x(0.32f), y(0.50f))
                        lineTo(x(0.62f), y(0.80f))
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "dialpad" -> {
                    val r = s * 0.085f
                    val cols = floatArrayOf(0.26f, 0.50f, 0.74f)
                    val rows = floatArrayOf(0.22f, 0.44f, 0.66f)
                    for (ry in rows) for (cx in cols) canvas.drawCircle(x(cx), y(ry), r, fillPaint)
                    canvas.drawCircle(x(0.50f), y(0.86f), r, fillPaint)
                }
                "moon" -> {
                    val p = Path().apply {
                        moveTo(x(0.76f), y(0.58f))
                        cubicTo(x(0.62f), y(0.84f), x(0.24f), y(0.80f), x(0.22f), y(0.48f))
                        cubicTo(x(0.20f), y(0.24f), x(0.42f), y(0.14f), x(0.56f), y(0.18f))
                        cubicTo(x(0.44f), y(0.34f), x(0.54f), y(0.60f), x(0.76f), y(0.58f))
                        close()
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "sun" -> {
                    canvas.drawCircle(x(0.50f), y(0.50f), s * 0.19f, strokePaint)
                    val angles = intArrayOf(0, 45, 90, 135, 180, 225, 270, 315)
                    for (deg in angles) {
                        val rad = Math.toRadians(deg.toDouble())
                        val c = Math.cos(rad).toFloat()
                        val sn = Math.sin(rad).toFloat()
                        canvas.drawLine(x(0.50f) + c * s * 0.29f, y(0.50f) + sn * s * 0.29f, x(0.50f) + c * s * 0.39f, y(0.50f) + sn * s * 0.39f, strokePaint)
                    }
                }
                "dots" -> {
                    val r = s * 0.075f
                    canvas.drawCircle(x(0.50f), y(0.24f), r, fillPaint)
                    canvas.drawCircle(x(0.50f), y(0.50f), r, fillPaint)
                    canvas.drawCircle(x(0.50f), y(0.76f), r, fillPaint)
                }
                "whatsapp" -> {
                    canvas.drawCircle(x(0.50f), y(0.48f), s * 0.33f, strokePaint)
                    val tail = Path().apply {
                        moveTo(x(0.27f), y(0.71f))
                        lineTo(x(0.18f), y(0.84f))
                        lineTo(x(0.35f), y(0.79f))
                    }
                    canvas.drawPath(tail, strokePaint)
                    val handset = Path().apply {
                        moveTo(x(0.38f), y(0.36f))
                        quadTo(x(0.42f), y(0.56f), x(0.62f), y(0.60f))
                    }
                    canvas.drawPath(handset, strokePaint)
                }
                "telegram" -> {
                    val p = Path().apply {
                        moveTo(x(0.84f), y(0.20f))
                        lineTo(x(0.16f), y(0.48f))
                        lineTo(x(0.44f), y(0.58f))
                        lineTo(x(0.72f), y(0.78f))
                        close()
                    }
                    canvas.drawPath(p, strokePaint)
                    canvas.drawLine(x(0.44f), y(0.58f), x(0.80f), y(0.24f), strokePaint)
                }
                "sms" -> {
                    canvas.drawRoundRect(RectF(x(0.16f), y(0.22f), x(0.84f), y(0.70f)), s * 0.14f, s * 0.14f, strokePaint)
                    val tail = Path().apply {
                        moveTo(x(0.30f), y(0.70f))
                        lineTo(x(0.22f), y(0.84f))
                        lineTo(x(0.44f), y(0.70f))
                    }
                    canvas.drawPath(tail, strokePaint)
                    canvas.drawLine(x(0.32f), y(0.41f), x(0.68f), y(0.41f), strokePaint)
                    canvas.drawLine(x(0.32f), y(0.54f), x(0.56f), y(0.54f), strokePaint)
                }
                "add_person" -> {
                    canvas.drawCircle(x(0.42f), y(0.34f), s * 0.14f, strokePaint)
                    val p = Path().apply {
                        moveTo(x(0.16f), y(0.78f))
                        quadTo(x(0.16f), y(0.58f), x(0.42f), y(0.58f))
                        quadTo(x(0.64f), y(0.58f), x(0.66f), y(0.78f))
                    }
                    canvas.drawPath(p, strokePaint)
                    canvas.drawLine(x(0.78f), y(0.34f), x(0.78f), y(0.54f), strokePaint)
                    canvas.drawLine(x(0.68f), y(0.44f), x(0.88f), y(0.44f), strokePaint)
                }
                "backspace" -> {
                    val p = Path().apply {
                        moveTo(x(0.36f), y(0.24f))
                        lineTo(x(0.84f), y(0.24f))
                        lineTo(x(0.84f), y(0.76f))
                        lineTo(x(0.36f), y(0.76f))
                        lineTo(x(0.16f), y(0.50f))
                        close()
                    }
                    canvas.drawPath(p, strokePaint)
                    canvas.drawLine(x(0.48f), y(0.40f), x(0.68f), y(0.60f), strokePaint)
                    canvas.drawLine(x(0.68f), y(0.40f), x(0.48f), y(0.60f), strokePaint)
                }
                "chevron_down" -> {
                    val p = Path().apply {
                        moveTo(x(0.22f), y(0.38f))
                        lineTo(x(0.50f), y(0.66f))
                        lineTo(x(0.78f), y(0.38f))
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "close" -> {
                    canvas.drawLine(x(0.26f), y(0.26f), x(0.74f), y(0.74f), strokePaint)
                    canvas.drawLine(x(0.74f), y(0.26f), x(0.26f), y(0.74f), strokePaint)
                }
                "play" -> {
                    val p = Path().apply {
                        moveTo(x(0.32f), y(0.22f))
                        lineTo(x(0.78f), y(0.50f))
                        lineTo(x(0.32f), y(0.78f))
                        close()
                    }
                    canvas.drawPath(p, fillPaint)
                }
                "pause" -> {
                    canvas.drawRoundRect(RectF(x(0.26f), y(0.22f), x(0.43f), y(0.78f)), s * 0.06f, s * 0.06f, fillPaint)
                    canvas.drawRoundRect(RectF(x(0.57f), y(0.22f), x(0.74f), y(0.78f)), s * 0.06f, s * 0.06f, fillPaint)
                }
                "star", "star_filled" -> {
                    val p = Path()
                    val cx = x(0.50f); val cy = y(0.52f)
                    val ro = s * 0.36f; val ri = s * 0.16f
                    for (i in 0 until 10) {
                        val r = if (i % 2 == 0) ro else ri
                        val ang = Math.toRadians((i * 36 - 90).toDouble())
                        val px = cx + (Math.cos(ang) * r).toFloat()
                        val py = cy + (Math.sin(ang) * r).toFloat()
                        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                    }
                    p.close()
                    canvas.drawPath(p, if (kind == "star_filled") fillPaint else strokePaint)
                }
                "edit" -> {
                    val p = Path().apply {
                        moveTo(x(0.22f), y(0.78f))
                        lineTo(x(0.28f), y(0.58f))
                        lineTo(x(0.68f), y(0.18f))
                        lineTo(x(0.82f), y(0.32f))
                        lineTo(x(0.42f), y(0.72f))
                        close()
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "share" -> {
                    canvas.drawCircle(x(0.74f), y(0.24f), s * 0.09f, strokePaint)
                    canvas.drawCircle(x(0.26f), y(0.50f), s * 0.09f, strokePaint)
                    canvas.drawCircle(x(0.74f), y(0.76f), s * 0.09f, strokePaint)
                    canvas.drawLine(x(0.34f), y(0.46f), x(0.66f), y(0.28f), strokePaint)
                    canvas.drawLine(x(0.34f), y(0.54f), x(0.66f), y(0.72f), strokePaint)
                }
                "block" -> {
                    canvas.drawCircle(x(0.50f), y(0.50f), s * 0.33f, strokePaint)
                    canvas.drawLine(x(0.27f), y(0.27f), x(0.73f), y(0.73f), strokePaint)
                }
                "trash" -> {
                    canvas.drawLine(x(0.20f), y(0.28f), x(0.80f), y(0.28f), strokePaint)
                    canvas.drawLine(x(0.38f), y(0.18f), x(0.62f), y(0.18f), strokePaint)
                    val p = Path().apply {
                        moveTo(x(0.28f), y(0.28f))
                        lineTo(x(0.32f), y(0.82f))
                        lineTo(x(0.68f), y(0.82f))
                        lineTo(x(0.72f), y(0.28f))
                    }
                    canvas.drawPath(p, strokePaint)
                    canvas.drawLine(x(0.44f), y(0.42f), x(0.44f), y(0.68f), strokePaint)
                    canvas.drawLine(x(0.56f), y(0.42f), x(0.56f), y(0.68f), strokePaint)
                }
                "eye_off" -> {
                    val p = Path().apply {
                        moveTo(x(0.14f), y(0.50f))
                        quadTo(x(0.50f), y(0.18f), x(0.86f), y(0.50f))
                        quadTo(x(0.50f), y(0.82f), x(0.14f), y(0.50f))
                    }
                    canvas.drawPath(p, strokePaint)
                    canvas.drawCircle(x(0.50f), y(0.50f), s * 0.11f, strokePaint)
                    canvas.drawLine(x(0.20f), y(0.20f), x(0.80f), y(0.80f), strokePaint)
                }
                "eye" -> {
                    val p = Path().apply {
                        moveTo(x(0.14f), y(0.50f))
                        quadTo(x(0.50f), y(0.20f), x(0.86f), y(0.50f))
                        quadTo(x(0.50f), y(0.80f), x(0.14f), y(0.50f))
                    }
                    canvas.drawPath(p, strokePaint)
                    canvas.drawCircle(x(0.50f), y(0.50f), s * 0.12f, fillPaint)
                }
                "lock" -> {
                    canvas.drawRoundRect(RectF(x(0.22f), y(0.46f), x(0.78f), y(0.84f)), s * 0.10f, s * 0.10f, strokePaint)
                    val p = Path().apply {
                        moveTo(x(0.34f), y(0.46f))
                        lineTo(x(0.34f), y(0.33f))
                        quadTo(x(0.34f), y(0.18f), x(0.50f), y(0.18f))
                        quadTo(x(0.66f), y(0.18f), x(0.66f), y(0.33f))
                        lineTo(x(0.66f), y(0.46f))
                    }
                    canvas.drawPath(p, strokePaint)
                    canvas.drawCircle(x(0.50f), y(0.64f), s * 0.055f, fillPaint)
                }
                "export" -> {
                    canvas.drawLine(x(0.50f), y(0.60f), x(0.50f), y(0.20f), strokePaint)
                    val arrow = Path().apply {
                        moveTo(x(0.34f), y(0.36f))
                        lineTo(x(0.50f), y(0.20f))
                        lineTo(x(0.66f), y(0.36f))
                    }
                    canvas.drawPath(arrow, strokePaint)
                    val tray = Path().apply {
                        moveTo(x(0.22f), y(0.56f))
                        lineTo(x(0.22f), y(0.80f))
                        lineTo(x(0.78f), y(0.80f))
                        lineTo(x(0.78f), y(0.56f))
                    }
                    canvas.drawPath(tray, strokePaint)
                }
                "search" -> {
                    canvas.drawCircle(x(0.44f), y(0.44f), s * 0.25f, strokePaint)
                    canvas.drawLine(x(0.63f), y(0.63f), x(0.82f), y(0.82f), strokePaint)
                }
            }
        }
    }

    inner class AvatarView(ctx: Context) : View(ctx) {
        private var bmp: Bitmap? = null
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val path = Path()
        private val rect = RectF()
        private val dst = RectF()
        private val bodyRect = RectF()
        private var cachedGrad: LinearGradient? = null
        private var cachedGradH = -1f
        private var cachedGradDark = false

        fun setPhoto(b: Bitmap?) {
            if (bmp !== b) {
                bmp = b
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val rad = if (avatarSquircle) w * 0.30f else w * 0.50f
            rect.set(0f, 0f, w, h)
            path.reset()
            path.addRoundRect(rect, rad, rad, Path.Direction.CW)

            val t = th()
            val save = canvas.save()
            canvas.clipPath(path)

            val photo = bmp
            if (photo != null && !photo.isRecycled) {
                val scale = max(w / photo.width.toFloat(), h / photo.height.toFloat())
                val dw = photo.width * scale
                val dh = photo.height * scale
                dst.set((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f)
                paint.shader = null
                paint.style = Paint.Style.FILL
                canvas.drawBitmap(photo, null, dst, paint)
            } else {
                if (cachedGrad == null || cachedGradH != h || cachedGradDark != isDark) {
                    cachedGrad = LinearGradient(0f, 0f, 0f, h, t.avTop, t.avBot, Shader.TileMode.CLAMP)
                    cachedGradH = h
                    cachedGradDark = isDark
                }
                paint.shader = cachedGrad
                paint.style = Paint.Style.FILL
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.color = t.avFg
                canvas.drawCircle(w * 0.50f, h * 0.38f, w * 0.18f, paint)
                bodyRect.set(w * 0.18f, h * 0.62f, w * 0.82f, h * 1.10f)
                canvas.drawOval(bodyRect, paint)
            }
            canvas.restoreToCount(save)
        }
    }

    inner class CallDirBadge(ctx: Context) : View(ctx) {
        private var callType = "outgoing"
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val arrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        fun setCallType(t: String) {
            if (callType != t) {
                callType = t
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val s = min(w, h)
            if (s <= 0f) return
            val t = th()
            val (bg, fg) = when (callType) {
                "outgoing" -> Pair(t.greenSoft, t.green)
                "incoming" -> Pair(t.accentSoft, t.accent)
                else -> Pair(t.redSoft, t.red)
            }
            bgPaint.color = bg
            canvas.drawCircle(w / 2f, h / 2f, s * 0.48f, bgPaint)

            arrPaint.color = fg
            arrPaint.strokeWidth = s * 0.095f
            val cx = w / 2f; val cy = h / 2f; val r = s * 0.22f
            if (callType == "outgoing") {
                canvas.drawLine(cx - r, cy + r, cx + r, cy - r, arrPaint)
                canvas.drawLine(cx - r * 0.15f, cy - r, cx + r, cy - r, arrPaint)
                canvas.drawLine(cx + r, cy - r, cx + r, cy + r * 0.15f, arrPaint)
            } else {
                canvas.drawLine(cx - r, cy - r, cx + r, cy + r, arrPaint)
                canvas.drawLine(cx + r, cy + r, cx - r * 0.15f, cy + r, arrPaint)
                canvas.drawLine(cx + r, cy + r, cx + r, cy - r * 0.15f, arrPaint)
            }
        }
    }

    inner class DonutChartView(ctx: Context) : View(ctx) {
        var outRatio = 0.5f
        var inRatio = 0.5f
        var centerText = "0"
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
        private val oval = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val s = min(width, height).toFloat()
            if (s <= 0f) return
            val t = th()
            val sw = s * 0.15f
            arcPaint.strokeWidth = sw
            val pad = sw / 2f + 2f
            oval.set(pad, pad, s - pad, s - pad)

            arcPaint.color = t.surfaceAlt
            canvas.drawArc(oval, 0f, 360f, false, arcPaint)

            val outSweep = outRatio * 360f
            val inSweep = inRatio * 360f
            if (outSweep > 1f) {
                arcPaint.color = t.green
                canvas.drawArc(oval, -90f, outSweep, false, arcPaint)
            }
            if (inSweep > 1f) {
                arcPaint.color = t.accent
                canvas.drawArc(oval, -90f + outSweep, inSweep, false, arcPaint)
            }
            txtPaint.color = t.text
            txtPaint.textSize = s * 0.20f
            val yOff = (txtPaint.descent() + txtPaint.ascent()) / 2f
            canvas.drawText(centerText, s / 2f, s / 2f - yOff, txtPaint)
        }
    }

    inner class MiniBarChartView(ctx: Context) : View(ctx) {
        var values: IntArray = IntArray(24)
        var hotIndex: Int = -1
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f || values.isEmpty()) return
            val t = th()
            val maxV = max(1, values.maxOrNull() ?: 1)
            val gap = w * 0.012f
            val barW = (w - gap * (values.size - 1)) / values.size
            for (i in values.indices) {
                val frac = max(0.08f, values[i].toFloat() / maxV.toFloat())
                val bh = h * frac
                val left = i * (barW + gap)
                p.color = if (i == hotIndex) t.accent else t.accentSoft
                rect.set(left, h - bh, left + barW, h)
                canvas.drawRoundRect(rect, barW / 2f, barW / 2f, p)
            }
        }
    }

    inner class SwipeRowFrame(ctx: Context) : FrameLayout(ctx) {
        val bgLayer = FrameLayout(ctx)
        val fgLayer = LinearLayout(ctx)
        private val callLbl = TextView(ctx)
        private val waLbl = TextView(ctx)
        var onSwipeCall: (() -> Unit)? = null
        var onSwipeWa: (() -> Unit)? = null
        var onRowTap: (() -> Unit)? = null

        private var sx = 0f
        private var sy = 0f
        private var dx = 0f
        private var dragging = false
        private var buzzed = false

        init {
            bgLayer.alpha = 0f
            callLbl.apply {
                setTextColor(Color.WHITE); textSize = 14f; typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER_VERTICAL or Gravity.START; setPadding(dp(22), 0, dp(22), 0)
            }
            waLbl.apply {
                setTextColor(Color.WHITE); textSize = 14f; typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER_VERTICAL or Gravity.END; setPadding(dp(22), 0, dp(22), 0)
            }
            bgLayer.addView(callLbl, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.START))
            bgLayer.addView(waLbl, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.END))
            addView(bgLayer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

            fgLayer.orientation = LinearLayout.HORIZONTAL
            fgLayer.gravity = Gravity.CENTER_VERTICAL
            fgLayer.setPadding(dp(16), dp(8), dp(16), dp(8))
            addView(fgLayer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        fun updateLabels() {
            callLbl.text = tr("Call", "اتصال")
            waLbl.text = tr("WhatsApp", "واتساب")
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = ev.x; sy = ev.y; dx = 0f; dragging = false; buzzed = false
                    fgLayer.animate().cancel()
                    fgLayer.setBackgroundColor(th().pressTint)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = ev.x - sx; val my = ev.y - sy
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
                        val limit = dpF(126f)
                        dx = mx.coerceIn(-limit, limit)
                        fgLayer.translationX = dx
                        bgLayer.alpha = 1f
                        val t = th()
                        if (dx > 0f) {
                            bgLayer.setBackgroundColor(t.green)
                            callLbl.visibility = View.VISIBLE; waLbl.visibility = View.GONE
                        } else {
                            bgLayer.setBackgroundColor(t.wa)
                            callLbl.visibility = View.GONE; waLbl.visibility = View.VISIBLE
                        }
                        val thresh = dpF(74f)
                        if (!buzzed && abs(dx) >= thresh) {
                            buzzed = true; haptic("medium")
                        } else if (buzzed && abs(dx) < thresh - dpF(12f)) {
                            buzzed = false
                        }
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    fgLayer.setBackgroundColor(th().surface)
                    val wasDrag = dragging; val finalDx = dx
                    dragging = false; dx = 0f
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (wasDrag) {
                        fgLayer.animate().translationX(0f).setDuration(180L).withEndAction { bgLayer.alpha = 0f }.start()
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

    // ==================== BOTTOM FLOATING AUDIO PLAYER (NEVER COVERS HEADER OR CHIPS) ====================
    private fun refreshPlayingRow() {
        if (::phoneAdapter.isInitialized) {
            phoneAdapter.refreshPlayingState()
        }
        for (cb in detailPlaySyncCallbacks) {
            try { cb() } catch (_: Throwable) {}
        }
    }

    private fun configureAudioManagerRouting(earpiece: Boolean) {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (earpiece) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val earDev = am.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                    if (earDev != null) am.setCommunicationDevice(earDev)
                }
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                }
                am.mode = AudioManager.MODE_NORMAL
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = true
            }
        } catch (_: Throwable) {}
    }

    private fun startMediaPlayerAt(uriStr: String, seekMs: Int, earpiece: Boolean): MediaPlayer {
        configureAudioManagerRouting(earpiece)
        val usage = if (earpiece) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA
        return MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            setDataSource(this@MainActivity, Uri.parse(uriStr))
            setOnCompletionListener { stopAudio() }
            prepare()
            if (seekMs > 0 && seekMs < duration) seekTo(seekMs)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try { playbackParams = playbackParams.setSpeed(playbackSpeed) } catch (_: Throwable) {}
            }
            start()
        }
    }

    private fun togglePlayRec(uriStr: String, title: String = "") {
        val cur = mediaPlayer
        if (playingRecUri == uriStr && cur != null) {
            try {
                if (cur.isPlaying) cur.pause() else cur.start()
                updateAudioBarPlayState()
                refreshPlayingRow()
            } catch (_: Throwable) { stopAudio() }
            return
        }
        stopAudio()
        try {
            val mp = startMediaPlayerAt(uriStr, 0, audioEarpiece)
            mediaPlayer = mp
            playingRecUri = uriStr
            playingRecTitle = title
            audioExpanded = false
            showFloatingAudioPlayer()
            startAudioTicker()
            refreshPlayingRow()
        } catch (_: Throwable) {
            stopAudio()
            Toast.makeText(this, tr("Cannot play recording", "تعذر تشغيل التسجيل"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun switchAudioOutput(earpiece: Boolean) {
        val uri = playingRecUri ?: return
        val cur = mediaPlayer ?: return
        val wasPlaying = try { cur.isPlaying } catch (_: Throwable) { true }
        val pos = try { cur.currentPosition } catch (_: Throwable) { 0 }
        audioEarpiece = earpiece
        try { cur.stop() } catch (_: Throwable) {}
        try { cur.release() } catch (_: Throwable) {}
        try {
            val mp = startMediaPlayerAt(uri, pos, earpiece)
            if (!wasPlaying) mp.pause()
            mediaPlayer = mp
            updateAudioBarPlayState()
            refreshPlayingRow()
        } catch (_: Throwable) {
            stopAudio()
        }
    }

    private fun showFloatingAudioPlayer() {
        audioBarOverlay?.let { try { rootFrame.removeView(it) } catch (_: Throwable) {} }
        val mp = mediaPlayer ?: return
        val t = th()

        val barWrap = FrameLayout(this).apply {
            elevation = dpF(42f)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }

        val capsule = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    if (isDark) Color.parseColor("#FA162032") else Color.parseColor("#FA141C2B"),
                    if (isDark) Color.parseColor("#FA101827") else Color.parseColor("#FA101725")
                )
            ).apply {
                cornerRadius = dpF(22f)
                setStroke(dp(1), Color.parseColor("#32FFFFFF"))
            }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            isClickable = true
            setOnClickListener {
                haptic("light")
                audioExpanded = !audioExpanded
                showFloatingAudioPlayer()
            }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val playIco = VectorIconView(this, if (mp.isPlaying) "pause" else "play", Color.WHITE)
        audioPlayIcon = playIco
        val playBtn = FrameLayout(this).apply {
            background = roundBg(t.accent, 18f)
            addView(playIco, FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER))
            attachPressScale(this, 0.88f)
            setOnClickListener {
                haptic("light")
                val m = mediaPlayer ?: return@setOnClickListener
                try {
                    if (m.isPlaying) m.pause() else m.start()
                    updateAudioBarPlayState()
                    refreshPlayingRow()
                } catch (_: Throwable) {}
            }
        }
        topRow.addView(playBtn, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) })

        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleCol.addView(TextView(this).apply {
            text = playingRecTitle.ifBlank { tr("Call Recording", "تسجيل مكالمة") }
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        val timeTv = TextView(this).apply {
            text = "${fmtClockMs(mp.currentPosition)} / ${fmtClockMs(mp.duration)}"
            textSize = 10.5f
            setTextColor(Color.parseColor("#94A3B8"))
        }
        audioTimeTv = timeTv
        titleCol.addView(timeTv)
        topRow.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        // Real Speaker / Earpiece output toggle (re-routes AudioAttributes cleanly!)
        val earBtn = TextView(this).apply {
            text = if (audioEarpiece) tr("Ear", "أذن") else tr("Spk", "سبيكر")
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (audioEarpiece) Color.parseColor("#38BDF8") else Color.WHITE)
            background = roundBg(if (audioEarpiece) Color.parseColor("#3338BDF8") else Color.parseColor("#22FFFFFF"), 11f)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener {
                haptic("light")
                val nextEar = !audioEarpiece
                switchAudioOutput(nextEar)
                text = if (audioEarpiece) tr("Ear", "أذن") else tr("Spk", "سبيكر")
                setTextColor(if (audioEarpiece) Color.parseColor("#38BDF8") else Color.WHITE)
                background = roundBg(if (audioEarpiece) Color.parseColor("#3338BDF8") else Color.parseColor("#22FFFFFF"), 11f)
            }
        }
        topRow.addView(earBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(5) })

        val speedBtn = TextView(this).apply {
            text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = roundBg(Color.parseColor("#22FFFFFF"), 11f)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener {
                haptic("light")
                playbackSpeed = when (playbackSpeed) {
                    1.0f -> 1.5f
                    1.5f -> 2.0f
                    else -> 1.0f
                }
                text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    try { mediaPlayer?.let { it.playbackParams = it.playbackParams.setSpeed(playbackSpeed) } } catch (_: Throwable) {}
                }
            }
        }
        topRow.addView(speedBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(5) })

        val shareBtn = FrameLayout(this).apply {
            background = roundBg(Color.parseColor("#22FFFFFF"), 14f)
            addView(VectorIconView(this@MainActivity, "share", Color.WHITE), FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER))
            setOnClickListener {
                haptic("light")
                playingRecUri?.let { shareRecording(it, playingRecTitle) }
            }
        }
        topRow.addView(shareBtn, LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(5) })

        val closeBtn = FrameLayout(this).apply {
            background = roundBg(Color.parseColor("#20FFFFFF"), 15f)
            addView(VectorIconView(this@MainActivity, "close", Color.parseColor("#CBD5E1")), FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER))
            setOnClickListener { haptic("light"); stopAudio() }
        }
        topRow.addView(closeBtn, LinearLayout.LayoutParams(dp(28), dp(28)))
        capsule.addView(topRow)

        if (audioExpanded) {
            val seekRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val back10 = TextView(this).apply {
                text = "-10s"
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#CBD5E1"))
                background = roundBg(Color.parseColor("#1FFFFFFF"), 10f)
                setPadding(dp(7), dp(3), dp(7), dp(3))
                setOnClickListener {
                    haptic("light")
                    try { mediaPlayer?.let { it.seekTo(max(0, it.currentPosition - 10_000)) } } catch (_: Throwable) {}
                }
            }
            val fwd10 = TextView(this).apply {
                text = "+10s"
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#CBD5E1"))
                background = roundBg(Color.parseColor("#1FFFFFFF"), 10f)
                setPadding(dp(7), dp(3), dp(7), dp(3))
                setOnClickListener {
                    haptic("light")
                    try { mediaPlayer?.let { it.seekTo(min(it.duration, it.currentPosition + 10_000)) } } catch (_: Throwable) {}
                }
            }
            val sb = SeekBar(this).apply {
                max = kotlin.math.max(1, mp.duration)
                progress = mp.currentPosition
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        if (fromUser) try { mediaPlayer?.seekTo(p) } catch (_: Throwable) {}
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            audioSeekBar = sb
            audioProgressLine = null
            seekRow.addView(back10)
            seekRow.addView(sb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(4); marginEnd = dp(4)
            })
            seekRow.addView(fwd10)
            capsule.addView(seekRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            })
        } else {
            audioSeekBar = null
            val track = FrameLayout(this).apply { background = roundBg(Color.parseColor("#2AFFFFFF"), 2f) }
            val fill = View(this).apply { background = roundBg(t.accent, 2f) }
            audioProgressLine = fill
            track.addView(fill, FrameLayout.LayoutParams(dp(4), FrameLayout.LayoutParams.MATCH_PARENT))
            capsule.addView(track, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply {
                topMargin = dp(7)
            })
        }

        barWrap.addView(capsule, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        audioBarOverlay = barWrap
        // Dock cleanly right above the bottom dock/action pill so it NEVER covers header, chips, or insights!
        rootFrame.addView(
            barWrap,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                setMargins(dp(14), 0, dp(14), navBarHeight() + dp(82))
            }
        )
        barWrap.translationY = dpF(50f)
        barWrap.alpha = 0f
        barWrap.animate().translationY(0f).alpha(1f).setDuration(200L).setInterpolator(DecelerateInterpolator(2.0f)).start()
    }

    private fun updateAudioBarPlayState() {
        val m = mediaPlayer
        val parent = audioPlayIcon?.parent as? FrameLayout ?: return
        parent.removeAllViews()
        val ico = VectorIconView(this, if (m?.isPlaying == true) "pause" else "play", Color.WHITE)
        audioPlayIcon = ico
        parent.addView(ico, FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER))
    }

    private fun startAudioTicker() {
        audioTicker?.let { mainHandler.removeCallbacks(it) }
        val r = object : Runnable {
            override fun run() {
                val mp = mediaPlayer ?: return
                try {
                    val pos = mp.currentPosition
                    val dur = kotlin.math.max(1, mp.duration)
                    audioSeekBar?.max = dur
                    audioSeekBar?.progress = pos
                    audioTimeTv?.text = "${fmtClockMs(pos)} / ${fmtClockMs(dur)}"
                    val line = audioProgressLine
                    val trackW = (line?.parent as? View)?.width ?: 0
                    if (line != null && trackW > 0) {
                        val w = max(dp(4), (trackW * (pos.toFloat() / dur.toFloat())).roundToInt())
                        if (line.layoutParams.width != w) {
                            line.layoutParams.width = w
                            line.requestLayout()
                        }
                    }
                    mainHandler.postDelayed(this, 280L)
                } catch (_: Throwable) {}
            }
        }
        audioTicker = r
        mainHandler.post(r)
    }

    private fun fmtClockMs(ms: Int): String {
        val s = max(0, ms / 1000)
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }

    private fun stopAudio() {
        audioTicker?.let { mainHandler.removeCallbacks(it) }
        audioTicker = null
        try { mediaPlayer?.stop() } catch (_: Throwable) {}
        try { mediaPlayer?.release() } catch (_: Throwable) {}
        mediaPlayer = null
        playingRecUri = null
        audioEarpiece = false
        configureAudioManagerRouting(false)
        audioBarOverlay?.let { try { rootFrame.removeView(it) } catch (_: Throwable) {} }
        audioBarOverlay = null
        audioSeekBar = null
        audioTimeTv = null
        audioPlayIcon = null
        audioProgressLine = null
        refreshPlayingRow()
    }

    // ==================== ROOT UI SHELL & QUIET-LUXURY FLOATING DOCK ====================
    private fun recreateUI() {
        val wasAudio = mediaPlayer != null
        setupEdgeToEdge()
        buildRootUI()
        rebuildPhoneRows()
        rebuildContactRows()
        if (activeTab == "stats") renderStatsUI()
        if (wasAudio) showFloatingAudioPlayer()
    }

    private fun buildRootUI() {
        val t = th()
        rootFrame = FrameLayout(this).apply {
            background = appBgDrawable()
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }

        phoneView = buildPhoneView()
        contactsView = buildContactsView()
        statsView = buildStatsView()

        val match = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        rootFrame.addView(phoneView, match)
        rootFrame.addView(contactsView, match)
        rootFrame.addView(statsView, match)

        // Soft bottom fade scrim so scrolling text melts gently behind the floating dock
        val bottomFade = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, if (isDark) Color.parseColor("#D90B0F17") else Color.parseColor("#DCF2F5FA"))
            )
        }
        rootFrame.addView(
            bottomFade,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, navBarHeight() + dp(96), Gravity.BOTTOM)
        )

        // Quiet-Luxury Floating Dialpad FAB (Obsidian in Light, Pearl in Dark — zero loud neon!)
        fabDialpad = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(t.fabBg, t.fabBg)).apply {
                cornerRadius = dpF(20f)
                setStroke(dp(1), t.specular)
            }
            elevation = dpF(6f)
            addView(VectorIconView(this@MainActivity, "dialpad", t.fabFg), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
            attachPressScale(this, 0.90f)
            setOnClickListener { haptic("light"); openDialpad() }
        }
        rootFrame.addView(
            fabDialpad,
            FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(18)
                bottomMargin = navBarHeight() + dp(84)
            }
        )

        // Bottom Dock (supports Floating Glass or Flush Docked Bottom Bar)
        val isDockedBar = (dockStyle == "docked")
        dockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = if (isDockedBar) glassDockedBottomBg() else glassDockBg()
            elevation = dpF(if (isDockedBar) 10f else 6f)
            isClickable = true
            isFocusable = true
            if (isDockedBar) {
                setPadding(dp(12), dp(8), dp(12), navBarHeight() + dp(8))
            } else {
                setPadding(dp(8), dp(7), dp(8), dp(7))
            }
        }
        buildDockItems()
        rootFrame.addView(
            dockContainer,
            if (isDockedBar) {
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            } else {
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(64), Gravity.BOTTOM).apply {
                    setMargins(dp(16), 0, dp(16), navBarHeight() + dp(10))
                }
            }
        )

        setContentView(rootFrame)
        switchTab(activeTab, animate = false)
    }

    private fun buildDockItems() {
        dockContainer.removeAllViews()
        val t = th()
        val tabs = listOf(
            Triple("phone", "phone", tr("Phone", "الهاتف")),
            Triple("contacts", "contacts", tr("Contacts", "جهات الاتصال")),
            Triple("stats", "stats", tr("Stats", "الإحصائيات"))
        )
        for ((key, ico, lbl) in tabs) {
            val active = activeTab == key
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = if (active) roundBg(t.accentSoft, 22f) else null
                setPadding(dp(6), dp(6), dp(6), dp(6))
                attachPressScale(this, 0.93f)
                setOnClickListener {
                    if (multiSelectMode != null) exitMultiSelectMode()
                    if (activeTab != key) {
                        haptic("light")
                        switchTab(key)
                    } else {
                        haptic("light")
                        if (key == "phone" && ::phoneListView.isInitialized) phoneListView.smoothScrollToPosition(0)
                        else if (key == "contacts" && ::contactsListView.isInitialized) contactsListView.smoothScrollToPosition(0)
                    }
                }
            }
            val tint = if (active) t.accent else t.textSub
            item.addView(VectorIconView(this, ico, tint), LinearLayout.LayoutParams(dp(21), dp(21)))
            item.addView(
                TextView(this).apply {
                    text = lbl
                    textSize = 11f
                    typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    setTextColor(tint)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(0, dp(3), 0, 0)
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            dockContainer.addView(item, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        }
    }

    private fun switchTab(tab: String, animate: Boolean = true) {
        activeTab = tab
        phoneView.visibility = if (tab == "phone") View.VISIBLE else View.GONE
        contactsView.visibility = if (tab == "contacts") View.VISIBLE else View.GONE
        statsView.visibility = if (tab == "stats") View.VISIBLE else View.GONE
        fabDialpad.visibility = if (tab == "phone") View.VISIBLE else View.GONE
        buildDockItems()
        if (tab == "stats") renderStatsUI()
    }

    // =========================================================================
    //  INTERACTIVE LIQUID GLASS PHOTO CROPPER (DRAG + PINCH + ZOOM SLIDER)
    // =========================================================================
    inner class PhotoCropView(ctx: Context, private val src: Bitmap) : View(ctx) {
        private val imgMatrix = Matrix()
        private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 5, 8, 14) }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(220, 255, 255, 255)
            strokeWidth = dpF(1.6f)
        }
        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(72, 255, 255, 255)
            strokeWidth = dpF(0.8f)
        }
        private val cropRect = RectF()
        private var minScale = 1f
        private var curScale = 1f
        private var tx = 0f
        private var ty = 0f
        private var initialized = false
        private var lastX = 0f
        private var lastY = 0f
        private var dragging = false
        var onScaleChanged: ((Float) -> Unit)? = null

        private val scaleDetector = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                applyScale(curScale * detector.scaleFactor, detector.focusX, detector.focusY)
                return true
            }
        })

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            val padH = dpF(18f)
            val frameW = w - padH * 2f
            val frameH = min(h * 0.62f, frameW * 0.90f)
            val left = (w - frameW) / 2f
            val top = (h - frameH) / 2f
            cropRect.set(left, top, left + frameW, top + frameH)
            minScale = max(cropRect.width() / src.width.toFloat(), cropRect.height() / src.height.toFloat())
            if (!initialized) {
                initialized = true
                curScale = minScale * 1.05f
                tx = cropRect.centerX() - (src.width * curScale) / 2f
                // Bias slightly upward so faces in portraits start near top-center!
                ty = cropRect.top - (src.height * curScale - cropRect.height()) * 0.22f
                clampMatrix()
            } else {
                clampMatrix()
            }
        }

        fun setZoomFraction(frac: Float) {
            if (!initialized) return
            val target = minScale + frac.coerceIn(0f, 1f) * (minScale * 2.5f)
            applyScale(target, cropRect.centerX(), cropRect.centerY())
        }

        private fun applyScale(newScale: Float, fx: Float, fy: Float) {
            val clamped = newScale.coerceIn(minScale, minScale * 3.5f)
            val ratio = clamped / curScale
            tx = fx - (fx - tx) * ratio
            ty = fy - (fy - ty) * ratio
            curScale = clamped
            clampMatrix()
            val frac = ((curScale - minScale) / (minScale * 2.5f)).coerceIn(0f, 1f)
            onScaleChanged?.invoke(frac)
            invalidate()
        }

        private fun clampMatrix() {
            val imgW = src.width * curScale
            val imgH = src.height * curScale
            if (tx > cropRect.left) tx = cropRect.left
            if (tx + imgW < cropRect.right) tx = cropRect.right - imgW
            if (ty > cropRect.top) ty = cropRect.top
            if (ty + imgH < cropRect.bottom) ty = cropRect.bottom - imgH
            imgMatrix.reset()
            imgMatrix.postScale(curScale, curScale)
            imgMatrix.postTranslate(tx, ty)
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = ev.x; lastY = ev.y; dragging = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragging && !scaleDetector.isInProgress && ev.pointerCount == 1) {
                        tx += ev.x - lastX
                        ty += ev.y - lastY
                        lastX = ev.x; lastY = ev.y
                        clampMatrix()
                        invalidate()
                    }
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    val idx = if (ev.actionIndex == 0) 1 else 0
                    if (idx < ev.pointerCount) {
                        lastX = ev.getX(idx); lastY = ev.getY(idx)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
            }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawBitmap(src, imgMatrix, null)
            // Darken outside crop frame
            canvas.drawRect(0f, 0f, width.toFloat(), cropRect.top, scrimPaint)
            canvas.drawRect(0f, cropRect.bottom, width.toFloat(), height.toFloat(), scrimPaint)
            canvas.drawRect(0f, cropRect.top, cropRect.left, cropRect.bottom, scrimPaint)
            canvas.drawRect(cropRect.right, cropRect.top, width.toFloat(), cropRect.bottom, scrimPaint)
            // Subtle rule-of-thirds guides
            val tw = cropRect.width() / 3f
            val thh = cropRect.height() / 3f
            canvas.drawLine(cropRect.left + tw, cropRect.top, cropRect.left + tw, cropRect.bottom, gridPaint)
            canvas.drawLine(cropRect.left + tw * 2f, cropRect.top, cropRect.left + tw * 2f, cropRect.bottom, gridPaint)
            canvas.drawLine(cropRect.left, cropRect.top + thh, cropRect.right, cropRect.top + thh, gridPaint)
            canvas.drawLine(cropRect.left, cropRect.top + thh * 2f, cropRect.right, cropRect.top + thh * 2f, gridPaint)
            // Crisp rounded frame border
            canvas.drawRoundRect(cropRect, dpF(18f), dpF(18f), borderPaint)
        }

        fun renderCroppedBitmap(): Bitmap {
            val outW = 960
            val outH = max(480, (outW * (cropRect.height() / max(1f, cropRect.width()))).roundToInt())
            val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val scaleOut = outW.toFloat() / max(1f, cropRect.width())
            val m = Matrix(imgMatrix)
            m.postTranslate(-cropRect.left, -cropRect.top)
            m.postScale(scaleOut, scaleOut)
            canvas.drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            return out
        }
    }

    private fun openPhotoCropper(targetKey: String, src: Bitmap) {
        closePhotoCropper(true)
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#090C14"))
            isClickable = true
            isFocusable = true
            elevation = dpF(46f)
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            alpha = 0f
        }

        val cropView = PhotoCropView(this, src)
        overlay.addView(
            cropView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), statusBarHeight() + dp(14), dp(20), dp(10))
        }
        topBar.addView(TextView(this).apply {
            text = tr("Adjust Photo", "تظبيط الصورة")
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        topBar.addView(TextView(this).apply {
            text = tr("Drag and zoom to frame the face", "اسحب الصورة وكبّرها لتظبيط الوش داخل الإطار")
            textSize = 12.5f
            setTextColor(Color.parseColor("#B6C2D9"))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        })
        overlay.addView(
            topBar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        // Bottom Controls (Zoom slider + Cancel/Save)
        val botBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(Color.argb(215, 16, 21, 34), 26f, Color.argb(55, 255, 255, 255), 1f)
            setPadding(dp(18), dp(14), dp(18), dp(16))
        }
        val zoomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        zoomRow.addView(TextView(this).apply {
            text = "−"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(4), 0, dp(8), 0)
        })
        var updatingSlider = false
        val seek = SeekBar(this).apply {
            max = 100
            progress = 4
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser && !updatingSlider) cropView.setZoomFraction(p / 100f)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        cropView.onScaleChanged = { frac ->
            updatingSlider = true
            seek.progress = (frac * 100f).roundToInt().coerceIn(0, 100)
            updatingSlider = false
        }
        zoomRow.addView(seek, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        zoomRow.addView(TextView(this).apply {
            text = "+"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(8), 0, dp(4), 0)
        })
        botBox.addView(
            zoomRow,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        )

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cancelBtn = TextView(this).apply {
            text = tr("Cancel", "إلغاء")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = roundBg(Color.argb(46, 255, 255, 255), 16f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this)
            setOnClickListener { haptic("light"); closePhotoCropper() }
        }
        val saveBtn = TextView(this).apply {
            text = tr("Save Photo", "حفظ الصورة")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0B101C"))
            gravity = Gravity.CENTER
            background = roundBg(Color.WHITE, 16f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this)
            setOnClickListener {
                haptic("medium")
                val cropped = cropView.renderCroppedBitmap()
                ioExec.execute {
                    val ok = saveCroppedPhotoBitmap(targetKey, cropped)
                    mainHandler.post {
                        closePhotoCropper()
                        if (ok) {
                            phoneAdapter.notifyDataSetChanged()
                            contactsAdapter.notifyDataSetChanged()
                            photoPickCallback?.invoke()
                            Toast.makeText(this@MainActivity, tr("Photo saved", "تم حفظ الصورة"), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        btnRow.addView(cancelBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        btnRow.addView(saveBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) })
        botBox.addView(btnRow)

        overlay.addView(
            botBox,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                setMargins(dp(16), 0, dp(16), dp(16) + navBarHeight())
            }
        )

        cropOverlay = overlay
        rootFrame.addView(
            overlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.animate().alpha(1f).setDuration(200).start()
    }

    private fun closePhotoCropper(immediate: Boolean = false) {
        val ov = cropOverlay ?: return
        cropOverlay = null
        if (immediate) {
            rootFrame.removeView(ov)
            return
        }
        ov.animate().alpha(0f).setDuration(150).withEndAction { rootFrame.removeView(ov) }.start()
    }

    // ==================== GLASS HEADERS & MAIN TABS (RTL-CLEAN + ZERO SHADOW OVERDRAW) ====================
    private fun hideKeyboard(v: View?) {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val token = v?.windowToken ?: window.decorView.windowToken
            imm?.hideSoftInputFromWindow(token, 0)
        } catch (_: Throwable) {}
    }

    private fun buildHeaderBar(title: String, subtitle: String? = null, extraAction: View? = null): LinearLayout {
        val t = th()
        val ar = isAr()
        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassHeaderBg()
            setPadding(dp(16), statusBarHeight() + dp(10), dp(16), dp(12))
            layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
        }
        titleCol.addView(TextView(this).apply {
            text = title
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.START
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            textDirection = if (ar) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
            includeFontPadding = false
        })
        if (subtitle != null) {
            val subTv = TextView(this).apply {
                text = subtitle
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.textSub)
                gravity = Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                textDirection = if (ar) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
                setPadding(0, dp(2), 0, 0)
            }
            if (title == tr("Contacts", "جهات الاتصال")) contactsCountTv = subTv
            if (title == tr("Stats", "الإحصائيات")) statsSubTv = subTv
            titleCol.addView(subTv)
        }
        topRow.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        if (extraAction != null) {
            topRow.addView(extraAction, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(8) })
        }

        val themeBtn = FrameLayout(this).apply {
            addView(VectorIconView(this@MainActivity, if (isDark) "sun" else "moon", t.text), FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER))
            attachPressScale(this, 0.88f)
            setOnClickListener {
                haptic("light")
                isDark = !isDark
                prefs.edit().putBoolean("dark", isDark).apply()
                recreateUI()
            }
        }
        topRow.addView(themeBtn, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(4) })

        val menuBtn = FrameLayout(this).apply {
            addView(VectorIconView(this@MainActivity, "dots", t.text), FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER))
            attachPressScale(this, 0.88f)
            setOnClickListener {
                haptic("light")
                openSettings()
            }
        }
        topRow.addView(menuBtn, LinearLayout.LayoutParams(dp(38), dp(38)))
        hdr.addView(topRow)
        return hdr
    }

    private fun buildChipsRow(items: List<Pair<String, String>>, selectedKey: String, onSelect: (String) -> Unit): HorizontalScrollView {
        val t = th()
        val hsv = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(2))
        }
        val tight = items.size >= 5
        val tabItems = ArrayList<Triple<String, TextView, View>>(items.size)
        fun styleTabs(activeKey: String) {
            for ((k, tv, ind) in tabItems) {
                val active = k == activeKey
                tv.setTextColor(if (active) t.accent else t.textMuted)
                tv.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                ind.visibility = if (active) View.VISIBLE else View.INVISIBLE
            }
        }
        for ((idx, pair) in items.withIndex()) {
            val (k, lbl) = pair
            val active = k == selectedKey
            val tabWrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(if (tight) 4 else 12), dp(4), dp(if (tight) 4 else 12), dp(2))
                setOnClickListener {
                    haptic("light")
                    styleTabs(k)
                    onSelect(k)
                }
            }
            val tv = TextView(this).apply {
                text = lbl
                textSize = if (tight) 12.5f else 13.5f
                typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(if (active) t.accent else t.textMuted)
                setPadding(0, dp(2), 0, dp(6))
            }
            val indicator = View(this).apply {
                background = roundBg(t.accent, 3f)
                visibility = if (active) View.VISIBLE else View.INVISIBLE
            }
            tabWrap.addView(tv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            tabWrap.addView(indicator, LinearLayout.LayoutParams(dp(if (tight) 22 else 28), dp(3)))
            tabItems.add(Triple(k, tv, indicator))
            val lp = if (tight) {
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            } else {
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (idx < items.lastIndex) marginEnd = dp(6)
                }
            }
            row.addView(tabWrap, lp)
        }
        hsv.addView(row, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        return hsv
    }

    private fun buildPhoneView(): FrameLayout {
        val t = th()
        val frame = FrameLayout(this)

        phoneAdapter = PhoneListAdapter()
        phoneListView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity).apply {
                isItemPrefetchEnabled = true
                initialPrefetchItemCount = 12
            }
            adapter = phoneAdapter
            setHasFixedSize(true)
            setItemViewCacheSize(24)
            itemAnimator = null
            setBackgroundColor(t.bg)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, statusBarHeight() + dp(116), 0, navBarHeight() + dp(102))
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                    val flinging = (newState == RecyclerView.SCROLL_STATE_SETTLING)
                    if (isPhoneFlinging && !flinging) {
                        isPhoneFlinging = false
                    } else {
                        isPhoneFlinging = flinging
                    }
                }
            })
        }
        frame.addView(phoneListView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val hdr = buildHeaderBar(tr("Phone", "الهاتف"))
        phoneHeaderBox = hdr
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
            if (phoneFilter != k) {
                phoneFilter = k
                if (multiSelectMode != null) exitMultiSelectMode()
                rebuildPhoneRowsAsync()
                phoneListView.scrollToPosition(0)
            }
        }
        phoneChipsBar = chips
        hdr.addView(chips)
        frame.addView(hdr, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        return frame
    }

    private fun buildContactsView(): FrameLayout {
        val t = th()
        val frame = FrameLayout(this)

        contactsAdapter = ContactsListAdapter()
        contactsListView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity).apply {
                isItemPrefetchEnabled = true
                initialPrefetchItemCount = 12
            }
            adapter = contactsAdapter
            setHasFixedSize(true)
            setItemViewCacheSize(24)
            itemAnimator = null
            setBackgroundColor(t.bg)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, statusBarHeight() + dp(142), 0, navBarHeight() + dp(102))
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                    if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                        hideKeyboard(rv)
                    }
                    isContactsFlinging = (newState == RecyclerView.SCROLL_STATE_SETTLING)
                }
            })
        }
        frame.addView(contactsListView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val addContactBtn = FrameLayout(this).apply {
            background = roundBg(t.accentSoft, 20f)
            addView(VectorIconView(this@MainActivity, "add_person", t.accent), FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
            attachPressScale(this, 0.90f)
            setOnClickListener {
                haptic("light")
                openAddEditDialog(null, "")
            }
        }

        val hdr = buildHeaderBar(
            tr("Contacts", "جهات الاتصال"),
            tr("${allContacts.count { !isHiddenPhone(it.phone) }} contacts", "${allContacts.count { !isHiddenPhone(it.phone) }} جهة اتصال"),
            addContactBtn
        )

        val searchBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(t.surfaceAlt, 16f, t.border, 1f)
            setPadding(dp(12), dp(6), dp(10), dp(6))
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        searchBox.addView(
            VectorIconView(this, "search", t.textMuted),
            LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }
        )

        val clearBtn = FrameLayout(this).apply {
            visibility = if (contactSearchQuery.isNotEmpty()) View.VISIBLE else View.GONE
            addView(VectorIconView(this@MainActivity, "close", t.textMuted), FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER))
        }

        val searchEt = EditText(this).apply {
            setText(contactSearchQuery)
            hint = tr("Search name or number...", "ابحث بالاسم أو الرقم...")
            textSize = 14f
            setTextColor(t.text)
            setHintTextColor(t.textMuted)
            background = null
            isSingleLine = true
            setPadding(0, dp(4), 0, dp(4))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    contactSearchQuery = s?.toString() ?: ""
                    clearBtn.visibility = if (contactSearchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                    contactsSearchDebounce?.let { mainHandler.removeCallbacks(it) }
                    val r = Runnable { rebuildContactRowsAsync() }
                    contactsSearchDebounce = r
                    mainHandler.postDelayed(r, 60L)
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        contactsSearchEt = searchEt
        clearBtn.setOnClickListener {
            haptic("light")
            searchEt.setText("")
        }
        searchBox.addView(searchEt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        searchBox.addView(clearBtn, LinearLayout.LayoutParams(dp(28), dp(28)))

        hdr.addView(searchBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10)
        })
        frame.addView(hdr, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        return frame
    }

    private fun buildStatsView(): FrameLayout {
        val frame = FrameLayout(this)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(dp(16), statusBarHeight() + dp(136), dp(16), navBarHeight() + dp(104))
        }
        statsContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        scroll.addView(statsContent, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        frame.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val hdr = buildHeaderBar(
            tr("Stats", "الإحصائيات"),
            tr("Call overview", "ملخص المكالمات")
        )
        val chips = buildChipsRow(
            listOf(
                "all" to tr("All Time", "كل الوقت"),
                "1" to tr("Today", "اليوم"),
                "7" to tr("7 Days", "7 أيام"),
                "30" to tr("30 Days", "30 يوم")
            ),
            statsPeriod
        ) { k ->
            if (statsPeriod != k) {
                statsPeriod = k
                renderStatsUI()
            }
        }
        hdr.addView(chips)
        frame.addView(hdr, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        return frame
    }

    // ==================== MULTI-SELECT BULK ACTIONS (HIDE / BLOCK / DELETE) ====================
    private fun enterMultiSelectMode(mode: String, firstKey: String) {
        if (firstKey.isEmpty()) return
        haptic("medium")
        multiSelectMode = mode
        selectedKeys.clear()
        selectedKeys.add(firstKey)
        showMultiSelectBar()
        if (mode == "phone" && ::phoneAdapter.isInitialized) phoneAdapter.notifyItemRangeChanged(0, phoneAdapter.itemCount)
        if (mode == "contacts" && ::contactsAdapter.isInitialized) contactsAdapter.notifyItemRangeChanged(0, contactsAdapter.itemCount)
    }

    private fun toggleSelectKey(key: String, adapterPos: Int) {
        if (key.isEmpty()) return
        haptic("light")
        if (selectedKeys.contains(key)) selectedKeys.remove(key) else selectedKeys.add(key)
        if (selectedKeys.isEmpty()) {
            exitMultiSelectMode()
            return
        }
        updateMultiSelectCountLabel()
        if (multiSelectMode == "phone" && ::phoneAdapter.isInitialized && adapterPos >= 0) {
            phoneAdapter.notifyItemChanged(adapterPos)
        } else if (multiSelectMode == "contacts" && ::contactsAdapter.isInitialized && adapterPos >= 0) {
            contactsAdapter.notifyItemChanged(adapterPos)
        }
    }

    private fun exitMultiSelectMode() {
        val prev = multiSelectMode ?: return
        multiSelectMode = null
        selectedKeys.clear()
        multiSelectBar?.let { bar ->
            bar.animate().translationY(dpF(90f)).alpha(0f).setDuration(160L).withEndAction {
                try { rootFrame.removeView(bar) } catch (_: Throwable) {}
            }.start()
        }
        multiSelectBar = null
        multiSelectCountTv = null
        dockContainer.visibility = View.VISIBLE
        if (activeTab == "phone") fabDialpad.visibility = View.VISIBLE
        if (prev == "phone" && ::phoneAdapter.isInitialized) phoneAdapter.notifyItemRangeChanged(0, phoneAdapter.itemCount)
        if (prev == "contacts" && ::contactsAdapter.isInitialized) contactsAdapter.notifyItemRangeChanged(0, contactsAdapter.itemCount)
    }

    private fun updateMultiSelectCountLabel() {
        val n = selectedKeys.size
        multiSelectCountTv?.text = "$n"
    }

    private fun showMultiSelectBar() {
        multiSelectBar?.let { try { rootFrame.removeView(it) } catch (_: Throwable) {} }
        val t = th()
        val ar = isAr()
        dockContainer.visibility = View.GONE
        fabDialpad.visibility = View.GONE

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassDockedBottomBg()
            elevation = dpF(12f)
            setPadding(dp(14), dp(12), dp(14), navBarHeight() + dp(12))
            layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            translationY = dpF(80f)
            alpha = 0f
        }

        val closeBtn = FrameLayout(this).apply {
            background = roundBg(t.surfaceAlt, 16f)
            addView(VectorIconView(this@MainActivity, "close", t.text), FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER))
            attachPressScale(this)
            setOnClickListener { haptic("light"); exitMultiSelectMode() }
        }
        bar.addView(closeBtn, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(8) })

        val cntTv = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            maxLines = 1
        }
        multiSelectCountTv = cntTv
        updateMultiSelectCountLabel()
        bar.addView(cntTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        fun actionPill(label: String, bg: Int, fg: Int, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                textSize = 11.8f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
                background = roundBg(bg, 14f)
                setPadding(dp(10), dp(7), dp(10), dp(7))
                attachPressScale(this)
                setOnClickListener { haptic("light"); onClick() }
            }
        }

        bar.isClickable = true
        bar.isFocusable = true

        val selAllBtn = actionPill(tr("All", "الكل"), t.surfaceAlt, t.textSub) {
            val keys = if (multiSelectMode == "phone") phoneAdapter.allSelectableKeys() else contactsAdapter.allSelectableKeys()
            if (selectedKeys.size >= keys.size && keys.isNotEmpty()) {
                selectedKeys.clear()
                exitMultiSelectMode()
            } else {
                selectedKeys.clear()
                selectedKeys.addAll(keys)
                updateMultiSelectCountLabel()
                if (multiSelectMode == "phone") phoneAdapter.notifyItemRangeChanged(0, phoneAdapter.itemCount)
                else contactsAdapter.notifyItemRangeChanged(0, contactsAdapter.itemCount)
            }
        }
        bar.addView(selAllBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) })

        val hideBtn = actionPill(tr("Hide", "إخفاء"), t.accentSoft, t.accent) {
            val targets = ArrayList(selectedKeys)
            if (targets.isEmpty()) return@actionPill
            if (vaultPin.isEmpty()) {
                openPinSetupSheet(isChanging = false) {
                    hiddenKeys.addAll(targets)
                    saveVaultPrefs()
                    exitMultiSelectMode()
                    rebuildPhoneRowsAsync()
                    rebuildContactRowsAsync()
                    Toast.makeText(this, tr("Hidden in Vault (${targets.size})", "تم الإخفاء في الخزنة (${targets.size})"), Toast.LENGTH_SHORT).show()
                }
            } else {
                hiddenKeys.addAll(targets)
                saveVaultPrefs()
                exitMultiSelectMode()
                rebuildPhoneRowsAsync()
                rebuildContactRowsAsync()
                Toast.makeText(this, tr("Hidden in Vault (${targets.size})", "تم الإخفاء في الخزنة (${targets.size})"), Toast.LENGTH_SHORT).show()
            }
        }
        bar.addView(hideBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) })

        val blockBtn = actionPill(tr("Block", "حظر"), t.surfaceAlt, t.amber) {
            val targets = ArrayList(selectedKeys)
            if (targets.isEmpty()) return@actionPill
            val bMsg = tr("Block ${targets.size} selected number(s)?", "حظر ${targets.size} رقم محدد؟")
            showGlassConfirmDialog("block", t.surfaceAlt, t.amber, tr("Confirm Block", "تأكيد الحظر"), bMsg, tr("Block", "حظر"), t.amber) {
                blockedNumbers.addAll(targets)
                saveBlocklistPrefs()
                exitMultiSelectMode()
                rebuildPhoneRowsAsync()
                rebuildContactRowsAsync()
                Toast.makeText(this, tr("Blocked ${targets.size}", "تم حظر ${targets.size}"), Toast.LENGTH_SHORT).show()
            }
        }
        bar.addView(blockBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(12) })

        val delBtn = actionPill(tr("Delete", "حذف"), t.redSoft, t.red) {
            val targets = ArrayList(selectedKeys)
            val mode = multiSelectMode ?: return@actionPill
            if (targets.isEmpty()) return@actionPill
            val msg = if (mode == "phone") {
                tr("Delete call history for ${targets.size} selected?", "حذف سجل المكالمات لـ ${targets.size} محدد؟")
            } else {
                tr("Delete ${targets.size} selected contacts permanently?", "حذف ${targets.size} جهة اتصال نهائياً؟")
            }
            showGlassConfirmDialog("trash", t.redSoft, t.red, tr("Confirm Delete", "تأكيد الحذف"), msg, tr("Delete", "حذف"), t.red) {
                if (mode == "phone" && !hasPerm(Manifest.permission.WRITE_CALL_LOG)) {
                    requestPermissions(arrayOf(Manifest.permission.WRITE_CALL_LOG), PERM_REQ)
                    Toast.makeText(this, tr("Grant Call Log permission to delete", "اسمح بصلاحية تعديل سجل المكالمات للحذف"), Toast.LENGTH_SHORT).show()
                    return@showGlassConfirmDialog
                }
                exitMultiSelectMode()
                ioExec.execute {
                    var deleted = 0
                    val keySet = targets.toHashSet()
                    if (mode == "phone") {
                        val idsToDel = allCalls.filter { keySet.contains(phoneKey(it.phone)) }.map { it.id }
                        for (cid in idsToDel) {
                            if (cid.startsWith("opt_")) {
                                deleted++
                                continue
                            }
                            try {
                                deleted += contentResolver.delete(CallLog.Calls.CONTENT_URI, "${CallLog.Calls._ID}=?", arrayOf(cid))
                            } catch (_: Throwable) {}
                        }
                    } else {
                        for (pk in targets) {
                            val c = contactsByKey[pk]
                            if (c != null && deleteContactFromSystem(c.id)) deleted++
                        }
                    }
                    mainHandler.post {
                        if (deleted > 0) {
                            if (mode == "phone") {
                                lastDialedOptimistic?.let { opt ->
                                    if (keySet.contains(phoneKey(opt.phone))) lastDialedOptimistic = null
                                }
                                val remaining = allCalls.filter { !keySet.contains(phoneKey(it.phone)) }.toMutableList()
                                allCalls = remaining
                                callsByPhoneKey = buildCallsIndex(remaining)
                                applyPhoneRows(computePhoneRows(remaining))
                                if (activeTab == "stats") renderStatsUI()
                            } else {
                                val remainingContacts = allContacts.filter { !keySet.contains(phoneKey(it.phone)) }.toMutableList()
                                val newCMap = HashMap<String, ContactItem>(remainingContacts.size * 2)
                                for (c in remainingContacts) newCMap[phoneKey(c.phone)] = c
                                val updatedCalls = allCalls.map { cl ->
                                    val pk = phoneKey(cl.phone)
                                    if (keySet.contains(pk)) cl.copy(name = "") else cl
                                }.toMutableList()
                                allContacts = remainingContacts
                                contactsByKey = newCMap
                                allCalls = updatedCalls
                                callsByPhoneKey = buildCallsIndex(updatedCalls)
                                monogramCache.evictAll()
                                applyPhoneRows(computePhoneRows(updatedCalls))
                                applyContactRows(computeContactRows(remainingContacts), remainingContacts.count { !isHiddenPhone(it.phone) })
                                if (activeTab == "stats") renderStatsUI()
                            }
                        }
                        Toast.makeText(this, tr("Deleted ($deleted)", "تم الحذف ($deleted)"), Toast.LENGTH_SHORT).show()
                        lastSyncTimeMs = 0L
                        loadAllDataAsync(force = true)
                    }
                }
            }
        }
        bar.addView(delBtn)

        multiSelectBar = bar
        rootFrame.addView(
            bar,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        )
        bar.animate().translationY(0f).alpha(1f).setDuration(190L).setInterpolator(DecelerateInterpolator(2.0f)).start()
    }

    // ==================== 120Hz ZERO-LAYOUT GPU CANVAS ENGINE ====================
    private fun spF(v: Float): Float = v * resources.displayMetrics.scaledDensity

    private var cachedRowPaints: RowPaintSet? = null
    private var cachedRowPaintsSpec: String = ""

    inner class RowPaintSet {
        val t = th()
        val avSize = rowAvatarSizePx()
        val rowHeight = dp(if (compactMode) 52 else 68)
        val padH = dpF(16f)
        val textLeft = padH + avSize + dpF(12f)
        val divLeft = textLeft
        val simPadH = dpF(5f)
        val simPadV = dpF(2f)
        val simRad = dpF(6f)
        val badgeSize = dpF(22f)
        val badgeGap = dpF(6f)
        val starSize = dpF(15f)
        val callLabel = tr("Call", "اتصال")
        val waLabel = tr("WhatsApp", "واتساب")

        val fMul = fontScaleMul()
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = spF((if (compactMode) 14.2f else 15.8f) * fMul)
            typeface = Typeface.DEFAULT_BOLD
            color = t.text
        }
        val nameMissedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = spF((if (compactMode) 14.2f else 15.8f) * fMul)
            typeface = Typeface.DEFAULT_BOLD
            color = t.red
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = spF((if (compactMode) 11.4f else 12.3f) * fMul)
            typeface = Typeface.DEFAULT
            color = t.textSub
        }
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = spF(11.5f)
            typeface = Typeface.DEFAULT_BOLD
            color = t.textSub
        }
        val simBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = t.surfaceAlt
        }
        val simTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = spF(9.5f)
            typeface = Typeface.DEFAULT_BOLD
            color = t.textSub
        }
        val recBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = t.accentSoft
        }
        val recActiveBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = t.accent
        }
        val recIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = t.accent
        }
        val recActiveIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        val dirBgOutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = t.greenSoft }
        val dirBgInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = t.accentSoft }
        val dirBgMissPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = t.redSoft }
        val dirArrOutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            strokeWidth = badgeSize * 0.095f; color = t.green
        }
        val dirArrInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            strokeWidth = badgeSize * 0.095f; color = t.accent
        }
        val dirArrMissPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            strokeWidth = badgeSize * 0.095f; color = t.red
        }
        val divPaint = Paint().apply { style = Paint.Style.FILL; color = t.divider }
        val surfacePaint = Paint().apply { style = Paint.Style.FILL; color = t.bg }
        val selectedBgPaint = Paint().apply { style = Paint.Style.FILL; color = t.accentSoft }
        val checkFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = t.accent }
        val checkRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = dpF(1.8f); color = t.textMuted
        }
        val checkMarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            strokeWidth = dpF(2.0f); color = Color.WHITE
        }
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = t.amber }
        val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    }

    private fun rowPaints(): RowPaintSet {
        val spec = "${isDark}_${themePreset}_${compactMode}_${fontSizeMode}_${avatarShape}_${isAr()}"
        val cur = cachedRowPaints
        if (cur != null && cachedRowPaintsSpec == spec) return cur
        val fresh = RowPaintSet()
        cachedRowPaints = fresh
        cachedRowPaintsSpec = spec
        return fresh
    }

    // ==================== PHONE LIST ENGINE (BACKGROUND COMPUTE + DIFFUTIL + GPU SWIPE) ====================
    private fun computePhoneRows(sourceCalls: List<CallItem>): List<PhoneRow> {
        val filter = phoneFilter
        val grouped = groupCalls
        val ar = isAr()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        val yestStart = todayStart - 86_400_000L
        val sdf = SimpleDateFormat(if (ar) "d MMM yyyy" else "MMM d, yyyy", if (ar) Locale("ar", "EG") else Locale.US)
        val tmpDate = Date()

        val out = ArrayList<PhoneRow>(min(sourceCalls.size, 800) + 16)
        var lastDay = ""
        val dayRowByKey = HashMap<String, PhoneRow>(64)

        for (c in sourceCalls) {
            if (isHiddenPhone(c.phone)) continue
            val matchFilter = when (filter) {
                "missed" -> c.type == "missed" || c.type == "rejected"
                "recorded" -> c.recUri != null
                "outgoing" -> c.type == "outgoing"
                "incoming" -> c.type == "incoming"
                else -> true
            }
            if (!matchFilter) continue
            if (hideUnansweredCalls && (filter == "all" || filter == "outgoing") && c.type == "outgoing" && c.duration == 0) continue

            val dayLbl = fmtDayLabelWithCal(c.date, todayStart, yestStart, sdf, tmpDate)
            if (dayLbl != lastDay) {
                lastDay = dayLbl
                dayRowByKey.clear()
                out.add(PhoneRow(isHeader = true, headerLabel = dayLbl, stableId = ("H_$dayLbl").hashCode().toLong()))
            }
            val pk = phoneKey(c.phone)
            val isMissedCall = (c.type == "missed" || c.type == "rejected")
            val groupBucket = "${pk}_${if (isMissedCall) "M" else "C"}"
            if (grouped) {
                val existing = dayRowByKey[groupBucket]
                if (existing != null) {
                    existing.dayCount++
                    existing.displayName = "${existing.call?.name ?: c.name} (${existing.dayCount})"
                    // Only carry a recording onto non-missed grouped calls
                    if (!existing.isMissed && existing.recUri == null && c.recUri != null) {
                        existing.recUri = c.recUri
                    }
                    continue
                }
            }
            val sub = buildString {
                append(c.phone)
                if (c.duration > 0) {
                    append(" • ")
                    append(fmtDur(c.duration))
                } else if (c.type == "missed") {
                    append(" • ")
                    if (c.ringTime > 0) {
                        append(if (ar) "فائتة • رنّ ${fmtDur(c.ringTime)}" else "Missed • Rang ${fmtDur(c.ringTime)}")
                    } else {
                        append(if (ar) "فائتة" else "Missed")
                    }
                } else if (c.type == "rejected") {
                    append(" • ")
                    append(if (ar) "مرفوضة" else "Declined")
                }
                if (blockedNumbers.contains(pk)) {
                    append(" • ")
                    append(if (ar) "محظور ⊘" else "Blocked ⊘")
                }
            }
            val sid = (c.id.toLongOrNull() ?: ("P_${dayLbl}_${pk}_${c.date}").hashCode().toLong())
            val row = PhoneRow(
                isHeader = false,
                call = c,
                dayCount = 1,
                displayName = c.name,
                phoneKey = pk,
                simText = if (c.sim in 1..2) "${c.sim}" else "",
                isMissed = (c.type == "missed" || c.type == "rejected"),
                timeLabel = fmtClockWithCal(c.date, cal),
                subLabel = sub,
                recUri = c.recUri ?: if (filter != "recorded") latestRecByPhoneKey[pk] else null,
                stableId = sid
            )
            if (grouped) dayRowByKey[groupBucket] = row
            out.add(row)
        }
        return out
    }

    private fun applyPhoneRows(rows: List<PhoneRow>) {
        if (!::phoneAdapter.isInitialized) return
        phoneAdapter.submitRows(rows)
    }

    private fun rebuildPhoneRows() {
        if (!::phoneAdapter.isInitialized) return
        applyPhoneRows(computePhoneRows(allCalls))
    }

    private fun rebuildPhoneRowsAsync() {
        val snapshot = ArrayList(allCalls)
        ioExec.execute {
            val rows = computePhoneRows(snapshot)
            mainHandler.post { applyPhoneRows(rows) }
        }
    }

    // Pure GPU translationX Swipe Container (ZERO CPU redraws during horizontal swipe!)
    inner class GpuSwipeRowContainer(ctx: Context, val fgView: View) : FrameLayout(ctx) {
        private val bgLayer = FrameLayout(ctx).apply { visibility = View.GONE }
        private val callLbl = TextView(ctx).apply {
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START; setPadding(dp(22), 0, dp(22), 0)
        }
        private val waLbl = TextView(ctx).apply {
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL or Gravity.END; setPadding(dp(22), 0, dp(22), 0)
        }
        var swipeEnabled: Boolean = true
        var onSwipeCall: (() -> Unit)? = null
        var onSwipeWa: (() -> Unit)? = null
        var onTapAt: ((Float, Float) -> Unit)? = null
        var onLongPressRow: (() -> Unit)? = null

        private var sx = 0f
        private var sy = 0f
        private var dx = 0f
        private var dragging = false
        private var buzzed = false
        private var longPressed = false
        private var touchDown = false
        private var bgSide = 0 // 0=none, 1=call, -1=wa
        private val longPressRun = Runnable {
            if (!dragging && touchDown) {
                longPressed = true
                onLongPressRow?.invoke()
            }
        }

        init {
            bgLayer.addView(callLbl, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.START))
            bgLayer.addView(waLbl, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.END))
            addView(bgLayer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            addView(fgView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        fun resetInstant() {
            removeCallbacks(longPressRun)
            fgView.animate().cancel()
            if (fgView.translationX != 0f) fgView.translationX = 0f
            if (fgView.layerType != View.LAYER_TYPE_NONE) fgView.setLayerType(View.LAYER_TYPE_NONE, null)
            if (bgLayer.visibility != View.GONE) bgLayer.visibility = View.GONE
            bgSide = 0
            dragging = false
            buzzed = false
            if (!touchDown) longPressed = false
            dx = 0f
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val h = rowPaints().rowHeight
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = ev.x; sy = ev.y; dx = 0f; dragging = false; buzzed = false; longPressed = false; touchDown = true
                    fgView.animate().cancel()
                    postDelayed(longPressRun, 420L)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = ev.x - sx; val my = ev.y - sy
                    if (abs(mx) > dpF(8f) || abs(my) > dpF(8f)) removeCallbacks(longPressRun)
                    if (!dragging) {
                        if (swipeEnabled && multiSelectMode == null && abs(mx) > dpF(14f) && abs(mx) > abs(my) * 1.4f) {
                            dragging = true
                            parent?.requestDisallowInterceptTouchEvent(true)
                            // Activate hardware GPU texture layer ONLY during active horizontal swipe!
                            fgView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                            val rp = rowPaints()
                            callLbl.text = rp.callLabel
                            waLbl.text = rp.waLabel
                            bgLayer.visibility = View.VISIBLE
                        } else if (abs(my) > dpF(10f)) {
                            removeCallbacks(longPressRun)
                            return false
                        }
                    }
                    if (dragging) {
                        val limit = dpF(126f)
                        dx = mx.coerceIn(-limit, limit)
                        // Pure GPU transform: ZERO invalidate(), ZERO CPU onDraw()!
                        fgView.translationX = dx
                        val side = if (dx >= 0f) 1 else -1
                        if (side != bgSide) {
                            bgSide = side
                            val t = th()
                            if (side == 1) {
                                bgLayer.setBackgroundColor(t.green)
                                callLbl.visibility = View.VISIBLE; waLbl.visibility = View.GONE
                            } else {
                                bgLayer.setBackgroundColor(t.wa)
                                callLbl.visibility = View.GONE; waLbl.visibility = View.VISIBLE
                            }
                        }
                        val thresh = dpF(74f)
                        if (!buzzed && abs(dx) >= thresh) {
                            buzzed = true; haptic("medium")
                        } else if (buzzed && abs(dx) < thresh - dpF(12f)) {
                            buzzed = false
                        }
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    removeCallbacks(longPressRun)
                    val wasDrag = dragging
                    val wasLong = longPressed
                    val finalDx = dx
                    dragging = false
                    touchDown = false
                    longPressed = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (wasDrag) {
                        fgView.animate().translationX(0f).setDuration(190L)
                            .setInterpolator(DecelerateInterpolator())
                            .withEndAction {
                                fgView.setLayerType(View.LAYER_TYPE_NONE, null)
                                bgLayer.visibility = View.GONE
                                bgSide = 0
                            }.start()
                        if (ev.actionMasked == MotionEvent.ACTION_UP) {
                            val thresh = dpF(74f)
                            if (finalDx >= thresh) onSwipeCall?.invoke()
                            else if (finalDx <= -thresh) onSwipeWa?.invoke()
                        }
                    } else if (!wasLong && ev.actionMasked == MotionEvent.ACTION_UP && abs(ev.x - sx) < dpF(14f) && abs(ev.y - sy) < dpF(14f)) {
                        onTapAt?.invoke(ev.x, ev.y)
                    }
                    return true
                }
            }
            return super.onTouchEvent(ev)
        }
    }

    inner class FastPhoneCanvasView(ctx: Context) : View(ctx) {
        private var boundRow: PhoneRow? = null
        private var ellipName: String = ""
        private var ellipSub: String = ""
        private var cachedWidth: Int = -1
        private var cachedTimeW: Float = 0f
        private var cachedSimW: Float = 0f
        var recHitLeft: Float = -1f
        var recHitRight: Float = -1f

        private val tmpRect = RectF()
        private val playPath = Path()

        fun bind(row: PhoneRow) {
            boundRow = row
            cachedWidth = -1
            invalidate()
        }

        private fun prepareLayout(w: Int, rp: RowPaintSet, row: PhoneRow) {
            cachedWidth = w
            cachedTimeW = rp.timePaint.measureText(row.timeLabel)
            cachedSimW = if (showSimBadge && row.simText.isNotEmpty()) {
                rp.simTextPaint.measureText(row.simText) + rp.simPadH * 2f + dpF(5f)
            } else 0f
            val topRightW = cachedTimeW + cachedSimW
            val botRightW = rp.badgeSize + (if (row.recUri != null) rp.badgeSize + rp.badgeGap else 0f)
            val rightBlockW = max(topRightW, botRightW)
            val maxTextW = max(dpF(40f), w.toFloat() - rp.textLeft - rightBlockW - rp.padH - dpF(8f))
            val nPaint = if (row.isMissed) rp.nameMissedPaint else rp.namePaint
            ellipName = TextUtils.ellipsize(row.displayName, nPaint, maxTextW, TextUtils.TruncateAt.END).toString()
            ellipSub = TextUtils.ellipsize(row.subLabel, rp.subPaint, maxTextW, TextUtils.TruncateAt.END).toString()
        }

        override fun onDraw(canvas: Canvas) {
            val row = boundRow ?: return
            val c = row.call ?: return
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return
            val rp = rowPaints()
            if (cachedWidth != w) prepareLayout(w, rp, row)

            val wf = w.toFloat()
            val hf = h.toFloat()
            val inSelect = multiSelectMode == "phone"
            val isSel = inSelect && selectedKeys.contains(row.phoneKey)

            // Solid background (needed for opaque GPU layer during swipe)
            canvas.drawRect(0f, 0f, wf, hf, if (isSel) rp.selectedBgPaint else rp.surfacePaint)

            // 1. Pre-clipped RAM Avatar (0.01ms, pauses disk decode during fast fling!)
            val avTop = (hf - rp.avSize) * 0.5f
            val bmp = if (isPhoneFlinging) {
                avatarThumbCache.get("${row.phoneKey}_${rp.avSize}_${if (avatarSquircle) 1 else 0}") ?: getMonogramAvatarBitmap(row.call?.name ?: row.displayName, row.phoneKey, rp.avSize)
            } else {
                getAvatarThumbFast(row.phoneKey, rp.avSize) { if (!isPhoneFlinging) invalidate() } ?: getMonogramAvatarBitmap(row.call?.name ?: row.displayName, row.phoneKey, rp.avSize)
            }
            canvas.drawBitmap(bmp, rp.padH, avTop, rp.bmpPaint)

            // Multi-select checkmark badge overlaid cleanly on avatar corner
            if (inSelect) {
                val cx = rp.padH + rp.avSize - dpF(6f)
                val cy = avTop + rp.avSize - dpF(6f)
                val cr = dpF(10f)
                if (isSel) {
                    canvas.drawCircle(cx, cy, cr, rp.checkFillPaint)
                    canvas.drawLine(cx - dpF(4f), cy, cx - dpF(1f), cy + dpF(3f), rp.checkMarkPaint)
                    canvas.drawLine(cx - dpF(1f), cy + dpF(3f), cx + dpF(4.5f), cy - dpF(3f), rp.checkMarkPaint)
                } else {
                    canvas.drawCircle(cx, cy, cr, rp.surfacePaint)
                    canvas.drawCircle(cx, cy, cr - dpF(1f), rp.checkRingPaint)
                }
            }

            // 2. Left-aligned Name & Subtitle
            val nPaint = if (row.isMissed) rp.nameMissedPaint else rp.namePaint
            val nameBaseY = hf * 0.41f - (nPaint.descent() + nPaint.ascent()) * 0.5f
            canvas.drawText(ellipName, rp.textLeft, nameBaseY, nPaint)

            val subBaseY = hf * 0.72f - (rp.subPaint.descent() + rp.subPaint.ascent()) * 0.5f
            canvas.drawText(ellipSub, rp.textLeft, subBaseY, rp.subPaint)

            // 3. Top-right: Time + optional SIM pill
            val rightEdge = wf - rp.padH
            val timeX = rightEdge - cachedTimeW
            val timeCenterY = hf * 0.34f
            val timeBaseY = timeCenterY - (rp.timePaint.descent() + rp.timePaint.ascent()) * 0.5f
            canvas.drawText(row.timeLabel, timeX, timeBaseY, rp.timePaint)

            if (showSimBadge && row.simText.isNotEmpty()) {
                val simTxtW = rp.simTextPaint.measureText(row.simText)
                val pillW = simTxtW + rp.simPadH * 2f
                val pillH = (rp.simTextPaint.descent() - rp.simTextPaint.ascent()) + rp.simPadV * 2f
                val pillRight = timeX - dpF(5f)
                val pillLeft = pillRight - pillW
                tmpRect.set(pillLeft, timeCenterY - pillH * 0.5f, pillRight, timeCenterY + pillH * 0.5f)
                canvas.drawRoundRect(tmpRect, rp.simRad, rp.simRad, rp.simBgPaint)
                val simBaseY = timeCenterY - (rp.simTextPaint.descent() + rp.simTextPaint.ascent()) * 0.5f
                canvas.drawText(row.simText, pillLeft + rp.simPadH, simBaseY, rp.simTextPaint)
            }

            // 4. Bottom-right: Direction Badge + optional Recording Play/Pause button
            val bs = rp.badgeSize
            val botCenterY = hf * 0.70f
            val dirCx = rightEdge - bs * 0.5f
            val dirBgP = when (c.type) {
                "outgoing" -> rp.dirBgOutPaint
                "incoming" -> rp.dirBgInPaint
                else -> rp.dirBgMissPaint
            }
            val dirArrP = when (c.type) {
                "outgoing" -> rp.dirArrOutPaint
                "incoming" -> rp.dirArrInPaint
                else -> rp.dirArrMissPaint
            }
            canvas.drawCircle(dirCx, botCenterY, bs * 0.48f, dirBgP)
            val r = bs * 0.22f
            if (c.type == "outgoing") {
                canvas.drawLine(dirCx - r, botCenterY + r, dirCx + r, botCenterY - r, dirArrP)
                canvas.drawLine(dirCx - r * 0.15f, botCenterY - r, dirCx + r, botCenterY - r, dirArrP)
                canvas.drawLine(dirCx + r, botCenterY - r, dirCx + r, botCenterY + r * 0.15f, dirArrP)
            } else {
                canvas.drawLine(dirCx - r, botCenterY - r, dirCx + r, botCenterY + r, dirArrP)
                canvas.drawLine(dirCx + r, botCenterY + r, dirCx - r * 0.15f, botCenterY + r, dirArrP)
                canvas.drawLine(dirCx + r, botCenterY + r, dirCx + r, botCenterY - r * 0.15f, dirArrP)
            }

            val recUri = row.recUri
            if (recUri != null) {
                val recCx = rightEdge - bs - rp.badgeGap - bs * 0.5f
                recHitLeft = recCx - dpF(20f)
                recHitRight = recCx + dpF(16f)
                val isPlayingThis = (playingRecUri == recUri && mediaPlayer?.isPlaying == true)
                canvas.drawCircle(recCx, botCenterY, bs * 0.50f, if (isPlayingThis) rp.recActiveBgPaint else rp.recBgPaint)
                if (isPlayingThis) {
                    val bw = bs * 0.10f
                    val bh = bs * 0.22f
                    canvas.drawRect(recCx - bw * 1.5f, botCenterY - bh, recCx - bw * 0.4f, botCenterY + bh, rp.recActiveIconPaint)
                    canvas.drawRect(recCx + bw * 0.4f, botCenterY - bh, recCx + bw * 1.5f, botCenterY + bh, rp.recActiveIconPaint)
                } else {
                    val pr = bs * 0.21f
                    playPath.reset()
                    playPath.moveTo(recCx - pr * 0.7f, botCenterY - pr)
                    playPath.lineTo(recCx + pr * 1.15f, botCenterY)
                    playPath.lineTo(recCx - pr * 0.7f, botCenterY + pr)
                    playPath.close()
                    canvas.drawPath(playPath, rp.recIconPaint)
                }
            } else {
                recHitLeft = -1f
                recHitRight = -1f
            }

            // 5. Hairline Divider
            if (showDividers) {
                canvas.drawRect(rp.divLeft, hf - dpF(1f), wf - rp.padH, hf, rp.divPaint)
            }
        }
    }

    inner class PhoneHeaderVH(val tv: TextView) : RecyclerView.ViewHolder(tv)
    inner class PhoneItemVH(val box: GpuSwipeRowContainer, val canvasView: FastPhoneCanvasView) : RecyclerView.ViewHolder(box)

    inner class PhoneListAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var rows: List<PhoneRow> = emptyList()

        init { setHasStableIds(true) }

        fun allSelectableKeys(): List<String> = rows.mapNotNull { if (!it.isHeader && it.phoneKey.isNotEmpty()) it.phoneKey else null }.distinct()

        fun refreshPlayingState() {
            for (i in rows.indices) {
                if (!rows[i].isHeader && rows[i].recUri != null) notifyItemChanged(i)
            }
        }

        fun submitRows(newRows: List<PhoneRow>) {
            val oldRows = rows
            if (oldRows.isEmpty()) {
                rows = newRows
                notifyDataSetChanged()
                return
            }
            val wasAtTop = ::phoneListView.isInitialized && !phoneListView.canScrollVertically(-1)
            val oldTopId = oldRows.firstOrNull { !it.isHeader }?.stableId
            val newTopId = newRows.firstOrNull { !it.isHeader }?.stableId
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = oldRows.size
                override fun getNewListSize() = newRows.size
                override fun areItemsTheSame(o: Int, n: Int): Boolean {
                    val a = oldRows[o]; val b = newRows[n]
                    return a.isHeader == b.isHeader && a.stableId == b.stableId
                }
                override fun areContentsTheSame(o: Int, n: Int): Boolean = oldRows[o] == newRows[n]
            }, false)
            rows = newRows
            diff.dispatchUpdatesTo(this)
            if (wasAtTop && oldTopId != newTopId && newRows.isNotEmpty()) {
                phoneListView.scrollToPosition(0)
            }
        }

        override fun getItemCount(): Int = rows.size
        override fun getItemId(position: Int): Long = rows[position].stableId
        override fun getItemViewType(position: Int): Int = if (rows[position].isHeader) 0 else 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (viewType == 0) {
                val tv = TextView(this@MainActivity).apply {
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(th().textSub)
                    gravity = if (isAr()) Gravity.RIGHT else Gravity.LEFT
                    setPadding(dp(18), dp(14), dp(18), dp(6))
                    layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                return PhoneHeaderVH(tv)
            }
            val cv = FastPhoneCanvasView(this@MainActivity)
            val box = GpuSwipeRowContainer(this@MainActivity, cv).apply {
                layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowPaints().rowHeight)
            }
            return PhoneItemVH(box, cv)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val row = rows[position]
            if (holder is PhoneHeaderVH) {
                if (holder.tv.text != row.headerLabel) holder.tv.text = row.headerLabel
                return
            }
            val vh = holder as PhoneItemVH
            val c = row.call ?: return
            vh.box.resetInstant()
            vh.canvasView.bind(row)
            vh.box.onSwipeCall = { placeCall(c.phone) }
            vh.box.onSwipeWa = { openWhatsApp(c.phone) }
            vh.box.onLongPressRow = {
                if (multiSelectMode == null) enterMultiSelectMode("phone", row.phoneKey)
                else toggleSelectKey(row.phoneKey, vh.bindingAdapterPosition)
            }
            vh.box.onTapAt = { x, y ->
                if (multiSelectMode == "phone") {
                    toggleSelectKey(row.phoneKey, vh.bindingAdapterPosition)
                } else {
                    val recUri = row.recUri
                    if (recUri != null && vh.canvasView.recHitLeft > 0f && x >= vh.canvasView.recHitLeft && x <= vh.canvasView.recHitRight && y >= vh.box.height * 0.40f) {
                        haptic("light")
                        togglePlayRec(recUri, c.name)
                    } else if (tapAction == "call") {
                        if (confirmDirectCall) showConfirmCallSheet(c.name, c.phone) else placeCall(c.phone)
                    } else {
                        openContactDetail(c.name, c.phone)
                    }
                }
            }
        }
    }

    // ==================== CONTACTS LIST ENGINE (BACKGROUND COMPUTE + DIFFUTIL + GPU SWIPE) ====================
    private fun computeContactRows(sourceContacts: List<ContactItem>): List<ContactRow> {
        val q = contactSearchQuery.trim().lowercase(Locale.getDefault())
        val visible = sourceContacts.filter { c ->
            if (isHiddenPhone(c.phone)) return@filter false
            if (q.isEmpty()) true
            else c.name.lowercase(Locale.getDefault()).contains(q) || c.phone.contains(q)
        }
        val out = ArrayList<ContactRow>(visible.size + 30)
        val favs = ArrayList<ContactItem>()
        val favSeen = HashSet<String>()
        for (c in visible) {
            if (c.starred) {
                favs.add(c)
                favSeen.add(phoneKey(c.phone))
            }
        }
        if (q.isEmpty()) {
            for ((lpk, lphone) in localFavPhones) {
                if (lpk.isNotEmpty() && !favSeen.contains(lpk) && !hiddenKeys.contains(lpk)) {
                    favs.add(ContactItem(id = "tmp_fav_$lpk", name = lphone, phone = lphone, starred = true))
                    favSeen.add(lpk)
                }
            }
        }
        if (favs.isNotEmpty() && q.isEmpty()) {
            val fLbl = tr("★ Favorites", "★ المفضلة")
            out.add(ContactRow(isHeader = true, headerLabel = fLbl, stableId = -90001L))
            for (c in favs) {
                val pk = phoneKey(c.phone)
                out.add(ContactRow(isHeader = false, contact = c, phoneKey = pk, stableId = ("F_${c.id}_$pk").hashCode().toLong()))
            }
        }
        var lastLetter = ""
        for (c in visible) {
            val ch = c.name.trim().firstOrNull()?.uppercaseChar() ?: '#'
            val sec = if (Character.isLetter(ch)) ch.toString() else "#"
            if (sec != lastLetter) {
                lastLetter = sec
                out.add(ContactRow(isHeader = true, headerLabel = sec, stableId = ("CH_$sec").hashCode().toLong()))
            }
            val pk = phoneKey(c.phone)
            out.add(ContactRow(isHeader = false, contact = c, phoneKey = pk, stableId = ("C_${c.id}_$pk").hashCode().toLong()))
        }
        return out
    }

    private fun applyContactRows(rows: List<ContactRow>, visibleCount: Int) {
        contactsCountTv?.text = tr("$visibleCount contacts", "$visibleCount جهة اتصال")
        if (!::contactsAdapter.isInitialized) return
        // Preserve exact scroll anchor so adding a Favorite never jumps user back to top!
        val lm = if (::contactsListView.isInitialized) contactsListView.layoutManager as? LinearLayoutManager else null
        val firstPos = lm?.findFirstVisibleItemPosition() ?: RecyclerView.NO_POSITION
        val firstView = if (firstPos >= 0) lm?.findViewByPosition(firstPos) else null
        val firstTop = firstView?.top ?: 0
        val anchorId = if (firstPos >= 0) contactsAdapter.idAt(firstPos) else RecyclerView.NO_ID

        contactsAdapter.submitRows(rows)

        if (firstPos > 0 && anchorId != RecyclerView.NO_ID && lm != null) {
            val newIdx = rows.indexOfFirst { it.stableId == anchorId }
            if (newIdx >= 0 && newIdx != firstPos) {
                lm.scrollToPositionWithOffset(newIdx, firstTop - contactsListView.paddingTop)
            }
        }
    }

    private fun rebuildContactRows() {
        val visibleCount = allContacts.count { !isHiddenPhone(it.phone) }
        applyContactRows(computeContactRows(allContacts), visibleCount)
    }

    private fun rebuildContactRowsAsync() {
        val snapshot = ArrayList(allContacts)
        ioExec.execute {
            val rows = computeContactRows(snapshot)
            val q = contactSearchQuery.trim().lowercase(Locale.getDefault())
            val visCount = snapshot.count { c ->
                !isHiddenPhone(c.phone) && (q.isEmpty() || c.name.lowercase(Locale.getDefault()).contains(q) || c.phone.contains(q))
            }
            mainHandler.post { applyContactRows(rows, visCount) }
        }
    }

    inner class FastContactCanvasView(ctx: Context) : View(ctx) {
        private var boundRow: ContactRow? = null
        private var ellipName: String = ""
        private var ellipPhone: String = ""
        private var cachedWidth: Int = -1
        private val starPath = Path()

        fun bind(row: ContactRow) {
            boundRow = row
            cachedWidth = -1
            invalidate()
        }

        private fun prepareLayout(w: Int, rp: RowPaintSet, c: ContactItem) {
            cachedWidth = w
            val rightReserve = if (c.starred) rp.starSize + dpF(12f) else 0f
            val maxTextW = max(dpF(40f), w.toFloat() - rp.textLeft - rightReserve - rp.padH - dpF(6f))
            ellipName = TextUtils.ellipsize(c.name, rp.namePaint, maxTextW, TextUtils.TruncateAt.END).toString()
            ellipPhone = TextUtils.ellipsize(c.phone, rp.subPaint, maxTextW, TextUtils.TruncateAt.END).toString()
        }

        override fun onDraw(canvas: Canvas) {
            val row = boundRow ?: return
            val c = row.contact ?: return
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return
            val rp = rowPaints()
            if (cachedWidth != w) prepareLayout(w, rp, c)

            val wf = w.toFloat()
            val hf = h.toFloat()
            val inSelect = multiSelectMode == "contacts"
            val isSel = inSelect && selectedKeys.contains(row.phoneKey)

            canvas.drawRect(0f, 0f, wf, hf, if (isSel) rp.selectedBgPaint else rp.surfacePaint)

            // 1. Pre-clipped RAM Avatar
            val avTop = (hf - rp.avSize) * 0.5f
            val bmp = if (isContactsFlinging) {
                avatarThumbCache.get("${row.phoneKey}_${rp.avSize}_${if (avatarSquircle) 1 else 0}") ?: getMonogramAvatarBitmap(c.name, row.phoneKey, rp.avSize)
            } else {
                getAvatarThumbFast(row.phoneKey, rp.avSize) { if (!isContactsFlinging) invalidate() } ?: getMonogramAvatarBitmap(c.name, row.phoneKey, rp.avSize)
            }
            canvas.drawBitmap(bmp, rp.padH, avTop, rp.bmpPaint)

            if (inSelect) {
                val cx = rp.padH + rp.avSize - dpF(6f)
                val cy = avTop + rp.avSize - dpF(6f)
                val cr = dpF(10f)
                if (isSel) {
                    canvas.drawCircle(cx, cy, cr, rp.checkFillPaint)
                    canvas.drawLine(cx - dpF(4f), cy, cx - dpF(1f), cy + dpF(3f), rp.checkMarkPaint)
                    canvas.drawLine(cx - dpF(1f), cy + dpF(3f), cx + dpF(4.5f), cy - dpF(3f), rp.checkMarkPaint)
                } else {
                    canvas.drawCircle(cx, cy, cr, rp.surfacePaint)
                    canvas.drawCircle(cx, cy, cr - dpF(1f), rp.checkRingPaint)
                }
            }

            // 2. Left-aligned Name & Phone
            val nameBaseY = hf * 0.41f - (rp.namePaint.descent() + rp.namePaint.ascent()) * 0.5f
            canvas.drawText(ellipName, rp.textLeft, nameBaseY, rp.namePaint)

            val phoneBaseY = hf * 0.72f - (rp.subPaint.descent() + rp.subPaint.ascent()) * 0.5f
            canvas.drawText(ellipPhone, rp.textLeft, phoneBaseY, rp.subPaint)

            // 3. Optional Favorite Star
            if (c.starred) {
                val cx = wf - rp.padH - rp.starSize * 0.5f
                val cy = hf * 0.5f
                val outerR = rp.starSize * 0.48f
                val innerR = outerR * 0.44f
                starPath.reset()
                for (i in 0 until 10) {
                    val ang = Math.toRadians((i * 36.0) - 90.0)
                    val rad = if (i % 2 == 0) outerR else innerR
                    val px = cx + (Math.cos(ang) * rad).toFloat()
                    val py = cy + (Math.sin(ang) * rad).toFloat()
                    if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                }
                starPath.close()
                canvas.drawPath(starPath, rp.starPaint)
            }

            // 4. Hairline Divider
            if (showDividers) {
                canvas.drawRect(rp.divLeft, hf - dpF(1f), wf - rp.padH, hf, rp.divPaint)
            }
        }
    }

    inner class ContactHeaderVH(val tv: TextView) : RecyclerView.ViewHolder(tv)
    inner class ContactItemVH(val box: GpuSwipeRowContainer, val canvasView: FastContactCanvasView) : RecyclerView.ViewHolder(box)

    inner class ContactsListAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var rows: List<ContactRow> = emptyList()

        init { setHasStableIds(true) }

        fun idAt(pos: Int): Long = if (pos in rows.indices) rows[pos].stableId else RecyclerView.NO_ID
        fun allSelectableKeys(): List<String> = rows.mapNotNull { if (!it.isHeader && it.phoneKey.isNotEmpty()) it.phoneKey else null }.distinct()

        fun submitRows(newRows: List<ContactRow>) {
            val oldRows = rows
            if (oldRows.isEmpty()) {
                rows = newRows
                notifyDataSetChanged()
                return
            }
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = oldRows.size
                override fun getNewListSize() = newRows.size
                override fun areItemsTheSame(o: Int, n: Int): Boolean {
                    val a = oldRows[o]; val b = newRows[n]
                    return a.isHeader == b.isHeader && a.stableId == b.stableId
                }
                override fun areContentsTheSame(o: Int, n: Int): Boolean = oldRows[o] == newRows[n]
            }, false)
            rows = newRows
            diff.dispatchUpdatesTo(this)
        }

        override fun getItemCount(): Int = rows.size
        override fun getItemId(position: Int): Long = rows[position].stableId
        override fun getItemViewType(position: Int): Int = if (rows[position].isHeader) 0 else 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (viewType == 0) {
                val tv = TextView(this@MainActivity).apply {
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(th().accent)
                    gravity = if (isAr()) Gravity.RIGHT else Gravity.LEFT
                    setPadding(dp(18), dp(12), dp(18), dp(5))
                    layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                return ContactHeaderVH(tv)
            }
            val cv = FastContactCanvasView(this@MainActivity)
            val box = GpuSwipeRowContainer(this@MainActivity, cv).apply {
                layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowPaints().rowHeight)
            }
            return ContactItemVH(box, cv)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val row = rows[position]
            if (holder is ContactHeaderVH) {
                if (holder.tv.text != row.headerLabel) holder.tv.text = row.headerLabel
                return
            }
            val vh = holder as ContactItemVH
            val c = row.contact ?: return
            vh.box.resetInstant()
            vh.canvasView.bind(row)
            vh.box.onSwipeCall = { placeCall(c.phone) }
            vh.box.onSwipeWa = { openWhatsApp(c.phone) }
            vh.box.onLongPressRow = {
                if (multiSelectMode == null) enterMultiSelectMode("contacts", row.phoneKey)
                else toggleSelectKey(row.phoneKey, vh.bindingAdapterPosition)
            }
            vh.box.onTapAt = { _, _ ->
                if (multiSelectMode == "contacts") {
                    toggleSelectKey(row.phoneKey, vh.bindingAdapterPosition)
                } else {
                    openContactDetail(c)
                }
            }
        }
    }

    // ==================== QUIET-LUXURY BORDERLESS LIQUID GLASS DIALPAD ====================
    private fun openDialpad(prefill: String? = null) {
        if (prefill != null) dialInput = cleanPhone(prefill)
        closeDialpad(true)
        audioBarOverlay?.visibility = View.GONE
        val t = th()

        val overlay = FrameLayout(this).apply {
            elevation = dpF(26f)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            isClickable = true
        }
        val scrim = View(this).apply {
            setBackgroundColor(Color.argb(if (isDark) 145 else 95, 8, 12, 20))
            setOnClickListener { closeDialpad() }
        }
        overlay.addView(scrim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSheetBg(32f)
            setPadding(dp(18), dp(12), dp(18), navBarHeight() + dp(18))
            isClickable = true
        }

        // Top subtle handle bar
        val handle = View(this).apply { background = roundBg(t.border, 3f) }
        sheet.addView(handle, LinearLayout.LayoutParams(dp(40), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(10)
        })

        // T9 Live Suggestions Container
        val t9Box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        dialT9Box = t9Box
        sheet.addView(t9Box, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Header Row: Add Contact + Number Display + Backspace
        val headRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(4), dp(2), dp(12))
        }
        val waTintBg = Color.argb(if (isDark) 44 else 28, 37, 211, 102)
        val addBtn = FrameLayout(this).apply {
            background = roundBg(t.accentSoft, 15f)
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
            textSize = 29f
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

        // Bulletproof Backspace in matching soft-tinted squircle style
        val backBtn = FrameLayout(this).apply {
            background = roundBg(t.surfaceAlt, 15f)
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
                        holding = true; repeated = false
                        mainHandler.removeCallbacks(delRunnable)
                        mainHandler.postDelayed(delRunnable, 420L)
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100L).start()
                        val wasRep = repeated
                        holding = false; repeated = false
                        mainHandler.removeCallbacks(delRunnable)
                        if (!wasRep && dialInput.isNotEmpty()) {
                            haptic("light")
                            dialInput = dialInput.dropLast(1)
                            refreshDialpadUI()
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100L).start()
                        holding = false; repeated = false
                        mainHandler.removeCallbacks(delRunnable)
                        true
                    }
                    else -> false
                }
            }
        }
        headRow.addView(backBtn, LinearLayout.LayoutParams(dp(42), dp(42)))
        sheet.addView(headRow)

        // Borderless floating Apple-style numeric keypad (no heavy boxes!)
        val keys = listOf(
            listOf("1" to "", "2" to "", "3" to ""),
            listOf("4" to "", "5" to "", "6" to ""),
            listOf("7" to "", "8" to "", "9" to ""),
            listOf("*" to "", "0" to "+", "#" to "")
        )
        for (rowKeys in keys) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(2), dp(4), dp(2))
            }
            for ((idx, pair) in rowKeys.withIndex()) {
                val (num, sub) = pair
                val keyBtn = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = null
                    setOnTouchListener { v, ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                v.background = roundBg(t.pressTint, 28f)
                                v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(75L).start()
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                v.background = null
                                v.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
                            }
                        }
                        false
                    }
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
                keyBtn.addView(
                    TextView(this).apply {
                        text = num
                        textSize = if (num == "*" || num == "#") 27f else 28f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(t.text)
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                    },
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
                if (sub.isNotEmpty()) {
                    keyBtn.addView(
                        TextView(this).apply {
                            text = sub
                            textSize = 9.5f
                            typeface = Typeface.DEFAULT_BOLD
                            letterSpacing = 0.10f
                            setTextColor(t.textMuted)
                            gravity = Gravity.CENTER
                            includeFontPadding = false
                            setPadding(0, dp(2), 0, 0)
                        },
                        LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    )
                }
                row.addView(keyBtn, LinearLayout.LayoutParams(0, dp(60), 1f).apply {
                    marginStart = dp(if (idx == 0) 0 else 4)
                    marginEnd = dp(if (idx == 2) 0 else 4)
                })
            }
            sheet.addView(row)
        }

        // Soft-tinted Quiet-Luxury Bottom Action Row matching Contact Detail
        val actRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(14), dp(4), dp(2))
        }
        fun sideIconBtn(icon: String, bgColor: Int, tint: Int, onClick: () -> Unit): FrameLayout {
            return FrameLayout(this).apply {
                background = roundBg(bgColor, 18f)
                addView(VectorIconView(this@MainActivity, icon, tint), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
                attachPressScale(this, 0.91f)
                setOnClickListener { haptic("light"); onClick() }
            }
        }

        actRow.addView(sideIconBtn("copy", t.accentSoft, t.accent) {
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

        actRow.addView(sideIconBtn("whatsapp", waTintBg, t.wa) {
            if (dialInput.isNotEmpty()) openWhatsApp(dialInput)
        }, LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(10) })

        val callBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = roundBg(t.greenSoft, 20f, Color.argb(45, Color.red(t.green), Color.green(t.green), Color.blue(t.green)), 1f)
            addView(VectorIconView(this@MainActivity, "phone", t.green), LinearLayout.LayoutParams(dp(20), dp(20)))
            addView(
                TextView(this@MainActivity).apply {
                    text = tr("Call", "اتصال")
                    textSize = 15.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.green)
                    gravity = Gravity.CENTER
                    setPadding(dp(8), 0, 0, 0)
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            attachPressScale(this, 0.94f)
            setOnClickListener {
                val typed = dialInput
                // Stealth Vault Trigger: typing exact 4-digit PIN + pressing Call opens Hidden Vault silently!
                if (vaultPin.isNotEmpty() && typed == vaultPin) {
                    haptic("confirm")
                    dialInput = ""
                    closeDialpad()
                    openStealthVault()
                    return@setOnClickListener
                }
                haptic("medium")
                if (typed.isNotEmpty()) {
                    closeDialpad()
                    placeCall(typed)
                } else {
                    val lastVisible = allCalls.firstOrNull { !isHiddenPhone(it.phone) }
                    if (lastVisible != null) {
                        dialInput = lastVisible.phone
                        refreshDialpadUI()
                    }
                }
            }
        }
        actRow.addView(callBtn, LinearLayout.LayoutParams(0, dp(50), 1f).apply { marginEnd = dp(10) })

        actRow.addView(sideIconBtn("chevron_down", t.surfaceAlt, t.textSub) { closeDialpad() }, LinearLayout.LayoutParams(dp(50), dp(50)))

        sheet.addView(actRow)
        overlay.addView(sheet, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        dialpadOverlay = overlay
        rootFrame.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        audioBarOverlay?.bringToFront()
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
        val hits = allContacts.filter {
            !isHiddenPhone(it.phone) && (it.phone.contains(q) || toT9(it.name).contains(q))
        }.take(3)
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
            row.addView(TextView(this).apply {
                text = c.name; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(t.text)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(TextView(this).apply {
                text = c.phone; textSize = 12.5f; setTextColor(t.accent)
            })
            box.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })
        }
    }

    private fun toT9(name: String): String {
        val sb = StringBuilder()
        for (ch in name.lowercase(Locale.US)) {
            sb.append(when (ch) {
                'a', 'b', 'c' -> '2'; 'd', 'e', 'f' -> '3'; 'g', 'h', 'i' -> '4'
                'j', 'k', 'l' -> '5'; 'm', 'n', 'o' -> '6'; 'p', 'q', 'r', 's' -> '7'
                't', 'u', 'v' -> '8'; 'w', 'x', 'y', 'z' -> '9'; else -> ch
            })
        }
        return sb.toString()
    }

    private fun closeDialpad(immediate: Boolean = false) {
        val ov = dialpadOverlay ?: return
        dialpadOverlay = null
        audioBarOverlay?.visibility = View.VISIBLE
        dialDisplayTv = null
        dialT9Box = null
        if (immediate || ov.childCount < 2) {
            try { rootFrame.removeView(ov) } catch (_: Throwable) {}
            return
        }
        ov.getChildAt(0).animate().alpha(0f).setDuration(150L).start()
        ov.getChildAt(1).animate().translationY(dpF(260f)).setDuration(170L).withEndAction {
            try { rootFrame.removeView(ov) } catch (_: Throwable) {}
        }.start()
    }

    // =========================================================================
    //  CONTACT DETAIL SCREEN (EDITORIAL HERO POSTER + FROSTED LIQUID GLASS)
    // =========================================================================
    private fun openContactDetail(name: String, phone: String) {
        val pk = phoneKey(phone)
        val existing = contactsByKey[pk]
        if (existing != null) {
            openContactDetail(existing, false)
        } else {
            val temp = ContactItem("tmp_$pk", name.ifBlank { phone }, phone, false)
            openContactDetail(temp, false)
        }
    }

    private fun openContactDetail(contact: ContactItem, keepLogs: Boolean = false) {
        closeDetailSilently()
        detailContact = contact
        lastDetailSig = computeDetailSignature(contact)
        detailPlaySyncCallbacks.clear()
        if (!keepLogs) detailLogsShown = 25

        val t = th()
        val pk = phoneKey(contact.phone)
        val matched = contactsByKey[pk] ?: if (!contact.id.startsWith("tmp_")) contact else null
        val displayName = (matched?.name ?: contact.name).ifBlank { contact.phone }
        val phone = contact.phone
        val isBlocked = blockedNumbers.contains(pk)
        val isHidden = hiddenKeys.contains(pk)
        val photo = getContactPhoto(phone)

        val overlay = FrameLayout(this).apply {
            background = appBgDrawable()
            isClickable = true
            isFocusable = true
            elevation = dpF(26f)
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            alpha = 0f
            translationX = dpF(if (isAr()) -28f else 28f)
        }

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(116) + navBarHeight())
        }

        // ---- 1. DYNAMIC HERO POSTER (TALL FOR REAL PHOTOS, COMPACT FOR DEFAULT SILHOUETTE) ----
        val hasPhoto = photo != null
        val heroH = statusBarHeight() + dp(if (hasPhoto) 320 else 232)
        val heroCorner = dpF(30f)
        val heroFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                heroH
            )
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) {
                    o.setRoundRect(0, -heroCorner.toInt(), v.width, v.height, heroCorner)
                }
            }
            clipToOutline = true
        }
        val heroTextColor = if (hasPhoto || isDark) Color.WHITE else t.text
        val heroSubColor = if (hasPhoto || isDark) Color.argb(215, 238, 243, 252) else t.textSub
        val heroBtnBgColor = if (hasPhoto) Color.argb(92, 10, 14, 24)
        else if (isDark) Color.argb(120, 28, 35, 50)
        else Color.argb(215, 255, 255, 255)
        val heroBtnStroke = if (hasPhoto) Color.argb(72, 255, 255, 255) else t.border
        val heroBtnIconColor = if (hasPhoto || isDark) Color.WHITE else t.text

        if (photo != null) {
            // Full-bleed editorial portrait inside fixed Hero rectangle ONLY (no mini avatar!)
            val posterIv = ImageView(this).apply {
                setImageBitmap(photo)
                scaleType = ImageView.ScaleType.CENTER_CROP
                setOnClickListener {
                    haptic("light")
                    showFullPhotoPreview(photo, displayName)
                }
            }
            heroFrame.addView(
                posterIv,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )

            // Top readability scrim
            val topScrim = View(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.argb(128, 6, 10, 18), Color.TRANSPARENT)
                )
            }
            heroFrame.addView(
                topScrim,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    statusBarHeight() + dp(72),
                    Gravity.TOP
                )
            )

            // Bottom editorial scrim for crisp Name & Phone over photo
            val botScrim = View(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb(125, 8, 12, 20),
                        Color.argb(218, 8, 12, 20)
                    )
                )
            }
            heroFrame.addView(
                botScrim,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(136),
                    Gravity.BOTTOM
                )
            )
        } else {
            // Calm porcelain/obsidian frosted hero when no photo is set
            heroFrame.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(t.heroTop, t.heroBot)
            )
        }

        // Top nav buttons inside Hero (Back & Copy)
        val heroTopBar = FrameLayout(this).apply {
            setPadding(dp(16), statusBarHeight() + dp(10), dp(16), 0)
        }
        val backBtn = FrameLayout(this).apply {
            background = roundBg(heroBtnBgColor, 22f, heroBtnStroke, 1f)
            addView(
                VectorIconView(this@MainActivity, "back", heroBtnIconColor),
                FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
            )
            attachPressScale(this)
            setOnClickListener { haptic("light"); closeContactDetail() }
        }
        heroTopBar.addView(
            backBtn,
            FrameLayout.LayoutParams(dp(42), dp(42), Gravity.START or Gravity.TOP)
        )

        val copyBtn = FrameLayout(this).apply {
            background = roundBg(heroBtnBgColor, 22f, heroBtnStroke, 1f)
            addView(
                VectorIconView(this@MainActivity, "copy", heroBtnIconColor),
                FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
            )
            attachPressScale(this)
            setOnClickListener { haptic("light"); copyText(phone) }
        }
        heroTopBar.addView(
            copyBtn,
            FrameLayout.LayoutParams(dp(42), dp(42), Gravity.END or Gravity.TOP)
        )
        heroFrame.addView(
            heroTopBar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        // Hero identity block (anchored cleanly at bottom of Hero)
        val heroInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), 0, dp(22), dp(20))
        }
        if (!hasPhoto) {
            val av = AvatarView(this).apply {
                setPhoto(null)
            }
            heroInfo.addView(
                av,
                LinearLayout.LayoutParams(dp(76), dp(76)).apply { bottomMargin = dp(12) }
            )
        }

        val nameTv = TextView(this).apply {
            text = displayName
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(heroTextColor)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        heroInfo.addView(nameTv)

        val numRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        val phoneTv = TextView(this).apply {
            text = phone
            textSize = 13.5f
            setTextColor(heroSubColor)
            textDirection = View.TEXT_DIRECTION_LTR
            gravity = Gravity.CENTER
        }
        numRow.addView(phoneTv)

        if (isHidden) {
            val hidPill = TextView(this).apply {
                text = tr("Hidden", "مخفي")
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = roundBg(Color.argb(175, 42, 108, 224), 10f)
                setPadding(dp(8), dp(2), dp(8), dp(2))
            }
            numRow.addView(
                hidPill,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) }
            )
        }
        if (isBlocked) {
            val blkPill = TextView(this).apply {
                text = tr("Blocked", "محظور")
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = roundBg(Color.argb(190, 214, 59, 69), 10f)
                setPadding(dp(8), dp(2), dp(8), dp(2))
            }
            numRow.addView(
                blkPill,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) }
            )
        }
        heroInfo.addView(numRow)

        heroFrame.addView(
            heroInfo,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        )
        body.addView(heroFrame)

        // ---- 2. FOUR QUIET-LUXURY FROSTED ACTION CARDS (CLEANLY BELOW HERO) ----
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(14), dp(16), dp(6))
        }
        val waTintBg = Color.argb(if (isDark) 44 else 28, 37, 211, 102)
        val smsTintFg = Color.parseColor(if (isDark) "#A79BFF" else "#5B54D6")
        val smsTintBg = Color.argb(if (isDark) 46 else 26, 124, 115, 255)

        fun buildActionTile(
            label: String,
            iconKind: String,
            iconBg: Int,
            iconFg: Int,
            onClick: () -> Unit
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = glassCardBg(20f)
                setPadding(dp(6), dp(12), dp(6), dp(11))
                val iconBox = FrameLayout(this@MainActivity).apply {
                    background = roundBg(iconBg, 14f)
                    addView(
                        VectorIconView(this@MainActivity, iconKind, iconFg),
                        FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                    )
                }
                addView(iconBox, LinearLayout.LayoutParams(dp(42), dp(42)))
                val lbl = TextView(this@MainActivity).apply {
                    text = label
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.text)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setPadding(0, dp(7), 0, 0)
                }
                addView(lbl)
                attachPressScale(this, 0.94f)
                setOnClickListener { haptic("light"); onClick() }
            }
        }

        val actionSpecs = listOf(
            Triple(tr("Call", "اتصال"), "phone", Pair(t.greenSoft, t.green)),
            Triple(tr("WhatsApp", "واتساب"), "whatsapp", Pair(waTintBg, t.wa)),
            Triple(tr("Telegram", "تليجرام"), "telegram", Pair(t.accentSoft, t.accent)),
            Triple(tr("SMS", "رسالة"), "sms", Pair(smsTintBg, smsTintFg))
        )
        actionSpecs.forEachIndexed { idx, spec ->
            val tile = buildActionTile(spec.first, spec.second, spec.third.first, spec.third.second) {
                when (idx) {
                    0 -> if (confirmDirectCall) showConfirmCallSheet(displayName, phone) else placeCall(phone)
                    1 -> openWhatsApp(phone)
                    2 -> openTelegram(phone)
                    3 -> openSms(phone)
                }
            }
            actionsRow.addView(
                tile,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(8)
                }
            )
        }
        body.addView(actionsRow)

        // ---- 3. CONTACT INSIGHTS CARD (HUMAN-READABLE + ANSWER RATE + WHO CALLS MORE) ----
        val cLogs = callsByPhoneKey[pk] ?: allCalls.filter { phoneKey(it.phone) == pk }
        val connectedLogs = cLogs.filter { it.duration >= 1 }
        val outConn = connectedLogs.count { it.type == "outgoing" }
        val inConn = connectedLogs.count { it.type == "incoming" }
        val attemptsCount = cLogs.count { it.type == "outgoing" && it.duration == 0 }
        val missedCount = cLogs.count { it.type == "missed" || it.type == "rejected" }
        val totalTalkSec = connectedLogs.sumOf { it.duration }
        val ansRate = if (cLogs.isNotEmpty()) ((connectedLogs.size * 100f) / cLogs.size).roundToInt() else 0
        val longestC = connectedLogs.maxByOrNull { it.duration }?.duration ?: 0
        val avgC = if (connectedLogs.isNotEmpty()) totalTalkSec / connectedLogs.size else 0

        val cHours = IntArray(24)
        val cCal = Calendar.getInstance()
        for (cl in connectedLogs) {
            cCal.timeInMillis = cl.date
            val h = cCal.get(Calendar.HOUR_OF_DAY)
            if (h in 0..23) cHours[h]++
        }
        val cPeakH = cHours.indices.maxByOrNull { cHours[it] } ?: -1
        val cPeakCnt = if (cPeakH >= 0) cHours[cPeakH] else 0
        fun fmtHr(h: Int): String {
            val h12 = when { h == 0 -> 12; h > 12 -> h - 12; else -> h }
            return if (isAr()) { if (h < 12) "$h12 ص" else "$h12 م" } else { if (h < 12) "$h12 AM" else "$h12 PM" }
        }

        val insightsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(24f)
            setPadding(dp(16), dp(15), dp(16), dp(16))
        }
        insightsCard.addView(
            TextView(this).apply {
                text = tr("Contact Insights", "ملخص التواصل")
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.text)
                gravity = Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                setPadding(dp(2), 0, dp(2), dp(12))
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val metricsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun metricTile(value: String, label: String, valColor: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = roundBg(t.surfaceAlt, 16f, t.border, 0.7f)
                setPadding(dp(6), dp(12), dp(6), dp(12))
                addView(
                    TextView(this@MainActivity).apply {
                        text = value
                        textSize = 16.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(valColor)
                        gravity = Gravity.CENTER
                        maxLines = 1
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
                addView(
                    TextView(this@MainActivity).apply {
                        text = label
                        textSize = 11f
                        setTextColor(t.textSub)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        setPadding(0, dp(4), 0, 0)
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            }
        }
        metricsRow.addView(
            metricTile(fmtDur(totalTalkSec), tr("Talk Time", "وقت كلامكم"), t.accent),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        metricsRow.addView(
            metricTile(connectedLogs.size.toString(), tr("Connected", "مكتملة"), t.text),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8) }
        )
        metricsRow.addView(
            metricTile("$ansRate%", tr("Answer Rate", "نسبة الرد"), if (ansRate >= 50) t.green else t.amber),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8) }
        )
        insightsCard.addView(metricsRow)

        if (connectedLogs.isNotEmpty()) {
            val outW = max(0.08f, outConn.toFloat() / connectedLogs.size.toFloat())
            val inW = max(0.08f, inConn.toFloat() / connectedLogs.size.toFloat())
            val splitBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            }
            splitBar.addView(View(this).apply { background = roundBg(t.green, 5f) }, LinearLayout.LayoutParams(0, dp(7), outW))
            splitBar.addView(View(this), LinearLayout.LayoutParams(dp(4), dp(7)))
            splitBar.addView(View(this).apply { background = roundBg(t.accent, 5f) }, LinearLayout.LayoutParams(0, dp(7), inW))
            insightsCard.addView(
                splitBar,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(13); bottomMargin = dp(6)
                }
            )
            val splitRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            splitRow.addView(
                TextView(this).apply {
                    text = if (isAr()) "إنت اتصلت: $outConn" else "You called: $outConn"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.green)
                    gravity = Gravity.START
                    textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            splitRow.addView(
                TextView(this).apply {
                    text = if (isAr()) "هو اتصل: $inConn" else "Called you: $inConn"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.accent)
                    gravity = Gravity.END
                    textAlignment = View.TEXT_ALIGNMENT_VIEW_END
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            insightsCard.addView(splitRow)
        }

        // Concise bottom facts inside Insights card
        val factsLines = ArrayList<String>()
        if (longestC > 0) {
            factsLines.add(
                if (isAr()) "أطول مكالمة: ${fmtDur(longestC)}  •  المتوسط: ${fmtDur(avgC)}"
                else "Longest: ${fmtDur(longestC)}  •  Avg: ${fmtDur(avgC)}"
            )
        }
        val missParts = ArrayList<String>()
        if (missedCount > 0) missParts.add(if (isAr()) "فائتة: $missedCount" else "Missed: $missedCount")
        if (attemptsCount > 0) missParts.add(if (isAr()) "محاولات بدون رد: $attemptsCount" else "No answer: $attemptsCount")
        if (cPeakCnt > 0) missParts.add(if (isAr()) "أكتر وقت: ${fmtHr(cPeakH)}" else "Peak: ${fmtHr(cPeakH)}")
        if (missParts.isNotEmpty()) factsLines.add(missParts.joinToString("  •  "))

        if (factsLines.isNotEmpty()) {
            val factsBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundBg(t.surfaceAlt, 14f)
                setPadding(dp(12), dp(9), dp(12), dp(9))
            }
            factsLines.forEachIndexed { i, ln ->
                factsBox.addView(
                    TextView(this).apply {
                        text = ln
                        textSize = 11.5f
                        setTextColor(t.textSub)
                        gravity = Gravity.CENTER
                        if (i > 0) setPadding(0, dp(3), 0, 0)
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            }
            insightsCard.addView(
                factsBox,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(10)
                }
            )
        }

        body.addView(
            insightsCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(16), dp(10), dp(16), dp(10))
            }
        )

        // ---- 4. CALL LOGS CARD (IN-PLACE "SHOW MORE" — ZERO SCROLL JUMP!) ----
        val logsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(24f)
            setPadding(dp(16), dp(15), dp(16), dp(14))
        }
        logsCard.addView(
            TextView(this).apply {
                text = if (isAr()) "سجل المكالمات (${cLogs.size})" else "CALL LOGS (${cLogs.size})"
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.textSub)
                gravity = Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                setPadding(dp(2), 0, dp(2), dp(8))
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val logsListBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        logsCard.addView(logsListBox)

        fun buildCallLogRowView(call: CallItem, addDividerAbove: Boolean): LinearLayout {
            val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            if (addDividerAbove && showDividers) {
                holder.addView(
                    View(this).apply { setBackgroundColor(t.divider) },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
                        marginStart = dp(46)
                    }
                )
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(11), dp(2), dp(11))
            }
            val dirBadge = CallDirBadge(this).apply { setCallType(call.type) }
            row.addView(dirBadge, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(12) })

            val infoCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val typeLabel = when (call.type) {
                "incoming" -> tr("Incoming", "واردة")
                "missed" -> tr("Missed", "فائتة")
                "rejected" -> tr("Rejected", "مرفوضة")
                else -> tr("Outgoing", "صادرة")
            }
            val titleStr = when {
                call.duration >= 1 -> if (isAr()) "$typeLabel • \u2067${fmtDur(call.duration)}\u2069" else "$typeLabel • ${fmtDur(call.duration)}"
                call.type == "missed" && call.ringTime > 0 -> if (isAr()) "فائتة • رنّ \u2067${fmtDur(call.ringTime)}\u2069" else "Missed • Rang ${fmtDur(call.ringTime)}"
                call.type == "outgoing" -> tr("Outgoing (No answer)", "صادرة (لم يتم الرد)")
                else -> typeLabel
            }
            infoCol.addView(
                TextView(this).apply {
                    text = titleStr
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(if (call.type == "missed" || call.type == "rejected") t.red else t.text)
                    gravity = Gravity.START
                    textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )

            val dateSubRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(2), 0, 0)
            }
            dateSubRow.addView(
                TextView(this).apply {
                    text = fmtFullDateTime(call.date)
                    textSize = 12f
                    setTextColor(t.textSub)
                    maxLines = 1
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            if (showSimBadge && call.sim > 0) {
                dateSubRow.addView(
                    TextView(this).apply {
                        text = "SIM ${call.sim}"
                        textSize = 9.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(t.textSub)
                        background = roundBg(t.surfaceAlt, 6f, t.border, 0.7f)
                        setPadding(dp(5), dp(1), dp(5), dp(1))
                    },
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(6) }
                )
            }
            infoCol.addView(dateSubRow)
            row.addView(infoCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            if (call.recUri != null) {
                val uriStr = call.recUri!!
                val playBtn = FrameLayout(this)
                fun syncPlayBtn() {
                    val isPlayingThis = playingRecUri == uriStr && mediaPlayer?.isPlaying == true
                    playBtn.removeAllViews()
                    playBtn.background = roundBg(if (isPlayingThis) t.accent else t.accentSoft, 20f)
                    playBtn.addView(
                        VectorIconView(
                            this@MainActivity,
                            if (isPlayingThis) "pause" else "play",
                            if (isPlayingThis) Color.WHITE else t.accent
                        ),
                        FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                    )
                }
                syncPlayBtn()
                detailPlaySyncCallbacks.add { syncPlayBtn() }
                attachPressScale(playBtn)
                playBtn.setOnClickListener {
                    haptic("light")
                    togglePlayRec(uriStr, displayName)
                }
                val shareRecBtn = FrameLayout(this).apply {
                    background = roundBg(t.surfaceAlt, 18f, t.border, 0.8f)
                    addView(VectorIconView(this@MainActivity, "share", t.textSub), FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER))
                    attachPressScale(this)
                    setOnClickListener {
                        haptic("light")
                        shareRecording(uriStr, displayName)
                    }
                }
                row.addView(shareRecBtn, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) })
                row.addView(playBtn, LinearLayout.LayoutParams(dp(38), dp(38)))
            }
            holder.addView(row)
            return holder
        }

        if (cLogs.isEmpty()) {
            logsListBox.addView(TextView(this).apply {
                text = tr("No call history yet", "لا يوجد سجل مكالمات حتى الآن")
                textSize = 13.5f
                setTextColor(t.textMuted)
                gravity = Gravity.CENTER
                setPadding(0, dp(20), 0, dp(20))
            })
        } else {
            var renderedCount = min(detailLogsShown, cLogs.size)
            for (i in 0 until renderedCount) {
                logsListBox.addView(buildCallLogRowView(cLogs[i], i > 0))
            }
            if (cLogs.size > renderedCount) {
                val moreBtn = TextView(this).apply {
                    text = tr(
                        "Show more (${cLogs.size - renderedCount} left)",
                        "عرض المزيد (${cLogs.size - renderedCount} متبقية)"
                    )
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.accent)
                    gravity = Gravity.CENTER
                    background = roundBg(t.accentSoft, 14f)
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    attachPressScale(this)
                }
                moreBtn.setOnClickListener {
                    haptic("light")
                    val nextEnd = min(renderedCount + 30, cLogs.size)
                    for (i in renderedCount until nextEnd) {
                        logsListBox.addView(buildCallLogRowView(cLogs[i], i > 0))
                    }
                    renderedCount = nextEnd
                    detailLogsShown = renderedCount
                    val left = cLogs.size - renderedCount
                    if (left > 0) {
                        moreBtn.text = tr("Show more ($left left)", "عرض المزيد ($left متبقية)")
                    } else {
                        moreBtn.visibility = View.GONE
                    }
                }
                logsCard.addView(
                    moreBtn,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                )
            }
        }
        body.addView(
            logsCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16), 0, dp(16), dp(12)) }
        )

        scroll.addView(body)
        overlay.addView(
            scroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        // Soft bottom fade scrim behind floating pill
        val bottomFade = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, Color.argb(if (isDark) 215 else 210, Color.red(t.bgBottom), Color.green(t.bgBottom), Color.blue(t.bgBottom)))
            )
            isClickable = false
        }
        overlay.addView(
            bottomFade,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(96) + navBarHeight(),
                Gravity.BOTTOM
            )
        )

        // ---- 5. FLOATING 94%-FROSTED BOTTOM ACTION PILL (FAVORITE / EDIT / SHARE / MORE) ----
        val bottomPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = glassDockBg()
            elevation = dpF(12f)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        fun pillAction(
            iconKind: String,
            label: String,
            tint: Int,
            onClick: () -> Unit
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(6), dp(4), dp(6))
                addView(
                    VectorIconView(this@MainActivity, iconKind, tint),
                    LinearLayout.LayoutParams(dp(20), dp(20))
                )
                addView(
                    TextView(this@MainActivity).apply {
                        text = label
                        textSize = 10.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(tint)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        setPadding(0, dp(3), 0, 0)
                    },
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
                attachPressScale(this)
                setOnClickListener { haptic("light"); onClick() }
            }
        }

        val isStarred = isNumberFavorited(pk)
        lateinit var favWrap: LinearLayout
        favWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(6), dp(4), dp(6))
            val favIcoBox = FrameLayout(this@MainActivity)
            val favLbl = TextView(this@MainActivity).apply {
                text = tr("Favorite", "المفضلة")
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, dp(3), 0, 0)
            }
            fun renderFavState(st: Boolean) {
                val col = if (st) t.amber else t.textSub
                favIcoBox.removeAllViews()
                favIcoBox.addView(
                    VectorIconView(this@MainActivity, if (st) "star_filled" else "star", col),
                    FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                )
                favLbl.setTextColor(col)
            }
            renderFavState(isStarred)
            addView(favIcoBox, LinearLayout.LayoutParams(dp(20), dp(20)))
            addView(favLbl, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            attachPressScale(this)
            setOnClickListener {
                haptic("light")
                val liveTarget = contactsByKey[pk] ?: matched
                if (liveTarget != null && !liveTarget.id.startsWith("tmp_")) {
                    toggleContactStarred(liveTarget) { nextSt -> renderFavState(nextSt) }
                } else if (pk.isNotEmpty()) {
                    val next = !localFavPhones.containsKey(pk)
                    if (next) localFavPhones[pk] = phone else localFavPhones.remove(pk)
                    saveLocalFavs()
                    renderFavState(next)
                    rebuildContactRowsAsync()
                    Toast.makeText(
                        this@MainActivity,
                        if (next) tr("Added to favorites", "تمت الإضافة للمفضلة")
                        else tr("Removed from favorites", "تمت الإزالة من المفضلة"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        bottomPill.addView(favWrap, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        bottomPill.addView(
            pillAction(
                "edit",
                if (matched != null) tr("Edit", "تعديل") else tr("Save", "حفظ"),
                t.accent
            ) {
                openAddEditDialog(matched, phone)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        bottomPill.addView(
            pillAction("share", tr("Share", "مشاركة"), t.textSub) {
                try {
                    val shareTxt = if (displayName != phone) "$displayName\n$phone" else phone
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareTxt)
                    }
                    startActivity(Intent.createChooser(intent, tr("Share Contact", "مشاركة جهة الاتصال")))
                } catch (_: Throwable) {}
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        bottomPill.addView(
            pillAction("dots", tr("More", "المزيد"), t.text) {
                showContactMoreSheet(displayName, phone, matched)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        overlay.addView(
            bottomPill,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(62),
                Gravity.BOTTOM
            ).apply {
                setMargins(dp(18), 0, dp(18), dp(14) + navBarHeight())
            }
        )

        detailOverlay = overlay
        rootFrame.addView(
            overlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.animate().alpha(1f).translationX(0f).setDuration(210)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeDetailSilently() {
        detailOverlay?.let { rootFrame.removeView(it) }
        detailOverlay = null
    }

    private fun closeContactDetail(immediate: Boolean = false) {
        val ov = detailOverlay ?: return
        detailOverlay = null
        detailContact = null
        detailPlaySyncCallbacks.clear()
        // Intentionally NEVER stops audio so Top Dynamic Island keeps playing!
        if (immediate) {
            rootFrame.removeView(ov)
            return
        }
        ov.animate().alpha(0f).translationX(dpF(if (isAr()) -24f else 24f)).setDuration(170)
            .withEndAction { rootFrame.removeView(ov) }.start()
    }

    private fun toggleContactStarred(c: ContactItem, onUpdated: ((Boolean) -> Unit)? = null) {
        if (!hasPerm(Manifest.permission.WRITE_CONTACTS)) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_CONTACTS), PERM_REQ)
            return
        }
        val pk = phoneKey(c.phone)
        val cur = contactsByKey[pk]?.starred ?: c.starred
        val next = !cur
        // Instant 0ms UI & RAM update so the star ALWAYS lights up gold immediately!
        c.starred = next
        contactsByKey[pk]?.starred = next
        for (item in allContacts) {
            if (phoneKey(item.phone) == pk || (c.id.isNotEmpty() && item.id == c.id)) {
                item.starred = next
            }
        }
        onUpdated?.invoke(next)
        rebuildContactRowsAsync()
        Toast.makeText(
            this,
            if (next) tr("Added to favorites", "تمت الإضافة للمفضلة")
            else tr("Removed from favorites", "تمت الإزالة من المفضلة"),
            Toast.LENGTH_SHORT
        ).show()

        ioExec.execute {
            try {
                var targetId = if (c.id.isNotEmpty() && !c.id.startsWith("local_") && !c.id.startsWith("tmp_")) c.id else ""
                if (targetId.isEmpty() && c.phone.isNotEmpty()) {
                    try {
                        val lookupUri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(c.phone))
                        contentResolver.query(lookupUri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use { cur2 ->
                            if (cur2.moveToFirst()) targetId = cur2.getString(0) ?: ""
                        }
                    } catch (_: Throwable) {}
                }
                val starVal = if (next) 1 else 0
                val cv = ContentValues().apply { put(ContactsContract.Contacts.STARRED, starVal) }
                var updated = 0
                if (targetId.isNotEmpty()) {
                    updated = contentResolver.update(
                        ContactsContract.Contacts.CONTENT_URI,
                        cv,
                        "${ContactsContract.Contacts._ID}=?",
                        arrayOf(targetId)
                    )
                    // Also update RawContacts.STARRED for Realme/OEM & Google sync consistency
                    try {
                        val rcv = ContentValues().apply { put(ContactsContract.RawContacts.STARRED, starVal) }
                        contentResolver.update(
                            ContactsContract.RawContacts.CONTENT_URI,
                            rcv,
                            "${ContactsContract.RawContacts.CONTACT_ID}=?",
                            arrayOf(targetId)
                        )
                    } catch (_: Throwable) {}
                }
                // If targetId was stale and returned 0, re-resolve via PhoneLookup and update!
                if (updated == 0 && c.phone.isNotEmpty()) {
                    try {
                        val lookupUri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(c.phone))
                        contentResolver.query(lookupUri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use { cur3 ->
                            while (cur3.moveToNext()) {
                                val resolvedId = cur3.getString(0) ?: ""
                                if (resolvedId.isNotEmpty()) {
                                    contentResolver.update(
                                        ContactsContract.Contacts.CONTENT_URI,
                                        cv,
                                        "${ContactsContract.Contacts._ID}=?",
                                        arrayOf(resolvedId)
                                    )
                                    val rcv = ContentValues().apply { put(ContactsContract.RawContacts.STARRED, starVal) }
                                    contentResolver.update(
                                        ContactsContract.RawContacts.CONTENT_URI,
                                        rcv,
                                        "${ContactsContract.RawContacts.CONTACT_ID}=?",
                                        arrayOf(resolvedId)
                                    )
                                }
                            }
                        }
                    } catch (_: Throwable) {}
                }
            } catch (_: Throwable) {}
        }
    }

    // =========================================================================
    //  LIQUID GLASS SHEETS: MORE (HIDE / BLOCK / DELETE), CONFIRMATIONS, PHOTO
    // =========================================================================
    private fun showContactMoreSheet(displayName: String, phone: String, matched: ContactItem?) {
        val t = th()
        val pk = phoneKey(phone)
        val isBlocked = blockedNumbers.contains(pk)
        val isHidden = hiddenKeys.contains(pk)

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(128, 6, 10, 20))
            isClickable = true
            isFocusable = true
            elevation = dpF(34f)
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            alpha = 0f
        }
        fun dismiss() {
            backdrop.animate().alpha(0f).setDuration(150).withEndAction {
                rootFrame.removeView(backdrop)
            }.start()
        }
        backdrop.setOnClickListener { dismiss() }

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSheetBg(30f)
            isClickable = true
            setPadding(dp(20), dp(12), dp(20), dp(22) + navBarHeight())
            translationY = dpF(240f)
        }
        val handle = View(this).apply { background = roundBg(t.divider, 3f) }
        sheet.addView(
            handle,
            LinearLayout.LayoutParams(dp(40), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(14)
            }
        )
        sheet.addView(TextView(this).apply {
            text = displayName
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(4), 0, dp(4), dp(12))
        })

        fun sheetRow(
            iconKind: String,
            title: String,
            subtitle: String,
            iconBg: Int,
            iconFg: Int,
            titleColor: Int = t.text,
            onClick: () -> Unit
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundBg(t.surfaceAlt, 18f, t.border, 0.8f)
                setPadding(dp(14), dp(13), dp(14), dp(13))
                val icBox = FrameLayout(this@MainActivity).apply {
                    background = roundBg(iconBg, 13f)
                    addView(
                        VectorIconView(this@MainActivity, iconKind, iconFg),
                        FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                    )
                }
                addView(icBox, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(13) })
                val col = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                col.addView(TextView(this@MainActivity).apply {
                    text = title
                    textSize = 14.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(titleColor)
                })
                col.addView(TextView(this@MainActivity).apply {
                    text = subtitle
                    textSize = 11.5f
                    setTextColor(t.textSub)
                    setPadding(0, dp(2), 0, 0)
                })
                addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                attachPressScale(this, 0.97f)
                setOnClickListener {
                    haptic("light")
                    dismiss()
                    onClick()
                }
            }
        }

        // 1. Hide / Unhide Contact (Stealth Vault)
        val hideRow = sheetRow(
            if (isHidden) "eye" else "eye_off",
            if (isHidden) tr("Unhide Contact", "إظهار جهة الاتصال") else tr("Hide Contact", "إخفاء جهة الاتصال"),
            if (isHidden) tr("Return to Phone, Contacts & Stats", "إعادتها لسجل الهاتف والأسماء والإحصائيات")
            else tr("Move to private PIN space", "نقلها للمساحة السرية برمز PIN"),
            t.accentSoft,
            t.accent
        ) {
            if (isHidden) {
                hiddenKeys.remove(pk)
                saveVaultPrefs()
                rebuildPhoneRows()
                rebuildContactRows()
                renderStatsUI()
                Toast.makeText(this, tr("Contact unhidden", "تم إظهار جهة الاتصال"), Toast.LENGTH_SHORT).show()
                closeContactDetail()
            } else {
                val performHide = {
                    hiddenKeys.add(pk)
                    saveVaultPrefs()
                    rebuildPhoneRows()
                    rebuildContactRows()
                    renderStatsUI()
                    Toast.makeText(this, tr("Moved to private space", "تم الإخفاء في المساحة السرية"), Toast.LENGTH_SHORT).show()
                    closeContactDetail()
                }
                if (vaultPin.isEmpty()) {
                    openPinSetupSheet(isChanging = false) { performHide() }
                } else {
                    performHide()
                }
            }
        }
        sheet.addView(
            hideRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        )

        // 2. Block / Unblock (always opens sleek confirmation sheet!)
        val blockRow = sheetRow(
            "block",
            if (isBlocked) tr("Unblock Number", "إلغاء حظر الرقم") else tr("Block Number", "حظر الرقم"),
            if (isBlocked) tr("Allow incoming calls from this number", "السماح بالمكالمات الواردة من هذا الرقم")
            else tr("Automatically reject incoming calls", "رفض المكالمات الواردة تلقائياً"),
            if (isBlocked) t.greenSoft else t.redSoft,
            if (isBlocked) t.green else t.red,
            if (isBlocked) t.text else t.red
        ) {
            showConfirmBlockSheet(displayName, phone, isBlocked)
        }
        sheet.addView(
            blockRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        )

        // 3. Delete Contact (when saved in system contacts)
        if (matched != null) {
            val delRow = sheetRow(
                "trash",
                tr("Delete Contact", "حذف جهة الاتصال"),
                tr("Remove permanently from device", "حذفها نهائياً من الهاتف"),
                t.redSoft,
                t.red,
                t.red
            ) {
                showConfirmDeleteSheet(matched)
            }
            sheet.addView(
                delRow,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            )
        }

        val cancelBtn = TextView(this).apply {
            text = tr("Cancel", "إلغاء")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.textSub)
            gravity = Gravity.CENTER
            background = roundBg(t.chipBg, 16f, t.border, 0.8f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this)
            setOnClickListener { haptic("light"); dismiss() }
        }
        sheet.addView(cancelBtn)

        backdrop.addView(
            sheet,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        )
        rootFrame.addView(
            backdrop,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        backdrop.animate().alpha(1f).setDuration(180).start()
        sheet.animate().translationY(0f).setDuration(240).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun showConfirmBlockSheet(displayName: String, phone: String, currentlyBlocked: Boolean) {
        val t = th()
        val pk = phoneKey(phone)
        showGlassConfirmDialog(
            iconKind = "block",
            iconBg = if (currentlyBlocked) t.greenSoft else t.redSoft,
            iconFg = if (currentlyBlocked) t.green else t.red,
            title = if (currentlyBlocked) tr("Unblock $displayName?", "إلغاء حظر $displayName؟")
            else tr("Block $displayName?", "حظر $displayName؟"),
            message = if (currentlyBlocked) {
                tr("Incoming calls from $phone will ring normally again.", "ستستقبل المكالمات من $phone بشكل طبيعي مرة أخرى.")
            } else {
                tr("Incoming calls from $phone will be silently rejected.", "سيتم رفض أي مكالمة واردة من $phone تلقائياً.")
            },
            confirmLabel = if (currentlyBlocked) tr("Unblock", "إلغاء الحظر") else tr("Block", "حظر"),
            confirmBg = if (currentlyBlocked) t.green else t.red
        ) {
            if (currentlyBlocked) {
                blockedNumbers.remove(pk)
                saveBlocklistPrefs()
                Toast.makeText(this, tr("Number unblocked", "تم إلغاء الحظر"), Toast.LENGTH_SHORT).show()
            } else {
                blockedNumbers.add(pk)
                saveBlocklistPrefs()
                Toast.makeText(this, tr("Number blocked", "تم حظر الرقم"), Toast.LENGTH_SHORT).show()
            }
            detailContact?.let { openContactDetail(it, true) }
        }
    }

    private fun showConfirmDeleteSheet(contact: ContactItem) {
        val t = th()
        showGlassConfirmDialog(
            iconKind = "trash",
            iconBg = t.redSoft,
            iconFg = t.red,
            title = tr("Delete ${contact.name}?", "حذف ${contact.name}؟"),
            message = tr(
                "This contact will be permanently deleted from your phone.",
                "سيتم حذف جهة الاتصال نهائياً من الهاتف ولا يمكن التراجع عن ذلك."
            ),
            confirmLabel = tr("Delete", "حذف"),
            confirmBg = t.red
        ) {
            ioExec.execute {
                val ok = deleteContactFromSystem(contact.id)
                val pk = phoneKey(contact.phone)
                removeContactPhoto(pk)
                hiddenKeys.remove(pk)
                saveVaultPrefs()
                mainHandler.post {
                    if (ok) {
                        Toast.makeText(this, tr("Contact deleted", "تم حذف جهة الاتصال"), Toast.LENGTH_SHORT).show()
                        closeContactDetail()
                        loadAllDataAsync()
                    } else {
                        Toast.makeText(this, tr("Could not delete contact", "تعذر حذف جهة الاتصال"), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun showConfirmCallSheet(name: String, phone: String) {
        val t = th()
        showGlassConfirmDialog(
            iconKind = "phone",
            iconBg = t.greenSoft,
            iconFg = t.green,
            title = tr("Call $name?", "الاتصال بـ $name؟"),
            message = phone,
            confirmLabel = tr("Call Now", "اتصال الآن"),
            confirmBg = t.green
        ) {
            placeCall(phone)
        }
    }

    private fun showGlassConfirmDialog(
        iconKind: String,
        iconBg: Int,
        iconFg: Int,
        title: String,
        message: String,
        confirmLabel: String,
        confirmBg: Int,
        onConfirm: () -> Unit
    ) {
        val t = th()
        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(145, 6, 10, 20))
            isClickable = true
            isFocusable = true
            elevation = dpF(38f)
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            alpha = 0f
        }
        fun dismiss() {
            backdrop.animate().alpha(0f).setDuration(150).withEndAction {
                rootFrame.removeView(backdrop)
            }.start()
        }
        backdrop.setOnClickListener { dismiss() }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = glassCardBg(28f)
            isClickable = true
            setPadding(dp(22), dp(24), dp(22), dp(20))
            scaleX = 0.92f
            scaleY = 0.92f
        }

        val icBox = FrameLayout(this).apply {
            background = roundBg(iconBg, 22f)
            addView(
                VectorIconView(this@MainActivity, iconKind, iconFg),
                FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
            )
        }
        card.addView(icBox, LinearLayout.LayoutParams(dp(56), dp(56)).apply { bottomMargin = dp(14) })

        card.addView(TextView(this).apply {
            text = title
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = message
            textSize = 13.5f
            setTextColor(t.textSub)
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(8), dp(4), dp(20))
        })

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cancelBtn = TextView(this).apply {
            text = tr("Cancel", "إلغاء")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            background = roundBg(t.surfaceAlt, 16f, t.border, 0.9f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this)
            setOnClickListener { haptic("light"); dismiss() }
        }
        val okBtn = TextView(this).apply {
            text = confirmLabel
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = roundBg(confirmBg, 16f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this)
            setOnClickListener {
                haptic("medium")
                dismiss()
                onConfirm()
            }
        }
        btnRow.addView(cancelBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        btnRow.addView(
            okBtn,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        )
        card.addView(
            btnRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        backdrop.addView(
            card,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply { setMargins(dp(26), 0, dp(26), 0) }
        )
        rootFrame.addView(
            backdrop,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        backdrop.animate().alpha(1f).setDuration(170).start()
        card.animate().scaleX(1f).scaleY(1f).setDuration(200).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closePhotoPreview() {
        val v = photoPreviewOverlay ?: return
        photoPreviewOverlay = null
        v.animate().alpha(0f).setDuration(160).withEndAction {
            rootFrame.removeView(v)
        }.start()
    }

    private fun showFullPhotoPreview(bmp: Bitmap, title: String) {
        closePhotoPreview()
        val viewer = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(242, 6, 9, 16))
            isClickable = true
            isFocusable = true
            elevation = dpF(40f)
            alpha = 0f
        }
        photoPreviewOverlay = viewer
        fun dismiss() { closePhotoPreview() }
        val iv = ImageView(this).apply {
            setImageBitmap(bmp)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setOnClickListener { dismiss() }
        }
        viewer.addView(
            iv,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val topBar = FrameLayout(this).apply {
            setPadding(dp(16), statusBarHeight() + dp(12), dp(16), dp(12))
        }
        val closeBtn = FrameLayout(this).apply {
            background = roundBg(Color.argb(120, 255, 255, 255), 22f)
            addView(
                VectorIconView(this@MainActivity, "close", Color.WHITE),
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            )
            attachPressScale(this)
            setOnClickListener { dismiss() }
        }
        topBar.addView(closeBtn, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.END or Gravity.CENTER_VERTICAL))
        topBar.addView(
            TextView(this).apply {
                text = title
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.START or Gravity.CENTER_VERTICAL
            )
        )
        viewer.addView(
            topBar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )
        rootFrame.addView(
            viewer,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        viewer.animate().alpha(1f).setDuration(180).start()
    }

    // =========================================================================
    //  ADD / EDIT CONTACT LIQUID GLASS SHEET (WITH PHOTO PICKER)
    // =========================================================================
    private fun openAddEditDialog(contact: ContactItem?, prefillPhone: String) {
        closeEditSheet(true)
        val t = th()
        val initialPhone = contact?.phone ?: prefillPhone
        val pkInitial = phoneKey(initialPhone)

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(138, 6, 10, 20))
            isClickable = true
            isFocusable = true
            elevation = dpF(36f)
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            alpha = 0f
            tag = "modal_locked"
        }

        val editScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = false
        }
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(28f)
            isClickable = true
            setPadding(dp(20), dp(16), dp(20), dp(20))
            translationY = dpF(-36f)
        }
        backdrop.setOnClickListener { gentleShake(sheet) }

        val handle = View(this).apply { background = roundBg(t.divider, 3f) }
        sheet.addView(
            handle,
            LinearLayout.LayoutParams(dp(40), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
        )

        val titleTv = TextView(this).apply {
            text = if (contact != null) tr("Edit Contact", "تعديل جهة الاتصال")
            else tr("New Contact", "جهة اتصال جديدة")
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        }
        sheet.addView(titleTv)

        // Photo preview + Pick/Remove actions
        val photoBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 0, 0, dp(16))
        }
        val initialPhotoBmp = if (pkInitial.isNotEmpty()) getContactPhoto(pkInitial) else null
        val previewAv = AvatarView(this).apply {
            setPhoto(initialPhotoBmp)
        }
        var refreshPhotoBtnVis: ((Boolean) -> Unit)? = null
        photoBox.addView(previewAv, LinearLayout.LayoutParams(dp(82), dp(82)).apply { bottomMargin = dp(10) })

        val photoBtns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val nameEt = EditText(this).apply {
            hint = tr("Full name", "الاسم الكامل")
            setText(contact?.name ?: "")
            textSize = 15f
            setTextColor(t.text)
            setHintTextColor(t.textMuted)
            background = roundBg(t.surfaceAlt, 16f, t.border, 1f)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            isSingleLine = true
        }
        val phoneEt = EditText(this).apply {
            hint = tr("Phone number", "رقم الهاتف")
            setText(initialPhone)
            textSize = 15f
            setTextColor(t.text)
            setHintTextColor(t.textMuted)
            background = roundBg(t.surfaceAlt, 16f, t.border, 1f)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            inputType = InputType.TYPE_CLASS_PHONE
            textDirection = View.TEXT_DIRECTION_LTR
            isSingleLine = true
        }

        val pickPhotoBtn = TextView(this).apply {
            text = tr("Choose Photo", "اختيار صورة")
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.accent)
            background = roundBg(t.accentSoft, 14f)
            setPadding(dp(14), dp(7), dp(14), dp(7))
            attachPressScale(this)
            setOnClickListener {
                haptic("light")
                val targetPk = phoneKey(phoneEt.text.toString().ifBlank { initialPhone })
                if (targetPk.isEmpty()) {
                    Toast.makeText(this@MainActivity, tr("Enter phone number first", "اكتب رقم الهاتف أولاً"), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                photoPickTargetKey = targetPk
                photoPickCallback = {
                    val np = getContactPhoto(targetPk)
                    previewAv.setPhoto(np)
                    refreshPhotoBtnVis?.invoke(np != null)
                    detailContact?.let { dc ->
                        if (phoneKey(dc.phone) == targetPk) openContactDetail(dc, true)
                    }
                }
                try {
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        type = "image/*"
                        addCategory(Intent.CATEGORY_OPENABLE)
                    }
                    startActivityForResult(intent, PHOTO_PICK_REQ)
                } catch (_: Throwable) {}
            }
        }
        photoBtns.addView(pickPhotoBtn)

        val removePhotoBtn = TextView(this).apply {
            text = tr("Remove", "إزالة")
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.red)
            background = roundBg(t.redSoft, 14f)
            setPadding(dp(14), dp(7), dp(14), dp(7))
            attachPressScale(this)
            setOnClickListener {
                haptic("light")
                val targetPk = phoneKey(phoneEt.text.toString().ifBlank { initialPhone })
                if (targetPk.isNotEmpty()) {
                    removeContactPhoto(targetPk)
                    previewAv.setPhoto(null)
                    refreshPhotoBtnVis?.invoke(false)
                    phoneAdapter.notifyDataSetChanged()
                    contactsAdapter.notifyDataSetChanged()
                    detailContact?.let { dc ->
                        if (phoneKey(dc.phone) == targetPk) openContactDetail(dc, true)
                    }
                    Toast.makeText(this@MainActivity, tr("Photo removed", "تمت إزالة الصورة"), Toast.LENGTH_SHORT).show()
                }
            }
        }
        val adjustPhotoBtn = TextView(this).apply {
            text = tr("Adjust", "تظبيط")
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            background = roundBg(t.surfaceAlt, 14f, t.border, 0.8f)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            attachPressScale(this)
            setOnClickListener {
                haptic("light")
                val targetPk = phoneKey(phoneEt.text.toString().ifBlank { initialPhone })
                val curBmp = if (targetPk.isNotEmpty()) getContactPhoto(targetPk) else null
                if (curBmp != null) {
                    photoPickTargetKey = targetPk
                    photoPickCallback = {
                        previewAv.setPhoto(getContactPhoto(targetPk))
                        detailContact?.let { dc ->
                            if (phoneKey(dc.phone) == targetPk) openContactDetail(dc, true)
                        }
                    }
                    openPhotoCropper(targetPk, curBmp)
                } else {
                    Toast.makeText(this@MainActivity, tr("Choose a photo first", "اختر صورة أولاً"), Toast.LENGTH_SHORT).show()
                }
            }
        }
        refreshPhotoBtnVis = { hasP ->
            val v = if (hasP) View.VISIBLE else View.GONE
            adjustPhotoBtn.visibility = v
            removePhotoBtn.visibility = v
        }
        refreshPhotoBtnVis?.invoke(initialPhotoBmp != null)
        photoBtns.addView(
            adjustPhotoBtn,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
        )

        photoBtns.addView(
            removePhotoBtn,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
        )
        photoBox.addView(photoBtns)
        sheet.addView(photoBox)

        sheet.addView(
            nameEt,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        )
        sheet.addView(
            phoneEt,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        )

        val isNewContact = (contact == null || contact.id.startsWith("tmp_") || contact.id.startsWith("saved_"))
        val availableAccounts = if (isNewContact) getAvailableContactAccounts() else emptyList()
        val savedAccType = prefs.getString("last_save_acc_type", null)
        val savedAccName = prefs.getString("last_save_acc_name", null)
        var selectedAccount: ContactAccountOption? = availableAccounts.firstOrNull {
            it.accountType == savedAccType && it.accountName == savedAccName
        } ?: availableAccounts.firstOrNull()

        if (isNewContact && availableAccounts.isNotEmpty()) {
            val accLabel = TextView(this).apply {
                text = tr("Save to", "حفظ في")
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.textSub)
                gravity = Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }
            sheet.addView(accLabel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            })
            val accScroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            }
            val accRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val accBtns = ArrayList<Pair<ContactAccountOption, TextView>>()
            fun refreshAccPills() {
                for ((opt, tv) in accBtns) {
                    val active = (opt == selectedAccount)
                    tv.setTextColor(if (active) Color.WHITE else t.text)
                    tv.background = roundBg(if (active) t.accent else t.surfaceAlt, 14f, if (active) 0 else t.border, if (active) 0f else 0.9f)
                }
            }
            for ((idx, opt) in availableAccounts.withIndex()) {
                val pill = TextView(this).apply {
                    text = opt.label
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    maxLines = 1
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    setOnClickListener {
                        haptic("light")
                        selectedAccount = opt
                        refreshAccPills()
                    }
                }
                accBtns.add(opt to pill)
                accRow.addView(pill, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (idx < availableAccounts.lastIndex) marginEnd = dp(8)
                })
            }
            refreshAccPills()
            accScroll.addView(accRow)
            sheet.addView(accScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(18)
            })
        }

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cancelBtn = TextView(this).apply {
            text = tr("Cancel", "إلغاء")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            gravity = Gravity.CENTER
            background = roundBg(t.surfaceAlt, 16f, t.border, 0.9f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this)
            setOnClickListener { haptic("light"); closeEditSheet() }
        }
        val saveBtn = TextView(this).apply {
            text = tr("Save", "حفظ")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.fabFg)
            gravity = Gravity.CENTER
            background = roundBg(t.fabBg, 16f)
            setPadding(0, dp(13), 0, dp(13))
            attachPressScale(this)
            setOnClickListener {
                val nm = nameEt.text.toString().trim()
                val ph = phoneEt.text.toString().trim()
                if (nm.isEmpty() || ph.isEmpty()) {
                    Toast.makeText(
                        this@MainActivity,
                        tr("Please enter name and phone", "من فضلك أدخل الاسم والرقم"),
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }
                haptic("medium")
                if (isNewContact && selectedAccount != null) {
                    prefs.edit()
                        .putString("last_save_acc_type", selectedAccount?.accountType)
                        .putString("last_save_acc_name", selectedAccount?.accountName)
                        .apply()
                }
                ioExec.execute {
                    val savedId: String? = if (!isNewContact && contact != null) {
                        if (updateContactInSystem(contact.id, nm, ph)) contact.id else null
                    } else {
                        saveContactToSystem(nm, ph, selectedAccount?.accountType, selectedAccount?.accountName)
                    }
                    mainHandler.post {
                        if (savedId != null) {
                            Toast.makeText(this@MainActivity, tr("Saved", "تم الحفظ"), Toast.LENGTH_SHORT).show()
                            closeEditSheet()
                            applyContactSavedLocally(savedId, nm, ph, contact?.starred ?: false)
                            if (detailContact != null) {
                                openContactDetail(ContactItem(savedId, nm, ph, contact?.starred ?: false), true)
                            }
                            loadAllDataAsync(force = true)
                        } else {
                            Toast.makeText(this@MainActivity, tr("Could not save contact", "تعذر حفظ جهة الاتصال"), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        btnRow.addView(cancelBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        btnRow.addView(
            saveBtn,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        )
        sheet.addView(btnRow)

        val scrollWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), statusBarHeight() + dp(18), dp(16), dp(260) + navBarHeight())
            addView(sheet, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        editScroll.addView(scrollWrap)
        backdrop.addView(
            editScroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        editOverlay = backdrop
        rootFrame.addView(
            backdrop,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        backdrop.animate().alpha(1f).setDuration(180).start()
        sheet.animate().translationY(0f).setDuration(240).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun updateContactInSystem(contactId: String, newName: String, newPhone: String): Boolean {
        if (!hasPerm(Manifest.permission.WRITE_CONTACTS)) return false
        return try {
            // Find writable rawContactId for this contact
            var rawId = -1L
            contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID, ContactsContract.RawContacts.ACCOUNT_TYPE),
                "${ContactsContract.RawContacts.CONTACT_ID}=? AND ${ContactsContract.RawContacts.DELETED}=0",
                arrayOf(contactId),
                null
            )?.use { cur ->
                while (cur.moveToNext()) {
                    val rid = cur.getLong(0)
                    val at = (cur.getString(1) ?: "").lowercase(Locale.US)
                    if (rawId < 0L) rawId = rid
                    if (at == "com.google" || at.isEmpty()) { rawId = rid; break }
                }
            }
            val nameCv = ContentValues().apply {
                put(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, newName)
                put(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, newName)
                putNull(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME)
                putNull(ContactsContract.CommonDataKinds.StructuredName.MIDDLE_NAME)
                putNull(ContactsContract.CommonDataKinds.StructuredName.PREFIX)
                putNull(ContactsContract.CommonDataKinds.StructuredName.SUFFIX)
            }
            val nameUpdated = contentResolver.update(
                ContactsContract.Data.CONTENT_URI,
                nameCv,
                "${ContactsContract.Data.CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(contactId, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
            )
            if (nameUpdated == 0 && rawId > 0L) {
                nameCv.put(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                nameCv.put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                contentResolver.insert(ContactsContract.Data.CONTENT_URI, nameCv)
            }
            val phoneCv = ContentValues().apply {
                put(ContactsContract.CommonDataKinds.Phone.NUMBER, newPhone)
            }
            val phoneUpdated = contentResolver.update(
                ContactsContract.Data.CONTENT_URI,
                phoneCv,
                "${ContactsContract.Data.CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(contactId, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
            )
            if (phoneUpdated == 0 && rawId > 0L) {
                phoneCv.put(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                phoneCv.put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                phoneCv.put(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                contentResolver.insert(ContactsContract.Data.CONTENT_URI, phoneCv)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun closeEditSheet(immediate: Boolean = false) {
        val ov = editOverlay ?: return
        editOverlay = null
        if (immediate) {
            rootFrame.removeView(ov)
            return
        }
        ov.animate().alpha(0f).setDuration(160).withEndAction { rootFrame.removeView(ov) }.start()
    }

    // =========================================================================
    //  STEALTH VAULT PIN SETUP (iOS LIQUID GLASS 4-DIGIT PIN PAD)
    // =========================================================================
    private fun openPinSetupSheet(isChanging: Boolean = false, onPinReady: () -> Unit) {
        closePinOverlay(true)
        var step = 1 // 1 = enter new PIN, 2 = confirm PIN
        var firstPin = ""
        var current = ""
        val emergencyCodes = setOf("911", "112", "122", "123", "180", "999")

        val overlay = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F4090D16"), Color.parseColor("#FA101726"))
            )
            isClickable = true
            isFocusable = true
            elevation = dpF(44f)
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            alpha = 0f
        }

        val rootCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), statusBarHeight() + dp(18), dp(24), dp(26) + navBarHeight())
        }

        // Top close row
        val topRow = FrameLayout(this)
        val closeBtn = FrameLayout(this).apply {
            background = roundBg(Color.argb(46, 255, 255, 255), 22f, Color.argb(55, 255, 255, 255), 1f)
            addView(
                VectorIconView(this@MainActivity, "close", Color.WHITE),
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            )
            attachPressScale(this)
            setOnClickListener { haptic("light"); closePinOverlay() }
        }
        topRow.addView(closeBtn, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.END or Gravity.CENTER_VERTICAL))
        rootCol.addView(
            topRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) }
        )

        // Lock badge
        val lockBadge = FrameLayout(this).apply {
            background = roundBg(Color.argb(48, 79, 142, 247), 22f, Color.argb(90, 120, 170, 255), 1f)
            addView(
                VectorIconView(this@MainActivity, "lock", Color.parseColor("#8AB8FF")),
                FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
            )
        }
        rootCol.addView(lockBadge, LinearLayout.LayoutParams(dp(58), dp(58)).apply { bottomMargin = dp(16) })

        val titleTv = TextView(this).apply {
            text = if (isChanging) tr("Change Private PIN", "تغيير الرمز السري")
            else tr("Set Private PIN", "إنشاء رمز سري")
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        rootCol.addView(titleTv)

        val subTv = TextView(this).apply {
            text = tr(
                "Type this 4-digit PIN on the dialpad and press Call to open your private space",
                "اكتب هذا الرمز من 4 أرقام في لوحة الأرقام واضغط اتصال لفتح مساحتك السرية"
            )
            textSize = 13f
            setTextColor(Color.parseColor("#A4B0C8"))
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(24))
        }
        rootCol.addView(subTv)

        // 4 frosted PIN dots
        val dotsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val dots = ArrayList<View>()
        for (i in 0 until 4) {
            val d = View(this).apply {
                background = roundBg(Color.argb(38, 255, 255, 255), 10f, Color.argb(110, 255, 255, 255), 1.3f)
            }
            dots.add(d)
            dotsRow.addView(
                d,
                LinearLayout.LayoutParams(dp(15), dp(15)).apply {
                    marginStart = dp(10)
                    marginEnd = dp(10)
                }
            )
        }
        rootCol.addView(dotsRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        })

        val errTv = TextView(this).apply {
            text = ""
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FF7A85"))
            gravity = Gravity.CENTER
            minHeight = dp(20)
        }
        rootCol.addView(errTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(20)
        })

        fun updateDots() {
            for (i in 0 until 4) {
                val filled = i < current.length
                dots[i].background = if (filled) {
                    roundBg(Color.WHITE, 10f)
                } else {
                    roundBg(Color.argb(38, 255, 255, 255), 10f, Color.argb(110, 255, 255, 255), 1.3f)
                }
            }
        }

        fun shakeDots(msg: String) {
            haptic("heavy")
            errTv.text = msg
            dotsRow.animate().translationX(dpF(14f)).setDuration(55).withEndAction {
                dotsRow.animate().translationX(dpF(-14f)).setDuration(55).withEndAction {
                    dotsRow.animate().translationX(dpF(8f)).setDuration(50).withEndAction {
                        dotsRow.animate().translationX(0f).setDuration(50).start()
                    }.start()
                }.start()
            }.start()
        }

        fun onDigit(d: String) {
            if (current.length >= 4) return
            haptic("light")
            errTv.text = ""
            current += d
            updateDots()
            if (current.length == 4) {
                mainHandler.postDelayed({
                    if (step == 1) {
                        if (emergencyCodes.contains(current) || current == "0000") {
                            current = ""
                            updateDots()
                            shakeDots(tr("Choose a stronger 4-digit PIN", "اختر رمزاً أقوى من 4 أرقام"))
                            return@postDelayed
                        }
                        firstPin = current
                        current = ""
                        step = 2
                        updateDots()
                        titleTv.text = tr("Confirm PIN", "تأكيد الرمز السري")
                        subTv.text = tr("Re-enter the same 4 digits to confirm", "أعد إدخال نفس الـ 4 أرقام للتأكيد")
                    } else {
                        if (current == firstPin) {
                            haptic("medium")
                            vaultPin = current
                            saveVaultPrefs()
                            closePinOverlay()
                            Toast.makeText(
                                this@MainActivity,
                                if (isChanging) tr("PIN updated", "تم تحديث الرمز السري")
                                else tr("Private PIN saved", "تم حفظ الرمز السري"),
                                Toast.LENGTH_SHORT
                            ).show()
                            onPinReady()
                        } else {
                            current = ""
                            updateDots()
                            shakeDots(tr("PINs didn't match, try again", "الرمز غير متطابق، حاول مجدداً"))
                        }
                    }
                }, 130L)
            }
        }

        // Circular iOS Liquid Glass keypad
        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "DEL")
        )
        rows.forEach { rowDigits ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            rowDigits.forEach { label ->
                val cell = FrameLayout(this)
                if (label.isEmpty()) {
                    r.addView(cell, LinearLayout.LayoutParams(dp(74), dp(74)).apply {
                        setMargins(dp(11), dp(7), dp(11), dp(7))
                    })
                } else if (label == "DEL") {
                    cell.background = roundBg(Color.argb(26, 255, 255, 255), 37f, Color.argb(46, 255, 255, 255), 1f)
                    cell.addView(
                        VectorIconView(this@MainActivity, "backspace", Color.WHITE),
                        FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                    )
                    attachPressScale(cell, 0.90f)
                    cell.setOnClickListener {
                        if (current.isNotEmpty()) {
                            haptic("light")
                            current = current.dropLast(1)
                            updateDots()
                        }
                    }
                    r.addView(cell, LinearLayout.LayoutParams(dp(74), dp(74)).apply {
                        setMargins(dp(11), dp(7), dp(11), dp(7))
                    })
                } else {
                    cell.background = roundBg(Color.argb(38, 255, 255, 255), 37f, Color.argb(62, 255, 255, 255), 1f)
                    cell.addView(TextView(this@MainActivity).apply {
                        text = label
                        textSize = 27f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.WHITE)
                        gravity = Gravity.CENTER
                    }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    attachPressScale(cell, 0.90f)
                    cell.setOnClickListener { onDigit(label) }
                    r.addView(cell, LinearLayout.LayoutParams(dp(74), dp(74)).apply {
                        setMargins(dp(11), dp(7), dp(11), dp(7))
                    })
                }
            }
            pad.addView(r)
        }
        rootCol.addView(pad)

        overlay.addView(
            rootCol,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        pinOverlay = overlay
        rootFrame.addView(
            overlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.animate().alpha(1f).setDuration(200).start()
    }

    private fun closePinOverlay(immediate: Boolean = false) {
        val ov = pinOverlay ?: return
        pinOverlay = null
        if (immediate) {
            rootFrame.removeView(ov)
            return
        }
        ov.animate().alpha(0f).setDuration(160).withEndAction { rootFrame.removeView(ov) }.start()
    }

    // =========================================================================
    //  STEALTH PRIVATE VAULT (HIDDEN CONTACTS & PRIVATE CALL LOGS)
    // =========================================================================
    private fun openStealthVault() {
        closeVault(true)
        var vaultTab = "contacts" // contacts, logs

        val vCardBg = Color.argb(34, 255, 255, 255)
        val vBorder = Color.argb(56, 255, 255, 255)
        val vSubColor = Color.parseColor("#9BA8C2")
        val vAccent = Color.parseColor("#6BA3FF")

        val overlay = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FA080C15"), Color.parseColor("#FA111828"))
            )
            isClickable = true
            isFocusable = true
            elevation = dpF(32f)
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            alpha = 0f
            scaleX = 0.97f
            scaleY = 0.97f
        }

        val mainCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), statusBarHeight() + dp(14), dp(18), dp(12))
        }
        val lockIcon = FrameLayout(this).apply {
            background = roundBg(Color.argb(46, 107, 163, 255), 14f, Color.argb(72, 107, 163, 255), 1f)
            addView(
                VectorIconView(this@MainActivity, "lock", vAccent),
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            )
        }
        topBar.addView(lockIcon, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(11) })

        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleCol.addView(TextView(this).apply {
            text = tr("Private Space", "المساحة السرية")
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        titleCol.addView(TextView(this).apply {
            text = tr("Auto-locks when you leave", "تُقفل تلقائياً عند الخروج")
            textSize = 11.5f
            setTextColor(vSubColor)
        })
        topBar.addView(titleCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val pinBtn = TextView(this).apply {
            text = tr("Change PIN", "تغيير PIN")
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(vAccent)
            background = roundBg(Color.argb(36, 107, 163, 255), 14f, Color.argb(66, 107, 163, 255), 1f)
            setPadding(dp(11), dp(7), dp(11), dp(7))
            attachPressScale(this)
            setOnClickListener {
                haptic("light")
                openPinSetupSheet(isChanging = true) {}
            }
        }
        topBar.addView(
            pinBtn,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
        )

        val closeBtn = FrameLayout(this).apply {
            background = roundBg(vCardBg, 20f, vBorder, 1f)
            addView(
                VectorIconView(this@MainActivity, "close", Color.WHITE),
                FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
            )
            attachPressScale(this)
            setOnClickListener { haptic("light"); closeVault() }
        }
        topBar.addView(closeBtn, LinearLayout.LayoutParams(dp(38), dp(38)))
        mainCol.addView(topBar)

        // Inner Tabs (Hidden Contacts / Private Logs)
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBg(Color.argb(28, 255, 255, 255), 18f, vBorder, 0.8f)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val contentHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(34) + navBarHeight())
        }
        val tabContactsBtn = TextView(this)
        val tabLogsBtn = TextView(this)

        fun renderVaultContent() {
            val isC = vaultTab == "contacts"
            tabContactsBtn.apply {
                text = tr("Hidden Contacts", "الأسماء المخفية")
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(if (isC) Color.parseColor("#0C111E") else Color.WHITE)
                background = if (isC) roundBg(Color.WHITE, 14f) else null
                setPadding(0, dp(9), 0, dp(9))
            }
            tabLogsBtn.apply {
                text = tr("Private Logs", "السجل المخفي")
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(if (!isC) Color.parseColor("#0C111E") else Color.WHITE)
                background = if (!isC) roundBg(Color.WHITE, 14f) else null
                setPadding(0, dp(9), 0, dp(9))
            }

            contentHost.removeAllViews()
            if (isC) {
                val hiddenContacts = ArrayList<ContactItem>()
                val seen = HashSet<String>()
                for (c in allContacts) {
                    val pk = phoneKey(c.phone)
                    if (hiddenKeys.contains(pk) && seen.add(pk)) hiddenContacts.add(c)
                }
                for (pk in hiddenKeys) {
                    if (seen.add(pk)) {
                        val fromLog = allCalls.firstOrNull { phoneKey(it.phone) == pk }
                        val ph = fromLog?.phone ?: pk
                        val nm = fromLog?.name?.ifBlank { ph } ?: ph
                        hiddenContacts.add(ContactItem("tmp_$pk", nm, ph, false))
                    }
                }

                if (hiddenContacts.isEmpty()) {
                    contentHost.addView(TextView(this).apply {
                        text = tr(
                            "No hidden contacts yet.\nOpen any contact → More → Hide Contact.",
                            "لا توجد جهات اتصال مخفية بعد.\nافتح أي جهة اتصال ثم المزيد ثم إخفاء جهة الاتصال."
                        )
                        textSize = 13.5f
                        setTextColor(vSubColor)
                        gravity = Gravity.CENTER
                        setPadding(dp(16), dp(48), dp(16), dp(48))
                    })
                } else {
                    hiddenContacts.forEach { hc ->
                        val pk = phoneKey(hc.phone)
                        val card = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = roundBg(vCardBg, 20f, vBorder, 0.9f)
                            setPadding(dp(14), dp(12), dp(12), dp(12))
                            attachPressScale(this, 0.98f)
                            setOnClickListener {
                                haptic("light")
                                openContactDetail(hc, false)
                            }
                        }
                        val av = AvatarView(this).apply { setPhoto(getContactPhoto(hc.phone)) }
                        card.addView(av, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) })

                        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                        col.addView(TextView(this).apply {
                            text = hc.name.ifBlank { hc.phone }
                            textSize = 15f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.WHITE)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        col.addView(TextView(this).apply {
                            text = hc.phone
                            textSize = 12f
                            setTextColor(vSubColor)
                            textDirection = View.TEXT_DIRECTION_LTR
                            maxLines = 1
                        })
                        card.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

                        fun miniAct(ic: String, bg: Int, fg: Int, onClick: () -> Unit): FrameLayout {
                            return FrameLayout(this).apply {
                                background = roundBg(bg, 14f)
                                addView(
                                    VectorIconView(this@MainActivity, ic, fg),
                                    FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                                )
                                attachPressScale(this)
                                setOnClickListener { haptic("light"); onClick() }
                            }
                        }
                        card.addView(
                            miniAct("phone", Color.argb(46, 52, 208, 128), Color.parseColor("#54E69D")) {
                                placeCall(hc.phone)
                            },
                            LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(6) }
                        )
                        card.addView(
                            miniAct("whatsapp", Color.argb(42, 37, 211, 102), Color.parseColor("#4BE388")) {
                                openWhatsApp(hc.phone)
                            },
                            LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(6) }
                        )
                        card.addView(
                            miniAct("eye", Color.argb(42, 107, 163, 255), vAccent) {
                                hiddenKeys.remove(pk)
                                saveVaultPrefs()
                                rebuildPhoneRows()
                                rebuildContactRows()
                                renderStatsUI()
                                Toast.makeText(this, tr("Contact unhidden", "تم إظهار جهة الاتصال"), Toast.LENGTH_SHORT).show()
                                renderVaultContent()
                            },
                            LinearLayout.LayoutParams(dp(36), dp(36))
                        )

                        contentHost.addView(
                            card,
                            LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = dp(10) }
                        )
                    }
                }
            } else {
                val pLogs = allCalls.filter { isHiddenPhone(it.phone) }.take(80)
                if (pLogs.isEmpty()) {
                    contentHost.addView(TextView(this).apply {
                        text = tr("No private call logs", "لا يوجد سجل مكالمات مخفي")
                        textSize = 13.5f
                        setTextColor(vSubColor)
                        gravity = Gravity.CENTER
                        setPadding(dp(16), dp(48), dp(16), dp(48))
                    })
                } else {
                    pLogs.forEach { call ->
                        val card = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = roundBg(vCardBg, 18f, vBorder, 0.8f)
                            setPadding(dp(13), dp(11), dp(12), dp(11))
                            setOnClickListener {
                                haptic("light")
                                openContactDetail(call.name.ifBlank { call.phone }, call.phone)
                            }
                        }
                        card.addView(
                            CallDirBadge(this).apply { setCallType(call.type) },
                            LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(11) }
                        )
                        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                        col.addView(TextView(this).apply {
                            text = call.name.ifBlank { call.phone }
                            textSize = 14.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.WHITE)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        val subTxt = if (call.duration >= 1) "${fmtFullDateTime(call.date)} • ${fmtDur(call.duration)}"
                        else fmtFullDateTime(call.date)
                        col.addView(TextView(this).apply {
                            text = subTxt
                            textSize = 11.5f
                            setTextColor(vSubColor)
                            maxLines = 1
                        })
                        card.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

                        if (call.recUri != null) {
                            val uriStr = call.recUri!!
                            val playBtn = FrameLayout(this).apply {
                                background = roundBg(Color.argb(52, 107, 163, 255), 18f)
                                addView(
                                    VectorIconView(
                                        this@MainActivity,
                                        if (playingRecUri == uriStr && mediaPlayer?.isPlaying == true) "pause" else "play",
                                        Color.WHITE
                                    ),
                                    FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                                )
                                attachPressScale(this)
                                setOnClickListener {
                                    haptic("light")
                                    togglePlayRec(uriStr, call.name.ifBlank { call.phone })
                                    renderVaultContent()
                                }
                            }
                            card.addView(playBtn, LinearLayout.LayoutParams(dp(36), dp(36)))
                        }
                        contentHost.addView(
                            card,
                            LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = dp(8) }
                        )
                    }
                }
            }
        }

        tabContactsBtn.setOnClickListener { haptic("light"); vaultTab = "contacts"; renderVaultContent() }
        tabLogsBtn.setOnClickListener { haptic("light"); vaultTab = "logs"; renderVaultContent() }
        tabBar.addView(tabContactsBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        tabBar.addView(tabLogsBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        mainCol.addView(
            tabBar,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16), dp(4), dp(16), dp(10)) }
        )

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(contentHost)
        }
        mainCol.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        renderVaultContent()

        overlay.addView(
            mainCol,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        vaultOverlay = overlay
        rootFrame.addView(
            overlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeVault(immediate: Boolean = false) {
        val ov = vaultOverlay ?: return
        vaultOverlay = null
        if (immediate) {
            rootFrame.removeView(ov)
            return
        }
        ov.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f).setDuration(160)
            .withEndAction { rootFrame.removeView(ov) }.start()
    }

    // =========================================================================
    //  ADVANCED STATS ENGINE (EXCLUDES HIDDEN CONTACTS + CONNECTED VS ATTEMPTS)
    // =========================================================================
    private class TopAgg(val pk: String, var name: String, var phone: String, var calls: Int, var sec: Int)

    private fun renderStatsUI() {
        if (!::statsContent.isInitialized) return
        statsContent.removeAllViews()
        val t = th()

        // Privacy guarantee: hidden contacts never appear in Stats
        val statsSource = if (archivedCallsForStats.size >= allCalls.size) archivedCallsForStats else allCalls
        val visibleCalls = statsSource.filter { !isHiddenPhone(it.phone) }
        val cutoff = when (statsPeriod) {
            "1" -> Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            "7" -> System.currentTimeMillis() - 7L * 86_400_000L
            "30" -> System.currentTimeMillis() - 30L * 86_400_000L
            else -> 0L
        }
        val periodCalls = if (cutoff > 0L) visibleCalls.filter { it.date >= cutoff } else visibleCalls
        val connected = periodCalls.filter { it.duration >= 1 }
        val outConnected = connected.filter { it.type == "outgoing" }
        val inConnected = connected.filter { it.type == "incoming" }
        val outAttempts = periodCalls.count { it.type == "outgoing" && it.duration == 0 }
        val missedCount = periodCalls.count { it.type == "missed" || it.type == "rejected" }
        val recCount = periodCalls.count { it.recUri != null }

        statsSubTv?.text = if (isAr()) {
            "${connected.size} مكالمة مكتملة • $recCount مسجّلة"
        } else {
            "${connected.size} connected • $recCount recorded"
        }

        if (periodCalls.isEmpty()) {
            statsContent.addView(TextView(this).apply {
                text = tr("No call data for this period", "لا توجد بيانات مكالمات في هذه الفترة")
                textSize = 14f
                setTextColor(t.textMuted)
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(64), dp(20), dp(64))
            })
            return
        }

        val totalTalkSec = connected.sumOf { it.duration }
        val outTalkSec = outConnected.sumOf { it.duration }
        val inTalkSec = inConnected.sumOf { it.duration }
        val cal = Calendar.getInstance()
        val dayCounts = HashMap<String, Int>()
        val dayTs = HashMap<String, Long>()
        val hourBuckets = IntArray(24)
        for (c in connected) {
            cal.timeInMillis = c.date
            val dk = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
            dayCounts[dk] = (dayCounts[dk] ?: 0) + 1
            dayTs[dk] = c.date
            val hr = cal.get(Calendar.HOUR_OF_DAY)
            if (hr in 0..23) hourBuckets[hr]++
        }
        val activeDays = max(1, dayCounts.size)
        val dailyAvgSec = totalTalkSec / activeDays
        val avgCallSec = if (connected.isNotEmpty()) totalTalkSec / connected.size else 0
        val answerRate = if (periodCalls.isNotEmpty()) ((connected.size * 100f) / periodCalls.size).roundToInt() else 0
        val longestCall = connected.maxByOrNull { it.duration }
        val busiestEntry = dayCounts.maxByOrNull { it.value }
        val uniquePeople = connected.map { phoneKey(it.phone) }.toSet().size

        // ---- CARD 1: HERO TALK TIME (100% CENTERED & SYMMETRIC) ----
        val heroCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = glassCardBg(24f)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        heroCard.addView(
            TextView(this).apply {
                text = tr("Total Talk Time", "إجمالي وقت المكالمات")
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.textSub)
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        heroCard.addView(
            TextView(this).apply {
                text = fmtDur(totalTalkSec)
                textSize = 32f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.accent)
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, dp(8))
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val equiv = fmtTalkEquiv(totalTalkSec)
        if (equiv.isNotEmpty()) {
            heroCard.addView(
                TextView(this).apply {
                    text = equiv
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.accent)
                    gravity = Gravity.CENTER
                    background = roundBg(t.accentSoft, 12f)
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(14) }
            )
        }

        val subMetrics = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun smallStat(valStr: String, lblStr: String): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = roundBg(t.surfaceAlt, 14f, t.border, 0.6f)
                setPadding(dp(6), dp(10), dp(6), dp(10))
                addView(
                    TextView(this@MainActivity).apply {
                        text = valStr
                        textSize = 14f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(t.text)
                        gravity = Gravity.CENTER
                        maxLines = 1
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
                addView(
                    TextView(this@MainActivity).apply {
                        text = lblStr
                        textSize = 11f
                        setTextColor(t.textSub)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        setPadding(0, dp(3), 0, 0)
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            }
        }
        subMetrics.addView(smallStat(fmtDur(avgCallSec), tr("Avg Call", "متوسط المكالمة")), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        subMetrics.addView(smallStat(fmtDur(dailyAvgSec), tr("Daily Avg", "المتوسط اليومي")), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8) })
        subMetrics.addView(smallStat(dayCounts.size.toString(), tr("Active Days", "أيام النشاط")), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8) })
        heroCard.addView(subMetrics, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Outgoing vs Incoming Talk Time split bar (zero colliding labels!)
        if (totalTalkSec > 0) {
            val outW = max(0.08f, outTalkSec.toFloat() / totalTalkSec.toFloat())
            val inW = max(0.08f, inTalkSec.toFloat() / totalTalkSec.toFloat())
            val splitBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            }
            splitBar.addView(View(this).apply { background = roundBg(t.green, 5f) }, LinearLayout.LayoutParams(0, dp(7), outW))
            splitBar.addView(View(this), LinearLayout.LayoutParams(dp(4), dp(7)))
            splitBar.addView(View(this).apply { background = roundBg(t.accent, 5f) }, LinearLayout.LayoutParams(0, dp(7), inW))
            heroCard.addView(
                splitBar,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(14); bottomMargin = dp(7) }
            )
            val splitLbls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            splitLbls.addView(
                TextView(this).apply {
                    text = if (isAr()) "صادرة: ${fmtDur(outTalkSec)}" else "Outgoing: ${fmtDur(outTalkSec)}"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.green)
                    gravity = Gravity.START
                    textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                    maxLines = 1
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            splitLbls.addView(
                TextView(this).apply {
                    text = if (isAr()) "واردة: ${fmtDur(inTalkSec)}" else "Incoming: ${fmtDur(inTalkSec)}"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.accent)
                    gravity = Gravity.END
                    textAlignment = View.TEXT_ALIGNMENT_VIEW_END
                    maxLines = 1
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            heroCard.addView(splitLbls, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        statsContent.addView(
            heroCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        )

        // ---- CARD 2: 2x2 CLEAN CENTERED KPI GRID (WITH ANSWER RATE %) ----
        fun kpiCard(valStr: String, valColor: Int, titleStr: String, subStr: String): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = glassCardBg(22f)
                setPadding(dp(14), dp(15), dp(14), dp(15))
                addView(
                    TextView(this@MainActivity).apply {
                        text = valStr
                        textSize = 24f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(valColor)
                        gravity = Gravity.CENTER
                        maxLines = 1
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
                addView(
                    TextView(this@MainActivity).apply {
                        text = titleStr
                        textSize = 13f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(t.text)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        setPadding(0, dp(4), 0, dp(3))
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
                addView(
                    TextView(this@MainActivity).apply {
                        text = subStr
                        textSize = 11f
                        setTextColor(t.textSub)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            }
        }

        val gridRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        gridRow1.addView(
            kpiCard(
                "$answerRate%",
                t.green,
                tr("Answer Rate", "نسبة الرد"),
                if (isAr()) "${connected.size} من ${periodCalls.size} محاولة" else "${connected.size} of ${periodCalls.size} tries"
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        gridRow1.addView(
            kpiCard(
                connected.size.toString(),
                t.text,
                tr("Connected Calls", "مكالمات اترد عليها"),
                if (isAr()) "$outAttempts بدون رد • $missedCount فائتة" else "$outAttempts no-ans • $missedCount missed"
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        )
        statsContent.addView(
            gridRow1,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        )

        val busiestDateStr = busiestEntry?.let {
            val ts = dayTs[it.key] ?: 0L
            SimpleDateFormat("d MMM", if (isAr()) Locale("ar") else Locale.US).format(Date(ts))
        } ?: "-"
        val gridRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        gridRow2.addView(
            kpiCard(
                if (longestCall != null) fmtDur(longestCall.duration) else "0s",
                t.accent,
                tr("Longest Call", "أطول مكالمة"),
                longestCall?.name?.ifBlank { longestCall.phone } ?: "-"
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        gridRow2.addView(
            kpiCard(
                "${busiestEntry?.value ?: 0}",
                t.green,
                tr("Busiest Day", "أكتر يوم مزدحم"),
                if (isAr()) "$busiestDateStr • $uniquePeople شخص" else "$busiestDateStr • $uniquePeople people"
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        )
        statsContent.addView(
            gridRow2,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        )

        // ---- CARD 3: TOP 5 PEOPLE (CONSISTENT ALIGNMENT + PROGRESS BARS) ----
        val topCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(24f)
            setPadding(dp(18), dp(16), dp(18), dp(14))
        }
        val topHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topHead.addView(
            TextView(this).apply {
                text = tr("Top 5 People", "أكتر 5 أشخاص بتكلمهم")
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.text)
                gravity = Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        val modeWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(t.surfaceAlt, 14f, t.border, 0.8f)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        fun modeSeg(id: String, lbl: String): TextView {
            val active = (topMode == id)
            return TextView(this).apply {
                text = lbl
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (active) Color.WHITE else t.textSub)
                background = if (active) roundBg(t.accent, 11f) else null
                setPadding(dp(10), dp(4), dp(10), dp(4))
                attachPressScale(this)
                setOnClickListener {
                    if (topMode != id) {
                        haptic("light")
                        topMode = id
                        renderStatsUI()
                    }
                }
            }
        }
        modeWrap.addView(modeSeg("time", tr("Duration", "المدة")))
        modeWrap.addView(modeSeg("calls", tr("Calls", "العدد")))
        topHead.addView(modeWrap)
        topCard.addView(topHead, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(10)
        })

        val aggMap = HashMap<String, TopAgg>()
        for (c in connected) {
            val pk = phoneKey(c.phone)
            val a = aggMap.getOrPut(pk) { TopAgg(pk, c.name.ifBlank { c.phone }, c.phone, 0, 0) }
            if (a.name == a.phone && c.name.isNotBlank()) a.name = c.name
            a.calls++
            a.sec += c.duration
        }
        val ranked = aggMap.values.sortedByDescending { if (topMode == "time") it.sec else it.calls }.take(5)
        val topMax = max(1, ranked.firstOrNull()?.let { if (topMode == "time") it.sec else it.calls } ?: 1)
        ranked.forEachIndexed { idx, p ->
            val itemWrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(9), 0, dp(9))
                attachPressScale(this, 0.98f)
                setOnClickListener {
                    haptic("light")
                    openContactDetail(p.name, p.phone)
                }
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val av = AvatarView(this).apply { setPhoto(getContactPhoto(p.phone)) }
            row.addView(av, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })

            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            info.addView(
                TextView(this).apply {
                    text = "${idx + 1}. ${p.name}"
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.text)
                    gravity = Gravity.START
                    textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            info.addView(
                TextView(this).apply {
                    text = if (isAr()) "${p.calls} مكالمة مكتملة" else "${p.calls} connected calls"
                    textSize = 11.5f
                    setTextColor(t.textSub)
                    gravity = Gravity.START
                    textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                    maxLines = 1
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) })

            row.addView(
                TextView(this).apply {
                    text = if (topMode == "time") fmtDur(p.sec) else "${p.calls}"
                    textSize = 13.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.accent)
                    maxLines = 1
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            itemWrap.addView(row)

            // Visual relative bar under each person
            val ratio = ((if (topMode == "time") p.sec else p.calls).toFloat() / topMax.toFloat()).coerceIn(0.06f, 1f)
            val barTrack = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = roundBg(t.surfaceAlt, 4f)
            }
            barTrack.addView(View(this).apply { background = roundBg(if (idx == 0) t.accent else t.green, 4f) }, LinearLayout.LayoutParams(0, dp(4), ratio))
            if (ratio < 1f) barTrack.addView(View(this), LinearLayout.LayoutParams(0, dp(4), 1f - ratio))
            itemWrap.addView(
                barTrack,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4)).apply {
                    marginStart = dp(52)
                    topMargin = dp(6)
                }
            )

            topCard.addView(itemWrap)
            if (idx < ranked.lastIndex && showDividers) {
                topCard.addView(View(this).apply { setBackgroundColor(t.divider) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
                    marginStart = dp(52)
                })
            }
        }
        statsContent.addView(
            topCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        )

        // ---- CARD 4: 24-HOUR PEAK ACTIVITY (PERFECT EDGE-ALIGNED AXIS) ----
        val peakHour = hourBuckets.indices.maxByOrNull { hourBuckets[it] } ?: -1
        val peakVal = if (peakHour >= 0) hourBuckets[peakHour] else 0
        fun fmtHourLabel(h: Int): String {
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            return if (isAr()) {
                if (h < 12) "$h12 ص" else "$h12 م"
            } else {
                if (h < 12) "$h12 AM" else "$h12 PM"
            }
        }

        val peakCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(24f)
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        val peakHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        peakHead.addView(
            TextView(this).apply {
                text = tr("Peak Calling Hours", "أوقات نشاطك")
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.text)
                gravity = Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        if (peakVal > 0) {
            peakHead.addView(TextView(this).apply {
                text = if (isAr()) "الذروة: ${fmtHourLabel(peakHour)} ($peakVal)"
                else "Peak: ${fmtHourLabel(peakHour)} ($peakVal)"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.accent)
                background = roundBg(t.accentSoft, 10f)
                setPadding(dp(9), dp(4), dp(9), dp(4))
            })
        }
        peakCard.addView(peakHead, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(14)
        })

        val barChart = MiniBarChartView(this).apply {
            values = hourBuckets
            hotIndex = if (peakVal > 0) peakHour else -1
        }
        peakCard.addView(barChart, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(88)))

        val axisRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(0, dp(6), 0, 0)
        }
        val axisHours = listOf(0, 6, 12, 18, 23)
        axisHours.forEachIndexed { idx, hr ->
            axisRow.addView(
                TextView(this).apply {
                    text = fmtHourLabel(hr)
                    textSize = 10.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.textMuted)
                    gravity = when (idx) {
                        0 -> Gravity.LEFT
                        axisHours.lastIndex -> Gravity.RIGHT
                        else -> Gravity.CENTER
                    }
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        peakCard.addView(axisRow)
        statsContent.addView(peakCard)
    }

    // =========================================================================
    //  SETTINGS SCREEN (QUIET-LUXURY, ZERO VAULT TRACE, UNBLOCK-ONLY LIST)
    // =========================================================================
    private fun openSettings() {
        closeSettings(true)
        val t = th()

        val overlay = FrameLayout(this).apply {
            background = appBgDrawable()
            isClickable = true
            isFocusable = true
            elevation = dpF(28f)
            layoutDirection = if (isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            alpha = 0f
            translationY = dpF(24f)
        }

        val rootCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Frosted Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassHeaderBg()
            setPadding(dp(16), statusBarHeight() + dp(12), dp(16), dp(14))
        }
        val backBtn = FrameLayout(this).apply {
            background = roundBg(t.surfaceAlt, 20f, t.border, 0.9f)
            addView(
                VectorIconView(this@MainActivity, "back", t.text),
                FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
            )
            attachPressScale(this)
            setOnClickListener { haptic("light"); closeSettings() }
        }
        topBar.addView(backBtn, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
        topBar.addView(TextView(this).apply {
            text = tr("Settings", "الإعدادات")
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
        })
        rootCol.addView(topBar)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(36) + navBarHeight())
        }

        fun sectionTitle(txt: String) {
            body.addView(TextView(this).apply {
                text = txt
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.textSub)
                setPadding(dp(6), dp(10), dp(6), dp(8))
            })
        }

        fun makeCard(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardBg(24f)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }

        fun addDivider(card: LinearLayout) {
            card.addView(View(this).apply { setBackgroundColor(t.divider) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1))
        }

        fun toggleRow(
            title: String,
            subtitle: String,
            checked: Boolean,
            onToggle: (Boolean) -> Unit
        ): LinearLayout {
            var state = checked
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(12), 0, dp(12))
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(TextView(this).apply {
                text = title
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.text)
            })
            if (subtitle.isNotEmpty()) {
                col.addView(TextView(this).apply {
                    text = subtitle
                    textSize = 11.5f
                    setTextColor(t.textSub)
                    setPadding(0, dp(2), 0, 0)
                })
            }
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(12) })

            val track = FrameLayout(this).apply {
                layoutDirection = View.LAYOUT_DIRECTION_LTR
            }
            val knob = View(this).apply { background = roundBg(Color.WHITE, 12f) }
            track.addView(knob, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER_VERTICAL).apply {
                marginStart = dp(3)
            })
            fun syncVisual(anim: Boolean) {
                track.background = roundBg(if (state) t.accent else t.chipBg, 15f, if (state) 0 else t.border, 1f)
                val targetX = if (state) dpF(20f) else 0f
                if (anim) knob.animate().translationX(targetX).setDuration(160).start()
                else knob.translationX = targetX
            }
            syncVisual(false)
            row.addView(track, LinearLayout.LayoutParams(dp(48), dp(28)))

            row.setOnClickListener {
                haptic("light")
                state = !state
                syncVisual(true)
                onToggle(state)
            }
            return row
        }

        fun choiceRow(
            title: String,
            options: List<Pair<String, String>>,
            selected: String,
            onSelect: (String) -> Unit
        ): LinearLayout {
            val wrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(11), 0, dp(11))
            }
            wrap.addView(TextView(this).apply {
                text = title
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.text)
                setPadding(0, 0, 0, dp(8))
            })
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            options.forEachIndexed { idx, (key, lbl) ->
                val active = key == selected
                val btn = TextView(this).apply {
                    text = lbl
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(if (active) t.chipActiveText else t.text)
                    background = if (active) roundBg(t.chipActiveBg, 13f) else roundBg(t.surfaceAlt, 13f, t.border, 0.8f)
                    setPadding(dp(8), dp(9), dp(8), dp(9))
                    attachPressScale(this)
                    setOnClickListener {
                        if (key != selected) {
                            haptic("light")
                            onSelect(key)
                        }
                    }
                }
                row.addView(btn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(8)
                })
            }
            wrap.addView(row)
            return wrap
        }

        // ---- SECTION 1: THEMES & APPEARANCE ----
        sectionTitle(tr("THEMES & APPEARANCE", "الثيمات والتخصيص"))
        val appCard = makeCard()

        // Calm Color Themes Palette (6 curated presets)
        val themeBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        themeBox.addView(TextView(this).apply {
            text = tr("Color Theme", "ثيم الألوان")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
            setPadding(0, 0, 0, dp(10))
        })
        val themePresetsList = listOf(
            Triple("ocean", tr("Ocean", "أزرق هادي"), Color.parseColor("#2563EB")),
            Triple("sage", tr("Sage", "زيتي هادي"), Color.parseColor("#1E825A")),
            Triple("lavender", tr("Lavender", "بنفسجي ناعم"), Color.parseColor("#6D4AFF")),
            Triple("sand", tr("Warm Sand", "رملي دافي"), Color.parseColor("#B4691E")),
            Triple("rose", tr("Rose", "وردي باهت"), Color.parseColor("#C4457A")),
            Triple("mono", tr("Mono", "أحادي فخم"), Color.parseColor("#52525B"))
        )
        val themeScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val themeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((key, label, dotCol) in themePresetsList) {
            val active = (themePreset == key)
            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundBg(
                    if (active) t.accentSoft else t.surfaceAlt,
                    14f,
                    if (active) dotCol else t.border,
                    if (active) 1.5f else 0.8f
                )
                setPadding(dp(10), dp(7), dp(12), dp(7))
                attachPressScale(this)
                setOnClickListener {
                    haptic("light")
                    if (themePreset != key) {
                        themePreset = key
                        cachedThemeKey = ""
                        cachedThemeObj = null
                        cachedRowPaints = null
                        monogramCache.evictAll()
                        prefs.edit().putString("theme_preset", themePreset).apply()
                        setupEdgeToEdge()
                        closeSettings(true)
                        recreateUI()
                        openSettings()
                    }
                }
            }
            val dot = View(this).apply { background = roundBg(dotCol, 8f) }
            pill.addView(dot, LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(7) })
            pill.addView(TextView(this).apply {
                text = label
                textSize = 12f
                typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (active) t.text else t.textSub)
            })
            themeRow.addView(pill, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            })
        }
        themeScroll.addView(themeRow)
        themeBox.addView(themeScroll)
        appCard.addView(themeBox)

        addDivider(appCard)
        appCard.addView(
            toggleRow(
                tr("Dark Mode", "الوضع الداكن"),
                tr("True black OLED with smoked glass", "أسود OLED صريح مع زجاج دخاني هادي"),
                isDark
            ) {
                isDark = it
                cachedThemeKey = ""
                cachedThemeObj = null
                cachedRowPaints = null
                monogramCache.evictAll()
                prefs.edit().putBoolean("dark", isDark).apply()
                setupEdgeToEdge()
                closeSettings(true)
                recreateUI()
                openSettings()
            }
        )
        addDivider(appCard)
        appCard.addView(
            choiceRow(
                tr("Glass Effect", "أسلوب الزجاج"),
                listOf(
                    "soft" to tr("Soft", "ناعم"),
                    "frosted" to tr("Frosted", "واضح"),
                    "flat" to tr("Minimal", "أملس")
                ),
                glassStyle
            ) {
                glassStyle = it
                prefs.edit().putString("glass_style", glassStyle).apply()
                closeSettings(true)
                recreateUI()
                openSettings()
            }
        )
        addDivider(appCard)
        appCard.addView(
            choiceRow(
                tr("Bottom Bar Style", "شكل الشريط السفلي"),
                listOf(
                    "floating" to tr("Floating", "عائم"),
                    "docked" to tr("Docked", "مقفول من تحت")
                ),
                dockStyle
            ) {
                dockStyle = it
                prefs.edit().putString("dock_style", dockStyle).apply()
                closeSettings(true)
                recreateUI()
                openSettings()
            }
        )
        addDivider(appCard)
        appCard.addView(
            choiceRow(
                tr("Avatar Shape", "شكل صور الأسماء"),
                listOf(
                    "squircle" to tr("Squircle", "مربع ناعم"),
                    "circle" to tr("Circle", "دائري"),
                    "rounded" to tr("Rounded", "حواف خفيفة")
                ),
                avatarShape
            ) {
                avatarShape = it
                avatarSquircle = (it != "circle")
                cachedRowPaints = null
                monogramCache.evictAll()
                avatarThumbCache.evictAll()
                prefs.edit().putString("avatar_shape", avatarShape).putBoolean("squircle", avatarSquircle).apply()
                phoneAdapter.notifyDataSetChanged()
                contactsAdapter.notifyDataSetChanged()
                openSettings()
            }
        )
        addDivider(appCard)
        appCard.addView(
            choiceRow(
                tr("Avatar Colors", "ألوان الحروف"),
                listOf(
                    "pastel" to tr("Calm Pastel", "باستيل هادي"),
                    "unified" to tr("Theme Tint", "لون الثيم")
                ),
                if (avatarUnifiedColor) "unified" else "pastel"
            ) {
                avatarUnifiedColor = (it == "unified")
                monogramCache.evictAll()
                prefs.edit().putBoolean("avatar_unified", avatarUnifiedColor).apply()
                phoneAdapter.notifyDataSetChanged()
                contactsAdapter.notifyDataSetChanged()
                openSettings()
            }
        )
        addDivider(appCard)
        appCard.addView(
            choiceRow(
                tr("Font Size", "حجم الخط"),
                listOf(
                    "small" to tr("Small", "صغير"),
                    "normal" to tr("Normal", "عادي"),
                    "large" to tr("Large", "كبير")
                ),
                fontSizeMode
            ) {
                fontSizeMode = it
                cachedRowPaints = null
                prefs.edit().putString("font_size", fontSizeMode).apply()
                phoneListView.recycledViewPool.clear()
                contactsListView.recycledViewPool.clear()
                phoneListView.adapter = phoneAdapter
                contactsListView.adapter = contactsAdapter
                openSettings()
            }
        )
        addDivider(appCard)
        appCard.addView(
            toggleRow(
                tr("Compact Rows", "صفوف مضغوطة"),
                tr("Smaller row height to fit more calls & contacts", "تصغير ارتفاع الصفوف لعرض عدد أكبر على الشاشة"),
                compactMode
            ) {
                compactMode = it
                cachedRowPaints = null
                monogramCache.evictAll()
                avatarThumbCache.evictAll()
                prefs.edit().putBoolean("compact_mode", compactMode).apply()
                phoneListView.recycledViewPool.clear()
                contactsListView.recycledViewPool.clear()
                phoneListView.adapter = phoneAdapter
                contactsListView.adapter = contactsAdapter
            }
        )
        addDivider(appCard)
        appCard.addView(
            toggleRow(
                tr("Show Row Dividers", "إظهار الخطوط الفاصلة"),
                tr("Subtle hairlines between contacts and calls", "إظهار أو إخفاء الخطوط بين جهات الاتصال والمكالمات"),
                showDividers
            ) {
                showDividers = it
                prefs.edit().putBoolean("show_dividers", showDividers).apply()
                phoneAdapter.notifyDataSetChanged()
                contactsAdapter.notifyDataSetChanged()
            }
        )
        addDivider(appCard)
        appCard.addView(
            choiceRow(
                tr("Language", "اللغة"),
                listOf("auto" to tr("Auto", "تلقائي"), "ar" to "العربية", "en" to "English"),
                langMode
            ) {
                langMode = it
                prefs.edit().putString("lang", langMode).apply()
                closeSettings(true)
                recreateUI()
                openSettings()
            }
        )
        body.addView(appCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        // ---- SECTION 2: CALLING & BEHAVIOR ----
        sectionTitle(tr("CALLING & BEHAVIOR", "المكالمات والسلوك"))
        val callCard = makeCard()
        callCard.addView(
            choiceRow(
                tr("Tap Contact / Call Row", "عند الضغط على جهة اتصال"),
                listOf("detail" to tr("Open Details", "فتح التفاصيل"), "call" to tr("Call Directly", "اتصال مباشر")),
                tapAction
            ) {
                tapAction = it
                prefs.edit().putString("tap_action", tapAction).apply()
                openSettings()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("Confirm Before Calling", "تأكيد قبل الاتصال"),
                tr("Ask confirmation before placing a call", "إظهار نافذة تأكيد أنيقة قبل بدء المكالمة"),
                confirmDirectCall
            ) {
                confirmDirectCall = it
                prefs.edit().putBoolean("confirm_call", confirmDirectCall).apply()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("Group Repeated Calls", "تجميع المكالمات المتكررة"),
                tr("Combine consecutive calls from the same number", "دمج المكالمات المتكررة لنفس الشخص في نفس اليوم"),
                groupCalls
            ) {
                groupCalls = it
                prefs.edit().putBoolean("group_calls", groupCalls).apply()
                rebuildPhoneRows()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("Show SIM Badge", "إظهار شارة الشريحة SIM"),
                tr("Display SIM 1 / SIM 2 next to calls", "عرض رقم الشريحة بجانب كل مكالمة"),
                showSimBadge
            ) {
                showSimBadge = it
                prefs.edit().putBoolean("show_sim", showSimBadge).apply()
                phoneAdapter.notifyDataSetChanged()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("Haptic Feedback", "اهتزاز اللمس"),
                tr("Crisp tactile feel on keypad and actions", "استجابة لمسية ناعمة على الأزرار"),
                hapticsEnabled
            ) {
                hapticsEnabled = it
                prefs.edit().putBoolean("haptics", hapticsEnabled).apply()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("Show Seconds in Call Time", "إظهار الثواني في توقيت المكالمة"),
                tr("Show seconds on timestamps (call duration always shows seconds)", "عرض الثواني في ساعة المكالمة (مدة المكالمة تظل بالثانية دائماً)"),
                showTimeSeconds
            ) {
                showTimeSeconds = it
                prefs.edit().putBoolean("show_time_seconds", showTimeSeconds).apply()
                rebuildPhoneRows()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("24-Hour Time Format", "نظام 24 ساعة"),
                tr("Display call times as 14:30 instead of 2:30 PM", "عرض التوقيت بنظام 24 ساعة (مثل 14:30 بدلاً من ص / م)"),
                use24HourTime
            ) {
                use24HourTime = it
                prefs.edit().putBoolean("use_24h", use24HourTime).apply()
                rebuildPhoneRows()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("Hide Unanswered Outgoing Calls", "إخفاء المكالمات الصادرة بدون رد"),
                tr("Keep main call log clean while keeping full history inside contact details", "تنظيف السجل الرئيسي من الرنات التي لم يُرد عليها مع حفظها داخل صفحة الشخص"),
                hideUnansweredCalls
            ) {
                hideUnansweredCalls = it
                prefs.edit().putBoolean("hide_unanswered", hideUnansweredCalls).apply()
                rebuildPhoneRows()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("Play Recordings on Earpiece", "تشغيل التسجيل على سماعة الأذن تلقائياً"),
                tr("Start call recordings privately on earpiece instead of speaker", "فتح تسجيلات المكالمات للخصوصية على سماعة الأذن بدلاً من السبيكر"),
                recDefaultEarpiece
            ) {
                recDefaultEarpiece = it
                audioEarpiece = it
                prefs.edit().putBoolean("rec_earpiece", recDefaultEarpiece).apply()
            }
        )
        addDivider(callCard)
        callCard.addView(
            toggleRow(
                tr("Missed Call Notifications", "إشعارات المكالمات الفائتة"),
                tr("Show a standalone Kdial card per caller with Call & WhatsApp buttons", "إظهار كارت إشعار مستقل لكل متصل فائت مع زراري اتصال وواتساب"),
                missedNotifEnabled
            ) {
                missedNotifEnabled = it
                prefs.edit().putBoolean("missed_notif", missedNotifEnabled).apply()
                if (!it) clearMissedCallNotifications()
            }
        )
        addDivider(callCard)
        val listenerGranted = isNotificationListenerEnabled()
        callCard.addView(
            toggleRow(
                tr("Block Other Dialers' Missed Alerts", "منع إشعارات المكالمات الفائتة الأخرى"),
                if (suppressOtherMissed && listenerGranted) {
                    tr("Active — automatically hides other phone apps' missed call alerts", "مفعّل — يمسح تلقائياً إشعارات المكالمات الفائتة من أي تطبيق اتصال تاني")
                } else {
                    tr("Tap to enable Notification Access so only Kdial shows missed calls", "فعّل صلاحية الوصول للإشعارات عشان يظهر إشعار Kdial بس")
                },
                suppressOtherMissed && listenerGranted
            ) { on ->
                suppressOtherMissed = on
                prefs.edit().putBoolean("suppress_other_missed", suppressOtherMissed).apply()
                if (on && !isNotificationListenerEnabled()) {
                    openNotificationAccessSettings()
                }
            }
        )
        addDivider(callCard)
        callCard.addView(
            choiceRow(
                tr("Default Country Code (WhatsApp / Telegram)", "كود الدولة الافتراضي (واتساب / تليجرام)"),
                listOf("+20" to "+20", "+966" to "+966", "+971" to "+971", "+1" to "+1"),
                countryCode
            ) {
                countryCode = it
                prefs.edit().putString("cc", countryCode).apply()
                openSettings()
            }
        )
        body.addView(callCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        // ---- SECTION 3: CALL PROTECTION (UNBLOCK-ONLY LIST) ----
        sectionTitle(tr("CALL PROTECTION", "حماية المكالمات"))
        val blkCard = makeCard()
        val roleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { haptic("light"); requestCallScreeningRole() }
        }
        val roleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        roleCol.addView(TextView(this).apply {
            text = tr("Activate Call Blocker", "تفعيل حاجب المكالمات")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.accent)
        })
        roleCol.addView(TextView(this).apply {
            text = tr("Set Kdial as Caller ID & Spam app", "تعيين Kdial كتطبيق حظر المكالمات الافتراضي")
            textSize = 11.5f
            setTextColor(t.textSub)
        })
        roleRow.addView(roleCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        blkCard.addView(roleRow)
        addDivider(blkCard)

        blkCard.addView(
            toggleRow(
                tr("Block Unknown / Private Numbers", "حظر الأرقام المجهولة والخاصة"),
                tr("Reject hidden caller IDs automatically", "رفض المكالمات التي لا يظهر لها رقم تلقائياً"),
                blockUnknown
            ) {
                blockUnknown = it
                saveBlocklistPrefs()
            }
        )
        addDivider(blkCard)

        blkCard.addView(TextView(this).apply {
            text = tr("Blocked Numbers (${blockedNumbers.size})", "الأرقام المحظورة (${blockedNumbers.size})")
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.textSub)
            setPadding(0, dp(12), 0, dp(8))
        })

        if (blockedNumbers.isEmpty()) {
            blkCard.addView(TextView(this).apply {
                text = tr(
                    "No blocked numbers. You can block any number from its contact page.",
                    "لا توجد أرقام محظورة. يمكنك حظر أي رقم من صفحة جهة الاتصال الخاصة به."
                )
                textSize = 12.5f
                setTextColor(t.textMuted)
                setPadding(0, dp(2), 0, dp(10))
            })
        } else {
            blockedNumbers.toList().forEachIndexed { idx, pk ->
                val cName = contactsByKey[pk]?.name
                val bRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(8), 0, dp(8))
                }
                val bInfo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                bInfo.addView(TextView(this).apply {
                    text = cName ?: pk
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.text)
                })
                if (cName != null) {
                    bInfo.addView(TextView(this).apply {
                        text = pk
                        textSize = 11.5f
                        setTextColor(t.textSub)
                        textDirection = View.TEXT_DIRECTION_LTR
                    })
                }
                bRow.addView(bInfo, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

                val unblkBtn = TextView(this).apply {
                    text = tr("Unblock", "إلغاء الحظر")
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(t.green)
                    background = roundBg(t.greenSoft, 12f)
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    attachPressScale(this)
                    setOnClickListener {
                        haptic("light")
                        blockedNumbers.remove(pk)
                        saveBlocklistPrefs()
                        Toast.makeText(this@MainActivity, tr("Unblocked", "تم إلغاء الحظر"), Toast.LENGTH_SHORT).show()
                        openSettings()
                    }
                }
                bRow.addView(unblkBtn)
                blkCard.addView(bRow)
                if (idx < blockedNumbers.size - 1) addDivider(blkCard)
            }
        }
        body.addView(blkCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        // ---- SECTION 4: BACKUP ----
        sectionTitle(tr("BACKUP", "النسخ الاحتياطي"))
        val bakCard = makeCard()
        val expRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
            attachPressScale(this, 0.98f)
            setOnClickListener { haptic("light"); exportContactsVcf() }
        }
        val expIcon = FrameLayout(this).apply {
            background = roundBg(t.accentSoft, 13f)
            addView(
                VectorIconView(this@MainActivity, "export", t.accent),
                FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
            )
        }
        expRow.addView(expIcon, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(12) })
        val expCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        expCol.addView(TextView(this).apply {
            text = tr("Export Contacts (.vcf)", "تصدير جهات الاتصال (.vcf)")
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(t.text)
        })
        expCol.addView(TextView(this).apply {
            text = tr("Save a clean backup file of your contacts", "حفظ نسخة احتياطية كاملة من أسمائك")
            textSize = 11.5f
            setTextColor(t.textSub)
        })
        expRow.addView(expCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bakCard.addView(expRow)
        body.addView(bakCard)

        scroll.addView(body)
        rootCol.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        overlay.addView(
            rootCol,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        settingsOverlay = overlay
        rootFrame.addView(
            overlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.animate().alpha(1f).translationY(0f).setDuration(210)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeSettings(immediate: Boolean = false) {
        val ov = settingsOverlay ?: return
        settingsOverlay = null
        if (immediate) {
            rootFrame.removeView(ov)
            return
        }
        ov.animate().alpha(0f).translationY(dpF(20f)).setDuration(160)
            .withEndAction { rootFrame.removeView(ov) }.start()
    }
}

// ==================== STANDALONE MISSED CALL NOTIFICATIONS RECEIVER ====================
class MissedCallReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != android.telephony.TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(android.telephony.TelephonyManager.EXTRA_STATE) ?: return
        val appPrefs = context.getSharedPreferences("kdial_native_v1", Context.MODE_PRIVATE)
        if (!appPrefs.getBoolean("missed_notif", true)) return

        val st = context.getSharedPreferences("kdial_missed_state", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        when (state) {
            android.telephony.TelephonyManager.EXTRA_STATE_RINGING -> {
                st.edit().putBoolean("was_ringing", true).putBoolean("answered", false).putLong("ring_ts", now).apply()
            }
            android.telephony.TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                st.edit().putBoolean("answered", true).apply()
            }
            android.telephony.TelephonyManager.EXTRA_STATE_IDLE -> {
                val wasRinging = st.getBoolean("was_ringing", false)
                val answered = st.getBoolean("answered", false)
                val ringTs = st.getLong("ring_ts", 0L)
                st.edit().putBoolean("was_ringing", false).putBoolean("answered", false).apply()
                if (!wasRinging || answered) return
                if (context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return
                if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

                val pending = goAsync()
                Thread {
                    try {
                        // Wait briefly so Realme/ColorOS finishes writing the missed call & ring_time to CallLog
                        Thread.sleep(950L)
                        postLatestMissedNotification(context, ringTs)
                    } catch (_: Throwable) {
                    } finally {
                        try { pending.finish() } catch (_: Throwable) {}
                    }
                }.start()
            }
        }
    }

    private fun normalizeKey(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) if (ch in '0'..'9') sb.append(ch)
        val d = sb.toString()
        return if (d.length > 9) d.takeLast(9) else d
    }

    private fun postLatestMissedNotification(ctx: Context, ringTs: Long) {
        val appPrefs = ctx.getSharedPreferences("kdial_native_v1", Context.MODE_PRIVATE)
        val langMode = appPrefs.getString("lang", "auto") ?: "auto"
        val ar = when (langMode) {
            "ar" -> true
            "en" -> false
            else -> Locale.getDefault().language == "ar"
        }
        val cc = (appPrefs.getString("cc", "+20") ?: "+20").filter { it in '0'..'9' }
        val hiddenKeys = ctx.getSharedPreferences("kdial_vault", Context.MODE_PRIVATE)
            .getStringSet("hidden_keys", emptySet()) ?: emptySet()
        val lastCleared = ctx.getSharedPreferences("kdial_missed_state", Context.MODE_PRIVATE)
            .getLong("last_cleared_ms", 0L)

        val now = System.currentTimeMillis()
        val windowStart = max(lastCleared, now - 12L * 3600L * 1000L)

        var latestNum = ""
        var latestName = ""
        var latestDate = 0L
        var latestRingSec = 0
        var latestPk = ""
        var countForCaller = 0

        try {
            ctx.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                null,
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.DATE} >= ?",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString(), windowStart.toString()),
                "${CallLog.Calls.DATE} DESC"
            )?.use { c ->
                val idxNum = c.getColumnIndex(CallLog.Calls.NUMBER)
                val idxName = c.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val idxDate = c.getColumnIndex(CallLog.Calls.DATE)
                val idxDur = c.getColumnIndex(CallLog.Calls.DURATION)
                val idxRing = listOf("ring_time", "ring_duration", "oplus_ring_time", "missed_ring_time")
                    .map { c.getColumnIndex(it) }.firstOrNull { it >= 0 } ?: -1

                while (c.moveToNext()) {
                    val dt = if (idxDate >= 0) c.getLong(idxDate) else 0L
                    val num = if (idxNum >= 0) (c.getString(idxNum) ?: "").trim() else ""
                    val pk = normalizeKey(num)
                    if (pk.isNotEmpty() && hiddenKeys.contains(pk)) continue

                    if (latestDate == 0L) {
                        // Must be close to the ring event we just saw
                        if (ringTs > 0L && dt < ringTs - 20_000L) return
                        latestDate = dt
                        latestNum = num
                        latestPk = pk
                        latestName = if (idxName >= 0) (c.getString(idxName) ?: "").trim() else ""
                        val rawRing = if (idxRing >= 0) c.getInt(idxRing) else 0
                        val dur = if (idxDur >= 0) c.getInt(idxDur) else 0
                        latestRingSec = when {
                            rawRing > 300 -> rawRing / 1000
                            rawRing > 0 -> rawRing
                            dur > 0 -> dur
                            else -> 0
                        }
                        countForCaller = 1
                    } else if (pk.isNotEmpty() && pk == latestPk) {
                        countForCaller++
                    }
                }
            }
        } catch (_: Throwable) { return }

        if (latestDate == 0L || latestNum.isEmpty()) return

        // Resolve contact name & circular avatar photo if READ_CONTACTS is granted
        var avatarBmp: Bitmap? = null
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            try {
                val lookupUri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(latestNum))
                ctx.contentResolver.query(
                    lookupUri,
                    arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.DISPLAY_NAME),
                    null, null, null
                )?.use { ccCur ->
                    if (ccCur.moveToFirst()) {
                        val cid = ccCur.getLong(0)
                        val dn = (ccCur.getString(1) ?: "").trim()
                        if (dn.isNotEmpty()) latestName = dn
                        val cUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, cid)
                        ContactsContract.Contacts.openContactPhotoInputStream(ctx.contentResolver, cUri, true)?.use { ins ->
                            val raw = BitmapFactory.decodeStream(ins)
                            if (raw != null) avatarBmp = makeCircleAvatar(raw, 160)
                        }
                    }
                }
            } catch (_: Throwable) {}
        }
        val displayName = latestName.ifBlank { latestNum }
        if (avatarBmp == null) avatarBmp = makeMissedBadgeAvatar(160)

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
        val chId = "kdial_missed_ch"
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = android.app.NotificationChannel(
                chId,
                if (ar) "المكالمات الفائتة" else "Missed Calls",
                android.app.NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = if (ar) "إشعارات المكالمات الفائتة من Kdial" else "Missed call alerts from Kdial"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }

        val notifId = 5000 + ((latestPk.ifEmpty { latestNum }).hashCode() and 0x7FFF)
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val openIntent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_contact_phone", latestNum)
            putExtra("open_contact_name", displayName)
        }
        val openPi = PendingIntent.getActivity(ctx, notifId, openIntent, piFlags)

        val callAction = if (ctx.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            Intent.ACTION_CALL
        } else Intent.ACTION_DIAL
        val callIntent = Intent(callAction, Uri.parse("tel:${Uri.encode(latestNum)}")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val callPi = PendingIntent.getActivity(ctx, notifId + 10000, callIntent, piFlags)

        val cleanDigits = latestNum.filter { it in '0'..'9' || it == '+' }
        val intl = when {
            cleanDigits.startsWith("+") -> cleanDigits.substring(1)
            cleanDigits.startsWith("00") -> cleanDigits.substring(2)
            cleanDigits.startsWith("0") && cc.isNotEmpty() -> cc + cleanDigits.substring(1)
            else -> cleanDigits
        }
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$intl")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val waPi = PendingIntent.getActivity(ctx, notifId + 20000, waIntent, piFlags)

        val title = if (countForCaller > 1) "$displayName ($countForCaller)" else displayName
        val ringPart = if (latestRingSec > 0) {
            if (ar) {
                if (countForCaller > 1) " • آخر رنّ $latestRingSec ث" else " • رنّ $latestRingSec ث"
            } else {
                if (countForCaller > 1) " • Last rang ${latestRingSec}s" else " • Rang ${latestRingSec}s"
            }
        } else ""
        val body = if (ar) {
            if (countForCaller > 1) "$countForCaller مكالمات فائتة$ringPart" else "مكالمة فائتة$ringPart"
        } else {
            if (countForCaller > 1) "$countForCaller missed calls$ringPart" else "Missed call$ringPart"
        }

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            android.app.Notification.Builder(ctx, chId)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(ctx)
        }
        builder
            .setSmallIcon(android.R.drawable.stat_notify_missed_call)
            .setLargeIcon(avatarBmp)
            .setColor(0xFFDC2626.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(android.app.Notification.CATEGORY_MISSED_CALL)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setWhen(latestDate)
            .setContentIntent(openPi)
            .addAction(
                android.app.Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(ctx, android.R.drawable.ic_menu_call),
                    if (ar) "اتصال" else "Call",
                    callPi
                ).build()
            )
            .addAction(
                android.app.Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(ctx, android.R.drawable.ic_dialog_email),
                    if (ar) "واتساب" else "WhatsApp",
                    waPi
                ).build()
            )

        nm.notify(notifId, builder.build())
    }

    private fun makeCircleAvatar(src: Bitmap, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val path = Path().apply { addOval(RectF(0f, 0f, size.toFloat(), size.toFloat()), Path.Direction.CW) }
        cv.clipPath(path)
        val s = max(size.toFloat() / src.width, size.toFloat() / src.height)
        val m = Matrix().apply {
            postScale(s, s)
            postTranslate((size - src.width * s) / 2f, (size - src.height * s) / 2f)
        }
        cv.drawBitmap(src, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun makeMissedBadgeAvatar(size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFFFEE2E2.toInt()
        cv.drawCircle(size / 2f, size / 2f, size / 2f, p)
        p.color = 0xFFDC2626.toInt()
        p.style = Paint.Style.STROKE
        p.strokeWidth = size * 0.085f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        // Clean missed-call bounce arrow
        val path = Path().apply {
            moveTo(size * 0.28f, size * 0.34f)
            lineTo(size * 0.50f, size * 0.62f)
            lineTo(size * 0.72f, size * 0.36f)
        }
        cv.drawPath(path, p)
        // Arrowhead on top-right
        val head = Path().apply {
            moveTo(size * 0.58f, size * 0.36f)
            lineTo(size * 0.72f, size * 0.36f)
            lineTo(size * 0.72f, size * 0.50f)
        }
        cv.drawPath(head, p)
        return out
    }
}

class MissedCallSuppressorService : android.service.notification.NotificationListenerService() {

    private fun isDialerPackage(pkg: String): Boolean {
        val p = pkg.lowercase()
        if (p == packageName.lowercase()) return false
        return p.contains("dialer") ||
            p.contains("telecom") ||
            p.contains("incallui") ||
            p == "com.android.phone" ||
            p == "com.android.server.telecom" ||
            p == "com.google.android.dialer" ||
            p == "com.oplus.dialer" ||
            p == "com.coloros.phonemanager" ||
            p == "com.samsung.android.dialer" ||
            p == "com.miui.phone" ||
            p == "com.truecaller" ||
            p == "com.android.contacts" ||
            p == "com.oplus.contacts" ||
            p == "com.coloros.contacts"
    }

    private fun isMissedCallNotification(sbn: android.service.notification.StatusBarNotification): Boolean {
        val n = sbn.notification ?: return false
        // Never dismiss active/ongoing call controls
        if (sbn.isOngoing) return false
        if ((n.flags and android.app.Notification.FLAG_ONGOING_EVENT) != 0) return false
        if (n.category == android.app.Notification.CATEGORY_CALL) return false
        if (!isDialerPackage(sbn.packageName ?: "")) return false

        if (n.category == android.app.Notification.CATEGORY_MISSED_CALL) return true

        val extras = n.extras
        val title = extras?.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()?.lowercase() ?: ""
        val text = extras?.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString()?.lowercase() ?: ""
        val ch = (if (android.os.Build.VERSION.SDK_INT >= 26) n.channelId else "")?.lowercase() ?: ""
        val tag = (sbn.tag ?: "").lowercase()
        val combined = "$title $text $ch $tag"

        return combined.contains("missed") ||
            combined.contains("فائت") ||
            combined.contains("فائتة") ||
            combined.contains("لم يُرد") ||
            combined.contains("لم يرد") ||
            combined.contains("مكالمة لم")
    }

    private fun shouldSuppress(): Boolean {
        return try {
            getSharedPreferences("kdial_native_v1", android.content.Context.MODE_PRIVATE)
                .getBoolean("suppress_other_missed", true)
        } catch (_: Throwable) { true }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (!shouldSuppress()) return
        try {
            val active = activeNotifications ?: return
            for (sbn in active) {
                if (isMissedCallNotification(sbn)) {
                    try { cancelNotification(sbn.key) } catch (_: Throwable) {}
                }
            }
        } catch (_: Throwable) {}
    }

    override fun onNotificationPosted(sbn: android.service.notification.StatusBarNotification?) {
        if (sbn == null || !shouldSuppress()) return
        try {
            if (isMissedCallNotification(sbn)) {
                cancelNotification(sbn.key)
            }
        } catch (_: Throwable) {}
    }
}