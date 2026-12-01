package com.example.damthoai.host

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Lượt nói (floor control) và PTT, port từ signaling_server.py (handle_floor_request ... relay_ptt).
 * Mỗi kênh của một sự kiện chỉ có một người giữ lượt; cấp cao hơn được chen ngang.
 */
internal class HostFloorControl(
    private val core: SignalingHostCore,
    private val clock: () -> Double
) {
    private class Floor(val userId: String, val priority: Int, val grantedAt: Double, var lastSeen: Double?)

    /** Khoá (mã sự kiện, kênh) như `floors` của Python. */
    private val floors = LinkedHashMap<Pair<String, String>, Floor>()

    // signaling_server.py: floor_state_payload
    private fun statePayload(channelId: String, holderId: String?, preemptedId: String? = null, reason: String = "") =
        buildJsonObject {
            put("type", "floor_state")
            put("channel_id", channelId)
            put("holder_id", holderId)
            put("preempted_id", preemptedId)
            put("reason", reason)
        }

    private fun channelOf(data: JsonObject): String =
        (data["channel_id"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content ?: ""

    /** Giống `bool(...)` của Python cho giá trị JSON. */
    private fun truthy(e: kotlinx.serialization.json.JsonElement?): Boolean {
        if (e == null || e is JsonNull) return false
        val p = e as? JsonPrimitive ?: return true
        p.booleanOrNull?.let { return it }
        return p.content.isNotEmpty() && p.content != "0" && p.content != "0.0"
    }

    // handle_floor_request
    fun request(userId: String, data: JsonObject): List<HostOutbound> {
        val profile = core.profiles[userId] ?: return emptyList()
        val pin = profile.eventPin
        val channelId = channelOf(data)
        if (channelId !in core.channelsOf(userId)) {
            return core.sendTo(userId, buildJsonObject {
                put("type", "floor_denied"); put("channel_id", channelId)
                put("holder_id", null); put("reason", "not_member")
            })
        }
        val key = pin to channelId
        val priority = ROLE_PRIORITY[profile.teamRole.ifEmpty { "tv" }] ?: 1
        val current = floors[key]
        val heldByOther = current != null && current.userId != userId && current.userId in core.connOf
        if (current != null && heldByOther && priority <= current.priority) {
            // Ngang hoặc thấp hơn người đang nói: phải chờ
            return core.sendTo(userId, buildJsonObject {
                put("type", "floor_denied"); put("channel_id", channelId)
                put("holder_id", current.userId); put("reason", "busy")
            })
        }
        val preempted = if (heldByOther) current?.userId else null
        val now = clock()
        // App mới gửi keepalive nên cứ 2 giây báo "vẫn đang nói"; im quá FLOOR_STALE_SECONDS thì thu hồi
        floors[key] = Floor(userId, priority, now, if (truthy(data["keepalive"])) now else null)
        return core.sendTo(userId, buildJsonObject { put("type", "floor_granted"); put("channel_id", channelId) }) +
            core.broadcast(pin, statePayload(channelId, userId, preempted, if (preempted != null) "preempted" else ""))
    }

    // handle_floor_release: chỉ người đang giữ mới nhả được
    fun release(userId: String, channelId: String): List<HostOutbound> {
        val pin = core.profiles[userId]?.eventPin ?: ""
        return releaseFloor(pin to channelId, userId, "released")
    }

    // release_floor
    private fun releaseFloor(key: Pair<String, String>, userId: String, reason: String): List<HostOutbound> {
        val current = floors[key]
        if (current == null || current.userId != userId) return emptyList()
        floors.remove(key)
        return core.broadcast(key.first, statePayload(key.second, null, reason = reason))
    }

    // end_emergency: giải phóng lượt của một kênh bất kể ai đang giữ (kênh SOS khi cảnh báo kết thúc)
    fun releaseChannel(pin: String, channelId: String, reason: String): List<HostOutbound> {
        val holder = floors[pin to channelId] ?: return emptyList()
        return releaseFloor(pin to channelId, holder.userId, reason)
    }

    // handle_floor_keepalive
    fun keepalive(userId: String, channelId: String) {
        val pin = core.profiles[userId]?.eventPin ?: ""
        val current = floors[pin to channelId]
        if (current != null && current.userId == userId) current.lastSeen = clock()
    }

    // floor_watchdog: gọi từ onTick
    fun watchdog(): List<HostOutbound> {
        val now = clock()
        val out = mutableListOf<HostOutbound>()
        for ((key, current) in floors.entries.toList()) {
            val seen = current.lastSeen
            val reason = when {
                now - current.grantedAt >= FLOOR_MAX_SECONDS -> "timeout"
                seen != null && now - seen >= FLOOR_STALE_SECONDS -> "stale"
                else -> null
            }
            if (reason != null) out += releaseFloor(key, current.userId, reason)
        }
        return out
    }

    // release_floors_of: thu hồi mọi lượt của một người, trừ các kênh còn thuộc về trong sự kiện [keepPin]
    fun releaseAllOf(userId: String, keepPin: String? = null, keepChannels: Set<String> = emptySet()): List<HostOutbound> {
        val out = mutableListOf<HostOutbound>()
        for ((key, current) in floors.entries.toList()) {
            if (current.userId != userId) continue
            if (key.first == keepPin && key.second in keepChannels) continue
            out += releaseFloor(key, userId, "left")
        }
        return out
    }

    // handle_register (cuối hàm): cho máy vừa vào biết kênh nào của sự kiện [pin] đang có người nói
    fun currentFor(pin: String, userId: String): List<HostOutbound> =
        floors.entries.filter { it.key.first == pin }.flatMap { (key, current) ->
            core.sendTo(userId, statePayload(key.second, current.userId))
        }

    // relay_ptt: gửi cho cả sự kiện (trừ người gửi); server tự gắn sender_id
    fun relayPtt(userId: String, data: JsonObject): List<HostOutbound> {
        val pin = core.profiles[userId]?.eventPin ?: ""
        return core.broadcast(pin, buildJsonObject {
            put("type", "ptt")
            put("sender_id", userId)
            put("channel_id", channelOf(data))
            put("talking", truthy(data["talking"]))
        }, exclude = userId)
    }

    companion object {
        val ROLE_PRIORITY = mapOf("ban" to 3, "nhom" to 2, "tv" to 1)
        const val FLOOR_MAX_SECONDS = 60.0
        const val FLOOR_STALE_SECONDS = 5.0
    }
}
