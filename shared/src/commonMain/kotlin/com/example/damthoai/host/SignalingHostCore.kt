package com.example.damthoai.host

import com.example.damthoai.data.TeamChannels
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Lõi máy chủ signaling chạy trên điện thoại (port từ signaling_server.py), KHÔNG dính socket:
 * nhận sự kiện (mở/đóng/tin nhắn của từng kết nối [Int]) và trả về danh sách gói cần gửi.
 * [clock] tính bằng giây (như loop.time() của Python), dùng cho các bộ đếm giờ ở các task sau.
 */
class SignalingHostCore(
    internal val event: HostedEvent,
    internal val clock: () -> Double
) {
    /** Hồ sơ của các máy đang online, theo user_id (giữ thứ tự đăng ký để xếp danh sách ổn định). */
    internal val profiles = LinkedHashMap<String, HostProfile>()
    internal val connOf = LinkedHashMap<String, Int>()
    internal val userOf = LinkedHashMap<Int, String>()

    /** Sự kiện hiện tại: `event` là giá trị lúc khởi động, chủ sự kiện sửa tên/danh mục khi đang chạy. */
    internal var currentEvent: HostedEvent = event

    internal val floor = HostFloorControl(this, clock)
    internal val admin = HostAdmin(this)
    internal val emergency = HostEmergencyControl(this)

    /** Tăng mỗi lần một máy mở socket mới (xem "conn_id" trong handle_register). */
    private var connCounter = 0

    val onlineCount: Int get() = connOf.size

    /** Số máy đang online trong sự kiện này (không tính máy gửi sai mã, đang "lơ lửng" ngoài sự kiện). */
    val eventMemberCount: Int get() = connOf.keys.count { profiles[it]?.eventPin == event.pin }

    fun onOpen(conn: Int) {
        // Chưa làm gì tới khi máy gửi "register"
    }

    fun onMessage(conn: Int, text: String): List<HostOutbound> {
        val data = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (e: IllegalArgumentException) {
            null // Không phải JSON: bỏ qua như máy chủ Python
        } ?: return emptyList()

        return when (data.str("type")) {
            "register" -> handleRegister(conn, data)
            "offer", "answer", "ice_candidate" -> {
                val userId = userOf[conn] ?: return emptyList()
                routePeerMessage(userId, data)
            }
            "ptt" -> userOf[conn]?.let { floor.relayPtt(it, data) } ?: emptyList()
            "floor_request" -> userOf[conn]?.let { floor.request(it, data) } ?: emptyList()
            "floor_release" -> userOf[conn]?.let { floor.release(it, channelOf(data)) } ?: emptyList()
            "set_seat" -> userOf[conn]?.let { admin.setSeat(it, data) } ?: emptyList()
            "kick" -> userOf[conn]?.let { admin.kick(it, data) } ?: emptyList()
            "emergency" -> userOf[conn]?.let { emergency.send(it, data) } ?: emptyList()
            "emergency_cancel" -> userOf[conn]?.let { emergency.cancel(it, data) } ?: emptyList()
            "floor_keepalive" -> {
                userOf[conn]?.let { floor.keepalive(it, channelOf(data)) }
                emptyList()
            }
            else -> emptyList()
        }
    }

    private fun channelOf(data: JsonObject): String = data.str("channel_id")

    // signaling_server.py: signaling_handler (nhánh finally)
    fun onClose(conn: Int): List<HostOutbound> {
        val userId = userOf.remove(conn) ?: return emptyList()
        // Chỉ gỡ nếu ID vẫn trỏ tới đúng kết nối này (không xoá nhầm phiên kết nối lại mới hơn)
        if (connOf[userId] != conn) return emptyList()
        connOf.remove(userId)
        val profile = profiles.remove(userId)
        // Mất kết nối: báo danh sách rồi nhả lượt nói cho người khác (như Python)
        // Người phát cảnh báo rời đi: kết thúc cuộc gọi khẩn cấp của họ cho mọi máy nhận
        return notifyUserList(profile?.eventPin ?: "") + floor.releaseAllOf(userId) + emergency.endAllFrom(userId)
    }

    /** Gọi định kỳ (mỗi giây) cho các bộ đếm giờ; các task sau bổ sung. */
    fun onTick(): List<HostOutbound> = floor.watchdog()

    // ------------------------------------------------------------------
    // Hàm tiện ích
    // ------------------------------------------------------------------

    /** Các kênh một người được nói (port `user_channels`, gồm kênh SOS đang mở). */
    internal fun channelsOf(userId: String): Set<String> {
        val p = profiles[userId]
        val group = p?.channelId?.ifEmpty { null } ?: TeamChannels.GENERAL_ID
        val byRole = when (p?.teamRole?.ifEmpty { null } ?: "tv") {
            "ban" -> setOf(TeamChannels.COMMAND_ID)
            "nhom" -> setOf(TeamChannels.COMMAND_ID, group)
            else -> setOf(group)
        }
        return byRole + emergency.sosChannelsOf(userId)
    }

    // signaling_server.py: members_of — ban tổ chức đứng đầu, sau đó sắp theo tên
    internal fun membersOf(pin: String): List<JsonObject> =
        profiles.entries
            .filter { it.key in connOf && it.value.eventPin == pin }
            .sortedWith(compareBy({ !it.value.isOrganizer }, { it.value.displayName.ifEmpty { it.key }.lowercase() }))
            .map { HostPayloads.member(it.key, it.value) }

    /** Gửi một gói cho mọi máy online của sự kiện [pin] (trừ user_id [exclude]). */
    internal fun broadcast(pin: String, payload: JsonObject, exclude: String? = null): List<HostOutbound> {
        val text = payload.toString()
        return connOf.mapNotNull { (uid, conn) ->
            if (uid != exclude && profiles[uid]?.eventPin == pin) HostOutbound(conn, text) else null
        }
    }

    internal fun sendTo(userId: String, payload: JsonObject): List<HostOutbound> =
        connOf[userId]?.let { listOf(HostOutbound(it, payload.toString())) } ?: emptyList()

    // signaling_server.py: notify_user_list
    internal fun notifyUserList(pin: String): List<HostOutbound> =
        broadcast(pin, HostPayloads.userList(pin, membersOf(pin)))

    // ------------------------------------------------------------------
    // Xử lý gói tin
    // ------------------------------------------------------------------

    // signaling_server.py: handle_register (bỏ qua token: không có SIGNALING_TOKEN khi chạy ngoại tuyến)
    private fun handleRegister(conn: Int, data: JsonObject): List<HostOutbound> {
        val idElement = data["user_id"]
        if (!truthy(idElement)) return emptyList()
        val newUserId = (idElement as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (newUserId == null || newUserId.length > MAX_USER_ID_LEN) {
            return listOf(HostOutbound(conn, "", CLOSE_BAD_REQUEST, "bad user_id"))
        }
        // ID đã thuộc máy khác (device_key khác): từ chối trước khi đổi bất cứ trạng thái nào
        if (!admin.claimUserId(newUserId, data.str("device_key").ifEmpty { null })) {
            return listOf(HostOutbound(conn, "", CLOSE_USER_ID_TAKEN, "user_id taken"))
        }
        val out = mutableListOf<HostOutbound>()
        val oldUserId = userOf[conn]
        // Sự kiện cũ (của kết nối này, hoặc phiên trước cùng ID) để báo cho nhóm cũ khi đổi sự kiện
        val previousPin = profiles[oldUserId ?: newUserId]?.eventPin

        // Kết nối này trước đó đăng ký bằng ID khác: gỡ ID cũ
        if (oldUserId != null && oldUserId != newUserId && connOf[oldUserId] == conn) {
            connOf.remove(oldUserId)
            profiles.remove(oldUserId)
        }

        // Cùng ID đăng nhập lại từ kết nối mới (app kết nối lại khi đổi mạng): đóng phiên cũ
        val oldConn = connOf[newUserId]
        val isFirstRegister = oldConn != conn
        if (oldConn != null && oldConn != conn) {
            userOf.remove(oldConn) // để onClose của phiên cũ không xoá nhầm phiên mới
            out += HostOutbound(oldConn, "", CLOSE_REPLACED, "Đăng nhập từ kết nối khác")
        }

        connOf[newUserId] = conn
        userOf[conn] = newUserId
        var eventPin = data.str("event_pin").trim()
        val displayName = data.str("display_name").trim()

        // Chỉ nhận đúng mã của sự kiện này; mã khác thì không vào nhóm nào (event_pin rỗng)
        val claimsOrganizer = truthy(data["is_organizer"])
        if (eventPin.isNotEmpty() && eventPin != event.pin) {
            if (truthy(data["verify_event"]) && !claimsOrganizer) {
                out += sendTo(newUserId, HostPayloads.eventNotFound(eventPin))
            }
            eventPin = ""
        }

        // Đã bị chủ sự kiện xoá: không cho vào lại sự kiện này (kể cả quét QR / nhập PIN lại)
        if (eventPin.isNotEmpty() && admin.isBanned(newUserId)) {
            out += sendTo(newUserId, HostPayloads.kicked(eventPin, null))
            eventPin = ""
        }

        // Vừa TẠO sự kiện mới (new_event) mà PIN đã thuộc sự kiện này (khác mã quản trị): báo trùng
        if (eventPin.isNotEmpty() && claimsOrganizer && truthy(data["new_event"]) && admin.newEventPinTaken(data)) {
            out += sendTo(newUserId, HostPayloads.organizerDenied(eventPin, "pin_taken"))
            eventPin = ""
        }

        // Chủ sự kiện phải chứng minh bằng mã quản trị; sai mã thì vào như người thường
        var isOrganizer = false
        if (claimsOrganizer && eventPin.isNotEmpty()) {
            val (ok, extra) = admin.verifyOrganizer(newUserId, data)
            isOrganizer = ok
            out += extra
        }

        // Mã phiên kết nối: đổi mỗi khi máy kết nối socket MỚI
        val prevConn = profiles[newUserId]?.connId
        val connId = if (isFirstRegister || prevConn == null) ++connCounter else prevConn
        profiles[newUserId] = HostProfile(
            connId = connId,
            eventPin = eventPin,
            displayName = displayName,
            roleTitle = data.str("role_title").trim(),
            isOrganizer = isOrganizer,
            teamRole = data.str("team_role").trim().ifEmpty { "tv" },
            channelId = data.str("channel_id").trim().ifEmpty { TeamChannels.GENERAL_ID },
            channelName = data.str("channel_name").trim(),
            seatSig = data.str("seat_sig").trim().take(MAX_SEAT_SIG_LEN)
        )

        // Vai trò chờ xác nhận / chữ ký vai trò / danh mục phòng ban
        out += admin.afterRegister(newUserId)
        if (isOrganizer) out += admin.applyOrganizerUpdate(data)

        if (isFirstRegister) {
            // Cấp cấu hình STUN/TURN để thiết bị mở được cuộc gọi WebRTC
            out += sendTo(newUserId, HostPayloads.webrtcConfig())
        }
        if (eventPin.isNotEmpty()) {
            out += sendTo(newUserId, HostPayloads.eventInfo(currentEvent))
            // Chủ sự kiện vừa đặt/đổi tên: báo cho mọi người khác trong sự kiện
            if (isOrganizer && data.str("event_name").trim().isNotEmpty()) {
                out += broadcast(eventPin, HostPayloads.eventInfo(currentEvent), exclude = newUserId)
            }
        }

        out += notifyUserList(eventPin)
        if (previousPin != null && previousPin != eventPin) {
            out += notifyUserList(previousPin) // Nhóm cũ: bớt một người
        }
        // Đổi sự kiện/vai trò: thu hồi lượt nói ở những kênh không còn thuộc về
        out += floor.releaseAllOf(newUserId, eventPin, channelsOf(newUserId))
        // Cho máy vừa vào biết kênh nào đang có người nói
        out += floor.currentFor(eventPin, newUserId)
        return out
    }

    // signaling_server.py: route_peer_message — chuyển offer/answer/ice_candidate trong CÙNG sự kiện
    private fun routePeerMessage(userId: String, data: JsonObject): List<HostOutbound> {
        val targetId = (data["target_id"] as? JsonPrimitive)?.contentOrNull ?: return emptyList()
        val targetConn = connOf[targetId] ?: return emptyList() // Đang offline: bỏ qua, không lưu lại
        if (profiles[targetId]?.eventPin != profiles[userId]?.eventPin) return emptyList() // Khác sự kiện
        // Máy chủ tự gắn người gửi: thiết bị không giả mạo được
        val forwarded = JsonObject(data + ("sender_id" to JsonPrimitive(userId)))
        return listOf(HostOutbound(targetConn, forwarded.toString()))
    }

    // ------------------------------------------------------------------

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content ?: ""

    /** Giống `bool(...)` của Python cho giá trị JSON: null/false/0/"" là sai. */
    private fun truthy(e: JsonElement?): Boolean {
        if (e == null || e is JsonNull) return false
        val p = e as? JsonPrimitive ?: return true
        p.booleanOrNull?.let { return it }
        return p.content.isNotEmpty() && p.content != "0" && p.content != "0.0"
    }

    companion object {
        const val PORT = 8765
        private const val MAX_USER_ID_LEN = 64
        private const val MAX_SEAT_SIG_LEN = 64
        const val CLOSE_REPLACED = 4000
        const val CLOSE_BAD_REQUEST = 4002
        const val CLOSE_USER_ID_TAKEN = 4009
    }
}
