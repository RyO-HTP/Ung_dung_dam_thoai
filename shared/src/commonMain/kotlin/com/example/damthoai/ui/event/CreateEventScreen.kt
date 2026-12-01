package com.example.damthoai.ui.event

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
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
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.damthoai.resources.*
import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.ui.components.BackButton
import com.example.damthoai.ui.components.DamThoaiBackground
import com.example.damthoai.ui.components.GlassCard
import com.example.damthoai.ui.components.KitBottomSheet
import com.example.damthoai.ui.components.PrimaryButton
import com.example.damthoai.ui.components.SecondaryButton
import com.example.damthoai.ui.components.outerGlow
import com.example.damthoai.ui.theme.AccentAmber
import com.example.damthoai.ui.theme.AccentCyan
import com.example.damthoai.ui.theme.CueBorder
import com.example.damthoai.ui.theme.CueFill
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.DamType
import com.example.damthoai.ui.theme.GlassBg
import com.example.damthoai.ui.theme.GlassBorder
import com.example.damthoai.ui.theme.InputShape
import com.example.damthoai.ui.theme.TagCyanBg
import com.example.damthoai.ui.theme.TextPlaceholder
import com.example.damthoai.ui.theme.TextPrimary
import com.example.damthoai.ui.theme.TextSecondary

private fun generateSuggestedAdminCode(): String {
    val chars = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    val randomPart = (1..6).map { chars.random() }.joinToString("")
    return "ADM-$randomPart"
}

private fun generateSuggestedPinCode(): String {
    return (100000..999999).random().toString()
}

@Composable
fun CreateEventScreen(
    viewModel: CreateEventViewModel = androidx.lifecycle.viewmodel.compose.viewModel { CreateEventViewModel() },
    onBack: () -> Unit,
    onEventCreated: () -> Unit,
    onNavigateToRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = rememberTextClipboard()

    var eventName by rememberSaveable { mutableStateOf("") }
    val creator by viewModel.creator.collectAsState()
    var creatorName by rememberSaveable { mutableStateOf(creator.name) }
    var creatorRoleTitle by rememberSaveable { mutableStateOf(creator.roleTitle) }
    var adminCode by rememberSaveable { mutableStateOf("") }
    var eventPinCode by rememberSaveable { mutableStateOf("") }
    var showSuccessSheet by rememberSaveable { mutableStateOf(false) }

    val isFormValid = eventName.isNotBlank()

    val pal = com.example.damthoai.ui.theme.Pal
    Column(
        modifier
            .fillMaxSize()
            .background(pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 16.dp)
    ) {
        com.example.damthoai.ui.components.IosNavBar(
            title = "Sự kiện mới",
            leadingText = "Huỷ",
            onLeading = onBack
        )
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            com.example.damthoai.ui.components.IosSectionHeader("Tên sự kiện")
            com.example.damthoai.ui.components.IosGroup {
                com.example.damthoai.ui.components.IosTextFieldRow(
                    value = eventName,
                    onValueChange = { eventName = it },
                    label = "Hiển thị cho mọi người trong sự kiện",
                    placeholder = "Ví dụ: Lễ hội Ánh sáng 2026",
                    showDivider = false,
                    autoFocus = true
                )
            }
            com.example.damthoai.ui.components.IosSectionHeader("Bạn")
            com.example.damthoai.ui.components.IosGroup {
                com.example.damthoai.ui.components.IosTextFieldRow(
                    value = creatorName,
                    onValueChange = { creatorName = it },
                    label = "Tên hiển thị",
                    placeholder = "Nhập tên của bạn"
                )
                com.example.damthoai.ui.components.IosTextFieldRow(
                    value = creatorRoleTitle,
                    onValueChange = { creatorRoleTitle = it },
                    label = "Chức vụ",
                    placeholder = "Ví dụ: Tổng đạo diễn",
                    showDivider = false
                )
            }
            com.example.damthoai.ui.components.IosSectionFooter(
                "Bạn sẽ là chủ sự kiện (Cấp 1). Mã quản trị được tạo để khôi phục quyền nếu đổi máy. " +
                    "Phòng ban và mã QR được thiết lập ngay sau khi tạo."
            )
        }
        com.example.damthoai.ui.components.IosButton(
            text = "Tạo sự kiện",
            enabled = isFormValid,
            onClick = {
                viewModel.updateCreator(creatorName, creatorRoleTitle)
                val code = generateSuggestedAdminCode()
                val pin = generateSuggestedPinCode()
                adminCode = code
                eventPinCode = pin
                AppStartPrefs.setEventPin(pin)
                AppStartPrefs.setEventName(eventName)
                showSuccessSheet = true
            }
        )
        Text(
            "Khôi phục bằng mã quản trị",
            color = pal.tint,
            style = com.example.damthoai.ui.components.IosType.Subhead,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onNavigateToRestore)
                .padding(vertical = 14.dp)
        )
    }

    if (showSuccessSheet) {
        KitBottomSheet(onDismissRequest = { }) {
            var copied by remember { mutableStateOf(false) }
            LaunchedEffect(copied) {
                if (copied) {
                    kotlinx.coroutines.delay(2000)
                    copied = false
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(top = 8.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Đã tạo sự kiện", color = pal.label, style = com.example.damthoai.ui.components.IosType.Title2)
                Spacer(Modifier.height(4.dp))
                Text(eventName, color = pal.secondaryLabel, style = com.example.damthoai.ui.components.IosType.Subhead)
                com.example.damthoai.ui.components.IosSectionHeader("Mã sự kiện")
                com.example.damthoai.ui.components.IosGroup {
                    SelectionContainer {
                        Text(
                            com.example.damthoai.ui.screens.formatPin(eventPinCode),
                            color = pal.label,
                            style = com.example.damthoai.ui.components.IosType.LargeTitle.copy(letterSpacing = 4.sp),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                        )
                    }
                }
                com.example.damthoai.ui.components.IosSectionHeader("Mã quản trị · khôi phục quyền")
                com.example.damthoai.ui.components.IosGroup {
                    com.example.damthoai.ui.components.IosRow(
                        title = adminCode,
                        value = if (copied) "Đã chép" else "Sao chép",
                        showDivider = false,
                        onClick = {
                            clipboard.copy(adminCode)
                            copied = true
                        }
                    )
                }
                com.example.damthoai.ui.components.IosSectionFooter(
                    "Chia sẻ mã sự kiện cho ekip để họ vào kênh, và lưu mã quản trị để khôi phục quyền khi đổi máy."
                )
                Spacer(Modifier.height(16.dp))
                com.example.damthoai.ui.components.IosButton(
                    text = "Tiếp tục",
                    onClick = {
                        // Ban tổ chức đăng ký sự kiện (PIN + tên) lên server để người vào sau nhận đúng tên
                        val callManager = com.example.damthoai.service.DamThoaiCallManager.getInstance()
                        callManager.updateProfile(creatorName, creatorRoleTitle.ifBlank { "Ban tổ chức" })
                        callManager.joinEvent(
                            pin = eventPinCode,
                            eventNameHint = eventName.ifBlank { null },
                            asOrganizer = true,
                            // Server chỉ công nhận chủ sự kiện khi gửi đúng mã quản trị này
                            adminCode = adminCode,
                            // PIN trùng sự kiện khác trên máy chủ thì app tự đổi PIN (không vào nhầm sự kiện người khác)
                            newEvent = true
                        )
                        showSuccessSheet = false
                        onEventCreated()
                    }
                )
            }
        }
    }
}

@Preview
@Composable
private fun CreateEventScreenPreview() {
    DamThoaiTheme {
        CreateEventScreen(onBack = {}, onEventCreated = {}, onNavigateToRestore = {})
    }
}