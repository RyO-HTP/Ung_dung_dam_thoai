package com.example.damthoai.platform

import kotlinx.coroutines.flow.Flow

/** Máy chủ Signaling tìm thấy trong LAN qua mDNS/Bonjour. */
/** [pin]: mã sự kiện trong bản ghi TXT (chỉ máy chủ trên điện thoại quảng bá; máy chủ Python thì null). */
data class DiscoveredServer(val name: String, val host: String, val port: Int, val pin: String? = null) {
    val wsUrl: String get() = "ws://$host:$port"
}

/** Tìm máy chủ trong mạng LAN bằng mDNS (Android NSD / iOS Bonjour NWBrowser). */
interface ServerDiscovery {
    val serverFound: Flow<DiscoveredServer>
    fun startDiscovery()
    fun stopDiscovery()
}

/** Thao tác mạng mức thấp phục vụ quét LAN (socket TCP, đọc IP của các card mạng). */
interface LanProbe {
    /** Thử mở kết nối TCP. Hàm chặn luồng: gọi trên Dispatchers.IO / Default. */
    fun isPortOpen(host: String, port: Int, timeoutMs: Int): Boolean

    /** Các IPv4 cùng dải /24 với mạng LAN máy đang tham gia (trừ chính máy). */
    fun lanScanTargets(): List<String>

    /** Các IPv4 nội bộ của chính máy này (để không nhận nhầm máy chủ do chính mình chạy). */
    fun ownLanIps(): Set<String> = emptySet()
}

/** Báo khi đổi mạng (Wi-Fi <-> 4G) để chạy Seamless Handover. */
interface NetworkMonitor {
    fun start(onNetworkChanged: () -> Unit)
    fun stop()
}

/** Phiên âm thanh đàm thoại của hệ điều hành (Android: MODE_IN_COMMUNICATION, iOS: AVAudioSession .voiceChat). */
interface CallAudioSession {
    fun start()
    fun release()
}

/** Âm báo PTT của hệ điều hành. */
interface PttTones {
    /** Tiếng bíp "được lượt nói": phát đúng lúc mic mở, báo người dùng bắt đầu nói được. */
    fun playTalkPermit()

    /** Không phát gì (máy ảo, unit test). */
    object None : PttTones {
        override fun playTalkPermit() {}
    }
}

/**
 * Tập hợp các dịch vụ riêng của từng nền tảng. Gọi [install] một lần khi khởi động app
 * (Android: MainActivity/Application, iOS: MainViewController) TRƯỚC khi dùng DamThoaiCallManager.
 */
class PlatformServices(
    val rtc: RtcEngine,
    val discovery: ServerDiscovery,
    val lanProbe: LanProbe,
    val networkMonitorFactory: () -> NetworkMonitor,
    val callAudio: CallAudioSession,
    /** Địa chỉ máy chủ Signaling trên đám mây (Render); "" để tắt. */
    val cloudSignalingUrl: String,
    /** Hệ điều hành cho phép dùng phím âm lượng làm PTT không (iOS: không). */
    val supportsVolumeKeyPtt: Boolean,
    val pttTones: PttTones = PttTones.None,
    /**
     * Cho nhập "Máy chủ riêng" (Cài đặt → Kết nối): chỉ bản debug, để nhà phát triển thử máy chủ trên
     * máy tính. Bản phát hành ẩn mục này và bỏ qua địa chỉ đã lưu: lỡ nhập sai thì máy sẽ chỉ nối vào
     * địa chỉ sai và không thấy ai trong sự kiện.
     */
    val allowCustomServer: Boolean = false,
    /** Cho điện thoại làm máy chủ Signaling (Android); null = nền tảng không hỗ trợ (iOS). */
    val localServerHost: LocalServerHost? = null,
) {
    companion object {
        private var current: PlatformServices? = null

        fun install(services: PlatformServices) {
            current = services
        }

        val instance: PlatformServices
            get() = current ?: error("PlatformServices chưa được install() khi khởi động app")

        val isInstalled: Boolean get() = current != null
    }
}
