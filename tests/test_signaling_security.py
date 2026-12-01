"""
TV1 - Kiểm tra tự động phần bảo mật của signaling_server.py (mã truy cập, chống giả danh).

Chạy:  python -m unittest discover -s tests -v
Mỗi bài mở máy chủ thật trên một cổng ngẫu nhiên, trạng thái ghi ra thư mục tạm.
"""

import asyncio
import json
import os
import sys
import tempfile
import time
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
_TMP = tempfile.mkdtemp(prefix="damthoai-test-")
os.environ["STATE_FILE"] = os.path.join(_TMP, "state.json")
os.environ["DISABLE_MDNS"] = "1"

import websockets  # noqa: E402

import signaling_server as srv  # noqa: E402

KEY_A = "may-that-cua-A-0123456789"
KEY_THIEF = "may-ke-gian-9876543210"


class ServerTestBase(unittest.IsolatedAsyncioTestCase):
    """Mở máy chủ thật trên cổng ngẫu nhiên; các file test khác kế thừa lớp này."""

    async def asyncSetUp(self):
        for d in (srv.connected_clients, srv.client_profiles, srv.events, srv.pending_seats,
                  srv.banned, srv.device_claims, srv.floors, srv.emergencies):
            d.clear()
        for name in ("SIGNALING_TOKEN", "REQUIRE_DEVICE_KEY", "REQUIRE_SEAT_SIG"):
            os.environ.pop(name, None)
        self.server = await websockets.serve(srv.signaling_handler, "127.0.0.1", 0,
                                             process_request=srv.health_check, close_timeout=1)
        self.url = f"ws://127.0.0.1:{self.server.sockets[0].getsockname()[1]}"
        self.sockets = []

    async def asyncTearDown(self):
        for ws in self.sockets:
            await ws.close()
        self.server.close()
        await self.server.wait_closed()
        for name in ("SIGNALING_TOKEN", "REQUIRE_DEVICE_KEY", "REQUIRE_SEAT_SIG"):
            os.environ.pop(name, None)

    async def register(self, user_id, device_key=None, token=None, event_pin="123456"):
        ws = await websockets.connect(self.url)
        self.sockets.append(ws)
        msg = {"type": "register", "user_id": user_id, "event_pin": event_pin, "display_name": user_id}
        if device_key is not None:
            msg["device_key"] = device_key
        if token is not None:
            msg["token"] = token
        await ws.send(json.dumps(msg))
        return ws

    async def recv_type(self, ws, msg_type, timeout=2.0):
        deadline = time.monotonic() + timeout
        while True:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise AssertionError(f"Không nhận được gói '{msg_type}'")
            try:
                raw = await asyncio.wait_for(ws.recv(), timeout=remaining)
            except asyncio.TimeoutError:
                raise AssertionError(f"Không nhận được gói '{msg_type}'")
            msg = json.loads(raw)
            if msg.get("type") == msg_type:
                return msg

    async def expect_closed(self, ws, code):
        with self.assertRaises(websockets.exceptions.ConnectionClosed) as ctx:
            while True:
                await asyncio.wait_for(ws.recv(), timeout=2)
        self.assertEqual(ctx.exception.rcvd.code, code)


class SignalingSecurityTest(ServerTestBase):
    # ------------------------------------------------------------ mã truy cập

    async def test_open_mode_without_token(self):
        ws = await self.register("User_A", KEY_A)
        await self.recv_type(ws, "webrtc_config")

    async def test_wrong_or_missing_token_rejected(self):
        os.environ["SIGNALING_TOKEN"] = "ma-bi-mat-cua-nhom"
        wrong = await self.register("User_X", KEY_THIEF, token="doan-bua")
        await self.expect_closed(wrong, srv.CLOSE_UNAUTHORIZED)
        missing = await self.register("User_Y", KEY_THIEF)
        await self.expect_closed(missing, srv.CLOSE_UNAUTHORIZED)
        self.assertNotIn("User_X", srv.connected_clients)
        ok = await self.register("User_A", KEY_A, token="ma-bi-mat-cua-nhom")
        await self.recv_type(ok, "webrtc_config")

    # ------------------------------------------------------------ chống giả danh

    async def test_thief_cannot_take_over_online_user(self):
        victim = await self.register("User_A", KEY_A)
        await self.recv_type(victim, "webrtc_config")
        thief = await self.register("User_A", KEY_THIEF)
        await self.expect_closed(thief, srv.CLOSE_USER_ID_TAKEN)
        # Nạn nhân vẫn là kết nối hợp lệ, vẫn nhận được gói tin
        b = await self.register("User_B", "may-cua-B-0123456789")
        await self.recv_type(b, "webrtc_config")
        await b.send(json.dumps({"type": "offer", "target_id": "User_A", "sdp": "x"}))
        self.assertEqual((await self.recv_type(victim, "offer"))["sdp"], "x")

    async def test_thief_cannot_take_id_after_owner_leaves(self):
        a = await self.register("User_A", KEY_A)
        await self.recv_type(a, "webrtc_config")
        await a.close()
        await asyncio.sleep(0.2)
        thief = await self.register("User_A", KEY_THIEF)
        await self.expect_closed(thief, srv.CLOSE_USER_ID_TAKEN)

    async def test_owner_reconnects_after_network_change(self):
        old = await self.register("User_A", KEY_A)
        await self.recv_type(old, "webrtc_config")
        new = await self.register("User_A", KEY_A)  # đổi Wi-Fi -> 4G: cùng máy, cùng device_key
        await self.recv_type(new, "webrtc_config")
        await asyncio.sleep(0.2)
        self.assertIn("User_A", srv.connected_clients)

    async def test_old_app_without_key_cannot_take_claimed_id(self):
        a = await self.register("User_A", KEY_A)
        await self.recv_type(a, "webrtc_config")
        legacy = await self.register("User_A")
        await self.expect_closed(legacy, srv.CLOSE_USER_ID_TAKEN)
        # App cũ với ID chưa ai giữ vẫn vào được (tương thích ngược)
        legacy_ok = await self.register("User_Old")
        await self.recv_type(legacy_ok, "webrtc_config")

    async def test_require_device_key_blocks_old_apps(self):
        os.environ["REQUIRE_DEVICE_KEY"] = "1"
        legacy = await self.register("User_Old")
        await self.expect_closed(legacy, srv.CLOSE_USER_ID_TAKEN)

    async def test_overlong_user_id_rejected(self):
        ws = await self.register("U" * 200, KEY_A)
        await self.expect_closed(ws, srv.CLOSE_BAD_REQUEST)

    async def test_claims_saved_as_hash_and_survive_restart(self):
        a = await self.register("User_A", KEY_A)
        await self.recv_type(a, "webrtc_config")
        with open(os.environ["STATE_FILE"], encoding="utf-8") as f:
            saved = f.read()
        self.assertNotIn(KEY_A, saved, "không được lưu device_key gốc")
        srv.device_claims.clear()
        srv.load_state()
        self.assertIn("User_A", srv.device_claims)


if __name__ == "__main__":
    unittest.main(verbosity=2)
