package com.example.damthoai.host

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Port 1-1 của tests/test_emergency.py. */
class HostEmergencyTest {
    private val pin = HostHarness.EVENT.pin

    private fun HostHarness.boss() =
        register("User_Boss", organizer = true, extra = mapOf("display_name" to "Tên User_Boss", "role_title" to "Tổng đạo diễn"))

    private fun HostHarness.member(id: String, extra: Map<String, Any?> = emptyMap()) =
        register(id, extra = mapOf("display_name" to "Tên $id") + extra)

    private fun HostHarness.alert(boss: Int, id: String, targets: List<String>? = null) {
        if (targets == null) send(boss, "type" to "emergency", "alert_id" to id)
        else send(boss, "type" to "emergency", "alert_id" to id, "target_ids" to targets)
    }

    private fun HostHarness.xin(conn: Int, channel: String) =
        send(conn, "type" to "floor_request", "channel_id" to channel)

    private fun delivered(h: HostHarness, boss: Int) =
        h.last(boss, "emergency_sent")["delivered"]!!.jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun chiNguoiDuocChonNhan() {
        val h = HostHarness()
        val boss = h.boss()
        val a = h.member("User_A")
        val b = h.member("User_B")
        h.alert(boss, "alert_1", listOf("User_A"))

        val alert = h.last(a, "emergency_alert")
        assertEquals("alert_1", alert["alert_id"]!!.jsonPrimitive.content)
        assertEquals("User_Boss", alert["from_id"]!!.jsonPrimitive.content)
        assertEquals("Tên User_Boss", alert["from_name"]!!.jsonPrimitive.content)
        assertEquals("Tổng đạo diễn", alert["from_role"]!!.jsonPrimitive.content)
        assertEquals(pin, alert["event_pin"]!!.jsonPrimitive.content)
        assertTrue(alert["is_direct_call"]!!.jsonPrimitive.boolean)
        assertEquals(listOf("User_A"), delivered(h, boss))
        assertEquals("", h.last(boss, "emergency_sent")["reason"]!!.jsonPrimitive.content)
        assertTrue(h.received(b, "emergency_alert").isEmpty())
    }

    @Test
    fun danhSachRongLaCaSuKien() {
        val h = HostHarness()
        val boss = h.boss()
        val a = h.member("User_A")
        val other = h.register("User_Other", extra = mapOf("event_pin" to "999999"))
        h.alert(boss, "alert_all")

        assertEquals(1, h.received(a, "emergency_alert").size)
        assertEquals(listOf("User_A"), delivered(h, boss))
        assertTrue(h.received(other, "emergency_alert").isEmpty())
    }

    @Test
    fun thanhVienKhongGuiDuoc() {
        val h = HostHarness()
        h.boss()
        val a = h.member("User_A")
        val b = h.member("User_B")
        h.alert(a, "fake", listOf("User_B"))

        val sent = h.last(a, "emergency_sent")
        assertEquals("not_organizer", sent["reason"]!!.jsonPrimitive.content)
        assertEquals(JsonArray(emptyList()), sent["delivered"])
        assertTrue(h.received(b, "emergency_alert").isEmpty())
    }

    @Test
    fun chiNguoiGuiDuocKetThuc() {
        val h = HostHarness()
        val boss = h.boss()
        val a = h.member("User_A")
        h.alert(boss, "alert_2", listOf("User_A"))

        // Người nhận không được tự huỷ cảnh báo của người khác
        h.send(a, "type" to "emergency_cancel", "alert_id" to "alert_2")
        assertTrue(h.core.emergency.isActive("alert_2"))
        assertTrue(h.received(a, "emergency_cancelled").isEmpty())

        h.send(boss, "type" to "emergency_cancel", "alert_id" to "alert_2")
        val cancelled = h.last(a, "emergency_cancelled")
        assertEquals("alert_2", cancelled["alert_id"]!!.jsonPrimitive.content)
        assertEquals(pin, cancelled["event_pin"]!!.jsonPrimitive.content)
        assertFalse(h.core.emergency.isActive("alert_2"))
    }

    @Test
    fun kenhSosChoNoiXuyenVaiTro() {
        val h = HostHarness()
        val boss = h.boss()
        val a = h.member("User_A")
        val b = h.member("User_B")
        h.alert(boss, "alert_3", listOf("User_A"))
        val channel = "sos_alert_3"

        h.xin(a, channel)
        assertEquals(channel, h.last(a, "floor_granted")["channel_id"]!!.jsonPrimitive.content)
        h.send(a, "type" to "floor_release", "channel_id" to channel)
        h.xin(boss, channel)
        assertEquals(channel, h.last(boss, "floor_granted")["channel_id"]!!.jsonPrimitive.content)
        // Người không được gọi thì không vào được kênh khẩn cấp
        h.xin(b, channel)
        val denied = h.last(b, "floor_denied")
        assertEquals("not_member", denied["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun ketThucThiDongKenhSosVaTraLuot() {
        val h = HostHarness()
        val boss = h.boss()
        val a = h.member("User_A")
        h.alert(boss, "alert_4", listOf("User_A"))
        val channel = "sos_alert_4"
        h.xin(boss, channel)
        assertEquals(1, h.received(boss, "floor_granted").size)

        h.send(boss, "type" to "emergency_cancel", "alert_id" to "alert_4")
        h.last(a, "emergency_cancelled")
        val state = h.last(a, "floor_state")
        assertEquals(channel, state["channel_id"]!!.jsonPrimitive.content)
        assertEquals("left", state["reason"]!!.jsonPrimitive.content)
        h.xin(a, channel)
        assertEquals("not_member", h.last(a, "floor_denied")["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun nguoiGoiThoatThiKetThuc() {
        val h = HostHarness()
        val boss = h.boss()
        val a = h.member("User_A")
        h.alert(boss, "alert_5", listOf("User_A"))
        h.close(boss)

        assertEquals("alert_5", h.last(a, "emergency_cancelled")["alert_id"]!!.jsonPrimitive.content)
        assertFalse(h.core.emergency.isActive("alert_5"))
    }
}
