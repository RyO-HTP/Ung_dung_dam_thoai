"""
Kiểm tra tự động phần cảnh báo khẩn cấp của signaling_server.py:
chủ sự kiện phát "emergency" thì máy khác nhận "emergency_alert", kết thúc thì nhận "emergency_cancelled".

Chạy:  python -m unittest discover -s tests -v
"""

import asyncio
import json
import unittest

import websockets

from test_signaling_security import ServerTestBase, srv

PIN = "123456"


class EmergencyTest(ServerTestBase):
    async def join(self, user_id, organizer=False, event_pin=PIN):
        ws = await websockets.connect(self.url)
        self.sockets.append(ws)
        msg = {
            "type": "register", "user_id": user_id, "event_pin": event_pin,
            "display_name": f"Tên {user_id}", "role_title": "Tổng đạo diễn" if organizer else "",
            "device_key": f"khoa-rieng-cua-{user_id}-0123456789",
        }
        if organizer:
            msg.update(is_organizer=True, admin_code="ADM-TEST01")
        await ws.send(json.dumps(msg))
        await self.recv_type(ws, "webrtc_config")
        return ws

    async def assert_no(self, ws, msg_type, wait=0.4):
        try:
            while True:
                msg = json.loads(await asyncio.wait_for(ws.recv(), timeout=wait))
                self.assertNotEqual(msg.get("type"), msg_type, f"không được nhận '{msg_type}'")
        except asyncio.TimeoutError:
            pass

    async def test_organizer_alert_reaches_selected_members_only(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        b = await self.join("User_B")
        await boss.send(json.dumps({"type": "emergency", "alert_id": "alert_1", "target_ids": ["User_A"]}))

        alert = await self.recv_type(a, "emergency_alert")
        self.assertEqual(alert["alert_id"], "alert_1")
        self.assertEqual(alert["from_id"], "User_Boss")
        self.assertEqual(alert["from_name"], "Tên User_Boss")
        self.assertEqual(alert["from_role"], "Tổng đạo diễn")
        self.assertEqual(alert["event_pin"], PIN)
        sent = await self.recv_type(boss, "emergency_sent")
        self.assertEqual(sent["delivered"], ["User_A"])
        await self.assert_no(b, "emergency_alert")

    async def test_empty_targets_means_whole_event_but_not_other_events(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        other = await self.join("User_Other", event_pin="999999")
        await boss.send(json.dumps({"type": "emergency", "alert_id": "alert_all"}))
        await self.recv_type(a, "emergency_alert")
        sent = await self.recv_type(boss, "emergency_sent")
        self.assertEqual(sent["delivered"], ["User_A"])
        await self.assert_no(other, "emergency_alert")

    async def test_member_cannot_send_emergency(self):
        await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        b = await self.join("User_B")
        await a.send(json.dumps({"type": "emergency", "alert_id": "fake", "target_ids": ["User_B"]}))
        sent = await self.recv_type(a, "emergency_sent")
        self.assertEqual(sent["reason"], "not_organizer")
        self.assertEqual(sent["delivered"], [])
        await self.assert_no(b, "emergency_alert")

    async def test_cancel_reaches_targets_and_only_sender_can_cancel(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        await boss.send(json.dumps({"type": "emergency", "alert_id": "alert_2", "target_ids": ["User_A"]}))
        await self.recv_type(a, "emergency_alert")
        await self.recv_type(boss, "emergency_sent")

        # Người nhận không được tự huỷ cảnh báo của người khác
        await a.send(json.dumps({"type": "emergency_cancel", "alert_id": "alert_2"}))
        await asyncio.sleep(0.2)
        self.assertIn("alert_2", srv.emergencies)

        await boss.send(json.dumps({"type": "emergency_cancel", "alert_id": "alert_2"}))
        cancelled = await self.recv_type(a, "emergency_cancelled")
        self.assertEqual(cancelled["alert_id"], "alert_2")
        self.assertNotIn("alert_2", srv.emergencies)

    # ------------------------------------------------------------ nói chuyện trên kênh khẩn cấp

    async def start_alert(self, boss, alert_id, targets, receivers):
        await boss.send(json.dumps({"type": "emergency", "alert_id": alert_id, "target_ids": targets}))
        for ws in receivers:
            await self.recv_type(ws, "emergency_alert")
        await self.recv_type(boss, "emergency_sent")

    async def request_floor(self, ws, channel):
        await ws.send(json.dumps({"type": "floor_request", "channel_id": channel}))
        while True:
            msg = await self.recv_type_any(ws, ("floor_granted", "floor_denied"))
            if msg.get("channel_id") == channel:
                return msg

    async def recv_type_any(self, ws, types, timeout=2.0):
        deadline = asyncio.get_running_loop().time() + timeout
        while True:
            remaining = deadline - asyncio.get_running_loop().time()
            if remaining <= 0:
                raise AssertionError(f"Không nhận được gói {types}")
            msg = json.loads(await asyncio.wait_for(ws.recv(), timeout=remaining))
            if msg.get("type") in types:
                return msg

    async def test_sos_channel_lets_caller_and_target_talk_across_roles(self):
        boss = await self.join("User_Boss", organizer=True)  # trưởng ban: thường không nói được với thành viên
        a = await self.join("User_A")
        b = await self.join("User_B")
        await self.start_alert(boss, "alert_3", ["User_A"], [a])
        channel = srv.sos_channel("alert_3")

        self.assertEqual((await self.request_floor(a, channel))["type"], "floor_granted")
        await a.send(json.dumps({"type": "floor_release", "channel_id": channel}))
        self.assertEqual((await self.request_floor(boss, channel))["type"], "floor_granted")
        # Người không được gọi thì không vào được kênh khẩn cấp
        denied = await self.request_floor(b, channel)
        self.assertEqual(denied["type"], "floor_denied")
        self.assertEqual(denied["reason"], "not_member")

    async def test_cancel_closes_sos_channel_and_frees_floor(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        await self.start_alert(boss, "alert_4", ["User_A"], [a])
        channel = srv.sos_channel("alert_4")
        self.assertEqual((await self.request_floor(boss, channel))["type"], "floor_granted")

        await boss.send(json.dumps({"type": "emergency_cancel", "alert_id": "alert_4"}))
        await self.recv_type(a, "emergency_cancelled")
        self.assertNotIn((PIN, channel), srv.floors)
        self.assertEqual((await self.request_floor(a, channel))["type"], "floor_denied")

    async def test_caller_disconnect_ends_emergency_for_targets(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        await self.start_alert(boss, "alert_5", ["User_A"], [a])
        await boss.close()
        cancelled = await self.recv_type(a, "emergency_cancelled")
        self.assertEqual(cancelled["alert_id"], "alert_5")


if __name__ == "__main__":
    unittest.main(verbosity=2)
