package com.example.damthoai.ui.screens

import org.jetbrains.compose.resources.DrawableResource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.damthoai.resources.*
import com.example.damthoai.platform.LocalPlatformUi
import com.example.damthoai.hardware.HandsFreeSettings
import com.example.damthoai.ui.components.BackButton
import com.example.damthoai.ui.components.DamThoaiBackground
import com.example.damthoai.ui.components.GlassCard
import com.example.damthoai.ui.components.KitSwitch
import com.example.damthoai.ui.components.SectionLabel
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.DamType
import com.example.damthoai.ui.theme.AccentAmber
import com.example.damthoai.ui.theme.AccentCyan
import com.example.damthoai.ui.theme.CueBorder
import com.example.damthoai.ui.theme.GlassBorder
import com.example.damthoai.ui.theme.TextPrimary
import com.example.damthoai.ui.theme.TextSecondary

@Composable
fun HandsFreeAudioScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val platformUi = LocalPlatformUi.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                platformUi.refreshVolumeKeyService()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        platformUi.refreshVolumeKeyService()
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accessibilityEnabled by platformUi.volumeKeyServiceEnabled.collectAsState()
    val headsetButtonEnabled by HandsFreeSettings.headsetButtonEnabled.collectAsState()
    val volumeDownHoldEnabled by HandsFreeSettings.volumeDownHoldEnabled.collectAsState()
    val noiseSuppressionEnabled by HandsFreeSettings.noiseSuppressionEnabled.collectAsState()
    val autoMicGainEnabled by HandsFreeSettings.autoMicGainEnabled.collectAsState()
    val duckSecondaryEnabled by HandsFreeSettings.duckSecondaryEnabled.collectAsState()
    val beepHapticEnabled by HandsFreeSettings.beepHapticEnabled.collectAsState()
    val emergencyAlertEnabled by HandsFreeSettings.emergencyAlertEnabled.collectAsState()

    HandsFreeAudioContent(
        onBack = onBack,
        modifier = modifier,
        accessibilityEnabled = accessibilityEnabled,
        supportsVolumeKey = platformUi.supportsVolumeKeyPtt,
        headsetButtonEnabled = headsetButtonEnabled,
        volumeDownHoldEnabled = volumeDownHoldEnabled,
        noiseSuppressionEnabled = noiseSuppressionEnabled,
        autoMicGainEnabled = autoMicGainEnabled,
        duckSecondaryEnabled = duckSecondaryEnabled,
        beepHapticEnabled = beepHapticEnabled,
        emergencyAlertEnabled = emergencyAlertEnabled,
        onOpenAccessibilitySettings = { platformUi.openVolumeKeyServiceSettings() },
        onHeadsetButtonChange = HandsFreeSettings::setHeadsetButtonEnabled,
        onVolumeDownHoldChange = HandsFreeSettings::setVolumeDownHoldEnabled,
        onNoiseSuppressionChange = HandsFreeSettings::setNoiseSuppressionEnabled,
        onAutoMicGainChange = HandsFreeSettings::setAutoMicGainEnabled,
        onDuckSecondaryChange = HandsFreeSettings::setDuckSecondaryEnabled,
        onBeepHapticChange = HandsFreeSettings::setBeepHapticEnabled,
        onEmergencyAlertChange = HandsFreeSettings::setEmergencyAlertEnabled
    )
}

@Composable
private fun HandsFreeAudioContent(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    accessibilityEnabled: Boolean,
    /** iOS không cho dùng phím âm lượng làm PTT: ẩn tuỳ chọn và cảnh báo Trợ năng. */
    supportsVolumeKey: Boolean = true,
    headsetButtonEnabled: Boolean,
    volumeDownHoldEnabled: Boolean,
    noiseSuppressionEnabled: Boolean,
    autoMicGainEnabled: Boolean,
    duckSecondaryEnabled: Boolean,
    beepHapticEnabled: Boolean,
    emergencyAlertEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onHeadsetButtonChange: (Boolean) -> Unit,
    onVolumeDownHoldChange: (Boolean) -> Unit,
    onNoiseSuppressionChange: (Boolean) -> Unit,
    onAutoMicGainChange: (Boolean) -> Unit,
    onDuckSecondaryChange: (Boolean) -> Unit,
    onBeepHapticChange: (Boolean) -> Unit,
    onEmergencyAlertChange: (Boolean) -> Unit
) {
    val pal = com.example.damthoai.ui.theme.Pal
    Column(
        modifier
            .fillMaxSize()
            .background(pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        com.example.damthoai.ui.components.IosNavBar(title = "Rảnh tay & âm thanh", onBack = onBack, backLabel = "Cài đặt")
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            com.example.damthoai.ui.components.IosSectionHeader("Nút bấm để nói")
            com.example.damthoai.ui.components.IosGroup {
                HandsFreeSettingRow(
                    title = "Nút tai nghe",
                    description = "Bấm để mở hoặc tắt mic, có tiếng bíp",
                    checked = headsetButtonEnabled,
                    onCheckedChange = onHeadsetButtonChange,
                    showDivider = supportsVolumeKey
                )
                if (supportsVolumeKey) {
                    HandsFreeSettingRow(
                        title = "Giữ phím giảm âm lượng",
                        description = "Nói cả khi tắt màn hình, thả ra để ngắt",
                        checked = volumeDownHoldEnabled,
                        onCheckedChange = onVolumeDownHoldChange,
                        showDivider = false
                    )
                }
            }
            if (supportsVolumeKey && !accessibilityEnabled) {
                Text(
                    "Cần bật Trợ năng để nhận phím âm lượng khi tắt màn hình. Mở cài đặt",
                    style = com.example.damthoai.ui.components.IosType.Footnote,
                    color = pal.orange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAccessibilitySettings)
                        .padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 4.dp)
                )
            }
            com.example.damthoai.ui.components.IosSectionHeader("Âm thanh")
            com.example.damthoai.ui.components.IosGroup {
                HandsFreeSettingRow(
                    title = "Lọc tiếng ồn",
                    description = "Giảm tiếng ồn nền và tiếng vọng",
                    checked = noiseSuppressionEnabled,
                    onCheckedChange = onNoiseSuppressionChange
                )
                HandsFreeSettingRow(
                    title = "Tự cân âm lượng mic",
                    description = "Tự khuếch đại khi bạn nói nhỏ",
                    checked = autoMicGainEnabled,
                    onCheckedChange = onAutoMicGainChange
                )
                HandsFreeSettingRow(
                    title = "Giảm tiếng kênh phụ",
                    description = "Khi kênh chính có người nói",
                    checked = duckSecondaryEnabled,
                    onCheckedChange = onDuckSecondaryChange,
                    showDivider = false
                )
            }
            com.example.damthoai.ui.components.IosSectionHeader("Tiếng bíp & rung")
            com.example.damthoai.ui.components.IosGroup {
                HandsFreeSettingRow(
                    title = "Bíp và rung khi thao tác",
                    description = "Tiếng bíp khi thả nút nói, rung phản hồi",
                    checked = beepHapticEnabled,
                    onCheckedChange = onBeepHapticChange
                )
                HandsFreeSettingRow(
                    title = "Rung và nháy đèn khẩn cấp",
                    description = "Cho nơi quá ồn",
                    checked = emergencyAlertEnabled,
                    onCheckedChange = onEmergencyAlertChange,
                    showDivider = false
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HandsFreeSettingRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showDivider: Boolean = true
) {
    com.example.damthoai.ui.components.IosRow(
        title = title,
        subtitle = description,
        showDivider = showDivider,
        onClick = { onCheckedChange(!checked) },
        trailing = { KitSwitch(checked = checked, onCheckedChange = onCheckedChange) }
    )
}

@Preview
@Composable
private fun HandsFreeAudioScreenPreview() {
    DamThoaiTheme {
        HandsFreeAudioContent(
            onBack = {},
            accessibilityEnabled = false,
            headsetButtonEnabled = true,
            volumeDownHoldEnabled = true,
            noiseSuppressionEnabled = true,
            autoMicGainEnabled = true,
            duckSecondaryEnabled = true,
            beepHapticEnabled = true,
            emergencyAlertEnabled = true,
            onOpenAccessibilitySettings = {},
            onHeadsetButtonChange = {},
            onVolumeDownHoldChange = {},
            onNoiseSuppressionChange = {},
            onAutoMicGainChange = {},
            onDuckSecondaryChange = {},
            onBeepHapticChange = {},
            onEmergencyAlertChange = {}
        )
    }
}

@Preview
@Composable
private fun HandsFreeAudioAccessibilityEnabledPreview() {
    DamThoaiTheme {
        HandsFreeAudioContent(
            onBack = {},
            accessibilityEnabled = true,
            headsetButtonEnabled = true,
            volumeDownHoldEnabled = true,
            noiseSuppressionEnabled = true,
            autoMicGainEnabled = true,
            duckSecondaryEnabled = true,
            beepHapticEnabled = true,
            emergencyAlertEnabled = true,
            onOpenAccessibilitySettings = {},
            onHeadsetButtonChange = {},
            onVolumeDownHoldChange = {},
            onNoiseSuppressionChange = {},
            onAutoMicGainChange = {},
            onDuckSecondaryChange = {},
            onBeepHapticChange = {},
            onEmergencyAlertChange = {}
        )
    }
}
