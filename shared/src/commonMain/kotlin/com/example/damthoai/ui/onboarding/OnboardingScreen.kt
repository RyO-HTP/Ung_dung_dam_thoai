package com.example.damthoai.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.damthoai.resources.Res
import com.example.damthoai.resources.ic_mic
import com.example.damthoai.ui.components.IosBadge
import com.example.damthoai.ui.components.IosButton
import com.example.damthoai.ui.components.IosGroup
import com.example.damthoai.ui.components.IosRow
import com.example.damthoai.ui.components.IosType
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.Pal
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Màn giới thiệu một trang: biểu tượng, ba điểm chính, nút Bắt đầu. */
@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(48.dp))
            Box(
                modifier = Modifier.size(88.dp).clip(RoundedCornerShape(22.dp)).background(Pal.orange),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(Res.drawable.ic_mic), contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
            }
            Spacer(Modifier.height(22.dp))
            Text("Đàm Thoại", style = IosType.LargeTitle, color = Pal.label)
            Spacer(Modifier.height(8.dp))
            Text(
                "Bộ đàm cho đội vận hành sự kiện. Quét mã QR là vào đúng kênh, đúng vai trò.",
                style = IosType.Callout,
                color = Pal.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 40.dp)
            )
            Spacer(Modifier.height(36.dp))
        }

        IosGroup {
            IosRow(
                title = "Giữ để nói",
                subtitle = "Như bộ đàm thật",
                leading = { IosBadge("◉", Pal.orange) }
            )
            IosRow(
                title = "Kênh theo phòng ban",
                subtitle = "Chỉ nghe đúng việc của mình",
                leading = { IosBadge("≡", Pal.teal) }
            )
            IosRow(
                title = "Khẩn cấp & Live Cue",
                subtitle = "Báo động, nhắc tiết mục",
                leading = { IosBadge("!", Pal.red) },
                showDivider = false
            )
        }
        Spacer(Modifier.height(16.dp))
        IosButton("Bắt đầu", onClick = onFinishOnboarding)
    }
}

@Preview
@Composable
private fun OnboardingPreview() {
    DamThoaiTheme { OnboardingScreen(onFinishOnboarding = {}) }
}
