package com.example.damthoai.ui.screens

import org.jetbrains.compose.resources.DrawableResource
import com.example.damthoai.ui.components.AppToast
import androidx.compose.foundation.background
import io.ktor.http.encodeURLParameter
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import com.example.damthoai.util.rememberTextClipboard
import com.example.damthoai.platform.LocalPlatformUi
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.damthoai.resources.*
import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.data.Channel
import com.example.damthoai.data.Event
import com.example.damthoai.data.Member
import com.example.damthoai.data.MemberLevel
import com.example.damthoai.data.Seat
import com.example.damthoai.data.TeamChannels
import com.example.damthoai.data.TeamRole
import com.example.damthoai.data.seatFor
import com.example.damthoai.data.qr.ChannelQrLink
import com.example.damthoai.ui.channels.ChannelItemUiState
import com.example.damthoai.ui.channels.ChannelMenuSheet
import com.example.damthoai.ui.components.AvatarCircle
import com.example.damthoai.ui.components.BackButton
import com.example.damthoai.ui.components.BgVariant
import com.example.damthoai.ui.components.DamThoaiBackground
import com.example.damthoai.ui.components.DangerButton
import com.example.damthoai.ui.components.GlassCard
import com.example.damthoai.ui.components.GlassTextField
import com.example.damthoai.ui.components.IconBox
import com.example.damthoai.ui.components.KitBottomSheet
import com.example.damthoai.ui.components.KitDialog
import com.example.damthoai.ui.components.KitSwitch
import com.example.damthoai.ui.components.LevelTag
import com.example.damthoai.ui.components.PrimaryButton
import com.example.damthoai.ui.components.SecondaryButton
import com.example.damthoai.ui.components.QrCodeImage
import com.example.damthoai.ui.components.TagLabel
import com.example.damthoai.ui.event.EventMembersUiState
import com.example.damthoai.ui.event.EventMembersViewModel
import com.example.damthoai.ui.theme.AccentAmber
import com.example.damthoai.ui.theme.AccentCyan
import com.example.damthoai.ui.theme.AccentRed
import com.example.damthoai.ui.theme.ChipInk
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.DamType
import com.example.damthoai.ui.theme.DangerBrush
import com.example.damthoai.ui.theme.DangerText
import com.example.damthoai.ui.theme.GlassBg
import com.example.damthoai.ui.theme.GlassBorder
import com.example.damthoai.ui.theme.PrimaryBrush
import com.example.damthoai.ui.theme.TagNeutralBg
import com.example.damthoai.ui.theme.TextPlaceholder
import com.example.damthoai.ui.theme.TextPrimary
import com.example.damthoai.ui.theme.TextSecondary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Đường truyền được phép dùng để tìm máy chủ (lưu trên máy). Đổi công tắc thì tìm lại máy chủ ngay.
 * Không cho tắt cả hai: khi đó app không còn cách nào tới máy chủ.
 */
object ConnectionManager {
    private val _internetEnabled = MutableStateFlow(AppStartPrefs.isInternetEnabled())
    val internetEnabled: StateFlow<Boolean> = _internetEnabled.asStateFlow()

    private val _localNetworkEnabled = MutableStateFlow(AppStartPrefs.isLocalNetworkEnabled())
    val localNetworkEnabled: StateFlow<Boolean> = _localNetworkEnabled.asStateFlow()

    fun setInternetEnabled(enabled: Boolean) {
        if (!enabled && !_localNetworkEnabled.value) return showNeedOne()
        AppStartPrefs.setInternetEnabled(enabled)
        _internetEnabled.value = enabled
        com.example.damthoai.service.DamThoaiCallManager.getInstance().retryServerConnection()
    }

    fun setLocalNetworkEnabled(enabled: Boolean) {
        if (!enabled && !_internetEnabled.value) return showNeedOne()
        AppStartPrefs.setLocalNetworkEnabled(enabled)
        _localNetworkEnabled.value = enabled
        com.example.damthoai.service.DamThoaiCallManager.getInstance().retryServerConnection()
    }

    private fun showNeedOne() = AppToast.show("Cần bật ít nhất một đường truyền để kết nối máy chủ.")
}

@Composable
fun ChannelMenuRouteScreen(
    isMuted: Boolean,
    onDismiss: () -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onLeaveChannel: () -> Unit
) {
    DamThoaiBackground {
        ChannelMenuSheet(
            channelItem = ChannelItemUiState(
                channel = Channel(id = "ch_01", name = "Toàn sự kiện"),
                isMuted = isMuted
            ),
            onDismiss = onDismiss,
            onToggleMute = onToggleMute,
            onLeaveChannel = onLeaveChannel
        )
    }
}

@Composable
fun MultiLevelConnectionScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val internetEnabled by ConnectionManager.internetEnabled.collectAsStateWithLifecycle()
    val localNetworkEnabled by ConnectionManager.localNetworkEnabled.collectAsStateWithLifecycle()
    val callManager = com.example.damthoai.service.DamThoaiCallManager.getInstance()
    val serverStatus by callManager.serverStatus.collectAsStateWithLifecycle()
    val hostedClients by callManager.hostedClients.collectAsStateWithLifecycle()

    MultiLevelConnectionContent(
        onBack = onBack,
        modifier = modifier,
        internetEnabled = internetEnabled,
        localNetworkEnabled = localNetworkEnabled,
        serverStatus = serverStatus,
        hostedClients = hostedClients,
        allowCustomServer = callManager.allowCustomServer,
        initialCustomUrl = callManager.manualServerUrl(),
        onInternetChange = ConnectionManager::setInternetEnabled,
        onLocalNetworkChange = ConnectionManager::setLocalNetworkEnabled,
    )
}

@Composable
private fun MultiLevelConnectionContent(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    internetEnabled: Boolean,
    localNetworkEnabled: Boolean,
    serverStatus: com.example.damthoai.service.ServerStatus,
    hostedClients: Int = 0,
    onInternetChange: (Boolean) -> Unit,
    onLocalNetworkChange: (Boolean) -> Unit,
    allowCustomServer: Boolean = false,
    initialCustomUrl: String = "",
) {
    var signalingUrl by remember { mutableStateOf(initialCustomUrl) }
    var savedUrl by remember { mutableStateOf(initialCustomUrl) }
    val pal = com.example.damthoai.ui.theme.Pal
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    // Lưu địa chỉ: kiểm tra hợp lệ trước, rồi chuyển máy chủ ngay
    fun saveUrl(raw: String) {
        val normalized = AppStartPrefs.normalizeSignalingUrl(raw)
        if (normalized.isNotEmpty() && !com.example.damthoai.network.ServerLocator.isValidServerUrl(normalized)) {
            AppToast.show("Địa chỉ không hợp lệ. Ví dụ: ws://192.168.1.8:8765")
            return
        }
        focusManager.clearFocus()
        com.example.damthoai.service.DamThoaiCallManager.getInstance().setServerUrl(normalized)
        savedUrl = com.example.damthoai.service.DamThoaiCallManager.getInstance().manualServerUrl()
        signalingUrl = savedUrl
        AppToast.show(if (savedUrl.isEmpty()) "Đã chuyển về máy chủ tự động" else "Đã lưu, đang kết nối $savedUrl")
    }

    Column(
        modifier
            .fillMaxSize()
            .background(pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        com.example.damthoai.ui.components.IosNavBar(title = "Kết nối", onBack = onBack, backLabel = "Cài đặt")
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            // Máy chủ đang dùng thật sự: để người dùng thấy ngay app đang nối vào đâu
            com.example.damthoai.ui.components.IosSectionHeader("Máy chủ hiện tại")
            com.example.damthoai.ui.components.IosGroup {
                val (statusText, statusDetail) = when (serverStatus) {
                    is com.example.damthoai.service.ServerStatus.Connected ->
                        // Máy chủ chạy ngay trên máy này (không có Internet, không có máy chủ nào khác)
                        if (serverStatus.url == com.example.damthoai.service.HostingPolicy.LOCAL_URL) {
                            "Máy này đang làm máy chủ" to "Không có Internet · $hostedClients người đang kết nối"
                        } else "Đã kết nối" to serverStatus.url
                    com.example.damthoai.service.ServerStatus.Searching -> "Đang tìm máy chủ…" to savedUrl.ifEmpty { "Tự động" }
                    com.example.damthoai.service.ServerStatus.Reconnecting -> "Đang kết nối lại…" to savedUrl.ifEmpty { "Tự động" }
                    is com.example.damthoai.service.ServerStatus.NotFound -> "Không kết nối được" to
                        serverStatus.rejectReason.ifEmpty { serverStatus.lastUrl.ifEmpty { "Không có máy chủ nào được phép" } }
                    com.example.damthoai.service.ServerStatus.Idle -> "Chưa vào sự kiện" to
                        (savedUrl.ifEmpty { "Tự động: máy chủ đám mây, rồi mạng nội bộ" })
                }
                com.example.damthoai.ui.components.IosRow(title = statusText, subtitle = statusDetail, showDivider = false)
            }

            com.example.damthoai.ui.components.IosSectionHeader("Đường truyền")
            com.example.damthoai.ui.components.IosGroup {
                ConnectionLayerRow("Internet", "4G/5G hoặc Wi-Fi qua máy chủ đám mây", internetEnabled, onInternetChange)
                ConnectionLayerRow("Mạng nội bộ", "Wi-Fi hoặc hotspot, tự tìm máy chủ cùng mạng", localNetworkEnabled, onLocalNetworkChange)
                com.example.damthoai.ui.components.IosRow(
                    title = "Bluetooth / Wi-Fi Direct",
                    subtitle = "Chưa hỗ trợ: cần Internet hoặc cùng mạng Wi-Fi",
                    titleColor = pal.secondaryLabel,
                    showDivider = false
                )
            }
            com.example.damthoai.ui.components.IosSectionFooter(
                if (savedUrl.isNotEmpty()) "Đang dùng máy chủ riêng nên hai công tắc trên tạm không có tác dụng."
                else "Tự động thử máy chủ đám mây trước, không được thì tìm máy chủ trong cùng mạng Wi-Fi."
            )

            // Chỉ bản debug: thử máy chủ chạy trên máy tính trước khi đưa lên Render
            if (allowCustomServer) {
            com.example.damthoai.ui.components.IosSectionHeader("Máy chủ riêng (bản thử)")
            com.example.damthoai.ui.components.IosGroup {
                com.example.damthoai.ui.components.IosTextFieldRow(
                    value = signalingUrl,
                    onValueChange = { signalingUrl = it },
                    label = "Địa chỉ WebSocket",
                    placeholder = "Để trống để tự động",
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                        autoCorrectEnabled = false
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { saveUrl(signalingUrl) }),
                )
                com.example.damthoai.ui.components.IosRow(
                    title = if (signalingUrl.trim() == savedUrl) "Đã lưu" else "Lưu địa chỉ",
                    titleColor = if (signalingUrl.trim() == savedUrl) pal.secondaryLabel else pal.tint,
                    showDivider = savedUrl.isNotEmpty(),
                    onClick = { saveUrl(signalingUrl) }
                )
                if (savedUrl.isNotEmpty()) {
                    com.example.damthoai.ui.components.IosRow(
                        title = "Dùng máy chủ tự động",
                        titleColor = pal.tint,
                        showDivider = false,
                        onClick = { saveUrl("") }
                    )
                }
            }
            com.example.damthoai.ui.components.IosSectionFooter(
                "Chỉ nhập khi dùng máy chủ riêng, ví dụ ws://192.168.1.8:8765. Khi có địa chỉ ở đây, app CHỈ dùng máy chủ này."
            )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ConnectionLayerRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showDivider: Boolean = true
) {
    com.example.damthoai.ui.components.IosRow(
        title = title,
        subtitle = description,
        showDivider = showDivider,
        onClick = { onCheckedChange(!checked) },
        trailing = { KitSwitch(checked = checked, onCheckedChange = onCheckedChange) }
    )
}

@Preview
@Composable
private fun ChannelMenuRouteScreenPreview() {
    DamThoaiTheme { ChannelMenuRouteScreen(false, {}, {}, {}) }
}

@Preview
@Composable
private fun MultiLevelConnectionScreenPreview() {
    DamThoaiTheme {
        MultiLevelConnectionContent(
            onBack = {},
            internetEnabled = true,
            localNetworkEnabled = true,
            serverStatus = com.example.damthoai.service.ServerStatus.Idle,
            onInternetChange = {},
            onLocalNetworkChange = {},
        )
    }
}

