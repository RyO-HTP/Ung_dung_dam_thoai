package com.example.damthoai.service

import com.example.damthoai.network.ServerLocator
import com.example.damthoai.platform.DiscoveredServer

/**
 * Quy tắc để điện thoại của chủ sự kiện tự làm máy chủ Signaling khi không có máy chủ nào,
 * và nhường lại khi máy chủ đám mây (Render) hoặc một máy chủ khác trong LAN xuất hiện.
 */
object HostingPolicy {
    /** Máy chủ chạy ngay trên máy này: chủ sự kiện kết nối tới nó như mọi máy chủ khác. */
    const val LOCAL_URL = "ws://127.0.0.1:8765"

    /** Đang làm máy chủ: cứ chừng này lại kiểm tra xem có nên nhường không. */
    const val YIELD_CHECK_MS = 30_000L

    /**
     * Có nên tự bật máy chủ trên máy này không: chỉ chủ sự kiện, không dùng máy chủ tự nhập,
     * đang bật "Mạng nội bộ", nền tảng làm được máy chủ, và đã tìm khắp nơi mà không thấy máy chủ nào.
     */
    fun shouldStartHosting(
        isOrganizer: Boolean,
        hasManualServer: Boolean,
        lanEnabled: Boolean,
        canHost: Boolean,
        searchFoundNothing: Boolean
    ): Boolean = hostingAllowed(isOrganizer, hasManualServer, lanEnabled, canHost) && searchFoundNothing

    /** Máy này có được làm máy chủ không (bỏ qua chuyện đã tìm thấy máy chủ khác hay chưa). */
    fun hostingAllowed(isOrganizer: Boolean, hasManualServer: Boolean, lanEnabled: Boolean, canHost: Boolean): Boolean =
        isOrganizer && !hasManualServer && lanEnabled && canHost

    /**
     * Máy chủ trên máy này đang chạy nhưng không còn được phép (tắt "Mạng nội bộ", không còn là chủ sự kiện,
     * vừa nhập máy chủ riêng): phải tắt, kẻo bỏ lại một máy chủ mồ côi giữ các máy khác.
     */
    fun shouldStopDisallowedHost(running: Boolean, allowed: Boolean): Boolean = running && !allowed

    /**
     * Máy chủ đang phục vụ mã [hostedPin] nhưng sự kiện hiện tại là [currentPin] (đổi PIN lúc máy chủ đang bật):
     * phải bật lại cho mã mới. [hostedPin] null = nền tảng không cho biết, không làm gì.
     */
    fun needsRestartForPin(running: Boolean, hostedPin: String?, currentPin: String): Boolean =
        running && hostedPin != null && hostedPin != currentPin

    /** Số lần liên tiếp (mỗi [YIELD_CHECK_MS]) thấy Render sống thì mới nhường, tránh nhường qua lại khi mạng chập chờn. */
    const val CLOUD_YIELD_CONFIRMATIONS = 2

    /** Cập nhật chuỗi lần liên tiếp thấy Render sống: chết một lần là đếm lại từ đầu. */
    fun nextCloudStreak(streak: Int, cloudAlive: Boolean): Int = if (cloudAlive) streak + 1 else 0

    fun shouldYieldToCloud(streak: Int): Boolean = streak >= CLOUD_YIELD_CONFIRMATIONS

    /** Tiền tố tên dịch vụ mDNS của máy chủ chạy trên điện thoại (xem MdnsAdvertiser). */
    const val PHONE_SERVICE_PREFIX = ServerLocator.PHONE_SERVICE_PREFIX

    /** Đang làm máy chủ: có nên tắt để nhường không. */
    fun shouldStopHosting(isOrganizer: Boolean, cloudAlive: Boolean, otherLanServerFound: Boolean): Boolean =
        !isOrganizer || cloudAlive || otherLanServerFound

    /**
     * URL này là máy chủ trên chính máy này (127.0.0.1 hoặc IP của máy)? Khi đó không coi là "máy chủ khác":
     * không lưu làm địa chỉ lần trước, không tắt máy chủ của mình.
     */
    fun isOwnServerUrl(url: String, ownIps: Set<String>): Boolean {
        val host = ServerLocator.hostOf(url) ?: return false
        return host == "127.0.0.1" || host == "localhost" || host in ownIps
    }

    /**
     * Máy chủ tìm qua mDNS có đáng để nhường không. Bỏ qua:
     *  - dịch vụ của chính máy này (theo tên; NSD có thể đổi thành "tên (2)");
     *  - host không phải IPv4 (IPv6), loopback, hoặc là IP của máy này;
     *  - điện thoại làm máy chủ cho SỰ KIỆN KHÁC (TXT pin khác/không có): nhường cho nó thì hai chủ sự kiện
     *    sẽ nhường qua lại mãi, và máy chủ đó cũng không nhận mã sự kiện của mình.
     * Máy chủ không phải điện thoại (signaling_server.py trên laptop, phục vụ mọi mã) thì được nhận.
     */
    fun isBetterLanServer(server: DiscoveredServer, ownName: String?, ownIps: Set<String>, ourPin: String): Boolean {
        if (ownName != null && (server.name == ownName || server.name.startsWith("$ownName ("))) return false
        val parts = server.host.split('.')
        if (parts.size != 4 || parts.any { p -> p.toIntOrNull()?.let { it in 0..255 } != true }) return false
        if (parts[0] == "127" || server.host in ownIps) return false
        return ServerLocator.servesEvent(server, ourPin)
    }
}
