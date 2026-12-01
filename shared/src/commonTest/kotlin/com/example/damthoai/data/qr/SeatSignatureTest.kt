package com.example.damthoai.data.qr

import com.example.damthoai.data.TeamRole
import com.example.damthoai.util.HmacSha256
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SeatSignatureTest {
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    @Test
    fun sha256DungMauChuan() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            hex(HmacSha256.sha256("abc".encodeToByteArray()))
        )
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            hex(HmacSha256.sha256(ByteArray(0)))
        )
        // Dài hơn 1 khối 64 byte
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            hex(HmacSha256.sha256("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray()))
        )
    }

    @Test
    fun hmacDungMauRfc4231() {
        assertEquals(
            "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
            HmacSha256.hmacHex("Jefe", "what do ya want for nothing?")
        )
    }

    @Test
    fun chuKyKhopVoiMayChuPython() {
        // Cùng giá trị với tests/test_seat_sig.py (signaling_server.seat_sig)
        assertEquals("48175e64e08f7c78", SeatSignature.sign("ADM-TEST01", "123456", "nhom", "ch_02"))
        assertEquals("0f5b0b27a38557a5", SeatSignature.sign("adm-k7q2xz", "654321", "ban", "ch_01"))
    }

    @Test
    fun qrKyBangMaQuanTriVaDocLaiDuocChuKy() {
        val link = ChannelQrLink.build("123456", "Đêm nhạc", "ch_02", "Sân khấu", TeamRole.TRUONG_NHOM, adminCode = "ADM-TEST01")
        val payload = (QrTokenParser.parse(link, nowEpochSeconds = 1_000L) as QrParseResult.Valid).payload
        assertEquals("48175e64e08f7c78", payload.seatSig)
    }

    @Test
    fun qrTruongBanKyTheoKenhBanChiHuy() {
        val link = ChannelQrLink.build("654321", "X", "ch_02", "Sân khấu", TeamRole.TRUONG_BAN, adminCode = "ADM-K7Q2XZ")
        val result = QrTokenParser.parse(link, nowEpochSeconds = 1_000L)
        assertIs<QrParseResult.Valid>(result)
        assertEquals("0f5b0b27a38557a5", result.payload.seatSig)
    }

    @Test
    fun qrKhongCoMaQuanTriThiKhongKy() {
        val link = ChannelQrLink.build("123456", "Đêm nhạc", "ch_02", "Sân khấu", TeamRole.THANH_VIEN)
        assertNull((QrTokenParser.parse(link, nowEpochSeconds = 1_000L) as QrParseResult.Valid).payload.seatSig)
    }
}
