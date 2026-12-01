package com.example.damthoai

import com.example.damthoai.network.AndroidLanProbe
import com.example.damthoai.network.ServerLocator
import com.example.damthoai.platform.DiscoveredServer
import com.example.damthoai.platform.LanProbe
import com.example.damthoai.platform.ServerDiscovery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

class ServerLocatorTest {

    @Test
    fun portOf_readsPortOrFallsBackToDefault() {
        assertEquals(9000, ServerLocator.portOf("ws://192.168.1.8:9000"))
        assertEquals(8765, ServerLocator.portOf("ws://192.168.1.8"))
        assertEquals(8765, ServerLocator.portOf(""))
        assertEquals(8765, ServerLocator.portOf(null))
        // Địa chỉ Internet không ghi cổng: theo giao thức
        assertEquals(443, ServerLocator.portOf("wss://abc.trycloudflare.com"))
        assertEquals(8765, ServerLocator.portOf("ws://example.com"))
    }

    @Test
    fun hostOf_handlesBlankAndInvalid() {
        assertEquals("192.168.1.8", ServerLocator.hostOf("ws://192.168.1.8:8765"))
        assertNull(ServerLocator.hostOf(""))
        assertNull(ServerLocator.hostOf(null))
        assertNull(ServerLocator.hostOf("ws://bad host:8765"))
    }

    @Test
    fun isLanUrl_andHealthUrl() {
        assertTrue(ServerLocator.isLanUrl("ws://192.168.1.8:8765"))
        assertTrue(ServerLocator.isLanUrl("ws://10.0.0.5:8765"))
        assertTrue(ServerLocator.isLanUrl("ws://172.20.1.1:8765"))
        assertFalse(ServerLocator.isLanUrl("wss://damthoai-signaling.onrender.com"))
        assertFalse(ServerLocator.isLanUrl("ws://8.8.8.8:8765"))
        assertEquals("https://abc.onrender.com/healthz", ServerLocator.healthUrlOf("wss://abc.onrender.com"))
        assertEquals("http://192.168.1.8:8765/healthz", ServerLocator.healthUrlOf("ws://192.168.1.8:8765"))
    }

    /** Máy chủ HTTP tối giản: trả một phản hồi cố định cho mọi yêu cầu. */
    private fun withHttpServer(status: String, body: String, block: (port: Int) -> Unit) {
        ServerSocket(0).use { server ->
            val worker = Thread {
                runCatching {
                    while (!server.isClosed) {
                        server.accept().use { sock ->
                            val reader = sock.getInputStream().bufferedReader()
                            while (reader.readLine()?.isNotEmpty() == true) { /* bỏ qua header */ }
                            val bytes = body.toByteArray()
                            sock.getOutputStream().write(
                                ("HTTP/1.1 $status\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray() + bytes
                            )
                        }
                    }
                }
            }.apply { isDaemon = true; start() }
            block(server.localPort)
            worker.interrupt()
        }
    }

    @Test
    fun isServerAlive_requiresHealthyResponseNotJustOpenPort() {
        // Cổng mở nhưng không phải Signaling Server (VD tên miền *.onrender.com chưa deploy) → không sống.
        // Dùng "localhost" (không phải IP LAN) để đi đường kiểm tra /healthz.
        withHttpServer("404 Not Found", "Not Found") { port ->
            assertFalse(runBlocking { ServerLocator.isServerAlive("ws://localhost:$port") })
        }
        withHttpServer("200 OK", "OK 0 online") { port ->
            assertTrue(runBlocking { ServerLocator.isServerAlive("ws://localhost:$port") })
        }
    }

    @Test
    fun isPortOpen_detectsListeningAndClosedPorts() {
        ServerSocket(0).use { server ->
            assertTrue(AndroidLanProbe.isPortOpen("127.0.0.1", server.localPort, ServerLocator.PROBE_TIMEOUT_MS))
        }
        val closedPort = ServerSocket(0).use { it.localPort }
        assertFalse(AndroidLanProbe.isPortOpen("127.0.0.1", closedPort, 300))
    }

    @Test
    fun lanScanTargets_neverContainsLoopbackAndStaysWithinSlash24() {
        val targets = AndroidLanProbe.lanScanTargets()
        assertTrue(targets.none { it.startsWith("127.") })
        assertTrue(targets.all { it.split('.').size == 4 })
    }

    @Test
    fun boQuaMayChuCuaChinhMinhTrenMdns() {
        // mDNS thấy dịch vụ do chính máy này quảng bá (đang làm máy chủ) → phải bỏ qua
        val mdns = object : ServerDiscovery {
            override val serverFound: Flow<DiscoveredServer> =
                flowOf(DiscoveredServer("BoDamPhone-X", "192.168.43.1", 8765))
            override fun startDiscovery() {}
            override fun stopDiscovery() {}
        }
        val lan = object : LanProbe {
            override fun isPortOpen(host: String, port: Int, timeoutMs: Int) = false
            override fun lanScanTargets(): List<String> = emptyList()
        }
        val found = runBlocking {
            ServerLocator(mdns, lan).locate(emptyList(), searchLan = true, excludeHosts = setOf("192.168.43.1"))
        }
        assertNull(found)
    }

    @Test
    fun ungVienLaChinhMinhThiBoQua() {
        // Địa chỉ "lần trước" trùng IP của chính máy (đang làm máy chủ) → không nhận là máy chủ khác
        val mdns = object : ServerDiscovery {
            override val serverFound: Flow<DiscoveredServer> = flowOf()
            override fun startDiscovery() {}
            override fun stopDiscovery() {}
        }
        val lan = object : LanProbe {
            override fun isPortOpen(host: String, port: Int, timeoutMs: Int) = true
            override fun lanScanTargets(): List<String> = emptyList()
        }
        val found = runBlocking {
            ServerLocator(mdns, lan).locate(
                listOf("ws://192.168.43.1:8765"), searchLan = false, excludeHosts = setOf("192.168.43.1")
            )
        }
        assertNull(found)
    }

    @Test
    fun timTrenMdnsChiNhanMayDuocChapNhanVaConSong() {
        val mdns = object : ServerDiscovery {
            override val serverFound: Flow<DiscoveredServer> = flowOf(
                DiscoveredServer("BoDamPhone-Me", "192.168.43.1", 8765),   // bị loại
                DiscoveredServer("BoDamServer", "192.168.43.30", 8765),    // được nhận nhưng không sống
                DiscoveredServer("BoDamServer", "192.168.43.20", 8765)     // được nhận và sống
            )
            override fun startDiscovery() {}
            override fun stopDiscovery() {}
        }
        val lan = object : LanProbe {
            override fun isPortOpen(host: String, port: Int, timeoutMs: Int) = host != "192.168.43.30"
            override fun lanScanTargets(): List<String> = emptyList()
        }
        val found = runBlocking {
            ServerLocator(mdns, lan).findOnMdns { it.name != "BoDamPhone-Me" }
        }
        assertEquals("ws://192.168.43.20:8765", found)
    }
    @Test
    fun timTrongLanBoQuaDienThoaiCuaSuKienKhac() {
        val mdns = object : ServerDiscovery {
            override val serverFound: Flow<DiscoveredServer> = flowOf(
                DiscoveredServer("BoDamPhone-Galaxy", "192.168.43.50", 8765, pin = "999999"), // sự kiện khác
                DiscoveredServer("BoDamPhone-Cu", "192.168.43.51", 8765),                    // không có pin
                DiscoveredServer("BoDamPhone-Pixel", "192.168.43.52", 8765, pin = "123456")  // đúng sự kiện
            )
            override fun startDiscovery() {}
            override fun stopDiscovery() {}
        }
        val lan = object : LanProbe {
            override fun isPortOpen(host: String, port: Int, timeoutMs: Int) = false
            override fun lanScanTargets(): List<String> = emptyList()
        }
        val found = runBlocking { ServerLocator(mdns, lan).locate(emptyList(), searchLan = true, eventPin = "123456") }
        assertEquals("ws://192.168.43.52:8765", found)
    }

    @Test
    fun timTrongLanVanNhanMayChuLaptop() {
        val mdns = object : ServerDiscovery {
            override val serverFound: Flow<DiscoveredServer> = flowOf(
                DiscoveredServer("BoDamPhone-Galaxy", "192.168.43.50", 8765, pin = "999999"),
                DiscoveredServer("BoDamServer", "192.168.43.20", 8765)
            )
            override fun startDiscovery() {}
            override fun stopDiscovery() {}
        }
        val lan = object : LanProbe {
            override fun isPortOpen(host: String, port: Int, timeoutMs: Int) = false
            override fun lanScanTargets(): List<String> = emptyList()
        }
        val found = runBlocking { ServerLocator(mdns, lan).locate(emptyList(), searchLan = true, eventPin = "123456") }
        assertEquals("ws://192.168.43.20:8765", found)
    }

    @Test
    fun locMayChuTheoSuKien() {
        assertTrue(ServerLocator.servesEvent(DiscoveredServer("BoDamServer", "192.168.43.20", 8765), "123456"))
        assertTrue(ServerLocator.servesEvent(DiscoveredServer("BoDamPhone-A", "192.168.43.20", 8765, "123456"), "123456"))
        assertFalse(ServerLocator.servesEvent(DiscoveredServer("BoDamPhone-A", "192.168.43.20", 8765, "999999"), "123456"))
        assertFalse(ServerLocator.servesEvent(DiscoveredServer("BoDamPhone-A", "192.168.43.20", 8765), "123456"))
    }
}
