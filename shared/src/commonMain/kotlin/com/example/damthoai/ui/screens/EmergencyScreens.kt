package com.example.damthoai.ui.screens

import org.jetbrains.compose.resources.DrawableResource
import com.example.damthoai.platform.monotonicMillis
import com.example.damthoai.ui.components.AppToast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.damthoai.resources.*
import com.example.damthoai.data.Member
import com.example.damthoai.data.MemberLevel
import com.example.damthoai.hardware.PttController
import com.example.damthoai.hardware.PttSource
import com.example.damthoai.hardware.emergency.EmergencyAlert
import com.example.damthoai.hardware.emergency.EmergencyAlertManager
import com.example.damthoai.ui.components.AvatarCircle
import com.example.damthoai.ui.components.BackButton
import com.example.damthoai.ui.components.BgVariant
import com.example.damthoai.ui.components.DamThoaiBackground
import com.example.damthoai.ui.components.DangerButton
import com.example.damthoai.ui.components.GlassCard
import com.example.damthoai.ui.components.SecondaryButton
import com.example.damthoai.ui.components.SectionLabel
import com.example.damthoai.ui.theme.AccentRed
import com.example.damthoai.ui.theme.ButtonShape
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.DamType
import com.example.damthoai.ui.theme.DangerBrush
import com.example.damthoai.ui.theme.DangerEnd
import com.example.damthoai.ui.theme.DangerShadow
import com.example.damthoai.ui.theme.DangerStart
import com.example.damthoai.ui.theme.DangerText
import com.example.damthoai.ui.theme.DisabledButtonEnd
import com.example.damthoai.ui.theme.DisabledButtonStart
import com.example.damthoai.ui.theme.GlassBg
import com.example.damthoai.ui.theme.GlassBorder
import com.example.damthoai.ui.theme.TagRedBg
import com.example.damthoai.ui.theme.TagRedText
import com.example.damthoai.ui.theme.TextPrimary
import com.example.damthoai.ui.theme.TextSecondary
import com.example.damthoai.ui.theme.Transparent
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withTimeoutOrNull

data class EmergencyCallParticipant(
    val member: Member,
    val status: String,
    val isSpeaking: Boolean = false
)

@Composable
fun EmergencyCallSelectScreen(
    onBack: () -> Unit,
    onCall: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    recipients: List<Member> = emptyList()
) {
    var selectedIds by rememberSaveable(
        stateSaver = listSaver<Set<String>, String>(
            save = { it.toList() },
            restore = { it.toSet() }
        )
    ) {
        mutableStateOf(setOf(recipients.firstOrNull()?.id.orEmpty()))
    }

    EmergencyCallSelectContent(
        recipients = recipients,
        selectedIds = selectedIds,
        onSelectedIdsChange = { selectedIds = it },
        onBack = onBack,
        onCall = onCall,
        onShortHold = {
            AppToast.show("Giữ 2 giây để gọi")
        },
        modifier = modifier
    )
}

private val White = androidx.compose.ui.graphics.Color.White

@Composable
private fun EmergencyCallSelectContent(
    recipients: List<Member>,
    selectedIds: Set<String>,
    onSelectedIdsChange: (Set<String>) -> Unit,
    onBack: () -> Unit,
    onCall: (Set<String>) -> Unit,
    onShortHold: () -> Unit,
    modifier: Modifier = Modifier,
    previewProgress: Float? = null
) {
    val pal = com.example.damthoai.ui.theme.Pal
    val quickTargets = listOf(
        "Chủ sự kiện" to recipients.filter { it.level == MemberLevel.LEVEL_1 }.map { it.id }.toSet(),
        "Toàn sự kiện" to recipients.map { it.id }.toSet()
    ).filter { it.second.isNotEmpty() }

    Column(
        modifier
            .fillMaxSize()
            .background(pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        com.example.damthoai.ui.components.IosNavBar(title = "Gọi khẩn cấp", leadingText = "Huỷ", onLeading = onBack)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (quickTargets.isNotEmpty()) {
                com.example.damthoai.ui.components.IosSectionHeader("Gửi nhanh")
                com.example.damthoai.ui.components.IosGroup {
                    quickTargets.forEachIndexed { index, (target, ids) ->
                        com.example.damthoai.ui.components.IosRow(
                            title = target,
                            subtitle = "${ids.size} người",
                            trailing = { SelectMark(selected = selectedIds == ids) },
                            showDivider = index < quickTargets.lastIndex,
                            onClick = { onSelectedIdsChange(ids) }
                        )
                    }
                }
            }
            com.example.damthoai.ui.components.IosSectionHeader("Hoặc chọn người")
            com.example.damthoai.ui.components.IosGroup {
                recipients.forEachIndexed { index, member ->
                    com.example.damthoai.ui.components.IosRow(
                        title = member.name,
                        subtitle = "${member.roleTitle} · Cấp ${member.level.code}",
                        leading = { AvatarCircle(nameOrInitials = member.name, size = 36.dp) },
                        trailing = { SelectMark(selected = member.id in selectedIds) },
                        showDivider = index < recipients.lastIndex,
                        onClick = {
                            onSelectedIdsChange(if (member.id in selectedIds) selectedIds - member.id else selectedIds + member.id)
                        }
                    )
                }
            }
            com.example.damthoai.ui.components.IosSectionFooter(
                "Máy người nhận sẽ rung, nháy đèn rồi hai bên nói chuyện qua lại ngay trong app. Các kênh khác tự hạ âm."
            )
            Spacer(Modifier.height(16.dp))
        }
        Box(Modifier.padding(horizontal = 16.dp)) {
            HoldToCallButton(
                selectedIds = selectedIds,
                onCall = onCall,
                onShortHold = onShortHold,
                previewProgress = previewProgress
            )
        }
    }
}

/** Dấu chọn kiểu iOS: vòng tròn rỗng, chọn thì tô đỏ có dấu ✓. */
@Composable
private fun SelectMark(selected: Boolean) {
    val pal = com.example.damthoai.ui.theme.Pal
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) pal.red else Transparent)
            .border(1.5.dp, if (selected) pal.red else pal.tertiaryLabel, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                painter = painterResource(Res.drawable.ic_check),
                contentDescription = "Đã chọn",
                tint = White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun HoldToCallButton(
    selectedIds: Set<String>,
    onCall: (Set<String>) -> Unit,
    onShortHold: () -> Unit,
    previewProgress: Float? = null
) {
    val pal = com.example.damthoai.ui.theme.Pal
    val enabled = selectedIds.isNotEmpty()
    var isHolding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val currentSelectedIds by rememberUpdatedState(selectedIds)
    val currentOnCall by rememberUpdatedState(onCall)
    val currentOnShortHold by rememberUpdatedState(onShortHold)
    val haptic = LocalHapticFeedback.current
    val displayedProgress = (previewProgress ?: progress).coerceIn(0f, 1f)

    LaunchedEffect(isHolding) {
        if (!isHolding) {
            progress = 0f
            return@LaunchedEffect
        }
        val startNanos = withFrameNanos { it }
        while (isHolding && progress < 1f) {
            val elapsedNanos = withFrameNanos { it } - startNanos
            progress = (elapsedNanos / 2_000_000_000f).coerceIn(0f, 1f)
        }
        if (isHolding && progress >= 1f) progress = 1f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .then(
                if (previewProgress == null && enabled) {
                    Modifier.pointerInput(enabled) {
                        detectTapGestures(
                            onPress = {
                                isHolding = true
                                try {
                                    val holdStartedAt = monotonicMillis()
                                    val releasedBeforeTimeout = withTimeoutOrNull(2_000L) { tryAwaitRelease() }
                                    val heldDuration = monotonicMillis() - holdStartedAt
                                    when {
                                        releasedBeforeTimeout == null ||
                                            (releasedBeforeTimeout == true && heldDuration >= 2_000L) -> {
                                            progress = 1f
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentOnCall(currentSelectedIds)
                                        }
                                        releasedBeforeTimeout == true -> currentOnShortHold()
                                    }
                                } finally {
                                    isHolding = false
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) pal.red else pal.fill),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(displayedProgress)
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.18f))
        )
        Row(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_alert),
                contentDescription = null,
                tint = if (enabled) White else pal.secondaryLabel,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (enabled) "Giữ 2 giây để gọi" else "Chọn người nhận",
                color = if (enabled) White else pal.secondaryLabel,
                style = DamType.Button,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun EmergencyAlertIncomingScreen(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
    alertFlow: StateFlow<EmergencyAlert?> = EmergencyAlertManager.currentAlert,
    isVibratingFlow: StateFlow<Boolean> = EmergencyAlertManager.isVibrating,
    isFlashingFlow: StateFlow<Boolean> = EmergencyAlertManager.isFlashing
) {
    val alert by alertFlow.collectAsState()
    val isVibrating by isVibratingFlow.collectAsState()
    val isFlashing by isFlashingFlow.collectAsState()
    val pal = com.example.damthoai.ui.theme.Pal

    Column(
        modifier
            .fillMaxSize()
            .background(pal.red)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 18.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "CẢNH BÁO KHẨN CẤP",
            color = White.copy(alpha = 0.85f),
            style = com.example.damthoai.ui.components.IosType.CaptionBold
        )
        Spacer(Modifier.weight(1f))
        EmergencyAlertOrb()
        Spacer(Modifier.height(32.dp))
        Text(
            text = alert?.let { "${it.fromName} gọi khẩn cấp" }.orEmpty(),
            color = White,
            style = com.example.damthoai.ui.components.IosType.LargeTitle,
            textAlign = TextAlign.Center
        )
        Text(
            text = alert?.let { "${it.fromRole} · ${if (it.isDirectCall) "gọi riêng bạn" else "gọi toàn kênh"}" }.orEmpty(),
            color = White.copy(alpha = 0.85f),
            style = com.example.damthoai.ui.components.IosType.Body,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AlertStatusChip(iconRes = Res.drawable.ic_zap, text = "Đang rung", active = isVibrating)
            AlertStatusChip(iconRes = Res.drawable.ic_light, text = "Đèn đang nháy", active = isFlashing)
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(White)
                .clickable(onClick = onAccept),
            contentAlignment = Alignment.Center
        ) {
            Text("Trả lời", color = pal.red, style = DamType.Button)
        }
        Text(
            "Để sau",
            color = White,
            style = com.example.damthoai.ui.components.IosType.Body,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onDecline)
                .padding(vertical = 16.dp)
        )
    }
}

@Composable
private fun EmergencyAlertOrb() {
    val transition = rememberInfiniteTransition(label = "emergency_alert_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 950), repeatMode = RepeatMode.Reverse),
        label = "emergency_alert_scale"
    )
    val red = com.example.damthoai.ui.theme.Pal.red
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(200.dp)
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .background(White.copy(alpha = 0.14f), CircleShape)
        )
        Box(Modifier.size(150.dp).background(White.copy(alpha = 0.22f), CircleShape))
        Box(
            Modifier.size(108.dp).clip(CircleShape).background(White),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_alert),
                contentDescription = "Cảnh báo khẩn cấp",
                tint = red,
                modifier = Modifier.size(52.dp)
            )
        }
    }
}

@Composable
private fun AlertStatusChip(
    iconRes: DrawableResource,
    text: String,
    active: Boolean
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(White.copy(alpha = 0.18f))
            .alpha(if (active) 1f else 0.45f)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painter = painterResource(iconRes), contentDescription = null, tint = White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(text = text, color = White, style = com.example.damthoai.ui.components.IosType.Footnote)
    }
}

@Composable
fun EmergencyActiveCallScreen(
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier,
    caller: EmergencyAlert? = null,
    activeParticipants: List<EmergencyCallParticipant> = emptyList()
) {
    val displayParticipants = caller?.let { alert ->
        val callerTemplate = activeParticipants.firstOrNull()
        val callerParticipant = callerTemplate?.copy(
            member = callerTemplate.member.copy(name = alert.fromName, roleTitle = alert.fromRole),
            status = "${alert.fromRole} · đang nói",
            isSpeaking = true
        )
        listOfNotNull(callerParticipant) + activeParticipants.filterNot { it.member.name == alert.fromName }
    } ?: activeParticipants
    val isTalking by PttController.isPttActive.collectAsState()
    val windowInfo = LocalWindowInfo.current
    val latestOnEndCall by rememberUpdatedState(onEndCall)
    val finishCall = {
        PttController.forceReleasePtt()
        latestOnEndCall()
    }

    // Mất tiêu điểm cửa sổ (thông báo, cuộc gọi khác...) thì nhả mic để tránh kẹt mic mở
    LaunchedEffect(windowInfo) {
        snapshotFlow { windowInfo.isWindowFocused }.collect { hasFocus ->
            if (!hasFocus) PttController.forceReleasePtt()
        }
    }
    DisposableEffect(Unit) {
        onDispose { PttController.forceReleasePtt() }
    }

    EmergencyActiveCallContent(
        participants = displayParticipants,
        isTalking = isTalking,
        onEndCall = finishCall,
        modifier = modifier
    )
}

@Composable
private fun EmergencyActiveCallContent(
    participants: List<EmergencyCallParticipant>,
    isTalking: Boolean,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = com.example.damthoai.ui.theme.Pal
    Column(
        modifier
            .fillMaxSize()
            .background(pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        com.example.damthoai.ui.components.IosNavBar(title = "Kênh khẩn", trailingText = "Kết thúc", onTrailing = onEndCall)
        Text(
            "● Các kênh khác đã hạ âm",
            color = pal.red,
            style = com.example.damthoai.ui.components.IosType.Footnote,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            com.example.damthoai.ui.components.IosSectionHeader("Trong cuộc gọi · ${participants.size}")
            com.example.damthoai.ui.components.IosGroup {
                participants.forEachIndexed { index, participant ->
                    EmergencyParticipantRow(
                        participant = participant,
                        isUserTalking = isTalking,
                        showDivider = index < participants.lastIndex
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            EmergencyPttButton(isTalking = isTalking)
        }
        Text(
            if (isTalking) "Đang nói…" else "Giữ để nói",
            color = if (isTalking) pal.red else pal.secondaryLabel,
            style = com.example.damthoai.ui.components.IosType.Footnote,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EmergencyParticipantRow(
    participant: EmergencyCallParticipant,
    isUserTalking: Boolean,
    showDivider: Boolean
) {
    val pal = com.example.damthoai.ui.theme.Pal
    val isMe = participant.member.name == "Minh Hậu"
    val isSpeaking = participant.isSpeaking || (isMe && isUserTalking)
    com.example.damthoai.ui.components.IosRow(
        title = if (isMe) "${participant.member.name} (bạn)" else participant.member.name,
        subtitle = if (isMe && isUserTalking) "đang nói" else participant.status,
        subtitleColor = if (isSpeaking) pal.red else pal.secondaryLabel,
        leading = { AvatarCircle(nameOrInitials = participant.member.name, size = 36.dp) },
        trailing = { if (isSpeaking) SpeakingWaveform() },
        showDivider = showDivider
    )
}

@Composable
private fun SpeakingWaveform() {
    val waveColor = com.example.damthoai.ui.theme.Pal.red
    Canvas(Modifier.size(width = 26.dp, height = 24.dp)) {
        val centerY = size.height / 2f
        val heights = listOf(7f, 14f, 20f, 13f, 8f)
        val gap = 5.dp.toPx()
        val strokeWidth = 2.dp.toPx()
        heights.forEachIndexed { index, height ->
            val x = index * gap + strokeWidth
            drawLine(
                color = waveColor,
                start = Offset(x, centerY - height.dp.toPx() / 2f),
                end = Offset(x, centerY + height.dp.toPx() / 2f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun EmergencyPttButton(isTalking: Boolean) {
    val red = com.example.damthoai.ui.theme.Pal.red
    Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
        if (isTalking) {
            Box(Modifier.size(170.dp).background(red.copy(alpha = 0.18f), CircleShape))
        }
        Column(
            modifier = Modifier
                .size(130.dp)
                .graphicsLayer {
                    val scale = if (isTalking) 0.96f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(red)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            PttController.onKeyPressed(PttSource.SCREEN_BUTTON)
                            try {
                                tryAwaitRelease()
                            } finally {
                                PttController.onKeyReleased(PttSource.SCREEN_BUTTON)
                            }
                        }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_mic),
                contentDescription = "Giữ để nói",
                tint = White,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}