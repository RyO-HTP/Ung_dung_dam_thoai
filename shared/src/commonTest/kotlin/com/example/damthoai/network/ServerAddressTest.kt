package com.example.damthoai.network

import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.network.model.RegisterMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Địa chỉ máy chủ người dùng nhập trong Cài đặt → Kết nối. */
class ServerAddressTest {
    private fun norm(url: String) = AppStartPrefs.normalizeSignalingUrl(url)

    @Test
    fun chuanHoaDiaChi() {
        assertEquals("ws://192.168.1.8:8765", norm(" 192.168.1.8:8765 "))
        assertEquals("ws://192.168.1.8:8765", norm("http://192.168.1.8:8765/"))
        assertEquals("wss://ung-dung-dam-thoai.onrender.com", norm("https://ung-dung-dam-thoai.onrender.com/"))
        assertEquals("wss://x.onrender.com", norm("wss://x.onrender.com"))
        assertEquals("", norm("   "))
    }

    @Test
    fun kiemTraDiaChiHopLe() {
        assertTrue(ServerLocator.isValidServerUrl(norm("192.168.1.8:8765")))
        assertTrue(ServerLocator.isValidServerUrl("wss://ung-dung-dam-thoai.onrender.com"))
        assertFalse(ServerLocator.isValidServerUrl(norm("192.168.1.8:99999")))
        assertFalse(ServerLocator.isValidServerUrl(norm("192.168.1.8:abc")))
        assertFalse(ServerLocator.isValidServerUrl(norm("may chu")))
        assertFalse(ServerLocator.isValidServerUrl("ftp://192.168.1.8"))
    }

    @Test
    fun goiDangKyMangCoTaoSuKienMoi() {
        val encode = { msg: RegisterMessage ->
            Json.parseToJsonElement(SignalingJson.encodeToString(RegisterMessage.serializer(), msg)).jsonObject
        }
        assertEquals("true", encode(RegisterMessage(userId = "U", newEvent = true))["new_event"]?.jsonPrimitive?.content)
        assertNull(encode(RegisterMessage(userId = "U"))["new_event"])
    }
}
