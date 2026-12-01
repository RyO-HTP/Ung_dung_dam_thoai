"""
Kiểm tra tự động: chống tự nâng vai trò (chữ ký vai trò seat_sig) trong signaling_server.py.

Chạy:  python -m unittest discover -s tests -v
"""

import asyncio
import json
import os
import unittest

import websockets

from test_signaling_security import ServerTestBase, srv

PIN = "123456"
ADMIN = "ADM-TEST01"


class SeatSignatureTest(ServerTestBase):
    async def join(self, user_id, role="tv", channel="ch_general", sig=None, organizer=False, channel_name=""):
        ws = await websockets.connect(self.url)
        self.sockets.append(ws)
        msg = {
            "type": "register", "user_id": user_id, "event_pin": PIN, "display_name": user_id,
            "team_role": role, "channel_id": channel, "channel_name": channel_name,
            "device_key": f"khoa-rieng-cua-{user_id}-0123456789",
        }
        if sig is not None:
            msg["seat_sig"] = sig
        if organizer:
            msg.update(is_organizer=True, admin_code=ADMIN, team_role="ban", channel_id="ch_01")
        await ws.send(json.dumps(msg))
        # Giữ lại các gói đến trước webrtc_config (VD seat_assigned gửi ngay khi đăng ký)
        early = self.early.setdefault(id(ws), [])
        while True:
            m = json.loads(await asyncio.wait_for(ws.recv(), timeout=2))
            if m.get("type") == "webrtc_config":
                return ws
            early.append(m)

    async def asyncSetUp(self):
        await super().asyncSetUp()
        self.early = {}

    async def recv_type(self, ws, msg_type, timeout=2.0):
        for m in self.early.get(id(ws), []):
            if m.get("type") == msg_type:
                self.early[id(ws)].remove(m)
                return m
        return await super().recv_type(ws, msg_type, timeout)

    async def assert_no(self, ws, msg_type, wait=0.4):
        self.assertNotIn(msg_type, [m.get("type") for m in self.early.get(id(ws), [])])
        await self._assert_no_more(ws, msg_type, wait)

    async def _assert_no_more(self, ws, msg_type, wait=0.4):
        try:
            while True:
                msg = json.loads(await asyncio.wait_for(ws.recv(), timeout=wait))
                self.assertNotEqual(msg.get("type"), msg_type, f"không được nhận '{msg_type}'")
        except asyncio.TimeoutError:
            pass

    def test_signature_matches_app_reference_value(self):
        # Cùng giá trị với SeatSignatureTest.kt bên app: hai bên phải tính ra như nhau
        self.assertEqual(srv.seat_sig(ADMIN, PIN, "nhom", "ch_02"), "48175e64e08f7c78")

    async def test_self_declared_truong_ban_is_downgraded(self):
        os.environ["REQUIRE_SEAT_SIG"] = "1"
        await self.join("User_Boss", organizer=True)
        cheat = await self.join("User_Cheat", role="ban", channel="ch_01")
        assigned = await self.recv_type(cheat, "seat_assigned")
        self.assertEqual(assigned["reason"], "unverified")
        self.assertEqual(assigned["team_role"], "tv")
        self.assertEqual(assigned["channel_id"], "ch_general")
        self.assertEqual(srv.client_profiles["User_Cheat"]["team_role"], "tv")
        # Không còn vào được kênh Ban chỉ huy để chen ngang người khác
        await cheat.send(json.dumps({"type": "floor_request", "channel_id": "ch_01"}))
        denied = await self.recv_type(cheat, "floor_denied")
        self.assertEqual(denied["reason"], "not_member")

    async def test_wrong_signature_is_downgraded(self):
        os.environ["REQUIRE_SEAT_SIG"] = "1"
        await self.join("User_Boss", organizer=True)
        cheat = await self.join("User_Cheat", role="nhom", channel="ch_02", sig="0000000000000000")
        self.assertEqual((await self.recv_type(cheat, "seat_assigned"))["reason"], "unverified")

    async def test_signed_qr_role_is_kept(self):
        os.environ["REQUIRE_SEAT_SIG"] = "1"
        await self.join("User_Boss", organizer=True)
        sig = srv.seat_sig(ADMIN, PIN, "nhom", "ch_02")
        lead = await self.join("User_Lead", role="nhom", channel="ch_02", sig=sig)
        await self.assert_no(lead, "seat_assigned")
        self.assertEqual(srv.client_profiles["User_Lead"]["team_role"], "nhom")

    async def test_pin_member_needs_no_signature(self):
        os.environ["REQUIRE_SEAT_SIG"] = "1"
        await self.join("User_Boss", organizer=True)
        member = await self.join("User_A")
        await self.assert_no(member, "seat_assigned")

    async def test_without_flag_unsigned_role_is_only_logged(self):
        await self.join("User_Boss", organizer=True)
        old_app = await self.join("User_Old", role="nhom", channel="ch_02")
        await self.assert_no(old_app, "seat_assigned")
        self.assertEqual(srv.client_profiles["User_Old"]["team_role"], "nhom")

    async def test_set_seat_sends_signature_that_survives_reconnect(self):
        os.environ["REQUIRE_SEAT_SIG"] = "1"
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        await boss.send(json.dumps({"type": "set_seat", "target_id": "User_A", "team_role": "nhom",
                                    "channel_id": "ch_03", "channel_name": "Kỹ thuật"}))
        assigned = await self.recv_type(a, "seat_assigned")
        self.assertEqual(assigned["sig"], srv.seat_sig(ADMIN, PIN, "nhom", "ch_03"))
        # Máy đó xác nhận rồi kết nối lại (đổi mạng) với chữ ký vừa nhận: vẫn giữ vai trò
        await a.close()
        await asyncio.sleep(0.2)
        again = await self.join("User_A", role="nhom", channel="ch_03", sig=assigned["sig"],
                               channel_name="Kỹ thuật")
        await self.assert_no(again, "seat_assigned")
        self.assertEqual(srv.client_profiles["User_A"]["team_role"], "nhom")

    async def test_recheck_when_organizer_returns_after_server_restart(self):
        os.environ["REQUIRE_SEAT_SIG"] = "1"
        # Server vừa khởi động lại, mất mã quản trị: tạm cho vai trò tự khai
        cheat = await self.join("User_Cheat", role="ban", channel="ch_01")
        await self.assert_no(cheat, "seat_assigned")
        # Chủ sự kiện quay lại: kiểm tra lại, hạ người không có chữ ký
        await self.join("User_Boss", organizer=True)
        self.assertEqual((await self.recv_type(cheat, "seat_assigned"))["reason"], "unverified")


if __name__ == "__main__":
    unittest.main(verbosity=2)
