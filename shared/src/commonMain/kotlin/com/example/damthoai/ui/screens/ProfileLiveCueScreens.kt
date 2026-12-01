package com.example.damthoai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.data.LiveCue
import com.example.damthoai.data.TeamChannels
import com.example.damthoai.service.DamThoaiCallManager
import com.example.damthoai.ui.components.IosGroup
import com.example.damthoai.ui.components.IosNavBar
import com.example.damthoai.ui.components.IosRow
import com.example.damthoai.ui.components.IosSectionFooter
import com.example.damthoai.ui.components.IosSectionHeader
import com.example.damthoai.ui.components.IosTextFieldRow
import com.example.damthoai.ui.components.IosType
import com.example.damthoai.ui.components.LiveCueCard
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.Pal
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Soạn Live Cue: "Huỷ · Live Cue · Gửi", ô nội dung, xem trước. */
@Composable
fun LiveCueDraftScreen(
    onBack: () -> Unit,
    onSendCue: (LiveCue) -> Unit,
    modifier: Modifier = Modifier,
    initialCue: LiveCue = LiveCue()
) {
    var message by remember { mutableStateOf(initialCue.message) }
    val previewCue = remember(message) { initialCue.copy(message = message) }

    Column(
        modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        IosNavBar(
            title = "Live Cue",
            leadingText = "Huỷ",
            onLeading = onBack,
            trailingText = "Gửi",
            trailingBold = true,
            trailingEnabled = message.isNotBlank(),
            onTrailing = { onSendCue(previewCue) }
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            IosSectionHeader("Nội dung")
            IosGroup {
                BasicTextField(
                    value = message,
                    onValueChange = { message = it },
                    textStyle = IosType.Body.copy(color = Pal.label),
                    cursorBrush = SolidColor(Pal.tint),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp).padding(16.dp),
                    decorationBox = { inner ->
                        if (message.isEmpty()) {
                            Text("Ví dụ: Tiết mục tiếp theo: Múa lân. Chuẩn bị đèn follow.", style = IosType.Body, color = Pal.tertiaryLabel)
                        }
                        inner()
                    }
                )
            }
            IosSectionHeader("Gửi tới")
            IosGroup {
                IosRow(
                    title = "Cả sự kiện",
                    trailing = { Text("✓", style = IosType.BodySemibold, color = Pal.tint) },
                    showDivider = false
                )
            }
            IosSectionFooter("Hiện trên màn Kênh của mọi người trong sự kiện.")
            if (message.isNotBlank()) {
                IosSectionHeader("Xem trước")
                LiveCueCard(cue = previewCue, timeLabel = "vừa xong", modifier = Modifier.padding(horizontal = 16.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Hồ sơ: mở ra đã có tên / chức vụ hiện tại; Lưu gửi lên máy chủ để mọi người thấy ngay. */
@Composable
fun UserProfileScreen(
    onBack: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initialName = remember { AppStartPrefs.getDisplayName() }
    val initialRole = remember { AppStartPrefs.getRoleTitle() }
    var displayName by remember { mutableStateOf(initialName) }
    var role by remember { mutableStateOf(initialRole) }
    val changed = displayName.trim() != initialName || role.trim() != initialRole

    Column(
        modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        IosNavBar(
            title = "Hồ sơ",
            onBack = onBack,
            backLabel = "Cài đặt",
            trailingText = "Lưu",
            trailingBold = true,
            trailingEnabled = changed && displayName.isNotBlank(),
            onTrailing = {
                DamThoaiCallManager.getInstance().updateProfile(displayName.trim(), role.trim())
                onSave()
            }
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(16.dp))
            IosGroup {
                IosTextFieldRow(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = "Tên hiển thị",
                    placeholder = "Nhập tên của bạn",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
                IosTextFieldRow(
                    value = role,
                    onValueChange = { role = it },
                    label = "Chức vụ",
                    placeholder = "Ví dụ: Kỹ thuật âm thanh",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    showDivider = false
                )
            }
            IosSectionFooter("Lưu xong, tên mới hiện ngay trong danh sách thành viên của mọi người.")

            val isOrganizer = AppStartPrefs.isOrganizer()
            val seat = AppStartPrefs.getSeat()
            IosSectionHeader("Cấp của bạn")
            IosGroup {
                IosRow(
                    title = if (isOrganizer) "Cấp 1 · Chủ sự kiện" else seat.role.levelLabel,
                    value = if (isOrganizer) null else TeamChannels.channelName(seat.groupId, seat.groupName),
                    showDivider = false
                )
            }
            IosSectionFooter(
                if (isOrganizer) "Bạn đặt cấp và phòng ban cho mọi người bằng mã QR, và sửa lại trong tab Thành viên."
                else "Cấp và phòng ban theo mã QR. Chỉ chủ sự kiện được thay đổi."
            )
        }
    }
}

@Preview
@Composable
private fun LiveCueDraftScreenPreview() {
    DamThoaiTheme { LiveCueDraftScreen({}, {}) }
}

@Preview
@Composable
private fun UserProfileScreenPreview() {
    DamThoaiTheme { UserProfileScreen({}, {}) }
}
