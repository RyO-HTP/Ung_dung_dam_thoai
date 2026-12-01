package com.example.damthoai.host

import com.example.damthoai.data.TeamChannels
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Cảnh báo khẩn cấp và kênh SOS, port từ signaling_server.py (handle_emergency, handle_emergency_cancel,
 * end_emergency). Chỉ chủ sự kiện được phát; người nhận và người phát nói chuyện qua kênh `sos_<alert_id>`.
 */
internal class HostEmergencyControl(private val core: SignalingHostCore) {
    private class Alert(val fromId: String, val eventPin: String, val targets: List<String>)

    /** Các cảnh báo đang mở, theo alert_id (như `emergencies` của Python). */
    private val alerts = LinkedHashMap<String, Alert>()

    fun isActive(alertId: String): Boolean = alertId in alerts

    private fun alertIdOf(data: JsonObject): String =
        ((data["alert_id"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content ?: "").trim().take(MAX_ALERT_ID_LEN)

    // sos_channel / phần cộng thêm của user_channels: kênh SOS của các cảnh báo có người này (gửi hoặc nhận)
    fun sosChannelsOf(userId: String): Set<String> {
        val pin = core.profiles[userId]?.eventPin ?: ""
        return alerts.entries
            .filter { (_, a) -> a.eventPin == pin && (userId == a.fromId || userId in a.targets) }
            .map { TeamChannels.sosChannel(it.key) }
            .toSet()
    }

    // handle_emergency
    fun send(userId: String, data: JsonObject): List<HostOutbound> {
        val sender = core.profiles[userId] ?: return emptyList()
        val pin = sender.eventPin
        val alertId = alertIdOf(data)
        if (!sender.isOrganizer || pin.isEmpty()) {
            // Chỉ chủ sự kiện được phát: thành viên bị từ chối
            return core.sendTo(userId, sent(alertId, emptyList(), "not_organizer"))
        }
        if (alertId.isEmpty()) return emptyList()

        val rawTargets = data["target_ids"] as? JsonArray
        val wanted = rawTargets?.takeIf { it.isNotEmpty() }
            ?.map { (it as? JsonPrimitive)?.content ?: it.toString() }?.toSet()
        val targets = core.membersOf(pin)
            .map { (it["user_id"] as JsonPrimitive).content }
            .filter { it != userId && (wanted == null || it in wanted) }

        val out = mutableListOf<HostOutbound>()
        // Mỗi người chỉ một cuộc gọi khẩn cấp: phát cái mới thì kết thúc cái cũ
        for (oldId in alerts.filter { (id, a) -> a.fromId == userId && id != alertId }.keys.toList()) {
            out += end(oldId)
        }
        alerts[alertId] = Alert(userId, pin, targets)

        val payload = buildJsonObject {
            put("type", "emergency_alert")
            put("alert_id", alertId)
            put("event_pin", pin)
            put("from_id", userId) // Máy chủ tự gắn người gửi: thiết bị không giả mạo được
            put("from_name", sender.displayName.ifEmpty { userId })
            put("from_role", sender.roleTitle.ifEmpty { "Chủ sự kiện" })
            put("is_direct_call", if ("is_direct_call" in data) truthy(data["is_direct_call"]) else true)
        }
        val delivered = mutableListOf<String>()
        for (t in targets) {
            val sentOut = core.sendTo(t, payload)
            if (sentOut.isNotEmpty()) {
                out += sentOut
                delivered += t
            }
        }
        out += core.sendTo(userId, sent(alertId, delivered, ""))
        return out
    }

    // handle_emergency_cancel: chỉ người đã phát mới kết thúc được
    fun cancel(userId: String, data: JsonObject): List<HostOutbound> {
        val alertId = alertIdOf(data)
        val info = alerts[alertId]
        if (info == null || info.fromId != userId) return emptyList()
        return end(alertId)
    }

    // Người phát rời đi: kết thúc mọi cảnh báo của họ
    fun endAllFrom(userId: String): List<HostOutbound> =
        alerts.filter { it.value.fromId == userId }.keys.toList().flatMap { end(it) }

    // end_emergency: báo máy nhận tắt cảnh báo, đóng kênh SOS và trả lượt nói của kênh đó
    private fun end(alertId: String): List<HostOutbound> {
        val info = alerts.remove(alertId) ?: return emptyList()
        val payload = buildJsonObject {
            put("type", "emergency_cancelled")
            put("alert_id", alertId)
            put("event_pin", info.eventPin)
        }
        val out = info.targets.flatMap { core.sendTo(it, payload) }.toMutableList()
        out += core.floor.releaseChannel(info.eventPin, TeamChannels.sosChannel(alertId), "left")
        return out
    }

    private fun sent(alertId: String, delivered: List<String>, reason: String): JsonObject = buildJsonObject {
        put("type", "emergency_sent")
        put("alert_id", alertId)
        putJsonArray("delivered") { delivered.forEach { add(JsonPrimitive(it)) } }
        put("reason", reason)
    }

    private fun truthy(e: JsonElement?): Boolean {
        if (e == null || e is JsonNull) return false
        val p = e as? JsonPrimitive ?: return true
        p.booleanOrNull?.let { return it }
        return p.content.isNotEmpty() && p.content != "0" && p.content != "0.0"
    }

    companion object {
        const val MAX_ALERT_ID_LEN = 64
    }
}
