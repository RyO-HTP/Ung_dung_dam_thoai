package com.example.damthoai.ui.join
import com.example.damthoai.ui.theme.AvatarInk
import com.example.damthoai.ui.theme.ChipInk


import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.damthoai.ui.components.rememberEndCursorState
import com.example.damthoai.ui.components.BackButton
import com.example.damthoai.ui.components.DamThoaiBackground
import com.example.damthoai.ui.components.outerGlow
import com.example.damthoai.ui.components.PrimaryButton
import com.example.damthoai.ui.theme.AccentCyan
import com.example.damthoai.ui.theme.DamType
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.BlueAvatarA
import com.example.damthoai.ui.theme.BlueAvatarB
import com.example.damthoai.ui.theme.GlassBg
import com.example.damthoai.ui.theme.GlassBorder
import com.example.damthoai.ui.theme.InputShape
import com.example.damthoai.ui.theme.cssGradient
import com.example.damthoai.ui.theme.TextPrimary
import com.example.damthoai.ui.theme.TextSecondary
import com.example.damthoai.ui.theme.PureWhite

@Composable
fun UserInfoScreen(
    onBack: () -> Unit,
    onEnterChannel: (displayName: String, roleTitle: String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Điền sẵn tên/chức vụ đã dùng lần trước
    var displayName by remember { mutableStateOf(com.example.damthoai.data.AppStartPrefs.getDisplayName()) }
    var roleTitle by remember { mutableStateOf(com.example.damthoai.data.AppStartPrefs.getRoleTitle()) }
    // Cấp và phòng ban do chủ sự kiện đặt trong mã QR: chỉ hiển thị, không tự chọn
    val seat by com.example.damthoai.service.DamThoaiCallManager.getInstance().seat
        .collectAsState()
    var nameFocused by remember { mutableStateOf(true) }

    val pal = com.example.damthoai.ui.theme.Pal
    Column(
        modifier
            .fillMaxSize()
            .background(pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        com.example.damthoai.ui.components.IosNavBar(title = "Thông tin của bạn", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            com.example.damthoai.ui.components.IosSectionHeader("Hiển thị với mọi người")
            com.example.damthoai.ui.components.IosGroup {
                com.example.damthoai.ui.components.IosTextFieldRow(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = "Tên hiển thị",
                    placeholder = "Nhập tên của bạn",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    autoFocus = displayName.isBlank()
                )
                com.example.damthoai.ui.components.IosTextFieldRow(
                    value = roleTitle,
                    onValueChange = { roleTitle = it },
                    label = "Chức vụ",
                    placeholder = "Ví dụ: Kỹ thuật âm thanh",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    showDivider = false
                )
            }
            com.example.damthoai.ui.components.IosSectionHeader("Theo mã QR")
            val channelIds = com.example.damthoai.data.TeamChannels.channelsOf(seat)
            val channelNames = channelIds.joinToString(" + ") { com.example.damthoai.data.TeamChannels.channelName(it, seat.groupName) }
            val mainChannel = channelIds.lastOrNull() ?: seat.groupId
            com.example.damthoai.ui.components.IosGroup {
                com.example.damthoai.ui.components.IosRow(
                    title = seat.role.title,
                    subtitle = "Cấp",
                    leading = {
                        com.example.damthoai.ui.components.ChannelBadge(
                            com.example.damthoai.data.TeamChannels.channelName(mainChannel, seat.groupName),
                            com.example.damthoai.ui.theme.channelColor(mainChannel)
                        )
                    }
                )
                com.example.damthoai.ui.components.IosRow(title = channelNames, subtitle = "Kênh", showDivider = false)
            }
            com.example.damthoai.ui.components.IosSectionFooter("Cấp và kênh do chủ sự kiện đặt, chỉ chủ sự kiện thay đổi được.")
        }
        com.example.damthoai.ui.components.IosButton(
            text = "Vào kênh",
            onClick = { onEnterChannel(displayName.trim(), roleTitle.trim()) },
            enabled = displayName.isNotBlank()
        )
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    focused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    keyboardOptions: KeyboardOptions,
    placeholder: String = ""
) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = TextSecondary, style = DamType.Muted.copy(fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.fillMaxWidth()
                .height(52.dp)
                .then(
                    if (focused) {
                        Modifier.outerGlow(
                            color = AccentCyan,
                            corner = 18.dp,
                            spread = 14.dp,
                            maxAlpha = 0.18f
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(InputShape)
                .background(GlassBg)
                .border(if (focused) 1.5.dp else 1.dp, if (focused) AccentCyan else GlassBorder, InputShape)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            var textFieldValue by rememberEndCursorState(value)
            BasicTextField(
                value = textFieldValue,
                onValueChange = { newValue ->
                    textFieldValue = newValue
                    if (newValue.text != value) {
                        onValueChange(newValue.text)
                    }
                },
                modifier = Modifier.fillMaxWidth().onFocusChanged { onFocusChanged(it.isFocused) },
                singleLine = true,
                textStyle = DamType.Body16SemiBold.copy(color = TextPrimary),
                cursorBrush = Brush.horizontalGradient(listOf(AccentCyan, AccentCyan)),
                keyboardOptions = keyboardOptions,
                decorationBox = { innerTextField ->
                    Box {
                        if (value.isEmpty()) {
                            Text(placeholder, color = com.example.damthoai.ui.theme.TextPlaceholder, style = DamType.Body16SemiBold)
                        }
                        innerTextField()
                    }
                }
            )
        }
    }
}

@Composable
private fun LevelOption(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(40.dp)
            .clip(CircleShape)
            .background(if (selected) PureWhite else GlassBg)
            .border(1.dp, if (selected) PureWhite else GlassBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (selected) ChipInk else TextPrimary,
            style = DamType.Chip,
            textAlign = TextAlign.Center
        )
    }
}

@Preview
@Composable
private fun UserInfoScreenPreview() {
    DamThoaiTheme { UserInfoScreen(onBack = {}, onEnterChannel = { _, _ -> }) }
}
