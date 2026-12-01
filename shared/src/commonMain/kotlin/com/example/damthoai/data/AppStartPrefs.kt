package com.example.damthoai.data

import com.example.damthoai.platform.createSettings
import com.russhwolf.settings.Settings
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Lưu các cờ phục vụ xác định luồng khởi động ứng dụng.
 * Android: SharedPreferences "app_start_preferences" (giữ nguyên tên cũ để không mất dữ liệu).
 * iOS: NSUserDefaults cùng tên.
 *
 * ĐIỂM NỐI TV5: thay hasJoinedEvent bằng phiên sự kiện thật.
 */
object AppStartPrefs {
    private const val PREFERENCES_NAME = "app_start_preferences"
    private const val KEY_ONBOARDING_DONE = "onboarding_done"
    private const val KEY_EVENT_PIN = "event_pin"
    private const val KEY_MANUAL_SERVER_URL = "manual_server_url"
    private const val KEY_LAST_SERVER_URL = "signaling_url" // Giữ tên khóa cũ để dùng lại địa chỉ đã lưu
    private const val KEY_EVENT_NAME = "event_name"
    private const val KEY_USER_ID = "device_user_id"
    private const val KEY_DEVICE_KEY = "device_key"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_ROLE_TITLE = "role_title"
    private const val KEY_IS_ORGANIZER = "is_organizer"

    private val prefs: Settings by lazy { createSettings(PREFERENCES_NAME) }

    // Lưu trong bộ nhớ (volatile), khi tắt app hoàn toàn (kill process) sẽ mất,
    // yêu cầu người dùng phải vào kênh lại.
    private var memoryJoinedEvent = false

    /** Đọc trạng thái người dùng đã hoàn tất giới thiệu hay chưa. */
    fun isOnboardingDone(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

    /** Ghi trạng thái hoàn tất giới thiệu. */
    fun setOnboardingDone(done: Boolean) = prefs.putBoolean(KEY_ONBOARDING_DONE, done)

    /** Đọc trạng thái người dùng hiện đang tham gia sự kiện hay không. */
    fun hasJoinedEvent(): Boolean = memoryJoinedEvent

    /** Ghi trạng thái tham gia sự kiện. */
    fun setHasJoinedEvent(joined: Boolean) {
        memoryJoinedEvent = joined
    }

    /** Đọc mã PIN sự kiện hiện tại. */
    fun getEventPin(): String = prefs.getString(KEY_EVENT_PIN, "")

    /** Lưu mã PIN sự kiện mới. */
    fun setEventPin(pin: String) = prefs.putString(KEY_EVENT_PIN, pin)

    // ---- Địa chỉ máy chủ Signaling ----
    // Hai giá trị tách riêng:
    //  - Địa chỉ TỰ NHẬP trong cài đặt: ưu tiên cao nhất (VD thử server riêng). Trống = tự động.
    //  - Địa chỉ TÌM ĐƯỢC lần trước (máy chủ đám mây hoặc LAN): giúp lần sau kết nối nhanh hơn.
    // Không có IP mặc định cố định, vì IP máy chủ khác nhau ở mỗi mạng.

    /** Địa chỉ người dùng tự nhập ("" = để app tự chọn máy chủ). */
    fun getManualServerUrl(): String = prefs.getString(KEY_MANUAL_SERVER_URL, "")

    fun setManualServerUrl(url: String) = prefs.putString(KEY_MANUAL_SERVER_URL, normalizeSignalingUrl(url))

    /** Địa chỉ máy chủ app tìm được và kết nối thành công lần gần nhất. */
    fun getLastServerUrl(): String = prefs.getString(KEY_LAST_SERVER_URL, "")

    fun setLastServerUrl(url: String) = prefs.putString(KEY_LAST_SERVER_URL, normalizeSignalingUrl(url))

    /**
     * Chuẩn hoá địa chỉ máy chủ người dùng nhập:
     *  - Chỉ nhập IP:cổng → thêm "ws://" (WebSocket chỉ chấp nhận URL có scheme).
     *  - Dán nhầm http:// / https:// (VD copy từ trình duyệt) → đổi sang ws:// / wss://.
     *  - Bỏ dấu "/" thừa ở cuối.
     */
    fun normalizeSignalingUrl(url: String): String {
        val trimmed = url.trim().trimEnd('/')
        if (trimmed.isEmpty()) return trimmed
        val lower = trimmed.lowercase()
        return when {
            lower.startsWith("ws://") || lower.startsWith("wss://") -> trimmed
            lower.startsWith("http://") -> "ws://" + trimmed.substring(7)
            lower.startsWith("https://") -> "wss://" + trimmed.substring(8)
            else -> "ws://$trimmed"
        }
    }

    // ---- Đường truyền được phép dùng (Cài đặt → Kết nối) ----
    private const val KEY_USE_INTERNET = "use_internet_server"
    private const val KEY_USE_LAN = "use_lan_server"

    /** Được dùng máy chủ trên Internet (máy chủ đám mây). */
    fun isInternetEnabled(): Boolean = prefs.getBoolean(KEY_USE_INTERNET, true)

    fun setInternetEnabled(enabled: Boolean) = prefs.putBoolean(KEY_USE_INTERNET, enabled)

    /** Được tìm/dùng máy chủ trong mạng nội bộ (Wi-Fi, hotspot). */
    fun isLocalNetworkEnabled(): Boolean = prefs.getBoolean(KEY_USE_LAN, true)

    fun setLocalNetworkEnabled(enabled: Boolean) = prefs.putBoolean(KEY_USE_LAN, enabled)

    /** Tên hiển thị mặc định khi chưa có tên sự kiện thật. */
    const val DEFAULT_EVENT_NAME = "Sự kiện Đàm Thoại"

    /** Đọc tên sự kiện hiện tại (luôn trả về tên hiển thị được, không bao giờ rỗng). */
    fun getEventName(): String {
        val name = prefs.getString(KEY_EVENT_NAME, "")
        return if (name == "Sự kiện quét QR" || name.isBlank()) DEFAULT_EVENT_NAME else name
    }

    /** true nếu đã lưu tên sự kiện thật (không phải tên mặc định). */
    fun hasCustomEventName(): Boolean = getEventName() != DEFAULT_EVENT_NAME

    /** Lưu tên sự kiện mới. */
    fun setEventName(name: String) = prefs.putString(KEY_EVENT_NAME, name)

    /** Đọc hoặc tạo ID định danh duy nhất cho thiết bị. */
    /**
     * Mã bí mật riêng của máy (TV1 - chống giả danh): gửi kèm đăng ký để máy chủ biết ID
     * User_XXXX đúng là của máy này. Không hiển thị cho ai, không đổi trừ khi xoá dữ liệu app.
     */
    @OptIn(ExperimentalUuidApi::class)
    fun getDeviceKey(): String {
        var key = prefs.getStringOrNull(KEY_DEVICE_KEY)
        if (key.isNullOrBlank()) {
            key = Uuid.random().toHexString()
            prefs.putString(KEY_DEVICE_KEY, key)
        }
        return key
    }

    @OptIn(ExperimentalUuidApi::class)
    fun getUserId(): String {
        var uid = prefs.getStringOrNull(KEY_USER_ID)
        if (uid.isNullOrBlank()) {
            // Đủ dài để 2 máy gần như không thể trùng ID (trùng ID làm 2 máy không gọi được nhau)
            val randomSuffix = Uuid.random().toHexString().take(8).uppercase()
            uid = "User_$randomSuffix"
            prefs.putString(KEY_USER_ID, uid)
        }
        return uid
    }

    /** Tên hiển thị của người dùng trên thiết bị này (hiện trong danh sách thành viên). */
    fun getDisplayName(): String = prefs.getString(KEY_DISPLAY_NAME, "")

    /** Vai trò / chức vụ của người dùng trên thiết bị này. */
    fun getRoleTitle(): String = prefs.getString(KEY_ROLE_TITLE, "")

    /** Lưu tên hiển thị và vai trò. */
    fun setProfile(displayName: String, roleTitle: String) {
        prefs.putString(KEY_DISPLAY_NAME, displayName.trim())
        prefs.putString(KEY_ROLE_TITLE, roleTitle.trim())
    }

    private const val KEY_TEAM_ROLE = "team_role"
    private const val KEY_GROUP_ID = "group_channel_id"
    private const val KEY_GROUP_NAME = "group_channel_name"

    /** Vai trò + kênh nhóm hiện tại (mặc định: thành viên kênh chung). */
    fun getSeat(): Seat = Seat(
        role = TeamRole.fromWire(prefs.getStringOrNull(KEY_TEAM_ROLE)),
        groupId = prefs.getString(KEY_GROUP_ID, TeamChannels.GENERAL_ID),
        groupName = prefs.getString(KEY_GROUP_NAME, TeamChannels.GENERAL_NAME)
    )

    private const val KEY_SEAT_SIG = "seat_sig"

    /** Chữ ký của vai trò hiện tại ("" = không có: vai trò mặc định hoặc chủ sự kiện). */
    fun getSeatSig(): String = prefs.getString(KEY_SEAT_SIG, "")

    fun setSeatSig(sig: String) = prefs.putString(KEY_SEAT_SIG, sig.trim())

    fun setSeat(seat: Seat) {
        prefs.putString(KEY_TEAM_ROLE, seat.role.wire)
        prefs.putString(KEY_GROUP_ID, seat.groupId)
        prefs.putString(KEY_GROUP_NAME, seat.groupName)
    }

    /** true nếu thiết bị này là ban tổ chức (đã tạo sự kiện hiện tại). */
    fun isOrganizer(): Boolean = prefs.getBoolean(KEY_IS_ORGANIZER, false)

    fun setOrganizer(organizer: Boolean) = prefs.putBoolean(KEY_IS_ORGANIZER, organizer)

    // ---- Mã quản trị (bằng chứng là chủ sự kiện) — lưu theo từng mã PIN ----
    private fun adminKey(pin: String) = "admin_code_$pin"

    /** Mã quản trị của sự kiện [pin] trên máy này ("" nếu không có). Server chỉ công nhận chủ sự kiện khi mã đúng. */
    fun getAdminCode(pin: String = getEventPin()): String = prefs.getString(adminKey(pin), "")

    fun setAdminCode(pin: String, code: String) = prefs.putString(adminKey(pin), code.trim().uppercase())

    // ---- Danh mục nhóm/phòng ban do chủ sự kiện đặt — lưu theo từng mã PIN ----
    private fun catalogKey(pin: String) = "catalog_$pin"

    /** null = chưa từng lưu cho sự kiện này (dùng danh mục mặc định). */
    fun getCatalog(pin: String = getEventPin()): List<Channel>? =
        prefs.getStringOrNull(catalogKey(pin))?.let(::decodeCatalog)

    fun setCatalog(pin: String, catalog: List<Channel>) =
        prefs.putString(catalogKey(pin), encodeCatalog(catalog))

    /** Mỗi dòng "id<TAB>tên" (tên phòng ban không chứa tab/xuống dòng vì là ô nhập 1 dòng). */
    internal fun encodeCatalog(catalog: List<Channel>): String =
        catalog.joinToString("\n") { "${it.id}\t${it.name.replace('\t', ' ').replace('\n', ' ')}" }

    internal fun decodeCatalog(raw: String): List<Channel> =
        raw.lines().mapNotNull { line ->
            val id = line.substringBefore('\t', "").trim()
            val name = line.substringAfter('\t', "").trim()
            if (id.isEmpty() || name.isEmpty()) null else Channel(id = id, name = name)
        }

    /** Xóa toàn bộ cờ luồng khởi động để kiểm thử lại trải nghiệm người mới. */
    fun clearAll() {
        prefs.clear()
        memoryJoinedEvent = false
    }
}
