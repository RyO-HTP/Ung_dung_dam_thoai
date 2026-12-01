package com.example.damthoai.host

import com.example.damthoai.data.qr.SeatSignature
import com.example.damthoai.network.model.CatalogEntry
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HostAdminTest {
    private val pin = "123456"
    private val admin = "ADM-TEST01"
    private val keyA = "may-that-cua-A-0123456789"
    private val keyThief = "may-ke-gian-9876543210"

    private fun members(h: HostHarness, conn: Int) =
        h.last(conn, "user_list")["members"]!!.jsonArray.map { it.jsonObject }

    private fun memberIds(h: HostHarness, conn: Int) =
        members(h, conn).map { it["user_id"]!!.jsonPrimitive.content }

    private fun isOrganizer(h: HostHarness, conn: Int, userId: String) =
        members(h, conn).first { it["user_id"]!!.jsonPrimitive.content == userId }["is_organizer"]!!.jsonPrimitive.boolean

    private fun str(o: kotlinx.serialization.json.JsonObject, k: String) = o[k]!!.jsonPrimitive.content

    @Test
    fun dungMaQuanTriLaChuSuKien() {
        val h = HostHarness()
        val boss = h.register("User_Boss", organizer = true)
        assertTrue(isOrganizer(h, boss, "User_Boss"))
        assertTrue(h.received(boss, "organizer_denied").isEmpty())
    }

    @Test
    fun saiMaVaoNhuThanhVien() {
        val h = HostHarness()
        val boss = h.register("User_Boss", organizer = true)
        val other = h.register("User_Other", organizer = true, extra = mapOf("admin_code" to "ADM-SAI000"))

        assertEquals("bad_code", str(h.last(other, "organizer_denied"), "reason"))
        assertEquals(pin, str(h.last(other, "organizer_denied"), "event_pin"))
        assertEquals(listOf("User_Boss", "User_Other"), memberIds(h, boss))
        assertFalse(isOrganizer(h, boss, "User_Other"))
    }

    @Test
    fun khoiPhucTrenMayMoiThiMayCuMatQuyen() {
        val h = HostHarness()
        val old = h.register("User_Boss", organizer = true)
        // Máy mới đúng mã nhưng không "restore": không giành được quyền
        val fresh = h.register("User_Boss2", organizer = true)
        assertEquals("revoked", str(h.last(fresh, "organizer_denied"), "reason"))
        assertTrue(h.received(old, "organizer_denied").isEmpty())

        // Khôi phục: máy cũ mất quyền và được báo
        h.send(fresh, "type" to "register", "user_id" to "User_Boss2", "event_pin" to pin,
            "is_organizer" to true, "admin_code" to admin, "restore" to true)
        assertEquals("revoked", str(h.last(old, "organizer_denied"), "reason"))
        assertTrue(isOrganizer(h, fresh, "User_Boss2"))
        assertFalse(isOrganizer(h, fresh, "User_Boss"))
    }

    @Test
    fun taoSuKienTrungPinBiBao() {
        val h = HostHarness()
        val boss = h.register("User_Boss", organizer = true)
        val other = h.register(
            "User_Other", organizer = true,
            extra = mapOf("admin_code" to "ADM-KHAC99", "new_event" to true)
        )
        assertEquals("pin_taken", str(h.last(other, "organizer_denied"), "reason"))
        assertTrue(h.received(other, "webrtc_config").isNotEmpty())
        // Không bị nhét vào sự kiện của người khác
        assertEquals(listOf("User_Boss"), memberIds(h, boss))

        // Kết nối lại sự kiện của chính mình (cùng mã) thì được nhận
        h.send(boss, "type" to "register", "user_id" to "User_Boss", "event_pin" to pin,
            "is_organizer" to true, "admin_code" to admin, "new_event" to true)
        assertTrue(h.received(boss, "organizer_denied").isEmpty())
        assertTrue(isOrganizer(h, boss, "User_Boss"))
    }

    @Test
    fun keGiaMaoKhongChiemDuocId() {
        val h = HostHarness()
        val victim = h.register("User_A", extra = mapOf("device_key" to keyA))
        val thief = h.register("User_A", extra = mapOf("device_key" to keyThief))
        assertEquals(4009, h.closed[thief])

        // Nạn nhân vẫn là kết nối hợp lệ, vẫn nhận được gói tin
        val b = h.register("User_B")
        h.send(b, "type" to "offer", "target_id" to "User_A", "sdp" to "x")
        assertEquals("x", str(h.last(victim, "offer"), "sdp"))
        assertEquals(null, h.closed[victim])

        // Chủ ID rời đi rồi thì ID vẫn thuộc máy đó
        h.close(victim)
        val thief2 = h.register("User_A", extra = mapOf("device_key" to keyThief))
        assertEquals(4009, h.closed[thief2])
        // Máy không gửi device_key cũng không chiếm được ID đã có chủ
        val noKey = h.register("User_A")
        assertEquals(4009, h.closed[noKey])
    }

    @Test
    fun idQuaDaiBiTuChoi() {
        val h = HostHarness()
        val c = h.register("U".repeat(65))
        assertEquals(4002, h.closed[c])
    }

    @Test
    fun maSaiPinKhongVaoDanhSach() {
        val h = HostHarness()
        val a = h.register("User_A")
        h.register("User_X", extra = mapOf("event_pin" to "999999"))
        assertEquals(listOf("User_A"), memberIds(h, a))
    }

    @Test
    fun tuKhaiTruongBanBiHa() {
        val h = HostHarness()
        h.register("User_Boss", organizer = true)
        val cheat = h.register("User_Cheat", extra = mapOf("team_role" to "ban", "channel_id" to "ch_01"))

        val seat = h.last(cheat, "seat_assigned")
        assertEquals("unverified", str(seat, "reason"))
        assertEquals("tv", str(seat, "team_role"))
        assertEquals("ch_general", str(seat, "channel_id"))
        // Không còn vào được kênh Ban chỉ huy
        h.send(cheat, "type" to "floor_request", "channel_id" to "ch_01")
        assertEquals("not_member", str(h.last(cheat, "floor_denied"), "reason"))
    }

    @Test
    fun saiChuKyBiHa() {
        val h = HostHarness()
        h.register("User_Boss", organizer = true)
        val cheat = h.register(
            "User_Cheat",
            extra = mapOf("team_role" to "nhom", "channel_id" to "ch_02", "seat_sig" to "0000000000000000")
        )
        assertEquals("unverified", str(h.last(cheat, "seat_assigned"), "reason"))
    }

    @Test
    fun qrCoChuKyGiuVaiTro() {
        val h = HostHarness()
        h.register("User_Boss", organizer = true)
        val sig = SeatSignature.sign(admin, pin, "nhom", "ch_02")
        val lead = h.register(
            "User_Lead",
            extra = mapOf("team_role" to "nhom", "channel_id" to "ch_02", "seat_sig" to sig)
        )
        assertTrue(h.received(lead, "seat_assigned").isEmpty())
        val me = members(h, lead).first { str(it, "user_id") == "User_Lead" }
        assertEquals("nhom", str(me, "team_role"))
    }

    @Test
    fun thanhVienPinKhongCanChuKy() {
        val h = HostHarness()
        h.register("User_Boss", organizer = true)
        val member = h.register("User_A")
        assertTrue(h.received(member, "seat_assigned").isEmpty())
    }

    @Test
    fun doiVaiTroGuiKemChuKy() {
        val h = HostHarness()
        val boss = h.register("User_Boss", organizer = true, extra = mapOf("display_name" to "Chị Lan"))
        val a = h.register("User_A")
        h.send(boss, "type" to "set_seat", "target_id" to "User_A", "team_role" to "nhom",
            "channel_id" to "ch_02", "channel_name" to "Sân khấu")

        val seat = h.last(a, "seat_assigned")
        assertEquals("nhom", str(seat, "team_role"))
        assertEquals("ch_02", str(seat, "channel_id"))
        assertEquals("Chị Lan", str(seat, "by_name"))
        assertEquals("", str(seat, "reason"))
        assertEquals(SeatSignature.sign(admin, pin, "nhom", "ch_02"), str(seat, "sig"))
        assertEquals("nhom", str(members(h, boss).first { str(it, "user_id") == "User_A" }, "team_role"))

        // Máy đăng ký lại với vai trò cũ (chưa xác nhận): vai trò mới vẫn được áp
        val before = h.received(a, "seat_assigned").size
        h.send(a, "type" to "register", "user_id" to "User_A", "event_pin" to pin)
        assertEquals(before + 1, h.received(a, "seat_assigned").size)
        // Xác nhận bằng đúng vai trò mới thì không bị áp lại và không bị hạ
        h.send(a, "type" to "register", "user_id" to "User_A", "event_pin" to pin,
            "team_role" to "nhom", "channel_id" to "ch_02", "channel_name" to "Sân khấu",
            "seat_sig" to str(seat, "sig"))
        assertEquals(before + 1, h.received(a, "seat_assigned").size)
    }

    @Test
    fun nguoiThuongKhongDoiDuocVaiTro() {
        val h = HostHarness()
        h.register("User_Boss", organizer = true)
        val a = h.register("User_A")
        h.register("User_B")
        h.send(a, "type" to "set_seat", "target_id" to "User_B", "team_role" to "ban")
        assertEquals("not_organizer", str(h.last(a, "set_seat_denied"), "reason"))
    }

    @Test
    fun doiVaiTroKenhKhongHopLeBiTuChoi() {
        val h = HostHarness(HostedEvent(pin, admin, "Đêm nhạc", listOf(CatalogEntry("ch_02", "Sân khấu"))))
        val boss = h.register("User_Boss", organizer = true)
        h.register("User_A")
        for (channel in listOf("ch_bia_ra", "ch_01", "sos_alert_1")) {
            h.send(boss, "type" to "set_seat", "target_id" to "User_A", "team_role" to "nhom", "channel_id" to channel)
            assertEquals("bad_channel", str(h.last(boss, "set_seat_denied"), "reason"), channel)
        }
        assertEquals("ch_general", str(members(h, boss).first { str(it, "user_id") == "User_A" }, "channel_id"))

        // Kênh có trong danh mục thì lấy tên theo danh mục, không theo tên người gửi
        h.send(boss, "type" to "set_seat", "target_id" to "User_A", "team_role" to "nhom",
            "channel_id" to "ch_02", "channel_name" to "Tên giả")
        assertEquals("Sân khấu", str(h.last(boss, "user_list")["members"]!!.jsonArray
            .map { it.jsonObject }.first { str(it, "user_id") == "User_A" }, "channel_name"))
    }

    @Test
    fun kenhDaXoaKhoiDanhMucThiVeKenhChung() {
        val h = HostHarness(HostedEvent(pin, admin, "Đêm nhạc", listOf(CatalogEntry("ch_02", "Sân khấu"))))
        val sig = SeatSignature.sign(admin, pin, "nhom", "ch_09")
        val c = h.register("User_A", extra = mapOf("team_role" to "nhom", "channel_id" to "ch_09", "seat_sig" to sig))
        val seat = h.last(c, "seat_assigned")
        assertEquals("channel_deleted", str(seat, "reason"))
        assertEquals("ch_general", str(seat, "channel_id"))
    }

    @Test
    fun xoaNguoiKhoiSuKien() {
        val h = HostHarness()
        val boss = h.register("User_Boss", organizer = true, extra = mapOf("display_name" to "Chị Lan"))
        val a = h.register("User_A")
        h.send(boss, "type" to "kick", "target_id" to "User_A")

        assertEquals("Chị Lan", str(h.last(a, "kicked"), "by_name"))
        assertEquals(listOf("User_Boss"), memberIds(h, boss))

        // Đăng ký lại (PIN / QR) cũng không vào được
        val again = h.register("User_A")
        assertEquals(1, h.received(again, "kicked").size)
        assertEquals(listOf("User_Boss"), memberIds(h, boss))
    }

    @Test
    fun khongXoaDuocChuSuKienVaNguoiThuongKhongXoaDuoc() {
        val h = HostHarness()
        val boss = h.register("User_Boss", organizer = true)
        val a = h.register("User_A")
        h.send(a, "type" to "kick", "target_id" to "User_Boss")
        assertEquals("not_organizer", str(h.last(a, "set_seat_denied"), "reason"))
        h.send(boss, "type" to "kick", "target_id" to "User_Boss")
        assertEquals("not_in_event", str(h.last(boss, "set_seat_denied"), "reason"))
    }

    private fun orgRegister(h: HostHarness, boss: Int, vararg extra: Pair<String, Any?>) =
        h.send(boss, "type" to "register", "user_id" to "User_Boss", "event_pin" to pin,
            "is_organizer" to true, "admin_code" to admin, *extra)

    @Test
    fun chuSuKienDoiDanhMucThiDoiVaiTroDuocVaoKenhMoi() {
        val h = HostHarness(HostedEvent(pin, admin, "Đêm nhạc", listOf(CatalogEntry("ch_02", "Sân khấu"))))
        val boss = h.register("User_Boss", organizer = true)
        h.register("User_A")
        orgRegister(h, boss, "catalog" to listOf(
            mapOf("id" to "ch_02", "name" to "Sân khấu"), mapOf("id" to "ch_03", "name" to "Hậu đài")))
        h.send(boss, "type" to "set_seat", "target_id" to "User_A", "team_role" to "nhom",
            "channel_id" to "ch_03", "channel_name" to "x")
        assertTrue(h.received(boss, "set_seat_denied").isEmpty())
        val me = members(h, boss).first { str(it, "user_id") == "User_A" }
        assertEquals("ch_03", str(me, "channel_id"))
        assertEquals("Hậu đài", str(me, "channel_name"))
    }

    @Test
    fun xoaKenhThiThanhVienVeKenhChung() {
        val h = HostHarness(HostedEvent(pin, admin, "Đêm nhạc", listOf(CatalogEntry("ch_02", "Sân khấu"))))
        val boss = h.register("User_Boss", organizer = true)
        val sig = SeatSignature.sign(admin, pin, "nhom", "ch_02")
        val a = h.register("User_A", extra = mapOf(
            "team_role" to "nhom", "channel_id" to "ch_02", "channel_name" to "Sân khấu", "seat_sig" to sig))
        assertTrue(h.received(a, "seat_assigned").isEmpty())
        orgRegister(h, boss, "catalog" to listOf(mapOf("id" to "ch_05", "name" to "Khác")))
        val seat = h.last(a, "seat_assigned")
        assertEquals("channel_deleted", str(seat, "reason"))
        assertEquals("ch_general", str(seat, "channel_id"))
        assertEquals("nhom", str(seat, "team_role"))
    }

    @Test
    fun doiTenSuKienThiMoiNguoiNhanEventInfo() {
        val h = HostHarness()
        val boss = h.register("User_Boss", organizer = true)
        val a = h.register("User_A")
        orgRegister(h, boss, "event_name" to "Đêm nhạc 2")
        assertEquals("Đêm nhạc 2", str(h.last(a, "event_info"), "event_name"))
        assertEquals("Đêm nhạc 2", str(h.last(boss, "event_info"), "event_name"))
    }
}
