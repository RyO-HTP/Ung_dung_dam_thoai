package com.example.damthoai.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Bảng màu "Chuẩn iPhone" (bố cục I, màu I-B): màu hệ thống của iOS, có bản sáng và tối,
 * tự đổi theo chế độ của máy. Nút nói mang màu của kênh đang phát (xem [ChannelColors]).
 */
@Immutable
data class DamPalette(
    val isDark: Boolean,
    /** systemGroupedBackground: nền màn hình. */
    val groupedBg: Color,
    /** secondarySystemGroupedBackground: nền ô / thẻ / nhóm danh sách. */
    val cell: Color,
    /** Nền thanh tab và thanh dưới (mờ nhẹ). */
    val bar: Color,
    val label: Color,
    val secondaryLabel: Color,
    /** Mũi tên › và chữ phụ nhạt. */
    val tertiaryLabel: Color,
    val separator: Color,
    /** Nền ô chọn, rãnh thanh trượt, công tắc tắt. */
    val fill: Color,
    val tint: Color,
    val green: Color,
    val red: Color,
    val orange: Color,
    val teal: Color,
    val purple: Color,
    val pink: Color,
    val indigo: Color,
    val yellow: Color,
    /** Nền thông báo lỗi (khung đỏ nhạt). */
    val errorBg: Color,
    val errorText: Color,
)

val LightPalette = DamPalette(
    isDark = false,
    groupedBg = Color(0xFFF2F2F7),
    cell = Color(0xFFFFFFFF),
    bar = Color(0xF0F9F9F9),
    label = Color(0xFF000000),
    secondaryLabel = Color(0xFF8E8E93),
    tertiaryLabel = Color(0xFFC7C7CC),
    separator = Color(0xFFD1D1D6),
    fill = Color(0xFFE5E5EA),
    tint = Color(0xFF007AFF),
    green = Color(0xFF34C759),
    red = Color(0xFFFF3B30),
    orange = Color(0xFFFF9500),
    teal = Color(0xFF30B0C7),
    purple = Color(0xFFAF52DE),
    pink = Color(0xFFFF2D55),
    indigo = Color(0xFF5856D6),
    yellow = Color(0xFFFFCC00),
    errorBg = Color(0xFFFFE5E3),
    errorText = Color(0xFFB3261E),
)

val DarkPalette = DamPalette(
    isDark = true,
    groupedBg = Color(0xFF000000),
    cell = Color(0xFF1C1C1E),
    bar = Color(0xF0161618),
    label = Color(0xFFFFFFFF),
    secondaryLabel = Color(0xFF8E8E93),
    tertiaryLabel = Color(0xFF636366),
    separator = Color(0xFF38383A),
    fill = Color(0xFF3A3A3C),
    tint = Color(0xFF0A84FF),
    green = Color(0xFF30D158),
    red = Color(0xFFFF453A),
    orange = Color(0xFFFF9F0A),
    teal = Color(0xFF40C8E0),
    purple = Color(0xFFBF5AF2),
    pink = Color(0xFFFF375F),
    indigo = Color(0xFF5E5CE6),
    yellow = Color(0xFFFFD60A),
    errorBg = Color(0xFF3A0A0A),
    errorText = Color(0xFFFF8A80),
)

val LocalDamPalette = staticCompositionLocalOf { LightPalette }

/** Bảng màu hiện tại (sáng hoặc tối). */
val Pal: DamPalette
    @Composable @ReadOnlyComposable get() = LocalDamPalette.current

/** Màu của kênh theo thứ tự: cam, xanh ngọc, tím, xanh lá, hồng, chàm, vàng, xanh dương. */
val ChannelColors: List<Color>
    @Composable @ReadOnlyComposable get() = with(Pal) { listOf(orange, teal, purple, green, pink, indigo, yellow, tint) }

/**
 * Màu cố định cho một kênh, tính từ id nên mọi máy trong sự kiện thấy cùng một màu:
 * Ban chỉ huy = cam, Kênh chung = xanh lá, các phòng ban chia nhau các màu còn lại.
 */
@Composable
@ReadOnlyComposable
fun channelColor(channelId: String): Color {
    val pal = Pal
    if (channelId == com.example.damthoai.data.TeamChannels.COMMAND_ID) return pal.orange
    if (channelId == com.example.damthoai.data.TeamChannels.GENERAL_ID) return pal.green
    val colors = listOf(pal.teal, pal.purple, pal.pink, pal.indigo, pal.tint, pal.yellow)
    var hash = 0
    for (ch in channelId) hash = hash * 31 + ch.code
    return colors[(hash and 0x7FFFFFFF) % colors.size]
}

/** Viết tắt tên kênh / phòng ban cho ô màu (ví dụ "Ban chỉ huy" → "BC"). */
fun channelInitials(name: String): String {
    val words = name.split(' ', '–', '-', '/', '&').filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "#"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> "${words[0].first()}${words[1].first()}".uppercase()
    }
}

// ---------------------------------------------------------------------------------------------
// Tên màu cũ, giữ lại để các màn chưa làm lại vẫn chạy. Mỗi tên trỏ về một vai trò trong bảng màu.
// ---------------------------------------------------------------------------------------------

val PureWhite = Color.White
val Transparent = Color.Transparent

private val p: DamPalette @Composable @ReadOnlyComposable get() = LocalDamPalette.current

// Nền
val BgTop: Color @Composable @ReadOnlyComposable get() = p.groupedBg
val BgMid: Color @Composable @ReadOnlyComposable get() = p.groupedBg
val BgBottom: Color @Composable @ReadOnlyComposable get() = p.groupedBg
val BgGradientTop: Color @Composable @ReadOnlyComposable get() = p.groupedBg
val BgGradientBottom: Color @Composable @ReadOnlyComposable get() = p.groupedBg
val DeepSheet: Color @Composable @ReadOnlyComposable get() = p.groupedBg
val PocketBase = Color(0xFF000000)
val PocketBg = PocketBase
val EmergTop: Color @Composable @ReadOnlyComposable get() = p.groupedBg
val GlowPurple = Transparent
val GlowBlue = Transparent
val PocketGlow = Transparent
val EmergGlow = Transparent
val StarBlue = Transparent
val StarTint = Transparent

// Ô, thẻ, tấm
val GlassBg: Color @Composable @ReadOnlyComposable get() = p.cell
val GlassBgHover: Color @Composable @ReadOnlyComposable get() = p.fill
val IconBoxBg: Color @Composable @ReadOnlyComposable get() = p.fill
val GhostBtnBg: Color @Composable @ReadOnlyComposable get() = p.cell
val SheetBg: Color @Composable @ReadOnlyComposable get() = p.cell
val DialogBg: Color @Composable @ReadOnlyComposable get() = p.cell
val RoleToastBg: Color @Composable @ReadOnlyComposable get() = p.cell
val NavBg: Color @Composable @ReadOnlyComposable get() = p.bar
val LcdBg: Color @Composable @ReadOnlyComposable get() = p.cell
val CallActionBg: Color @Composable @ReadOnlyComposable get() = p.cell
val RoleBannerBg: Color @Composable @ReadOnlyComposable get() = p.cell
val Scrim = Color(0x66000000)

// Viền: ô kiểu iOS không có viền, chỉ có đường kẻ phân cách
val GlassBorder = Transparent
val IconBoxBorder = Transparent
val GhostBtnBorder = Transparent
val CallActionBorder = Transparent
val NavBorder: Color @Composable @ReadOnlyComposable get() = p.separator
val ChannelAddBorder: Color @Composable @ReadOnlyComposable get() = p.separator
val LcdBorder: Color @Composable @ReadOnlyComposable get() = p.separator
val Separator: Color @Composable @ReadOnlyComposable get() = p.separator

// Rãnh, công tắc tắt
val TrackBg: Color @Composable @ReadOnlyComposable get() = p.fill
val SwitchOff: Color @Composable @ReadOnlyComposable get() = p.fill
val CallVolumeTrack: Color @Composable @ReadOnlyComposable get() = p.fill
val CallVolumeInactive: Color @Composable @ReadOnlyComposable get() = p.fill
val CallUnlockTrack: Color @Composable @ReadOnlyComposable get() = p.fill
val TagNeutralBg: Color @Composable @ReadOnlyComposable get() = p.fill
val RoleCloseBg: Color @Composable @ReadOnlyComposable get() = p.fill
val QrBlock: Color @Composable @ReadOnlyComposable get() = p.fill
val QrFrame: Color @Composable @ReadOnlyComposable get() = p.separator

// Chữ
val TextPrimary: Color @Composable @ReadOnlyComposable get() = p.label
val TextSecondary: Color @Composable @ReadOnlyComposable get() = p.secondaryLabel
val TextMuted: Color @Composable @ReadOnlyComposable get() = p.secondaryLabel
val TextPlaceholder: Color @Composable @ReadOnlyComposable get() = p.tertiaryLabel
val TextTertiary: Color @Composable @ReadOnlyComposable get() = p.tertiaryLabel

// Màu nhấn (xanh hệ thống)
val AccentCyan: Color @Composable @ReadOnlyComposable get() = p.tint
val PrimaryStart: Color @Composable @ReadOnlyComposable get() = p.tint
val PrimaryEnd: Color @Composable @ReadOnlyComposable get() = p.tint
val Tint: Color @Composable @ReadOnlyComposable get() = p.tint
val CallVolumeStart: Color @Composable @ReadOnlyComposable get() = p.tint
val CallVolumeEnd: Color @Composable @ReadOnlyComposable get() = p.tint
val CallPttHighlight: Color @Composable @ReadOnlyComposable get() = p.tint
val CallPttMid: Color @Composable @ReadOnlyComposable get() = p.tint
val CallPttEnd: Color @Composable @ReadOnlyComposable get() = p.tint
val SpeakerTint: Color @Composable @ReadOnlyComposable get() = p.tint
val CallStatusBlue: Color @Composable @ReadOnlyComposable get() = p.tint
val PermissionBlue: Color @Composable @ReadOnlyComposable get() = p.tint
val IntroPill: Color @Composable @ReadOnlyComposable get() = p.tint
val IntroPillBorder = Transparent
val CameraBadgeBg: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.12f)
val TagCyanBg: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.14f)
val SelectedChannelBg: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.10f)
val CallStatusBlueBg: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.14f)
val CallDuckedFill: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.40f)

// Cam (Live Cue, cảnh báo nhẹ)
val AccentAmber: Color @Composable @ReadOnlyComposable get() = p.orange
val CueBorder: Color @Composable @ReadOnlyComposable get() = p.orange
val CueGradientStart: Color @Composable @ReadOnlyComposable get() = p.cell
val CueGradientEnd: Color @Composable @ReadOnlyComposable get() = p.cell
val CueFill: Color @Composable @ReadOnlyComposable get() = p.cell
val TagAmberBg: Color @Composable @ReadOnlyComposable get() = p.orange.copy(alpha = 0.16f)
val CallStatusAmber: Color @Composable @ReadOnlyComposable get() = p.orange
val CallStatusAmberBg: Color @Composable @ReadOnlyComposable get() = p.orange.copy(alpha = 0.16f)
val CrownStart: Color @Composable @ReadOnlyComposable get() = p.orange
val PermissionAmber: Color @Composable @ReadOnlyComposable get() = p.orange
val PermissionOrange: Color @Composable @ReadOnlyComposable get() = p.orange
val PermissionDeepOrange: Color @Composable @ReadOnlyComposable get() = p.orange

// Xanh lá (online, đang nghe)
val AccentMint: Color @Composable @ReadOnlyComposable get() = p.green
val CallStatusMint: Color @Composable @ReadOnlyComposable get() = p.green
val CallStatusMintBg: Color @Composable @ReadOnlyComposable get() = p.green.copy(alpha = 0.16f)
val MintAvatar: Color @Composable @ReadOnlyComposable get() = p.green
val PermissionGreen: Color @Composable @ReadOnlyComposable get() = p.green
val PermissionDarkGreen: Color @Composable @ReadOnlyComposable get() = p.green
val PttInactiveBg: Color @Composable @ReadOnlyComposable get() = p.green

// Đỏ (khẩn cấp, xoá, mất kết nối)
val AccentRed: Color @Composable @ReadOnlyComposable get() = p.red
val DangerStart: Color @Composable @ReadOnlyComposable get() = p.red
val DangerEnd: Color @Composable @ReadOnlyComposable get() = p.red
val DangerText: Color @Composable @ReadOnlyComposable get() = p.red
val TagRedText: Color @Composable @ReadOnlyComposable get() = p.red
val TagRedBg: Color @Composable @ReadOnlyComposable get() = p.red.copy(alpha = 0.14f)
val MicDeniedBg: Color @Composable @ReadOnlyComposable get() = p.errorBg
val MicDeniedBorder = Transparent
val CallStatusRed: Color @Composable @ReadOnlyComposable get() = p.red
val CallStatusRedBg: Color @Composable @ReadOnlyComposable get() = p.red.copy(alpha = 0.14f)
val CallStatusOffline: Color @Composable @ReadOnlyComposable get() = p.red
val CallStatusOfflineBg: Color @Composable @ReadOnlyComposable get() = p.red.copy(alpha = 0.14f)
val PttActiveBg: Color @Composable @ReadOnlyComposable get() = p.red
val PttErrorBg: Color @Composable @ReadOnlyComposable get() = p.red
val PermissionRed: Color @Composable @ReadOnlyComposable get() = p.red
val ErrorBg: Color @Composable @ReadOnlyComposable get() = p.errorBg
val ErrorText: Color @Composable @ReadOnlyComposable get() = p.errorText

// Nền nhạt cho thẻ quyền
val PermissionLightBlue: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.12f)
val PermissionLightGreen: Color @Composable @ReadOnlyComposable get() = p.green.copy(alpha = 0.14f)
val PermissionLightRed: Color @Composable @ReadOnlyComposable get() = p.errorBg
val PermissionLightOrange: Color @Composable @ReadOnlyComposable get() = p.orange.copy(alpha = 0.14f)
val PermissionLightAmber: Color @Composable @ReadOnlyComposable get() = p.orange.copy(alpha = 0.14f)

// Bóng / quầng sáng: phong cách iOS phẳng, không dùng
val PrimaryShadow = Transparent
val PrimaryGlow = Transparent
val DangerShadow = Transparent
val NavShadow = Transparent
val NavGlow = Transparent
val CallPttRing = Transparent
val CallPttGlow = Transparent

// Chữ trên nền màu (ô viết tắt, nút màu)
val AvatarInk = Color.White
val ChipInk = Color.White
val CallUnlockInk = Color.White
val AmberInk = Color.White
val AmberIconInk = Color.White
val RoleBannerInk = Color.White

// Nút bị khoá
val DisabledButtonStart: Color @Composable @ReadOnlyComposable get() = p.fill
val DisabledButtonEnd: Color @Composable @ReadOnlyComposable get() = p.fill

// Ảnh minh hoạ màn giới thiệu
val BlueGlowIntro: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.25f)
val CyanGlowIntro: Color @Composable @ReadOnlyComposable get() = p.teal.copy(alpha = 0.25f)
val AmberGlowIntro: Color @Composable @ReadOnlyComposable get() = p.orange.copy(alpha = 0.25f)
val BlueLineIntro: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.5f)
val AmberRingIntro: Color @Composable @ReadOnlyComposable get() = p.orange.copy(alpha = 0.35f)
val CyanNodeBgIntro: Color @Composable @ReadOnlyComposable get() = p.tint.copy(alpha = 0.14f)
val AmberChipBgIntro: Color @Composable @ReadOnlyComposable get() = p.orange.copy(alpha = 0.16f)
val AmberNodeFillIntro: Color @Composable @ReadOnlyComposable get() = p.orange.copy(alpha = 0.16f)

// Ảnh đại diện: một màu hệ thống, chữ trắng
val BlueAvatarA: Color @Composable @ReadOnlyComposable get() = p.tint
val BlueAvatarB: Color @Composable @ReadOnlyComposable get() = p.tint
val BlueAvatarC: Color @Composable @ReadOnlyComposable get() = p.tint
val PinkAvatarA: Color @Composable @ReadOnlyComposable get() = p.pink
val OrangeAvatarB: Color @Composable @ReadOnlyComposable get() = p.orange
val CyanAvatarB: Color @Composable @ReadOnlyComposable get() = p.teal
val TealAvatarA: Color @Composable @ReadOnlyComposable get() = p.teal
val PurpleAvatarA: Color @Composable @ReadOnlyComposable get() = p.purple
val PurpleAvatarB: Color @Composable @ReadOnlyComposable get() = p.purple

val AvatarGradients: List<Pair<Color, Color>>
    @Composable @ReadOnlyComposable get() = with(p) {
        listOf(tint to tint, pink to pink, teal to teal, orange to orange, green to green, purple to purple)
    }
