package com.example.damthoai.host

import com.example.damthoai.data.TeamChannels
import com.example.damthoai.data.qr.SeatSignature
import com.example.damthoai.network.model.CatalogEntry
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Chỗ ngồi (vai trò + kênh nhóm) của một người, khớp dict "seat" trong signaling_server.py. */
data class HostSeat(val teamRole: String, val channelId: String, val channelName: String)

/**
 * Quản trị sự kiện (port từ signaling_server.py): chủ sự kiện, giữ ID theo máy, chữ ký vai trò,
 * đổi vai trò và xoá người. Luôn bắt buộc chữ ký vai trò (như REQUIRE_SEAT_SIG=1) vì máy chủ
 * trên điện thoại biết sẵn mã quản trị.
 */
internal class HostAdmin(private val core: SignalingHostCore) {
    /** user_id -> device_key đã giữ ID đó (giữ trong bộ nhớ, không cần băm). */
    private val deviceClaims = HashMap<String, String>()

    /** Vai trò chủ sự kiện vừa đặt, chờ máy đó xác nhận bằng cách đăng ký lại (theo user_id). */
    private val pendingSeats = HashMap<String, HostSeat>()

    /** Người bị chủ sự kiện xoá: không vào lại được. */
    private val banned = HashSet<String>()

    /** Máy đang là chủ sự kiện (máy đầu tiên xác thực đúng mã, hoặc máy vừa Khôi phục). */
    private var organizerId: String? = null

    private val adminCode: String get() = core.event.adminCode.trim().uppercase()
    private val pin: String get() = core.event.pin

    fun isBanned(userId: String): Boolean = userId in banned

    // signaling_server.py: claim_user_id
    fun claimUserId(userId: String, deviceKey: String?): Boolean {
        if (deviceKey == null || deviceKey.length !in DEVICE_KEY_MIN_LEN..DEVICE_KEY_MAX_LEN) {
            return userId !in deviceClaims
        }
        val owner = deviceClaims[userId]
        if (owner == null) {
            deviceClaims[userId] = deviceKey
            return true
        }
        return owner == deviceKey
    }

    // signaling_server.py: verify_organizer. Máy đang đăng ký đã có kết nối trong core.connOf.
    fun verifyOrganizer(userId: String, data: JsonObject): Pair<Boolean, List<HostOutbound>> {
        val code = data.str("admin_code").trim().uppercase()
        fun deny(reason: String) = false to core.sendTo(userId, HostPayloads.organizerDenied(pin, reason))

        if (code.isEmpty() || code != adminCode) return deny("bad_code")
        val oldId = organizerId
        val out = mutableListOf<HostOutbound>()
        if (oldId != null && oldId != userId) {
            if (!truthy(data["restore"])) return deny("revoked")
            // Khôi phục trên máy mới: máy cũ mất quyền chủ sự kiện
            core.profiles[oldId]?.isOrganizer = false
            out += core.sendTo(oldId, HostPayloads.organizerDenied(pin, "revoked"))
        }
        organizerId = userId
        return true to out
    }

    // signaling_server.py: handle_register (nhánh new_event): mã quản trị gửi lên khác mã của sự kiện này
    fun newEventPinTaken(data: JsonObject): Boolean =
        data.str("admin_code").trim().uppercase() != adminCode

    // signaling_server.py: seat_sig_for
    private fun sigFor(seat: HostSeat): String = SeatSignature.sign(
        adminCode, pin,
        seat.teamRole.ifEmpty { "tv" },
        seat.channelId.ifEmpty { TeamChannels.GENERAL_ID }
    )

    // signaling_server.py: seat_verified (luôn biết mã quản trị nên không có trạng thái "chưa biết")
    private fun seatVerified(profile: HostProfile): Boolean {
        val role = profile.teamRole.ifEmpty { "tv" }
        val channel = profile.channelId.ifEmpty { TeamChannels.GENERAL_ID }
        if (profile.eventPin.isEmpty() || profile.isOrganizer || (role == "tv" && channel == TeamChannels.GENERAL_ID)) {
            return true
        }
        return profile.seatSig == sigFor(HostSeat(role, channel, ""))
    }

    private fun HostProfile.applySeat(seat: HostSeat) {
        teamRole = seat.teamRole
        channelId = seat.channelId
        channelName = seat.channelName
    }

    private fun organizerName(): String? = organizerId?.let { core.profiles[it]?.displayName }

    // signaling_server.py: enforce_seat — vai trò không có chữ ký hợp lệ thì hạ về Thành viên · Kênh chung
    fun enforceSeat(userId: String): List<HostOutbound> {
        val profile = core.profiles[userId] ?: return emptyList()
        if (profile.eventPin != pin || seatVerified(profile)) return emptyList()
        val seat = HostSeat("tv", TeamChannels.GENERAL_ID, TeamChannels.GENERAL_NAME)
        profile.applySeat(seat)
        return core.floor.releaseAllOf(userId, profile.eventPin, core.channelsOf(userId)) +
            core.sendTo(userId, HostPayloads.seatAssigned(seat, organizerName(), "unverified", sigFor(seat)))
    }

    // signaling_server.py: catalog_fix — kênh đã xoá thì về Kênh chung, đã đổi tên thì cập nhật tên
    private fun catalogFix(profile: HostProfile): Pair<HostSeat, String>? {
        val catalog = core.currentEvent.catalog
        val role = profile.teamRole.ifEmpty { "tv" }
        val group = profile.channelId.ifEmpty { TeamChannels.GENERAL_ID }
        if (catalog == null || role == "ban" || profile.isOrganizer ||
            group == TeamChannels.COMMAND_ID || group == TeamChannels.GENERAL_ID
        ) return null
        val entry = catalog.firstOrNull { it.id == group }
            ?: return HostSeat(role, TeamChannels.GENERAL_ID, TeamChannels.GENERAL_NAME) to "channel_deleted"
        if (entry.name != profile.channelName) return HostSeat(role, group, entry.name) to "channel_renamed"
        return null
    }

    // signaling_server.py: apply_catalog_fix
    fun applyCatalogFix(userId: String): List<HostOutbound> {
        val profile = core.profiles[userId] ?: return emptyList()
        if (profile.eventPin != pin) return emptyList()
        val (seat, reason) = catalogFix(profile) ?: return emptyList()
        pendingSeats[userId] = seat
        profile.applySeat(seat)
        return core.floor.releaseAllOf(userId, profile.eventPin, core.channelsOf(userId)) +
            core.sendTo(userId, HostPayloads.seatAssigned(seat, organizerName(), reason, sigFor(seat)))
    }

    /**
     * Phần cuối của handle_register sau khi hồ sơ đã dựng: áp vai trò chờ xác nhận, hạ vai trò
     * không có chữ ký, sửa theo danh mục phòng ban.
     */
    fun afterRegister(userId: String): List<HostOutbound> {
        val profile = core.profiles[userId] ?: return emptyList()
        if (profile.eventPin.isEmpty()) return emptyList()
        val out = mutableListOf<HostOutbound>()
        val pending = pendingSeats[userId]
        if (pending != null) {
            if (profile.teamRole == pending.teamRole && profile.channelId == pending.channelId &&
                profile.channelName == pending.channelName
            ) {
                pendingSeats.remove(userId)
            } else {
                profile.applySeat(pending)
                out += core.sendTo(userId, HostPayloads.seatAssigned(pending, organizerName(), "", sigFor(pending)))
            }
        } else if (!profile.isOrganizer) {
            // Vai trò tự khai (không do chủ sự kiện vừa đặt) phải có chữ ký hợp lệ
            out += enforceSeat(userId)
        }
        if (!profile.isOrganizer) out += applyCatalogFix(userId)
        return out
    }

    // signaling_server.py: parse_catalog — null nếu không phải danh sách
    private fun parseCatalog(raw: JsonElement?): List<CatalogEntry>? {
        val arr = raw as? JsonArray ?: return null
        return arr.take(100).mapNotNull { item ->
            val o = item as? JsonObject ?: return@mapNotNull null
            val id = o.str("id").trim().take(64)
            val name = o.str("name").trim().take(80)
            if (id.isNotEmpty() && name.isNotEmpty() && id != TeamChannels.COMMAND_ID) CatalogEntry(id, name) else null
        }
    }

    /**
     * Chủ sự kiện (đã xác thực) là nguồn duy nhất đặt tên sự kiện và danh mục phòng ban
     * (signaling_server.py: handle_register). Đổi danh mục thì chuyển ngay những người online ở kênh đã đổi.
     */
    fun applyOrganizerUpdate(data: JsonObject): List<HostOutbound> {
        val name = data.str("event_name").trim()
        if (name.isNotEmpty()) core.currentEvent = core.currentEvent.copy(eventName = name)
        val catalog = parseCatalog(data["catalog"])
        val out = mutableListOf<HostOutbound>()
        if (catalog != null && catalog != core.currentEvent.catalog) {
            core.currentEvent = core.currentEvent.copy(catalog = catalog)
            for (m in core.membersOf(pin)) out += applyCatalogFix(m["user_id"]!!.jsonPrimitive.content)
        }
        return out
    }

    // signaling_server.py: handle_set_seat
    fun setSeat(userId: String, data: JsonObject): List<HostOutbound> {
        val sender = core.profiles[userId]
        val targetId = data.str("target_id")
        val target = core.profiles[targetId]
        val role = data.str("team_role")
        fun deny(reason: String) = core.sendTo(userId, HostPayloads.setSeatDenied(targetId, reason))

        if (sender == null || !sender.isOrganizer || sender.eventPin.isEmpty()) return deny("not_organizer")
        if (target == null || target.eventPin != sender.eventPin || targetId == userId) return deny("not_in_event")
        if (target.isOrganizer) return deny("target_is_organizer")
        if (role !in ROLES) return deny("bad_role")

        val seat = if (role == "ban") {
            HostSeat("ban", TeamChannels.COMMAND_ID, TeamChannels.COMMAND_NAME)
        } else {
            val rawChannel = data.str("channel_id")
            val channelId = (if (rawChannel.isEmpty()) TeamChannels.GENERAL_ID else rawChannel).trim().take(64)
            var channelName = data.str("channel_name").trim().take(80)
            val catalog = core.currentEvent.catalog
            if (channelId == TeamChannels.GENERAL_ID) {
                channelName = channelName.ifEmpty { TeamChannels.GENERAL_NAME }
            } else if (channelId == TeamChannels.COMMAND_ID || channelId.startsWith(TeamChannels.SOS_PREFIX)) {
                // Không xếp người thường vào Ban chỉ huy / kênh khẩn cấp
                return deny("bad_channel")
            } else if (catalog != null) {
                val entry = catalog.firstOrNull { it.id == channelId } ?: return deny("bad_channel")
                channelName = entry.name.ifEmpty { channelName }
            }
            HostSeat(role, channelId, channelName)
        }
        pendingSeats[targetId] = seat
        target.applySeat(seat)
        // Lượt nói trên kênh người đó không còn thuộc về thì nhả ra
        return core.floor.releaseAllOf(targetId, target.eventPin, core.channelsOf(targetId)) +
            core.sendTo(targetId, HostPayloads.seatAssigned(seat, sender.displayName, "", sigFor(seat))) +
            core.notifyUserList(sender.eventPin)
    }

    // signaling_server.py: handle_kick
    fun kick(userId: String, data: JsonObject): List<HostOutbound> {
        val sender = core.profiles[userId]
        val targetId = data.str("target_id")
        val target = core.profiles[targetId]
        fun deny(reason: String) = core.sendTo(userId, HostPayloads.setSeatDenied(targetId, reason))

        if (sender == null || !sender.isOrganizer || sender.eventPin.isEmpty()) return deny("not_organizer")
        if (targetId == userId || targetId.isEmpty()) return deny("not_in_event")
        if (target != null && target.isOrganizer) return deny("target_is_organizer")

        val eventPin = sender.eventPin
        // Chặn cả khi người đó đang offline (vào lại sẽ bị đẩy ra ngay)
        banned += targetId
        pendingSeats.remove(targetId)
        val out = mutableListOf<HostOutbound>()
        if (target != null && target.eventPin == eventPin) {
            target.eventPin = ""
            out += core.sendTo(targetId, HostPayloads.kicked(eventPin, sender.displayName))
            out += core.floor.releaseAllOf(targetId)
        }
        return out + core.notifyUserList(eventPin)
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content ?: ""

    private fun truthy(e: JsonElement?): Boolean {
        if (e == null || e is JsonNull) return false
        val p = e as? JsonPrimitive ?: return true
        p.booleanOrNull?.let { return it }
        return p.content.isNotEmpty() && p.content != "0" && p.content != "0.0"
    }

    companion object {
        private const val DEVICE_KEY_MIN_LEN = 16
        private const val DEVICE_KEY_MAX_LEN = 128
        private val ROLES = setOf("ban", "nhom", "tv")
    }
}
