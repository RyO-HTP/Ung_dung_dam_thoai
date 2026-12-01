package com.example.damthoai.network

import com.example.damthoai.network.model.RegisterMessage
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** TV1: gói đăng ký phải mang device_key / token đúng tên trường mà signaling_server.py đọc. */
class RegisterSecurityTest {
    private fun encode(msg: RegisterMessage) =
        Json.parseToJsonElement(SignalingJson.encodeToString(RegisterMessage.serializer(), msg)).jsonObject

    @Test
    fun registerCarriesDeviceKeyAndToken() {
        val json = encode(RegisterMessage(userId = "User_A", deviceKey = "khoa-rieng-cua-may", token = "ma-nhom"))
        assertEquals("register", json["type"]?.jsonPrimitive?.content)
        assertEquals("khoa-rieng-cua-may", json["device_key"]?.jsonPrimitive?.content)
        assertEquals("ma-nhom", json["token"]?.jsonPrimitive?.content)
    }

    @Test
    fun tokenOmittedWhenBuildHasNone() {
        val json = encode(RegisterMessage(userId = "User_A", deviceKey = "khoa-rieng-cua-may"))
        assertFalse(json.containsKey("token"))
    }

    @Test
    fun rejectionCodesMatchServer() {
        assertEquals(4001, SignalingClient.CLOSE_UNAUTHORIZED)
        assertEquals(4002, SignalingClient.CLOSE_BAD_REQUEST)
        assertEquals(4009, SignalingClient.CLOSE_USER_ID_TAKEN)
    }
}
