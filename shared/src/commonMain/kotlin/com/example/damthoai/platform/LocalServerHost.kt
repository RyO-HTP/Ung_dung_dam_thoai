package com.example.damthoai.platform

import com.example.damthoai.host.HostedEvent
import com.example.damthoai.network.ServerLocator
import kotlinx.coroutines.flow.StateFlow

/** Điện thoại đóng vai máy chủ Signaling cho một sự kiện (chỉ Android hiện thực). */
interface LocalServerHost {
    /** Bật máy chủ cho [event] ở [port]; false nếu không mở được cổng. Đang chạy thì tắt bản cũ trước. */
    suspend fun start(event: HostedEvent, port: Int = ServerLocator.DEFAULT_PORT): Boolean

    suspend fun stop()

    val running: StateFlow<Boolean>

    /** Số máy đang kết nối (để hiện "N người"). */
    val clients: StateFlow<Int>

    /** Tên dịch vụ mDNS máy này đang quảng bá (để không nhận nhầm chính mình); null nếu không biết. */
    val advertisedName: String? get() = null

    /** Mã sự kiện máy chủ đang phục vụ (null khi đã tắt, hoặc nền tảng không cho biết). */
    val hostedPin: String? get() = null
}
