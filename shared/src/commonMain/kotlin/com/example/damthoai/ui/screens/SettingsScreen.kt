package com.example.damthoai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.resources.*
import com.example.damthoai.service.DamThoaiCallManager
import com.example.damthoai.ui.components.AvatarCircle
import com.example.damthoai.ui.components.BgVariant
import com.example.damthoai.ui.components.DamThoaiBackground
import com.example.damthoai.ui.components.IosBadge
import com.example.damthoai.ui.components.IosGroup
import com.example.damthoai.ui.components.IosLargeTitle
import com.example.damthoai.ui.components.IosNavBar
import com.example.damthoai.ui.components.IosRow
import com.example.damthoai.ui.components.IosType
import com.example.damthoai.ui.components.KitDialog
import com.example.damthoai.ui.components.TagLabel
import com.example.damthoai.ui.theme.DangerBrush
import com.example.damthoai.ui.theme.Pal
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Khung chung cho các màn con: thanh điều hướng iOS ("‹ Quay lại" + tiêu đề), nội dung cuộn.
 * Màn không có nút quay lại thì dùng tiêu đề lớn.
 */
@Composable
fun ScreenFrame(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    variant: BgVariant = BgVariant.Default,
    bottomPadding: Dp = 16.dp,
    backLabel: String = "",
    trailingText: String? = null,
    trailingEnabled: Boolean = true,
    onTrailing: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    DamThoaiBackground(modifier = modifier, variant = variant) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (onBack != null) {
                IosNavBar(
                    title = title,
                    onBack = onBack,
                    backLabel = backLabel,
                    trailingText = trailingText,
                    trailingEnabled = trailingEnabled,
                    trailingBold = true,
                    onTrailing = onTrailing
                )
            } else {
                IosLargeTitle(title)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

/** Ô biểu tượng kiểu iOS: nền màu, biểu tượng trắng. */
@Composable
fun ScreenIcon(
    iconRes: DrawableResource,
    tint: Color = Pal.tint,
    modifier: Modifier = Modifier,
    boxSize: Dp = 30.dp,
    iconSize: Dp = 18.dp,
    shape: Shape = RoundedCornerShape(boxSize * 0.27f)
) {
    Box(
        modifier = modifier.size(boxSize).clip(shape).background(tint),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize))
    }
}

/** Một dòng đứng riêng (nền ô trắng bo góc) có biểu tượng, tiêu đề, dòng phụ và mũi tên. */
@Composable
fun ActionRow(
    iconRes: DrawableResource,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Pal.cell)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ScreenIcon(iconRes)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Pal.label, style = IosType.Body)
            if (subtitle.isNotBlank()) Text(subtitle, color = Pal.secondaryLabel, style = IosType.Footnote)
        }
        if (tag != null) {
            TagLabel(text = tag, color = Pal.orange)
        } else {
            Text("›", style = IosType.Body, color = Pal.tertiaryLabel)
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = Pal.secondaryLabel,
        style = IosType.Footnote,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp)
    )
}

/** Tab Cài đặt: hồ sơ, rảnh tay & âm thanh, kết nối, quản lý sự kiện, rời sự kiện. */
@Composable
fun SettingsScreen(
    onProfile: () -> Unit,
    onManageEvent: () -> Unit,
    onLeaveEvent: () -> Unit,
    onMultiLevel: () -> Unit,
    onHandsFree: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLeaveDialog by rememberSaveable { mutableStateOf(false) }
    val callManager = remember { DamThoaiCallManager.getInstance() }
    val members by callManager.onlineMembers.collectAsState()
    val myId = remember { AppStartPrefs.getUserId() }
    val me = members.firstOrNull { it.userId == myId }
    val name = me?.displayName?.takeIf { it.isNotBlank() } ?: AppStartPrefs.getDisplayName().ifBlank { "Chưa đặt tên" }
    val roleTitle = me?.roleTitle?.takeIf { it.isNotBlank() } ?: AppStartPrefs.getRoleTitle()

    Column(
        modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        IosLargeTitle("Cài đặt")
        Spacer(Modifier.height(8.dp))
        IosGroup {
            IosRow(
                title = name,
                subtitle = listOf(roleTitle, "Hồ sơ").filter { it.isNotBlank() }.joinToString(" · "),
                leading = { AvatarCircle(name, 52.dp) },
                chevron = true,
                showDivider = false,
                onClick = onProfile
            )
        }
        Spacer(Modifier.height(22.dp))
        IosGroup {
            IosRow(
                title = "Rảnh tay & âm thanh",
                leading = { IosBadge("♪", Pal.pink) },
                chevron = true,
                onClick = onHandsFree
            )
            IosRow(
                title = "Kết nối",
                leading = { IosBadge("⇄", Pal.tint) },
                value = "Internet",
                chevron = true,
                onClick = onMultiLevel
            )
            IosRow(
                title = "Quản lý sự kiện",
                leading = { IosBadge("★", Pal.orange) },
                value = if (AppStartPrefs.isOrganizer()) null else "Chủ sự kiện",
                chevron = true,
                showDivider = false,
                onClick = onManageEvent
            )
        }
        Spacer(Modifier.height(22.dp))
        IosGroup {
            IosRow(
                title = "Rời sự kiện",
                titleColor = Pal.red,
                showDivider = false,
                onClick = { showLeaveDialog = true }
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showLeaveDialog) {
        KitDialog(
            title = "Rời khỏi sự kiện?",
            description = "Bạn sẽ cần quét mã QR hoặc nhập mã sự kiện để vào lại.",
            primaryButtonText = "Rời sự kiện",
            secondaryButtonText = "Ở lại",
            onPrimaryClick = {
                showLeaveDialog = false
                onLeaveEvent()
            },
            onDismissRequest = { showLeaveDialog = false },
            primaryBrush = DangerBrush
        )
    }
}
