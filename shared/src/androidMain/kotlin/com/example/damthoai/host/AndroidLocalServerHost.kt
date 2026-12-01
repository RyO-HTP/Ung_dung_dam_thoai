package com.example.damthoai.host

import com.example.damthoai.platform.LocalServerHost
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import java.net.InetSocketAddress

/**
 * Máy chủ Signaling thật chạy trên điện thoại: bọc [SignalingHostCore] bằng WebSocketServer (Java-WebSocket).
 * Lõi không an toàn đa luồng nên mọi lời gọi vào lõi đều chạy trên MỘT luồng ([loop]);
 * các callback của Java-WebSocket (luồng riêng của thư viện) chỉ chuyển việc sang đó.
 */
class AndroidLocalServerHost(
    private val advertise: (port: Int, pin: String) -> Unit,
    private val unadvertise: () -> Unit,
    private val advertisedNameProvider: () -> String? = { null },
    /** Chỉ để kiểm thử: chạy trước khi lõi xử lý mỗi gói (VD giả lập lỗi). */
    internal val beforeMessage: (String) -> Unit = {},
) : LocalServerHost {

    override val advertisedName: String? get() = advertisedNameProvider()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val loop = Dispatchers.Default.limitedParallelism(1)
    // Lưới an toàn cuối: một lỗi lọt ra khỏi coroutine chỉ ghi log, không được làm sập app của chủ sự kiện.
    // Không dùng android.util.Log để chạy được trong kiểm thử JVM.
    private val crashGuard = CoroutineExceptionHandler { _, e -> logError("Lỗi trong máy chủ", e) }
    private val scope = CoroutineScope(SupervisorJob() + loop + crashGuard)
    private val lifecycle = Mutex()

    private val _running = MutableStateFlow(false)
    override val running: StateFlow<Boolean> = _running.asStateFlow()
    private val _clients = MutableStateFlow(0)
    override val clients: StateFlow<Int> = _clients.asStateFlow()

    private var session: Session? = null

    @Volatile
    private var _hostedPin: String? = null
    override val hostedPin: String? get() = _hostedPin

    /** Một lần chạy máy chủ: lõi + bảng ánh xạ kết nối. Chỉ đụng tới trên [loop]. */
    private inner class Session(event: HostedEvent) {
        val core = SignalingHostCore(event) { System.nanoTime() / 1e9 }
        val sockets = HashMap<Int, WebSocket>()
        val ids = HashMap<WebSocket, Int>()
        var nextId = 1
        var active = true
        var server: WebSocketServer? = null
        var ticker: Job? = null

        fun dispatch(out: List<HostOutbound>) {
            for (o in out) {
                val ws = sockets[o.conn] ?: continue
                try {
                    if (o.text.isNotEmpty()) ws.send(o.text)
                    o.closeCode?.let { ws.close(it, o.closeReason) }
                } catch (_: Exception) {
                    // Kết nối vừa đứt: onClose sẽ dọn
                }
            }
        }

        /** Một gói hỏng (lỗi trong lõi) chỉ bị bỏ qua: máy chủ vẫn phục vụ các máy khác. */
        private inline fun guarded(what: String, block: () -> Unit) {
            try {
                block()
            } catch (e: Exception) {
                logError("Lỗi khi xử lý $what", e)
            } finally {
                _clients.value = core.eventMemberCount
            }
        }

        fun opened(ws: WebSocket) {
            if (!active) return
            val id = nextId++
            sockets[id] = ws
            ids[ws] = id
            guarded("kết nối mới") { core.onOpen(id) }
        }

        fun message(ws: WebSocket, text: String) {
            if (!active) return
            val id = ids[ws] ?: return
            guarded("gói tin") {
                beforeMessage(text)
                dispatch(core.onMessage(id, text))
            }
        }

        fun closed(ws: WebSocket) {
            if (!active) return
            val id = ids.remove(ws) ?: return
            sockets.remove(id)
            guarded("ngắt kết nối") { dispatch(core.onClose(id)) }
        }

        fun tick() {
            if (active) guarded("bộ đếm giờ") { dispatch(core.onTick()) }
        }
    }

    override suspend fun start(event: HostedEvent, port: Int): Boolean = lifecycle.withLock {
        stopLocked()
        val s = Session(event)
        val started = CompletableDeferred<Boolean>()
        val server = object : WebSocketServer(InetSocketAddress(port)) {
            override fun onOpen(conn: WebSocket, handshake: ClientHandshake?) {
                scope.launch { s.opened(conn) }
            }

            override fun onMessage(conn: WebSocket, message: String) {
                scope.launch { s.message(conn, message) }
            }

            override fun onClose(conn: WebSocket, code: Int, reason: String?, remote: Boolean) {
                scope.launch { s.closed(conn) }
            }

            override fun onError(conn: WebSocket?, ex: Exception?) {
                // conn == null: lỗi của chính máy chủ (thường là không mở được cổng)
                if (conn == null) started.complete(false)
            }

            override fun onStart() {
                started.complete(true)
            }
        }
        server.isReuseAddr = true
        server.connectionLostTimeout = 20
        server.start()
        // Không để bị hủy giữa chừng: nếu đã mở cổng mà mất tham chiếu thì cổng bị giữ mãi
        val ok = withContext(NonCancellable) { started.await() }
        if (!ok) {
            withContext(NonCancellable + Dispatchers.IO) { runCatching { server.stop(0) } }
            return@withLock false
        }
        s.server = server
        s.ticker = scope.launch {
            while (true) {
                delay(1000)
                s.tick()
            }
        }
        session = s
        _hostedPin = event.pin
        _running.value = true
        try {
            advertise(port, event.pin)
        } catch (_: Exception) {
            // Phát sóng mDNS hỏng thì vẫn chạy: máy khác nối được bằng địa chỉ IP
        }
        true
    }

    override suspend fun stop() = lifecycle.withLock { stopLocked() }

    private suspend fun stopLocked() = withContext(NonCancellable) {
        val s = session ?: return@withContext
        session = null
        try {
            unadvertise()
        } catch (_: Exception) {
        }
        s.ticker?.cancel()
        withContext(loop) { s.active = false }
        // Đóng mọi kết nối và giải phóng cổng
        withContext(Dispatchers.IO) { runCatching { s.server?.stop(1000) } }
        withContext(loop) {
            s.sockets.clear()
            s.ids.clear()
        }
        _hostedPin = null
        _running.value = false
        _clients.value = 0
    }

    private fun logError(message: String, e: Throwable) {
        println("[AndroidLocalServerHost] $message: $e")
    }
}
