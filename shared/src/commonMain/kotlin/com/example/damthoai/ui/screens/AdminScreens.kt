package com.example.damthoai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.data.Channel
import com.example.damthoai.data.Event
import com.example.damthoai.data.TeamChannels
import com.example.damthoai.data.TeamRole
import com.example.damthoai.data.qr.ChannelQrLink
import com.example.damthoai.data.seatFor
import com.example.damthoai.platform.LocalPlatformUi
import com.example.damthoai.resources.Res
import com.example.damthoai.resources.ic_check
import com.example.damthoai.resources.ic_del
import com.example.damthoai.ui.components.AppToast
import com.example.damthoai.ui.components.ChannelBadge
import com.example.damthoai.ui.components.IosBadge
import com.example.damthoai.ui.components.IosButton
import com.example.damthoai.ui.components.IosGroup
import com.example.damthoai.ui.components.IosNavBar
import com.example.damthoai.ui.components.IosRow
import com.example.damthoai.ui.components.IosSectionFooter
import com.example.damthoai.ui.components.IosSectionHeader
import com.example.damthoai.ui.components.IosSegmented
import com.example.damthoai.ui.components.IosType
import com.example.damthoai.ui.components.KitBottomSheet
import com.example.damthoai.ui.components.KitDialog
import com.example.damthoai.ui.components.QrCodeImage
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.DangerBrush
import com.example.damthoai.ui.theme.Pal
import com.example.damthoai.ui.theme.channelColor
import com.example.damthoai.util.rememberTextClipboard
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** "482190" → "482 190" cho dễ đọc. */
internal fun formatPin(pin: String): String =
    if (pin.length == 6) "${pin.take(3)} ${pin.drop(3)}" else pin

/**
 * Quản lý sự kiện (chỉ chủ sự kiện): tên, mã sự kiện, mã quản trị; phòng ban và mã QR từng phòng ban;
 * gửi Live Cue; kết thúc sự kiện.
 */
@Composable
fun ManageEventScreen(
    onBack: () -> Unit,
    onQrCode: () -> Unit,
    onMembers: () -> Unit,
    onLiveCue: () -> Unit,
    onEndEvent: () -> Unit,
    modifier: Modifier = Modifier,
    event: Event = Event(id = "default", name = "Sự kiện", pinCode = "240826", channels = emptyList(), members = emptyList()),
    channels: List<Channel> = emptyList(),
    onChannelQrCode: (String) -> Unit = { onQrCode() },
    onNavigateToActiveCall: () -> Unit = {},
    onAddChannel: (String) -> Unit = {},
    onRenameChannel: (String, String) -> Unit = { _, _ -> },
    onDeleteChannel: (String) -> Unit = {}
) {
    val departments = channels.ifEmpty { event.channels }
    val clipboard = rememberTextClipboard()
    var showAdminCode by rememberSaveable { mutableStateOf(false) }
    var showEndEventDialog by rememberSaveable { mutableStateOf(false) }
    var channelMenuId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteChannelId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddChannelDialog by rememberSaveable { mutableStateOf(false) }
    var renameChannelTarget by remember { mutableStateOf<Channel?>(null) }
    val selectedMenuChannel = departments.firstOrNull { it.id == channelMenuId }
    val pin = AppStartPrefs.getEventPin().ifBlank { event.pinCode }

    Column(
        modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        IosNavBar(title = "Quản lý sự kiện", onBack = onBack, backLabel = "Cài đặt")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            IosSectionHeader("Sự kiện")
            IosGroup {
                IosRow(title = "Tên", value = event.name)
                IosRow(
                    title = "Mã sự kiện",
                    value = formatPin(pin),
                    onClick = {
                        clipboard.copy(pin)
                        AppToast.show("Đã sao chép mã sự kiện")
                    },
                    showDivider = !event.adminCode.isNullOrBlank()
                )
                val code = event.adminCode
                if (!code.isNullOrBlank()) {
                    IosRow(
                        title = "Mã quản trị",
                        subtitle = "Dùng để khôi phục quyền trên máy khác",
                        value = if (showAdminCode) code else "••••••",
                        showDivider = false,
                        onClick = {
                            if (showAdminCode) {
                                clipboard.copy(code)
                                AppToast.show("Đã sao chép mã quản trị")
                            } else {
                                showAdminCode = true
                            }
                        }
                    )
                }
            }
            IosSectionFooter("Chạm vào mã để sao chép.")

            IosSectionHeader("Phòng ban · mã QR")
            IosGroup {
                departments.forEach { channel ->
                    IosRow(
                        title = channel.name,
                        leading = { ChannelBadge(channel.name, channelColor(channel.id)) },
                        chevron = true,
                        onClick = { onChannelQrCode(channel.id) },
                        onLongClick = { channelMenuId = channel.id }
                    )
                }
                IosRow(
                    title = "Thêm phòng ban",
                    titleColor = Pal.tint,
                    showDivider = false,
                    onClick = { showAddChannelDialog = true }
                )
            }
            IosSectionFooter("Chạm để lấy mã QR của phòng ban. Nhấn giữ để đổi tên hoặc xoá.")

            Spacer(Modifier.height(22.dp))
            IosGroup {
                IosRow(
                    title = "Gửi Live Cue",
                    leading = { IosBadge("✎", Pal.orange) },
                    chevron = true,
                    showDivider = false,
                    onClick = onLiveCue
                )
            }
            Spacer(Modifier.height(22.dp))
            IosGroup {
                IosRow(title = "Kết thúc sự kiện", titleColor = Pal.red, showDivider = false, onClick = { showEndEventDialog = true })
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showEndEventDialog) {
        KitDialog(
            title = "Kết thúc sự kiện?",
            description = "Mọi người sẽ không thể tiếp tục tham gia sự kiện này.",
            primaryButtonText = "Kết thúc",
            secondaryButtonText = "Ở lại",
            onPrimaryClick = {
                showEndEventDialog = false
                onEndEvent()
            },
            onDismissRequest = { showEndEventDialog = false },
            primaryBrush = DangerBrush
        )
    }
    if (deleteChannelId != null) {
        KitDialog(
            title = "Xoá phòng ban?",
            description = "Người đang ở phòng ban này sẽ được chuyển về ${TeamChannels.GENERAL_NAME}.",
            primaryButtonText = "Xoá",
            secondaryButtonText = "Huỷ",
            onPrimaryClick = {
                deleteChannelId?.let(onDeleteChannel)
                deleteChannelId = null
            },
            onDismissRequest = { deleteChannelId = null },
            primaryBrush = DangerBrush
        )
    }
    if (showAddChannelDialog) {
        ChannelInputDialog(
            title = "Thêm phòng ban",
            onDismiss = { showAddChannelDialog = false },
            onSubmit = { name -> onAddChannel(name) }
        )
    }
    renameChannelTarget?.let { channel ->
        ChannelInputDialog(
            title = "Đổi tên phòng ban",
            initialValue = channel.name,
            onDismiss = { renameChannelTarget = null },
            onSubmit = { newName -> onRenameChannel(channel.id, newName) }
        )
    }
    selectedMenuChannel?.let { channel ->
        KitBottomSheet(onDismissRequest = { channelMenuId = null }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    channel.name,
                    style = IosType.Footnote,
                    color = Pal.secondaryLabel,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                )
                IosGroup {
                    IosRow(
                        title = "Đổi tên",
                        titleColor = Pal.tint,
                        showDivider = !channel.isDefault,
                        onClick = {
                            renameChannelTarget = channel
                            channelMenuId = null
                        }
                    )
                    if (!channel.isDefault) {
                        IosRow(
                            title = "Xoá phòng ban",
                            titleColor = Pal.red,
                            showDivider = false,
                            onClick = {
                                deleteChannelId = channel.id
                                channelMenuId = null
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Hộp thoại nhập tên kiểu iOS (thêm / đổi tên phòng ban). */
@Composable
private fun ChannelInputDialog(
    title: String,
    initialValue: String = "",
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(280.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Pal.cell)
        ) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = IosType.BodySemibold, color = Pal.label)
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = IosType.Callout.copy(color = Pal.label),
                    cursorBrush = SolidColor(Pal.tint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(Pal.groupedBg)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(Pal.separator))
            Row(Modifier.fillMaxWidth().height(44.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    Text("Huỷ", style = IosType.Body, color = Pal.tint)
                }
                Box(Modifier.width(0.5.dp).fillMaxHeight().background(Pal.separator))
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(enabled = text.isNotBlank()) {
                        onSubmit(text.trim())
                        onDismiss()
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Lưu", style = IosType.BodySemibold, color = if (text.isNotBlank()) Pal.tint else Pal.tertiaryLabel)
                }
            }
        }
    }
}

/**
 * Mã QR của một phòng ban theo vai trò: người quét vào thẳng kênh đó với đúng vai trò.
 * [channel] = null thì cho chọn phòng ban ngay trên màn này.
 */
@Composable
fun MyQrCodeScreen(
    onBack: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    event: Event = Event(id = "default", name = "Sự kiện", pinCode = "240826", channels = emptyList(), members = emptyList()),
    channel: Channel? = null
) {
    val platformUi = LocalPlatformUi.current
    // Chỉ chủ sự kiện được tạo mã QR (mã QR quyết định cấp và phòng ban của người quét)
    if (!AppStartPrefs.isOrganizer()) {
        LaunchedEffect(Unit) {
            AppToast.show("Chỉ chủ sự kiện được tạo mã QR vào kênh.")
            onBack()
        }
        return
    }

    val roleOptions = listOf(TeamRole.TRUONG_BAN, TeamRole.TRUONG_NHOM, TeamRole.THANH_VIEN)
    val groups = event.channels.filter { it.id != TeamChannels.COMMAND_ID }
        .ifEmpty { listOf(Channel(id = TeamChannels.GENERAL_ID, name = TeamChannels.GENERAL_NAME)) }
    var roleIndex by rememberSaveable { mutableStateOf(2) }
    val role = roleOptions[roleIndex]
    var selectedChannelId by rememberSaveable { mutableStateOf(channel?.id ?: groups.first().id) }
    val group = groups.firstOrNull { it.id == selectedChannelId } ?: groups.first()

    val pin = AppStartPrefs.getEventPin().ifBlank { event.pinCode }
    // Ký vai trò bằng mã quản trị: người quét mới được máy chủ công nhận đúng vai trò này
    val qrContent = ChannelQrLink.build(
        pin = pin, eventName = event.name, channelId = group.id, channelName = group.name, role = role,
        adminCode = com.example.damthoai.data.AppStartPrefs.getAdminCode(pin)
    )
    val targetSeat = seatFor(role, group.id, group.name)
    val targetName = TeamChannels.channelsOf(targetSeat).joinToString(" + ") { TeamChannels.channelName(it, targetSeat.groupName) }
    val share = { platformUi.shareText(qrContent, "Chia sẻ mã QR kênh") }

    Column(
        modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        IosNavBar(
            title = if (channel != null) group.name else "Mã QR vào kênh",
            onBack = onBack,
            trailingText = "Chia sẻ",
            onTrailing = share
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(4.dp))
            IosSegmented(
                options = roleOptions.map { it.title },
                selected = roleIndex,
                onSelect = { roleIndex = it }
            )
            if (channel == null && role != TeamRole.TRUONG_BAN) {
                IosSectionHeader("Phòng ban")
                IosGroup {
                    groups.forEachIndexed { index, option ->
                        IosRow(
                            title = option.name,
                            leading = { ChannelBadge(option.name, channelColor(option.id)) },
                            trailing = { if (option.id == group.id) Text("✓", style = IosType.BodySemibold, color = Pal.tint) },
                            showDivider = index < groups.lastIndex,
                            onClick = { selectedChannelId = option.id }
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(16.dp)
            ) {
                QrCodeImage(content = qrContent, size = 220.dp, contentDescription = "Mã QR ${role.title} $targetName")
            }
            Spacer(Modifier.height(14.dp))
            Text(targetName, style = IosType.BodySemibold, color = Pal.label, textAlign = TextAlign.Center)
            Text("${role.title} · Mã ${formatPin(pin)}", style = IosType.Subhead, color = Pal.secondaryLabel)
            Spacer(Modifier.height(10.dp))
            Text(
                "Người quét mã này vào thẳng kênh $targetName với vai trò ${role.title}.",
                style = IosType.Footnote,
                color = Pal.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 40.dp)
            )
            Spacer(Modifier.height(16.dp))
        }
        IosButton("Chia sẻ mã QR", onClick = share)
    }
}

/** Màn báo kết thúc kiểu iOS: biểu tượng tròn, tiêu đề, mô tả, nút về màn chính. */
@Composable
private fun EndStateScreen(
    icon: DrawableResource,
    iconColor: Color,
    title: String,
    message: String,
    onReturn: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(iconColor), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(title, style = IosType.Title2, color = Pal.label, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(message, style = IosType.Callout, color = Pal.secondaryLabel, textAlign = TextAlign.Center)
        }
        IosButton("Về màn hình chính", onClick = onReturn)
    }
}

@Composable
fun EventEndedScreen(onReturn: () -> Unit, modifier: Modifier = Modifier) {
    val name = remember { AppStartPrefs.getEventName() }
    EndStateScreen(
        icon = Res.drawable.ic_check,
        iconColor = Pal.green,
        title = "Sự kiện đã kết thúc",
        message = if (name.isNotBlank()) "Chủ sự kiện đã kết thúc “$name”. Cảm ơn bạn đã tham gia." else "Cảm ơn bạn đã tham gia.",
        onReturn = onReturn,
        modifier = modifier
    )
}

@Composable
fun RemovedFromEventScreen(onReturn: () -> Unit, modifier: Modifier = Modifier) {
    EndStateScreen(
        icon = Res.drawable.ic_del,
        iconColor = Pal.red,
        title = "Bạn đã bị xoá khỏi sự kiện",
        message = "Chủ sự kiện đã xoá bạn khỏi sự kiện này. Muốn vào lại, hãy xin mã QR mới.",
        onReturn = onReturn,
        modifier = modifier
    )
}

@Preview
@Composable
private fun ManageEventPreview() {
    DamThoaiTheme { ManageEventScreen({}, {}, {}, {}, {}) }
}
