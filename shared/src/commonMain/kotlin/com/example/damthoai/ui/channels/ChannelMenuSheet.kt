package com.example.damthoai.ui.channels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.damthoai.data.Channel
import com.example.damthoai.ui.components.AvatarCircle
import com.example.damthoai.ui.components.ChannelBadge
import com.example.damthoai.ui.components.IosGroup
import com.example.damthoai.ui.components.IosRow
import com.example.damthoai.ui.components.IosSectionHeader
import com.example.damthoai.ui.components.IosType
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.Pal
import com.example.damthoai.ui.theme.Scrim
import com.example.damthoai.ui.theme.channelColor
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Menu khi nhấn giữ một kênh: tắt tiếng, âm lượng, ai đang trong kênh, rời kênh. */
@Composable
fun ChannelMenuSheet(
    channelItem: ChannelItemUiState,
    onDismiss: () -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onLeaveChannel: () -> Unit,
    modifier: Modifier = Modifier,
    onVolumeChange: (Float) -> Unit = {}
) {
    val color = channelColor(channelItem.channel.id)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Scrim)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .background(Pal.groupedBg)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 16.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(Pal.tertiaryLabel)
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                ChannelBadge(channelItem.channel.name, color, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(channelItem.channel.name, style = IosType.BodySemibold, color = Pal.label)
                    Text("${channelItem.members.size} người trong kênh", style = IosType.Footnote, color = Pal.secondaryLabel)
                }
            }
            Spacer(Modifier.height(14.dp))

            IosGroup {
                IosRow(
                    title = "Tắt tiếng kênh này",
                    trailing = {
                        Switch(
                            checked = channelItem.isMuted,
                            onCheckedChange = onToggleMute,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Pal.green,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Pal.fill,
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Âm lượng", style = IosType.Body, color = Pal.label, modifier = Modifier.weight(1f))
                        Text(
                            if (channelItem.isMuted) "Tắt" else "${(channelItem.volume * 100).toInt()}%",
                            style = IosType.Body,
                            color = Pal.secondaryLabel
                        )
                    }
                    Slider(
                        value = if (channelItem.isMuted) 0f else channelItem.volume,
                        onValueChange = onVolumeChange,
                        enabled = !channelItem.isMuted,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Pal.tint,
                            inactiveTrackColor = Pal.fill,
                            disabledThumbColor = Pal.fill,
                            disabledActiveTrackColor = Pal.fill,
                            disabledInactiveTrackColor = Pal.fill,
                        )
                    )
                }
            }

            IosSectionHeader("Thành viên trong kênh · ${channelItem.members.size}")
            IosGroup(Modifier.heightIn(max = 240.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (channelItem.members.isEmpty()) {
                        IosRow(title = "Chưa có ai online trong kênh", titleColor = Pal.secondaryLabel, showDivider = false)
                    }
                    channelItem.members.forEachIndexed { index, member ->
                        IosRow(
                            title = member.displayName + if (member.isMe) " (bạn)" else "",
                            subtitle = listOf(member.teamRoleTitle, member.roleTitle).filter { it.isNotBlank() }.joinToString(" · "),
                            leading = { AvatarCircle(member.displayName, 32.dp) },
                            value = if (member.isTalking) "Đang nói" else null,
                            showDivider = index < channelItem.members.lastIndex
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            IosGroup {
                IosRow(
                    title = "Rời kênh",
                    titleColor = Pal.red,
                    subtitle = "Muốn vào lại phải quét QR hoặc nhập mã",
                    showDivider = false,
                    onClick = onLeaveChannel
                )
            }
        }
    }
}

@Preview
@Composable
private fun ChannelMenuSheetPreview() {
    DamThoaiTheme {
        ChannelMenuSheet(
            channelItem = ChannelItemUiState(channel = Channel(id = "ch_01", name = "Ban chỉ huy", isDefault = true)),
            onDismiss = {},
            onToggleMute = {},
            onLeaveChannel = {}
        )
    }
}
