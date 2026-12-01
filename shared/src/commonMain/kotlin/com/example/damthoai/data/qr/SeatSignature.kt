package com.example.damthoai.data.qr

import com.example.damthoai.data.Seat
import com.example.damthoai.util.HmacSha256

/**
 * Chữ ký vai trò (khớp seat_sig trong signaling_server.py): HMAC-SHA256 của "pin|vai trò|kênh"
 * với khoá là mã quản trị, lấy 16 ký tự hex đầu.
 *
 * Chủ sự kiện nhúng chữ ký vào mã QR vai trò; người quét gửi kèm khi đăng ký. Máy chủ chỉ công nhận
 * vai trò có chữ ký đúng, nên người khác (không có mã quản trị) không tự tạo được QR "Trưởng ban".
 */
object SeatSignature {
    const val LENGTH = 16

    fun sign(adminCode: String, pin: String, seat: Seat): String =
        sign(adminCode, pin, seat.role.wire, seat.groupId)

    fun sign(adminCode: String, pin: String, teamRole: String, channelId: String): String =
        HmacSha256.hmacHex(adminCode.trim().uppercase(), "$pin|$teamRole|$channelId").take(LENGTH)
}
