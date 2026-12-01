package com.example.damthoai.host

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.java_websocket.client.WebSocketClient
import org.java_websocket.handshake.ServerHandshake
import java.net.ServerSocket
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Kiểm thử máy chủ thật trên JVM: socket thật tại 127.0.0.1. */
class AndroidLocalServerHostTest {

    private class TestClient(port: Int) : WebSocketClient(URI("ws://127.0.0.1:$port")) {
        val messages = CopyOnWriteArrayList<String>()
        val closed = CountDownLatch(1)
        override fun onOpen(handshakedata: ServerHandshake?) {}
        override fun onMessage(message: String) { messages += message }
        override fun onClose(code: Int, reason: String?, remote: Boolean) { closed.countDown() }
        override fun onError(ex: Exception?) {}

        fun types(): List<String> = messages.map { Json.parseToJsonElement(it).jsonObject["type"]!!.jsonPrimitive.content }

        fun ofType(type: String) = messages.map { Json.parseToJsonElement(it).jsonObject }
            .filter { it["type"]!!.jsonPrimitive.content == type }

        fun waitFor(type: String, timeoutMs: Long = 5000): Boolean {
            val end = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < end) {
                if (ofType(type).isNotEmpty()) return true
                Thread.sleep(25)
            }
            return false
        }
    }

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private fun connect(port: Int): TestClient {
        val c = TestClient(port)
        assertTrue(c.connectBlocking(5, TimeUnit.SECONDS), "không nối được")
        return c
    }

    private fun register(c: TestClient, userId: String, extra: String = "") {
        c.send("""{"type":"register","user_id":"$userId","event_pin":"${HostHarness.EVENT.pin}"$extra}""")
    }

    private fun newHost() = AndroidLocalServerHost(advertise = { _, _ -> }, unadvertise = {})

    @Test
    fun dangKyQuaSocketNhanDanhSach() = runBlocking {
        val host = newHost()
        val port = freePort()
        assertTrue(host.start(HostHarness.EVENT, port))
        try {
            val c = connect(port)
            register(c, "u1")
            assertTrue(c.waitFor("user_list"))
            val types = c.types()
            assertTrue(types.indexOf("webrtc_config") in 0 until types.indexOf("user_list"), "thứ tự: $types")
            withTimeout(3000) { while (host.clients.value != 1) kotlinx.coroutines.delay(20) }
            assertEquals(1, host.clients.value)
            c.closeBlocking()
        } finally {
            host.stop()
        }
    }

    @Test
    fun congBiChiemThiTraFalse() = runBlocking {
        val port = freePort()
        ServerSocket(port).use {
            val host = newHost()
            assertFalse(host.start(HostHarness.EVENT, port))
            assertFalse(host.running.value)
        }
    }

    @Test
    fun tatThiDongMoiKetNoi() = runBlocking {
        val host = newHost()
        val port = freePort()
        assertTrue(host.start(HostHarness.EVENT, port))
        assertTrue(host.running.value)
        val c = connect(port)
        register(c, "u1")
        assertTrue(c.waitFor("user_list"))
        host.stop()
        assertTrue(c.closed.await(5, TimeUnit.SECONDS), "client phải nhận onClose")
        assertFalse(host.running.value)
        assertTrue(host.start(HostHarness.EVENT, port), "khởi động lại cùng cổng")
        host.stop()
    }

    @Test
    fun donLuotKetTheoDongHo() = runBlocking {
        val host = newHost()
        val port = freePort()
        assertTrue(host.start(HostHarness.EVENT, port))
        try {
            val a = connect(port)
            val b = connect(port)
            register(a, "a")
            register(b, "b")
            assertTrue(a.waitFor("user_list"))
            assertTrue(b.waitFor("user_list"))
            a.send("""{"type":"floor_request","channel_id":"ch_general","keepalive":true}""")
            assertTrue(b.waitFor("floor_state"))
            Thread.sleep(6500)
            val reasons = b.ofType("floor_state").map { it["reason"]?.jsonPrimitive?.content }
            assertTrue("stale" in reasons, "reasons=$reasons")
            a.closeBlocking(); b.closeBlocking()
        } finally {
            host.stop()
        }
    }

    @Test
    fun huyGiuaChungVanGiaiPhongCong() = runBlocking {
        val host = newHost()
        val port = freePort()
        assertTrue(host.start(HostHarness.EVENT, port))
        // Hủy stop() ngay khi vừa chạy: vẫn phải tắt hẳn máy chủ và giải phóng cổng
        val job = launch(start = CoroutineStart.UNDISPATCHED) { host.stop() }
        job.cancel()
        job.join()
        assertFalse(host.running.value, "stop phải chạy tới cùng dù bị hủy")
        assertTrue(host.start(HostHarness.EVENT, port), "mở lại cùng cổng")
        // Hủy start() giữa chừng cũng không để lọt máy chủ giữ cổng
        val job2 = launch(start = CoroutineStart.UNDISPATCHED) { host.start(HostHarness.EVENT, port) }
        job2.cancel()
        job2.join()
        host.stop()
        assertTrue(host.start(HostHarness.EVENT, port), "vẫn mở lại được")
        host.stop()
    }
    @Test
    fun loiKhiXuLyMotGoiKhongLamSapMayChu() = runBlocking {
        val uncaught = CopyOnWriteArrayList<Throwable>()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
        val host = AndroidLocalServerHost(
            advertise = { _, _ -> }, unadvertise = {},
            beforeMessage = { if (it == "boom") throw IllegalStateException("lỗi giả") }
        )
        val port = freePort()
        try {
            assertTrue(host.start(HostHarness.EVENT, port))
            val c = connect(port)
            c.send("boom")
            register(c, "u1")
            assertTrue(c.waitFor("user_list"), "máy chủ vẫn phải xử lý gói sau gói lỗi")
            Thread.sleep(200)
            assertTrue(uncaught.isEmpty(), "không được để lỗi lọt ra luồng: $uncaught")
            c.closeBlocking()
        } finally {
            host.stop()
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
    }

    @Test
    fun maSuKienDangPhucVu() = runBlocking {
        val host = newHost()
        assertEquals(null, host.hostedPin)
        assertTrue(host.start(HostHarness.EVENT, freePort()))
        assertEquals(HostHarness.EVENT.pin, host.hostedPin)
        host.stop()
        assertEquals(null, host.hostedPin)
    }

    @Test
    fun demNguoiBoQuaMaySaiMa() = runBlocking {
        val host = newHost()
        val port = freePort()
        assertTrue(host.start(HostHarness.EVENT, port))
        try {
            val a = connect(port)
            val x = connect(port)
            register(a, "a")
            x.send("""{"type":"register","user_id":"x","event_pin":"999999"}""")
            assertTrue(a.waitFor("user_list"))
            assertTrue(x.waitFor("user_list"))
            Thread.sleep(200)
            assertEquals(1, host.clients.value)
            a.closeBlocking(); x.closeBlocking()
        } finally {
            host.stop()
        }
    }
}
