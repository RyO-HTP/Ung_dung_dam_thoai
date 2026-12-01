package com.example.damthoai.host

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Dựng các gói JSON gửi ra, đúng từng trường như signaling_server.py (snake_case). */
internal object HostPayloads {
    // signaling_server.py: handle_register (gói webrtc_config) + webrtc_config.get_ice_servers_config.
    // Chạy ngoại tuyến nên không có STUN/TURN: danh sách rỗng, máy nối nhau qua địa chỉ LAN.
    fun webrtcConfig(): JsonObject = buildJsonObject {
        put("type", "webrtc_config")
        put("config", buildJsonObject { put("iceServers", JsonArray(emptyList())) })
    }

    // signaling_server.py: event_info_payload
    fun eventInfo(event: HostedEvent): JsonObject = buildJsonObject {
        put("type", "event_info")
        put("event_pin", event.pin)
        put("event_name", event.eventName)
        put("found", event.eventName.isNotEmpty())
        putJsonArray("catalog") {
            event.catalog.orEmpty().forEach { add(buildJsonObject { put("id", it.id); put("name", it.name) }) }
        }
    }

    // signaling_server.py: handle_register (nhánh event_not_found)
    fun eventNotFound(pin: String): JsonObject = buildJsonObject {
        put("type", "event_not_found")
        put("event_pin", pin)
    }

    // signaling_server.py: members_of
    fun member(userId: String, p: HostProfile): JsonObject = buildJsonObject {
        put("user_id", userId)
        put("display_name", p.displayName.ifEmpty { userId })
        put("role_title", p.roleTitle)
        put("is_organizer", p.isOrganizer)
        put("team_role", p.teamRole.ifEmpty { "tv" })
        put("channel_id", p.channelId.ifEmpty { "ch_general" })
        put("channel_name", p.channelName)
        put("conn_id", p.connId)
    }

    // signaling_server.py: verify_organizer / handle_register (gói organizer_denied)
    fun organizerDenied(pin: String, reason: String): JsonObject = buildJsonObject {
        put("type", "organizer_denied")
        put("event_pin", pin)
        put("reason", reason)
    }

    // signaling_server.py: kicked_payload
    fun kicked(pin: String, byName: String?): JsonObject = buildJsonObject {
        put("type", "kicked")
        put("event_pin", pin)
        put("by_name", byName?.ifEmpty { null } ?: "Chủ sự kiện")
    }

    // signaling_server.py: seat_assigned_payload
    fun seatAssigned(seat: HostSeat, byName: String?, reason: String, sig: String): JsonObject = buildJsonObject {
        put("type", "seat_assigned")
        put("team_role", seat.teamRole)
        put("channel_id", seat.channelId)
        put("channel_name", seat.channelName)
        put("by_name", byName?.ifEmpty { null } ?: "Chủ sự kiện")
        put("reason", reason)
        put("sig", sig)
    }

    // signaling_server.py: handle_set_seat / handle_kick (nhánh deny)
    fun setSeatDenied(targetId: String, reason: String): JsonObject = buildJsonObject {
        put("type", "set_seat_denied")
        put("target_id", targetId)
        put("reason", reason)
    }

    // signaling_server.py: notify_user_list
    fun userList(pin: String, members: List<JsonObject>): JsonObject = buildJsonObject {
        put("type", "user_list")
        put("event_pin", pin)
        // Trường cũ, giữ để tương thích app bản trước
        putJsonArray("users") { members.forEach { add(it["user_id"] ?: JsonNull) } }
        put("members", JsonArray(members))
    }
}
