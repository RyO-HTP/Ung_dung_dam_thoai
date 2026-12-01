package com.example.damthoai.ui.channels

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.data.LiveCue
import com.example.damthoai.data.TeamRole
import com.example.damthoai.hardware.PttController
import com.example.damthoai.hardware.PttSource
import com.example.damthoai.resources.Res
import com.example.damthoai.resources.ic_alert
import com.example.damthoai.resources.ic_lock
import com.example.damthoai.resources.ic_plus
import com.example.damthoai.service.DamThoaiCallManager
import com.example.damthoai.service.FloorStatus
import com.example.damthoai.ui.components.ChannelBadge
import com.example.damthoai.ui.components.IosGroup
import com.example.damthoai.ui.components.IosLargeTitle
import com.example.damthoai.ui.components.IosRow
import com.example.damthoai.ui.components.IosSectionFooter
import com.example.damthoai.ui.components.IosType
import com.example.damthoai.ui.components.LiveCueCard
import com.example.damthoai.ui.components.ServerStatusBanner
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.Pal
import com.example.damthoai.ui.theme.channelColor
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * Màn Kênh (tab đầu): danh sách kênh theo phòng ban, chạm để chọn kênh phát,
 * nhấn giữ để tắt tiếng / chỉnh âm lượng / xem thành viên. Nút "Giữ để nói" ở đáy
 * mang màu của kênh đang phát.
 */
@Composable
fun ChannelListScreen(
    onNavigateToActiveCall: () -> Unit,
    onNavigateToAddChannel: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChannelViewModel = viewModel { ChannelViewModel() },
    onNavigateToPocketMode: () -> Unit = {},
    onNavigateToEmergency: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val callManager = remember { DamThoaiCallManager.getInstance() }
    val onlineMembers by callManager.onlineMembers.collectAsState()
    val floorStatus by callManager.floorStatus.collectAsState()

    LaunchedEffect(Unit) { viewModel.refreshEventName() }

    var dismissedCue by rememberSaveable { mutableStateOf<String?>(null) }
    val cueText = uiState.channels.firstNotNullOfOrNull { it.channel.liveCueMessage?.takeIf(String::isNotBlank) }

    val talkItem = uiState.channels.firstOrNull { it.channel.id == uiState.activeMicChannelId }
        ?: uiState.channels.firstOrNull()

    Box(modifier.fillMaxSize().background(Pal.groupedBg)) {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
            ) {
                IosLargeTitle(
                    title = "Kênh",
                    subtitle = {
                        Text(
                            buildAnnotatedString {
                                append(uiState.eventName)
                                append(" · ")
                                withStyle(SpanStyle(color = Pal.green)) { append("${onlineMembers.size} online") }
                            },
                            style = IosType.Footnote,
                            color = Pal.secondaryLabel
                        )
                    },
                    trailing = {
                        NavIconButton(Res.drawable.ic_lock, "Chế độ bỏ túi", Pal.tint, onNavigateToPocketMode)
                        if (AppStartPrefs.isOrganizer()) {
                            NavIconButton(Res.drawable.ic_alert, "Gọi khẩn cấp", Pal.red, onNavigateToEmergency)
                        }
                        NavIconButton(Res.drawable.ic_plus, "Vào thêm kênh", Pal.tint, onNavigateToAddChannel)
                    }
                )

                ServerStatusBanner(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

                if (cueText != null && cueText != dismissedCue) {
                    LiveCueCard(
                        cue = LiveCue(message = cueText),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        onDismiss = { dismissedCue = cueText }
                    )
                }

                Spacer(Modifier.height(6.dp))
                if (uiState.channels.isEmpty()) {
                    IosGroup {
                        IosRow(
                            title = "Chưa có kênh",
                            subtitle = "Quét mã QR của chủ sự kiện để vào kênh",
                            chevron = true,
                            showDivider = false,
                            onClick = onNavigateToAddChannel
                        )
                    }
                } else {
                    IosGroup {
                        uiState.channels.forEachIndexed { index, item ->
                            ChannelRow(
                                item = item,
                                isTalkChannel = item.channel.id == uiState.activeMicChannelId,
                                showDivider = index < uiState.channels.lastIndex,
                                onClick = { viewModel.selectMicChannel(item.channel.id) },
                                onLongClick = { viewModel.openChannelMenu(item) }
                            )
                        }
                    }
                    IosSectionFooter("Chạm một kênh để nói vào kênh đó. Nhấn giữ để tắt tiếng hoặc chỉnh âm lượng.")
                }
                Spacer(Modifier.height(24.dp))
            }

            if (talkItem != null) {
                PttDock(
                    channelName = talkItem.channel.name,
                    channelColor = channelColor(talkItem.channel.id),
                    floorStatus = floorStatus,
                    holderLabel = { holderId ->
                        val member = onlineMembers.firstOrNull { it.userId == holderId }
                        val name = member?.displayName?.takeIf { it.isNotBlank() } ?: "Người khác"
                        val role = member?.teamRole?.let { TeamRole.fromWire(it).title }
                        if (role != null) "$name ($role)" else name
                    }
                )
            }
        }

        uiState.roleChangedNotification?.let { notification ->
            RoleChangedBanner(
                visible = true,
                changedByName = notification.changedByName,
                newRoleTitle = notification.newRoleTitle,
                newLevelCode = notification.newLevelCode,
                onDismiss = viewModel::dismissRoleChangedBanner
            )
        }

        uiState.selectedMenuChannel?.let { selected ->
            ChannelMenuSheet(
                channelItem = selected,
                onDismiss = viewModel::closeChannelMenu,
                onToggleMute = { isMuted ->
                    viewModel.toggleMuteChannel(selected.channel.id, isMuted)
                    viewModel.closeChannelMenu()
                },
                onLeaveChannel = { viewModel.leaveChannel(selected.channel.id) },
                onVolumeChange = { viewModel.updateChannelVolume(selected.channel.id, it) }
            )
        }
    }
}

@Composable
private fun NavIconButton(icon: DrawableResource, description: String, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ChannelRow(
    item: ChannelItemUiState,
    isTalkChannel: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val color = channelColor(item.channel.id)
    val speaker = item.channel.currentSpeaker
    IosRow(
        title = item.channel.name,
        leading = { ChannelBadge(item.channel.name, color) },
        chevron = true,
        showDivider = showDivider,
        onClick = onClick,
        onLongClick = onLongClick,
        subtitleContent = {
            val people = "${item.channel.activeMembers} người"
            Text(
                buildAnnotatedString {
                    when {
                        !speaker.isNullOrBlank() -> withStyle(SpanStyle(color = color)) { append("● $speaker đang nói…") }
                        item.isMuted -> {
                            withStyle(SpanStyle(color = Pal.red)) { append("Tắt tiếng") }
                            append(" · $people")
                        }
                        isTalkChannel -> {
                            withStyle(SpanStyle(color = color)) { append("Đang phát") }
                            append(" · $people")
                        }
                        else -> append("Đang nghe · $people")
                    }
                },
                style = IosType.Footnote,
                color = Pal.secondaryLabel,
                maxLines = 1
            )
        }
    )
}

/**
 * Vùng nút nói ở đáy màn Kênh. Nút tròn mang màu kênh đang phát; xám khi người khác giữ lượt.
 * Lượt nói do máy chủ quyết định, nút chỉ báo bấm / nhả cho [PttController] (giống phím cứng, tai nghe).
 */
@Composable
private fun PttDock(
    channelName: String,
    channelColor: Color,
    floorStatus: FloorStatus,
    holderLabel: (String?) -> String
) {
    val talking = floorStatus is FloorStatus.Talking || floorStatus is FloorStatus.Requesting
    val busy = floorStatus is FloorStatus.Busy || floorStatus is FloorStatus.Cut

    var seconds by remember { mutableStateOf(0) }
    LaunchedEffect(talking) {
        seconds = 0
        while (talking) {
            delay(1000)
            seconds++
        }
    }

    val caption = when (floorStatus) {
        is FloorStatus.Talking, is FloorStatus.Requesting ->
            "● Đang phát · $channelName · ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
        is FloorStatus.Busy -> "${holderLabel(floorStatus.holderId)} đang nói"
        is FloorStatus.Cut -> "${holderLabel(floorStatus.byId)} đã chen ngang"
        FloorStatus.Idle -> "$channelName · Giữ để nói"
    }
    val buttonText = when {
        talking -> "Đang nói"
        busy -> "Kênh bận"
        else -> "Giữ để nói"
    }
    val buttonColor = if (busy) Pal.fill else channelColor
    val textColor = if (busy) Pal.secondaryLabel else Color.White

    val pulse = if (talking) {
        rememberInfiniteTransition(label = "ptt-pulse").animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
            label = "ptt-ring"
        ).value
    } else 1f

    val onPress by rememberUpdatedState { PttController.onKeyPressed(PttSource.SCREEN_BUTTON) }
    val onRelease by rememberUpdatedState { PttController.onKeyReleased(PttSource.SCREEN_BUTTON) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Pal.bar)
            .padding(top = 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Pal.separator))
        Spacer(Modifier.height(8.dp))
        Text(
            caption,
            style = IosType.Footnote,
            color = if (talking) channelColor else Pal.secondaryLabel,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            if (talking) {
                Box(
                    Modifier
                        .size(92.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(channelColor.copy(alpha = 0.22f))
                )
            }
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(buttonColor)
                    .semantics { contentDescription = "$buttonText, kênh $channelName" }
                    .pointerInput(Unit) {
                        // Luôn nhận cử chỉ kể cả khi bận: nếu gỡ giữa chừng, lần nhả bị mất và PTT kẹt
                        detectTapGestures(
                            onPress = {
                                onPress()
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    onRelease()
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    buttonText,
                    style = IosType.Footnote.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    color = textColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(70.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Preview
@Composable
private fun ChannelListScreenPreview() {
    DamThoaiTheme {
        ChannelListScreen(onNavigateToActiveCall = {}, onNavigateToAddChannel = {})
    }
}
