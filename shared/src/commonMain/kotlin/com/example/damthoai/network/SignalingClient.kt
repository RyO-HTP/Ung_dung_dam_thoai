package com.example.damthoai.network

import com.example.damthoai.data.Seat
import com.example.damthoai.data.TeamChannels
import com.example.damthoai.data.TeamRole
import com.example.damthoai.data.seatFor
import com.example.damthoai.network.model.*
import com.example.damthoai.platform.IceServerSpec
import com.example.damthoai.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile

/**
 * Trạng thái kết nối của Signaling Client
 */
sealed class SignalingConnectionState {
    object Disconnected : SignalingConnectionState()
    object Connecting : SignalingConnectionState()
    object Connected : SignalingConnectionState()
    data class Registered(val userId: String) : SignalingConnectionState()
    data class Error(val message: String, val throwable: Throwable? = null) : SignalingConnectionState()
}

/**
 * Các sự kiện nhận được từ Signaling Server
 */
sealed class SignalingEvent {
    data class ConfigReceived(val iceServers: List<IceServerSpec>) : SignalingEvent()
    data class OfferReceived(val senderId: String?, val sdp: String) : SignalingEvent()
    data class AnswerReceived(val senderId: String?, val sdp: String) : SignalingEvent()
    data class IceCandidateReceived(
        val senderId: String?,
        val sdpMid: String?,
        val sdpMLineIndex: Int,
        val candidate: String
    ) : SignalingEvent()
    data class UserListReceived(
        val users: List<String>,
        val members: List<OnlineMember>
    ) : SignalingEvent()
    data class EventInfoReceived(
        val eventPin: String,
        val eventName: String,
        val found: Boolean
    ) : SignalingEvent()
    /** Server cho mình giữ lượt nói trên [channelId]. */
    data class FloorGranted(val channelId: String) : SignalingEvent()
    /** Server từ chối: [holderId] đang nói ("busy") hoặc mình không thuộc kênh ("not_member"). */
    data class FloorDenied(val channelId: String, val holderId: String?, val reason: String) : SignalingEvent()
    /** Ai đang giữ lượt trên [channelId] (null = kênh trống); [preemptedId] vừa bị chen ngang. */
    data class FloorState(
        val channelId: String,
        val holderId: String?,
        val preemptedId: String?,
        val reason: String
    ) : SignalingEvent()
    /** Một thành viên bắt đầu/ngừng nói trên [channelId]. */
    data class PttReceived(
        val senderId: String,
        val channelId: String,
        val talking: Boolean
    ) : SignalingEvent()
    /** Chủ sự kiện ([byName]) đã đổi vai trò/phòng ban của mình thành [seat]. */
    data class SeatAssigned(val seat: Seat, val byName: String, val reason: String = "", val sig: String = "") : SignalingEvent()
    /** Server từ chối lệnh đổi vai trò mình gửi. */
    data class SetSeatDenied(val targetId: String?, val reason: String = "") : SignalingEvent()
    /** Chủ sự kiện ([byName]) đã xoá mình khỏi sự kiện [eventPin]. */
    data class Kicked(val eventPin: String, val byName: String) : SignalingEvent()
    /** Server không công nhận mình là chủ sự kiện: [reason] "bad_code" / "revoked". */
    data class OrganizerDenied(val eventPin: String, val reason: String) : SignalingEvent()
    /** Mã PIN [eventPin] vừa nhập/quét không thuộc sự kiện nào trên server. */
    data class EventNotFound(val eventPin: String) : SignalingEvent()
    /** Danh mục phòng ban chủ sự kiện đã lưu trên server cho sự kiện [eventPin]. */
    data class CatalogReceived(val eventPin: String, val catalog: List<CatalogEntry>) : SignalingEvent()
    /** Chủ sự kiện ([fromName]) phát cảnh báo khẩn cấp tới máy này. */
    data class EmergencyReceived(
        val alertId: String,
        val eventPin: String,
        val fromId: String,
        val fromName: String,
        val fromRole: String,
        val isDirectCall: Boolean
    ) : SignalingEvent()
    /** Cảnh báo [alertId] đã được người phát kết thúc. */
    data class EmergencyCancelled(val alertId: String) : SignalingEvent()
    /** Server xác nhận cảnh báo mình phát: [delivered] là những người đã nhận; [reason] khác rỗng = bị từ chối. */
    data class EmergencySent(val alertId: String, val delivered: List<String>, val reason: String) : SignalingEvent()
}

/**
 * Quản lý kết nối WebSocket và giao thức Signaling cho Tuần 1.
 * Đảm bảo gửi Handshake đăng ký, nhận cấu hình STUN/TURN và định tuyến P2P.
 */
class SignalingClient(
    private val clientScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    private val json: Json = SignalingJson
) {
    companion object {
        private const val TAG = "SignalingClient"
        private const val PING_INTERVAL_MS = 15_000L // Heartbeat chống rớt mạng
        private const val RECONNECT_DELAY_MS = 3000L

        /** Mã đóng kết nối khi máy chủ từ chối (khớp signaling_server.py) */
        const val CLOSE_UNAUTHORIZED = 4001
        const val CLOSE_BAD_REQUEST = 4002
        const val CLOSE_USER_ID_TAKEN = 4009
        private val REJECT_CODES = setOf(CLOSE_UNAUTHORIZED, CLOSE_BAD_REQUEST, CLOSE_USER_ID_TAKEN)

        fun describeRejection(code: Int): String = when (code) {
            CLOSE_UNAUTHORIZED -> "Máy chủ yêu cầu mã truy cập. Hãy cài bản app mới nhất."
            CLOSE_USER_ID_TAKEN -> "Mã định danh của máy này đang thuộc máy khác. Xoá dữ liệu app rồi vào lại."
            CLOSE_BAD_REQUEST -> "Thông tin đăng ký không hợp lệ."
            else -> "Máy chủ từ chối kết nối (mã $code)."
        }
    }

    /** Lý do máy chủ từ chối lần kết nối gần nhất (null nếu không bị từ chối) */
    @Volatile
    var rejectionMessage: String? = null
        private set

    private val httpClient: HttpClient by lazy { createHttpClient(webSocketPingMs = PING_INTERVAL_MS) }

    @Volatile
    private var session: DefaultClientWebSocketSession? = null
    @Volatile
    private var socketJob: Job? = null
    // Tăng mỗi lần connect(); callback của socket thuộc thế hệ cũ sẽ bị bỏ qua
    @Volatile
    private var connectionGeneration = 0
    private var currentServerUrl: String? = null
    // Gói đăng ký đầy đủ (PIN sự kiện, tên, vai trò) — gửi lại mỗi lần kết nối lại
    private var currentRegistration: RegisterMessage? = null
    private var shouldReconnect: Boolean = true
    private var reconnectJob: Job? = null

    // State flow cho trạng thái kết nối
    private val _connectionState = MutableStateFlow<SignalingConnectionState>(SignalingConnectionState.Disconnected)
    val connectionState: StateFlow<SignalingConnectionState> = _connectionState.asStateFlow()

    // Shared flow phát các sự kiện nhận từ server
    private val _events = MutableSharedFlow<SignalingEvent>(extraBufferCapacity = 256)
    val events: SharedFlow<SignalingEvent> = _events.asSharedFlow()

    /**
     * Kiểm tra xem WebSocket đã thực sự kết nối và sẵn sàng truyền dữ liệu chưa
     */
    fun isConnected(): Boolean {
        return when (_connectionState.value) {
            is SignalingConnectionState.Connected,
            is SignalingConnectionState.Registered -> true
            else -> false
        }
    }

    /**
     * Bắt đầu kết nối tới máy chủ Signaling và tự động gửi Handshake đăng ký
     * @param serverUrl URL dạng ws://[IP]:8765
     * @param userId Định danh người dùng (vd: "Tong_Dao_Dien")
     */
    fun connect(serverUrl: String, userId: String) {
        connect(serverUrl, RegisterMessage(userId = userId))
    }

    /**
     * Kết nối và đăng ký kèm hồ sơ (mã PIN sự kiện, tên hiển thị, vai trò).
     */
    fun connect(serverUrl: String, registration: RegisterMessage) {
        currentServerUrl = serverUrl
        currentRegistration = registration
        shouldReconnect = true
        rejectionMessage = null
        reconnectJob?.cancel()

        disconnectInternal()
        _connectionState.value = SignalingConnectionState.Connecting

        val generation = ++connectionGeneration
        socketJob = clientScope.launch {
            fun isStale() = generation != connectionGeneration
            var rejectedCode: Int? = null
            try {
                httpClient.webSocket(urlString = serverUrl) {
                    if (isStale()) return@webSocket
                    session = this
                    Log.d(TAG, "WebSocket đã kết nối thành công tới $currentServerUrl")
                    _connectionState.value = SignalingConnectionState.Connected

                    // B. ĐĂNG KÝ (HANDSHAKE) THEO YÊU CẦU TUẦN 1.
                    // Chỉ coi là "đã đăng ký" khi máy chủ gửi webrtc_config (máy chủ có thể từ chối).
                    currentRegistration?.let { registration ->
                        val registerJson = json.encodeToString(RegisterMessage.serializer(), registration)
                        Log.d(TAG, "Gửi gói tin đăng ký Handshake cho ${registration.userId}")
                        send(Frame.Text(registerJson))
                    }

                    for (frame in incoming) {
                        if (isStale()) break
                        if (frame is Frame.Text) {
                            val text = frame.readText()
                            Log.d(TAG, "Nhận tin nhắn: $text")
                            handleIncomingMessage(text)
                        }
                    }
                    val code = withTimeoutOrNull(1000) { closeReason.await() }?.code?.toInt()
                    if (code != null && code in REJECT_CODES) rejectedCode = code
                }
                // Socket cũ (đã bị thay bằng kết nối mới) đóng: không được đổi trạng thái hay kết nối lại,
                // nếu không sẽ đóng nhầm kết nối đang hoạt động và tạo vòng lặp ngắt/nối mỗi 3 giây.
                if (isStale()) return@launch
                rejectedCode?.let { code ->
                    // Bị từ chối (sai mã truy cập, ID của máy khác...): thử lại ngay cũng vô ích
                    Log.w(TAG, "Máy chủ từ chối kết nối: mã $code")
                    session = null
                    shouldReconnect = false
                    val message = describeRejection(code)
                    rejectionMessage = message
                    _connectionState.value = SignalingConnectionState.Error(message)
                    return@launch
                }
                Log.d(TAG, "WebSocket đã đóng.")
                session = null
                _connectionState.value = SignalingConnectionState.Disconnected
                scheduleReconnect()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (isStale()) return@launch
                Log.e(TAG, "Lỗi kết nối WebSocket: ${t.message}", t)
                session = null
                _connectionState.value = SignalingConnectionState.Error(t.message ?: "Mất kết nối", t)
                scheduleReconnect()
            }
        }
    }

    /**
     * Xử lý gói tin nhận được từ Server theo tài liệu Tuần 1
     */
    private suspend fun handleIncomingMessage(jsonStr: String) {
        try {
            val baseMsg = json.decodeFromString(BaseSignalingMessage.serializer(), jsonStr)

            when (baseMsg.type) {
                // C. LẤY CẤU HÌNH WEBRTC (STUN/TURN)
                SignalingType.WEBRTC_CONFIG -> {
                    val configMsg = json.decodeFromString(WebRtcConfigMessage.serializer(), jsonStr)
                    val rawConfigs = configMsg.config?.iceServers ?: emptyList()
                    val iceServers = rawConfigs.mapNotNull { it.toIceServerSpec() }
                    Log.d(TAG, "Nhận cấu hình WebRTC thành công: ${iceServers.size} ICE servers")
                    // Máy chủ chỉ gửi cấu hình sau khi chấp nhận đăng ký
                    currentRegistration?.let {
                        _connectionState.value = SignalingConnectionState.Registered(it.userId)
                    }
                    _events.emit(SignalingEvent.ConfigReceived(iceServers))
                }

                // D. ĐỊNH TUYẾN P2P (OFFER / ANSWER / ICE_CANDIDATE)
                SignalingType.OFFER -> {
                    val sdpMsg = json.decodeFromString(SdpSignalingMessage.serializer(), jsonStr)
                    _events.emit(SignalingEvent.OfferReceived(sdpMsg.senderId, sdpMsg.sdp))
                }

                SignalingType.ANSWER -> {
                    val sdpMsg = json.decodeFromString(SdpSignalingMessage.serializer(), jsonStr)
                    _events.emit(SignalingEvent.AnswerReceived(sdpMsg.senderId, sdpMsg.sdp))
                }

                SignalingType.ICE_CANDIDATE -> {
                    val iceMsg = json.decodeFromString(IceCandidateSignalingMessage.serializer(), jsonStr)
                    _events.emit(
                        SignalingEvent.IceCandidateReceived(
                            senderId = iceMsg.senderId,
                            sdpMid = iceMsg.sdpMid,
                            sdpMLineIndex = iceMsg.sdpMLineIndex,
                            candidate = iceMsg.candidate
                        )
                    )
                }

                SignalingType.USER_LIST -> {
                    val userListMsg = json.decodeFromString(UserListMessage.serializer(), jsonStr)
                    // Server mới gửi "members" (có tên, vai trò); server cũ chỉ gửi "users" (ID)
                    val members = userListMsg?.members?.filter { it.userId.isNotBlank() }
                        ?: userListMsg?.users.orEmpty().map { OnlineMember(userId = it) }
                    val userList = members.map { it.userId }
                    Log.d(TAG, "Nhận danh sách người dùng online: $userList")
                    _events.emit(SignalingEvent.UserListReceived(userList, members))
                }

                SignalingType.EVENT_INFO -> {
                    val info = json.decodeFromString(EventInfoMessage.serializer(), jsonStr)
                    _events.emit(
                        SignalingEvent.EventInfoReceived(
                            eventPin = info.eventPin.orEmpty(),
                            eventName = info.eventName.orEmpty(),
                            found = info.found
                        )
                    )
                    info.catalog?.takeIf { it.isNotEmpty() }?.let {
                        _events.emit(SignalingEvent.CatalogReceived(info.eventPin.orEmpty(), it))
                    }
                }

                SignalingType.KICKED -> {
                    val msg = json.decodeFromString(NoticeMessage.serializer(), jsonStr)
                    _events.emit(SignalingEvent.Kicked(msg.eventPin.orEmpty(), msg.byName.orEmpty()))
                }

                SignalingType.ORGANIZER_DENIED -> {
                    val msg = json.decodeFromString(NoticeMessage.serializer(), jsonStr)
                    _events.emit(SignalingEvent.OrganizerDenied(msg.eventPin.orEmpty(), msg.reason.orEmpty()))
                }

                SignalingType.EVENT_NOT_FOUND -> {
                    val msg = json.decodeFromString(NoticeMessage.serializer(), jsonStr)
                    _events.emit(SignalingEvent.EventNotFound(msg.eventPin.orEmpty()))
                }

                SignalingType.PTT -> {
                    val ptt = json.decodeFromString(PttMessage.serializer(), jsonStr)
                    val sender = ptt.senderId
                    if (!sender.isNullOrBlank() && ptt.channelId.isNotBlank()) {
                        _events.emit(SignalingEvent.PttReceived(sender, ptt.channelId, ptt.talking))
                    }
                }

                SignalingType.FLOOR_GRANTED,
                SignalingType.FLOOR_DENIED,
                SignalingType.FLOOR_STATE -> {
                    val floor = json.decodeFromString(FloorMessage.serializer(), jsonStr)
                    if (floor.channelId.isBlank()) return
                    _events.emit(
                        when (baseMsg.type) {
                            SignalingType.FLOOR_GRANTED -> SignalingEvent.FloorGranted(floor.channelId)
                            SignalingType.FLOOR_DENIED ->
                                SignalingEvent.FloorDenied(floor.channelId, floor.holderId, floor.reason.orEmpty())
                            else -> SignalingEvent.FloorState(
                                floor.channelId, floor.holderId, floor.preemptedId, floor.reason.orEmpty()
                            )
                        }
                    )
                }

                SignalingType.SEAT_ASSIGNED -> {
                    val msg = json.decodeFromString(SeatMessage.serializer(), jsonStr)
                    if (msg.teamRole.isBlank()) return
                    val seat = seatFor(TeamRole.fromWire(msg.teamRole), msg.channelId, msg.channelName)
                    _events.emit(
                        SignalingEvent.SeatAssigned(seat, msg.byName.orEmpty(), msg.reason.orEmpty(), msg.sig.orEmpty())
                    )
                }

                SignalingType.SET_SEAT_DENIED -> {
                    val msg = json.decodeFromString(SeatMessage.serializer(), jsonStr)
                    _events.emit(SignalingEvent.SetSeatDenied(msg.targetId, msg.reason.orEmpty()))
                }

                SignalingType.EMERGENCY_ALERT,
                SignalingType.EMERGENCY_CANCELLED,
                SignalingType.EMERGENCY_SENT -> {
                    val msg = json.decodeFromString(EmergencyMessage.serializer(), jsonStr)
                    if (msg.alertId.isBlank()) return
                    _events.emit(
                        when (baseMsg.type) {
                            SignalingType.EMERGENCY_ALERT -> SignalingEvent.EmergencyReceived(
                                alertId = msg.alertId,
                                eventPin = msg.eventPin.orEmpty(),
                                fromId = msg.fromId.orEmpty(),
                                fromName = msg.fromName?.takeIf { it.isNotBlank() } ?: "Chủ sự kiện",
                                fromRole = msg.fromRole?.takeIf { it.isNotBlank() } ?: "Chủ sự kiện",
                                isDirectCall = msg.isDirectCall
                            )
                            SignalingType.EMERGENCY_CANCELLED -> SignalingEvent.EmergencyCancelled(msg.alertId)
                            else -> SignalingEvent.EmergencySent(msg.alertId, msg.delivered.orEmpty(), msg.reason.orEmpty())
                        }
                    )
                }

                else -> {
                    Log.w(TAG, "Loại gói tin không xác định: ${baseMsg.type}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi giải mã gói tin signaling: ${e.message}", e)
        }
    }

    /**
     * Cập nhật hồ sơ đăng ký (đổi tên, vai trò, sự kiện) và gửi lại ngay nếu đang kết nối.
     * Nếu đang kết nối tới máy chủ khác hoặc chưa kết nối thì chỉ lưu lại để dùng ở lần kết nối sau.
     */
    /** Chỉ thay hồ sơ dùng cho lần kết nối lại sau, không gửi gì lên server. */
    fun replaceStoredRegistration(registration: RegisterMessage) {
        currentRegistration = registration
    }

    fun updateRegistration(registration: RegisterMessage) {
        currentRegistration = registration
        if (isConnected()) {
            sendMessage(json.encodeToString(RegisterMessage.serializer(), registration))
        }
    }

    /** URL máy chủ đang dùng (null nếu chưa từng kết nối). */
    fun currentServerUrl(): String? = currentServerUrl

    /**
     * Gửi Offer SDP cho người nhận
     */
    fun sendOffer(targetId: String, sdp: String): Boolean {
        val msg = SdpSignalingMessage(
            type = SignalingType.OFFER,
            targetId = targetId,
            senderId = currentRegistration?.userId,
            sdp = sdp
        )
        return sendMessage(json.encodeToString(SdpSignalingMessage.serializer(), msg))
    }

    /**
     * Gửi Answer SDP phản hồi Offer
     */
    fun sendAnswer(targetId: String, sdp: String): Boolean {
        val msg = SdpSignalingMessage(
            type = SignalingType.ANSWER,
            targetId = targetId,
            senderId = currentRegistration?.userId,
            sdp = sdp
        )
        return sendMessage(json.encodeToString(SdpSignalingMessage.serializer(), msg))
    }

    /**
     * Gửi ICE Candidate cho thiết bị đích
     */
    fun sendIceCandidate(
        targetId: String,
        sdpMid: String?,
        sdpMLineIndex: Int,
        candidate: String
    ): Boolean {
        val msg = IceCandidateSignalingMessage(
            targetId = targetId,
            senderId = currentRegistration?.userId,
            sdpMid = sdpMid,
            sdpMLineIndex = sdpMLineIndex,
            candidate = candidate
        )
        return sendMessage(json.encodeToString(IceCandidateSignalingMessage.serializer(), msg))
    }

    /** Báo cho cả sự kiện biết mình bắt đầu/ngừng nói trên [channelId]. */
    fun sendPtt(channelId: String, talking: Boolean): Boolean {
        val msg = PttMessage(channelId = channelId, talking = talking)
        return sendMessage(json.encodeToString(PttMessage.serializer(), msg))
    }

    /** Xin lượt nói trên [channelId] (server trả floor_granted / floor_denied). */
    fun requestFloor(channelId: String): Boolean = sendMessage(
        json.encodeToString(
            FloorMessage.serializer(),
            FloorMessage(SignalingType.FLOOR_REQUEST, channelId, keepalive = true)
        )
    )

    /** Báo "vẫn đang nói" trên [channelId] (gửi định kỳ khi đang giữ lượt). */
    fun sendFloorKeepalive(channelId: String): Boolean =
        sendMessage(json.encodeToString(FloorMessage.serializer(), FloorMessage(SignalingType.FLOOR_KEEPALIVE, channelId)))

    /** Nhả lượt nói trên [channelId]. */
    fun releaseFloor(channelId: String): Boolean =
        sendMessage(json.encodeToString(FloorMessage.serializer(), FloorMessage(SignalingType.FLOOR_RELEASE, channelId)))

    /** Chủ sự kiện đổi vai trò/phòng ban của [targetId] (server kiểm tra quyền rồi chuyển tới máy đó). */
    fun sendSetSeat(targetId: String, seat: Seat): Boolean = sendMessage(
        json.encodeToString(
            SeatMessage.serializer(),
            SeatMessage(
                type = SignalingType.SET_SEAT,
                targetId = targetId,
                teamRole = seat.role.wire,
                channelId = seat.groupId,
                channelName = TeamChannels.channelName(seat.groupId, seat.groupName)
            )
        )
    )

    /** Chủ sự kiện xoá [targetId] khỏi sự kiện (server kiểm tra quyền, báo máy đó và chặn vào lại). */
    fun sendKick(targetId: String): Boolean = sendMessage(
        json.encodeToString(NoticeMessage.serializer(), NoticeMessage(type = SignalingType.KICK, targetId = targetId))
    )

    /** Chủ sự kiện phát cảnh báo khẩn cấp [alertId] tới [targetIds] (rỗng = cả sự kiện). */
    fun sendEmergency(alertId: String, targetIds: Collection<String>): Boolean = sendMessage(
        json.encodeToString(
            EmergencyMessage.serializer(),
            EmergencyMessage(type = SignalingType.EMERGENCY, alertId = alertId, targetIds = targetIds.toList())
        )
    )

    /** Kết thúc cảnh báo [alertId] mình đã phát (máy nhận tắt rung/đèn). */
    fun sendEmergencyCancel(alertId: String): Boolean = sendMessage(
        json.encodeToString(
            EmergencyMessage.serializer(),
            EmergencyMessage(type = SignalingType.EMERGENCY_CANCEL, alertId = alertId)
        )
    )

    /**
     * Gửi chuỗi tin nhắn JSON qua WebSocket
     */
    private fun sendMessage(json: String): Boolean {
        val ws = session
        if (ws == null) {
            Log.w(TAG, "Không thể gửi, WebSocket chưa được khởi tạo!")
            return false
        }
        val success = ws.outgoing.trySend(Frame.Text(json)).isSuccess
        if (!success) {
            Log.w(TAG, "Gửi tin nhắn thất bại: $json")
        }
        return success
    }

    /**
     * Tự động lên lịch kết nối lại khi rớt mạng
     */
    private fun scheduleReconnect() {
        if (!shouldReconnect) return
        val url = currentServerUrl ?: return
        val registration = currentRegistration ?: return

        reconnectJob?.cancel()
        reconnectJob = clientScope.launch {
            Log.d(TAG, "Sẽ thử kết nối lại sau ${RECONNECT_DELAY_MS / 1000}s...")
            delay(RECONNECT_DELAY_MS)
            if (shouldReconnect) {
                Log.d(TAG, "Đang thử kết nối lại tới $url...")
                // Dùng lại hồ sơ đầy đủ (PIN, tên, vai trò). Đăng ký chỉ bằng ID sẽ mất PIN
                // → máy rơi khỏi nhóm sự kiện và biến mất khỏi danh sách thành viên.
                connect(url, currentRegistration ?: registration)
            }
        }
    }

    /**
     * Ngắt kết nối và giải phóng tài nguyên
     */
    fun disconnect() {
        shouldReconnect = false
        reconnectJob?.cancel()
        disconnectInternal()
        _connectionState.value = SignalingConnectionState.Disconnected
    }

    private fun disconnectInternal() {
        connectionGeneration++ // Vô hiệu hóa callback của socket sắp đóng
        val oldSession = session
        val oldJob = socketJob
        session = null
        socketJob = null
        if (oldSession != null) {
            clientScope.launch {
                runCatching { oldSession.close(CloseReason(CloseReason.Codes.NORMAL, "Chủ động ngắt kết nối")) }
                oldJob?.cancel()
            }
        } else {
            oldJob?.cancel()
        }
    }
}