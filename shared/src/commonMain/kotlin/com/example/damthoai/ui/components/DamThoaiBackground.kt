package com.example.damthoai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.damthoai.ui.theme.Pal
import com.example.damthoai.ui.theme.PocketBase

enum class BgVariant { Default, Emergency, Pocket }

/**
 * Nền màn hình kiểu iOS: phẳng, màu nền nhóm (systemGroupedBackground).
 * Bỏ túi dùng nền đen để tiết kiệm pin và không chói khi để trong túi.
 */
@Composable
fun DamThoaiBackground(
    modifier: Modifier = Modifier,
    variant: BgVariant = BgVariant.Default,
    content: @Composable BoxScope.() -> Unit
) {
    val color = when (variant) {
        BgVariant.Default, BgVariant.Emergency -> Pal.groupedBg
        BgVariant.Pocket -> PocketBase
    }
    Box(modifier.fillMaxSize().background(color), content = content)
}
