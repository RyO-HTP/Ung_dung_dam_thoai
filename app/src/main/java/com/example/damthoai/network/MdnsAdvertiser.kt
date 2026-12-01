package com.example.damthoai.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log

/**
 * Phát sóng mDNS "_bodam._tcp." để máy khác trong LAN tự tìm thấy điện thoại này khi làm máy chủ.
 * Lỗi phát sóng chỉ ghi log, không làm hỏng máy chủ.
 */
class MdnsAdvertiser(context: Context) {

    companion object {
        private const val TAG = "MdnsAdvertiser"
        private const val SERVICE_TYPE = "_bodam._tcp."
    }

    private val nsdManager: NsdManager =
        context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager

    private var listener: NsdManager.RegistrationListener? = null

    private val baseName = "BoDamPhone-${Build.MODEL}"

    // Tên NSD thật sự đăng ký (có thể bị đổi thành "… (2)" khi trùng tên trong mạng)
    @Volatile
    private var registeredName: String? = null

    /** Tên dịch vụ máy này đang quảng bá: tên đã đăng ký nếu biết, không thì tên gốc. */
    val advertisedName: String get() = registeredName ?: baseName

    /** Quảng bá máy chủ ở [port]; bản ghi TXT "pin" cho máy khác biết máy chủ này phục vụ sự kiện nào. */
    @Synchronized
    fun register(port: Int, pin: String) {
        unregister()
        val info = NsdServiceInfo().apply {
            serviceName = baseName
            serviceType = SERVICE_TYPE
            setPort(port)
            setAttribute("pin", pin)
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(registeredService: NsdServiceInfo) {
                synchronized(this@MdnsAdvertiser) {
                    // Báo muộn của lần đăng ký cũ (đã hủy) không được ghi đè tên của lần đăng ký hiện tại
                    if (listener !== this) return
                    registeredName = registeredService.serviceName
                }
                Log.d(TAG, "Đã phát sóng mDNS: ${registeredService.serviceName}")
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Lỗi phát sóng mDNS: mã lỗi $errorCode")
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "Đã dừng phát sóng mDNS.")
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Lỗi dừng phát sóng mDNS: mã lỗi $errorCode")
            }
        }
        // Gán trước khi đăng ký: callback có thể tới ngay, và chỉ nhận callback của listener hiện tại
        listener = l
        try {
            nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
        } catch (e: Exception) {
            listener = null
            Log.e(TAG, "Lỗi khi gọi registerService: ${e.message}", e)
        }
    }

    @Synchronized
    fun unregister() {
        val l = listener ?: return
        listener = null
        registeredName = null
        try {
            nsdManager.unregisterService(l)
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi hủy đăng ký mDNS: ${e.message}")
        }
    }
}
