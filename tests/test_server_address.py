"""
Kiểm tra: tạo sự kiện trùng PIN (pin_taken) và chủ sự kiện chỉ xếp người vào phòng ban hợp lệ (set_seat).

Chạy:  python -m unittest discover -s tests -v
"""

import json

import test_emergency
from test_signaling_security import ServerTestBase

PIN = "123456"


class ServerAddressTest(ServerTestBase):
    # Mượn hàm tiện ích (không kế thừa để không chạy lại các test khẩn cấp)
    join = test_emergency.EmergencyTest.join
    assert_no = test_emergency.EmergencyTest.assert_no

    async def test_new_event_with_taken_pin_is_told_to_pick_another(self):
        await self.join("User_Boss", organizer=True)
        ws = await self.raw_register({
            "user_id": "User_Other", "is_organizer": True, "admin_code": "ADM-KHAC99", "new_event": True,
        })
        denied = await self.recv_type(ws, "organizer_denied")
        self.assertEqual(denied["reason"], "pin_taken")
        await self.recv_type(ws, "webrtc_config")
        # Không bị nhét vào sự kiện của người khác
        self.assertEqual(self.srv_profile("User_Other")["event_pin"], "")

    async def test_reconnect_of_own_new_event_is_accepted(self):
        boss = await self.join("User_Boss", organizer=True)
        await boss.send(json.dumps({
            "type": "register", "user_id": "User_Boss", "event_pin": PIN, "display_name": "Tên User_Boss",
            "is_organizer": True, "admin_code": "ADM-TEST01", "new_event": True,
            "device_key": "khoa-rieng-cua-User_Boss-0123456789",
        }))
        await self.assert_no(boss, "organizer_denied")
        self.assertTrue(self.srv_profile("User_Boss")["is_organizer"])

    async def test_old_style_bad_code_still_joins_as_member(self):
        await self.join("User_Boss", organizer=True)
        ws = await self.raw_register({"user_id": "User_Other", "is_organizer": True, "admin_code": "ADM-KHAC99"})
        denied = await self.recv_type(ws, "organizer_denied")
        self.assertEqual(denied["reason"], "bad_code")
        self.assertEqual(self.srv_profile("User_Other")["event_pin"], PIN)

    async def set_catalog(self, boss):
        await boss.send(json.dumps({
            "type": "register", "user_id": "User_Boss", "event_pin": PIN, "display_name": "Tên User_Boss",
            "is_organizer": True, "admin_code": "ADM-TEST01",
            "device_key": "khoa-rieng-cua-User_Boss-0123456789",
            "catalog": [{"id": "ch_02", "name": "Sân khấu"}],
        }))
        await self.recv_type(boss, "user_list")

    async def test_set_seat_rejects_unknown_command_and_sos_channels(self):
        boss = await self.join("User_Boss", organizer=True)
        await self.join("User_A")
        await self.set_catalog(boss)
        for channel in ("ch_bia_ra", "ch_01", "sos_alert_1"):
            await boss.send(json.dumps({
                "type": "set_seat", "target_id": "User_A", "team_role": "nhom", "channel_id": channel,
            }))
            denied = await self.recv_type(boss, "set_seat_denied")
            self.assertEqual(denied["reason"], "bad_channel", channel)
        self.assertEqual(self.srv_profile("User_A")["channel_id"], "ch_general")

    async def test_set_seat_uses_catalog_name(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        await self.set_catalog(boss)
        await boss.send(json.dumps({
            "type": "set_seat", "target_id": "User_A", "team_role": "nhom",
            "channel_id": "ch_02", "channel_name": "Tên giả",
        }))
        seat = await self.recv_type(a, "seat_assigned")
        self.assertEqual(seat["channel_id"], "ch_02")
        self.assertEqual(seat["channel_name"], "Sân khấu")

    # ---------------------------------------------------------------- tiện ích
    async def raw_register(self, extra):
        import websockets
        ws = await websockets.connect(self.url)
        self.sockets.append(ws)
        msg = {"type": "register", "event_pin": PIN, "display_name": extra["user_id"],
               "device_key": f"khoa-rieng-cua-{extra['user_id']}-0123456789"}
        msg.update(extra)
        await ws.send(json.dumps(msg))
        return ws

    def srv_profile(self, user_id):
        from test_signaling_security import srv
        return srv.client_profiles[user_id]

