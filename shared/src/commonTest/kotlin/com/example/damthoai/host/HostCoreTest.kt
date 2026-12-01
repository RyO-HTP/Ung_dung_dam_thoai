package com.example.damthoai.host

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HostCoreTest {
    private fun users(h: HostHarness, conn: Int) =
        h.last(conn, "user_list")["users"]!!.jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun dangKyNhanCauHinhVaDanhSach() {
        val h = HostHarness()
        val a = h.register("User_A")

        // App đọc "config.iceServers" (như webrtc_config.py); ngoại tuyến nên rỗng
        val cfg = h.last(a, "webrtc_config")["config"]!!.jsonObject
        assertEquals(JsonArray(emptyList()), cfg["iceServers"])

        val info = h.last(a, "event_info")
        assertEquals("123456", info["event_pin"]!!.jsonPrimitive.content)
        assertEquals("Đêm nhạc", info["event_name"]!!.jsonPrimitive.content)
        assertTrue(info["found"]!!.jsonPrimitive.boolean)

        assertEquals(listOf("User_A"), users(h, a))
    }

    @Test
    fun thanhVienMoiVaoThiMoiNguoiNhanDanhSach() {
        val h = HostHarness()
        val a = h.register("User_A")
        h.register("User_B")

        assertEquals(listOf("User_A", "User_B"), users(h, a))
        val keys = setOf(
            "user_id", "display_name", "role_title", "is_organizer",
            "team_role", "channel_id", "channel_name", "conn_id"
        )
        val members = h.last(a, "user_list")["members"]!!.jsonArray
        assertEquals(2, members.size)
        members.forEach { assertEquals(keys, it.jsonObject.keys) }
    }

    @Test
    fun pinKhacThiKhongVaoSuKien() {
        val h = HostHarness()
        val a = h.register("User_A")
        val x = h.register("User_X", extra = mapOf("event_pin" to "999999", "verify_event" to true))

        assertEquals("999999", h.last(x, "event_not_found")["event_pin"]!!.jsonPrimitive.content)
        assertEquals(listOf("User_A"), users(h, a))
    }

    @Test
    fun chuyenTiepOfferDungNguoiNhan() {
        val h = HostHarness()
        val a = h.register("User_A")
        val b = h.register("User_B")
        val before = h.all(a).size

        h.send(a, "type" to "offer", "target_id" to "User_B", "sdp" to "x")

        val offer = h.last(b, "offer")
        // Máy chủ gắn người gửi vào "sender_id" (như signaling_server.py; app đọc trường này)
        assertEquals("User_A", offer["sender_id"]!!.jsonPrimitive.content)
        assertEquals("x", offer["sdp"]!!.jsonPrimitive.content)
        assertEquals(before, h.all(a).size)
    }

    @Test
    fun ngatKetNoiThiDanhSachCapNhat() {
        val h = HostHarness()
        val a = h.register("User_A")
        val b = h.register("User_B")

        h.close(b)

        assertEquals(listOf("User_A"), users(h, a))
        assertEquals(1, h.core.onlineCount)
    }

    @Test
    fun goiTinHongBiBoQua() {
        val h = HostHarness()
        val c = h.connect()
        h.sendRaw(c, "không phải json")
        h.sendRaw(c, "[1,2]")
        h.send(c, "type" to "offer")
        assertTrue(h.all(c).isEmpty())

        h.send(c, "type" to "register", "user_id" to "User_A", "event_pin" to "123456")
        assertEquals(listOf("User_A"), users(h, c))
    }

    @Test
    fun dangKyLaiTuKetNoiMoiThiDongPhienCu() {
        val h = HostHarness()
        val old = h.register("User_A")
        val new = h.register("User_A")

        assertEquals(4000, h.closed[old])
        h.close(old) // phiên cũ đóng muộn không được gỡ phiên mới
        assertEquals(1, h.core.onlineCount)
        assertEquals(listOf("User_A"), users(h, new))
    }
    @Test
    fun demNguoiChiTinhThanhVienSuKien() {
        val h = HostHarness()
        h.register("User_A")
        h.register("User_B")
        // Sai mã sự kiện: vẫn giữ socket nhưng không thuộc sự kiện nào
        h.register("User_X", extra = mapOf("event_pin" to "999999"))

        assertEquals(3, h.core.onlineCount)
        assertEquals(2, h.core.eventMemberCount)
    }
}
