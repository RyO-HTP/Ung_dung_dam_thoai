package com.example.damthoai.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.example.damthoai.platform.NetworkMonitor

/**
 * Android: theo dõi đổi mạng Wi-Fi <-> 4G bằng ConnectivityManager (cài đặt [NetworkMonitor]).
 *
 * Chỉ theo dõi MẠNG MẶC ĐỊNH (mạng app đang dùng). Nếu theo dõi mọi mạng có Internet, máy vừa có
 * Wi-Fi vừa giữ 4G chạy nền sẽ nhận onCapabilitiesChanged của cả hai (VD mỗi lần sóng 4G đổi) và
 * tưởng nhầm là vừa đổi mạng, gây ICE Restart liên tục làm âm thanh ngắt quãng.
 */
class NetworkChangeReceiver(context: Context) : NetworkMonitor {
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var onNetworkChanged: () -> Unit = {}

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        private var lastNetworkType: Int? = null

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            super.onCapabilitiesChanged(network, networkCapabilities)
            // Mạng mặc định báo lại (VD đổi cường độ sóng) mà vẫn cùng loại: không phải đổi mạng

            val isWifi = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            val isCellular = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            val currentNetworkType = when {
                isWifi -> 1
                isCellular -> 2
                else -> 0
            }

            // Kích hoạt Seamless Handover khi phát hiện nhảy mạng
            if (lastNetworkType != null && lastNetworkType != currentNetworkType && currentNetworkType != 0) {
                Log.d("NetworkChange", "Đổi mạng Wi-Fi/4G. Kích hoạt Seamless Handover...")
                onNetworkChanged()
            }
            lastNetworkType = currentNetworkType
        }
    }

    override fun start(onNetworkChanged: () -> Unit) {
        this.onNetworkChanged = onNetworkChanged
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        } catch (e: Exception) {
            Log.e("NetworkChange", "Không theo dõi được mạng: ${e.message}")
        }
    }

    override fun stop() {
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (e: Exception) {
            Log.e("NetworkChange", "Lỗi hủy đăng ký: ${e.message}")
        }
    }
}
