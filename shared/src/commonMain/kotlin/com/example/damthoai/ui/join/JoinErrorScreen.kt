package com.example.damthoai.ui.join

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.style.TextAlign
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.damthoai.resources.*
import com.example.damthoai.ui.components.DamThoaiBackground
import com.example.damthoai.ui.components.PrimaryButton
import com.example.damthoai.ui.components.SecondaryButton
import com.example.damthoai.ui.theme.AccentAmber
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.DamType
import com.example.damthoai.ui.theme.GlassBg
import com.example.damthoai.ui.theme.GlassBorder
import com.example.damthoai.ui.theme.TextPrimary

@Composable
fun JoinErrorScreen(
    onRetryQr: () -> Unit,
    onSwitchPin: () -> Unit,
    onNavigateToCreateEvent: () -> Unit,
    modifier: Modifier = Modifier,
    reason: com.example.damthoai.data.qr.QrJoinFailure? = null,
    customMessage: String? = null
) {
    val errorSubtitle = when (reason) {
        com.example.damthoai.data.qr.QrJoinFailure.EXPIRED -> "Mã QR đã hết hạn"
        com.example.damthoai.data.qr.QrJoinFailure.MALFORMED -> "Mã QR không đúng định dạng"
        com.example.damthoai.data.qr.QrJoinFailure.NOT_DAM_THOAI -> "Đây không phải mã của Đàm Thoại"
        com.example.damthoai.data.qr.QrJoinFailure.SERVER_REJECTED -> customMessage ?: "Máy chủ từ chối mã"
        com.example.damthoai.data.qr.QrJoinFailure.NETWORK -> "Không kết nối được máy chủ"
        null -> "Hãy kiểm tra lại các nguyên nhân thường gặp"
    }
    val pal = com.example.damthoai.ui.theme.Pal
    Column(
        modifier
            .fillMaxSize()
            .background(pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(72.dp).clip(CircleShape).background(pal.orange), contentAlignment = Alignment.Center) {
            Icon(painterResource(Res.drawable.ic_alert), contentDescription = null, tint = com.example.damthoai.ui.theme.PureWhite, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("Không vào được kênh", color = pal.label, style = com.example.damthoai.ui.components.IosType.Title2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(errorSubtitle, color = pal.secondaryLabel, style = com.example.damthoai.ui.components.IosType.Callout, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        com.example.damthoai.ui.components.IosSectionHeader("Nguyên nhân thường gặp")
        com.example.damthoai.ui.components.IosGroup {
            com.example.damthoai.ui.components.IosRow(title = "Mã QR hoặc mã sự kiện sai")
            com.example.damthoai.ui.components.IosRow(title = "Sự kiện đã kết thúc")
            com.example.damthoai.ui.components.IosRow(title = "Điện thoại chưa có mạng", showDivider = false)
        }
        Spacer(Modifier.weight(1f))
        com.example.damthoai.ui.components.IosButton("Quét lại", onClick = onRetryQr)
        Spacer(Modifier.height(10.dp))
        com.example.damthoai.ui.components.IosButton("Nhập mã sự kiện", onClick = onSwitchPin, filled = false)
        Text(
            "Tạo sự kiện mới",
            color = pal.tint,
            style = com.example.damthoai.ui.components.IosType.Subhead,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onNavigateToCreateEvent).padding(vertical = 14.dp)
        )
    }
}

@Preview
@Composable
private fun JoinErrorScreenPreview() {
    DamThoaiTheme {
        JoinErrorScreen(
            onRetryQr = {},
            onSwitchPin = {},
            onNavigateToCreateEvent = {}
        )
    }
}
