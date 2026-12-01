package com.example.damthoai.host

import com.example.damthoai.network.model.CatalogEntry

/** Sự kiện mà điện thoại này đang làm máy chủ (một máy chủ chỉ phục vụ đúng một sự kiện). */
data class HostedEvent(
    val pin: String,
    val adminCode: String,
    val eventName: String,
    val catalog: List<CatalogEntry>?
)

/**
 * Một gói tin máy chủ cần gửi ra cho kết nối [conn]. [closeCode] khác null = gửi [text] (nếu không
 * rỗng) rồi đóng kết nối với mã và lý do đó.
 */
data class HostOutbound(
    val conn: Int,
    val text: String,
    val closeCode: Int? = null,
    val closeReason: String = ""
)

/** Hồ sơ một thiết bị đang online (khớp `client_profiles` trong signaling_server.py). */
data class HostProfile(
    var connId: Int,
    var eventPin: String,
    var displayName: String = "",
    var roleTitle: String = "",
    var isOrganizer: Boolean = false,
    var teamRole: String = "tv",
    var channelId: String = "ch_general",
    var channelName: String = "",
    var seatSig: String = ""
)
