package com.example.damthoai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.damthoai.ui.theme.BeVietnamPro
import com.example.damthoai.ui.theme.Pal
import com.example.damthoai.ui.theme.channelInitials

/** Cỡ chữ theo thang của iOS (Dynamic Type mặc định). */
object IosType {
    val LargeTitle = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.02).em)
    val Title2 = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp)
    val NavTitle = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
    val Body = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp)
    val BodySemibold = Body.copy(fontWeight = FontWeight.SemiBold)
    val Callout = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 21.sp)
    val Subhead = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp)
    val Footnote = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp)
    val Caption = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)
    val CaptionBold = Caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.04.em)
    val Tab = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Medium, fontSize = 10.sp)
}

private val GroupShape = RoundedCornerShape(10.dp)

/** Tiêu đề lớn kiểu iOS ở đầu màn chính (Kênh, Thành viên, Cài đặt). */
@Composable
fun IosLargeTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = IosType.LargeTitle, color = Pal.label)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                subtitle()
            }
        }
        if (trailing != null) Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

/**
 * Thanh điều hướng kiểu iOS: nút "‹ Quay lại" bên trái, tiêu đề giữa, hành động bên phải.
 * [backLabel] là tên màn trước (iOS hiện tên màn cha cạnh mũi tên).
 */
@Composable
fun IosNavBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String = "",
    leadingText: String? = null,
    onLeading: (() -> Unit)? = null,
    trailingText: String? = null,
    trailingEnabled: Boolean = true,
    trailingBold: Boolean = false,
    onTrailing: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier.fillMaxWidth().height(44.dp).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            title,
            style = IosType.NavTitle,
            color = Pal.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 88.dp)
        )
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
            when {
                onBack != null -> Row(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .widthIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onBack)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("‹", style = IosType.Body.copy(fontSize = 30.sp, lineHeight = 30.sp), color = Pal.tint)
                    if (backLabel.isNotEmpty()) {
                        Spacer(Modifier.width(4.dp))
                        Text(backLabel, style = IosType.Body, color = Pal.tint, maxLines = 1)
                    }
                }
                leadingText != null -> NavTextButton(leadingText, onLeading ?: {}, enabled = true, bold = false)
            }
        }
        if (trailingText != null) {
            Box(Modifier.align(Alignment.CenterEnd)) {
                NavTextButton(trailingText, onTrailing ?: {}, trailingEnabled, trailingBold)
            }
        }
    }
}

@Composable
private fun NavTextButton(text: String, onClick: () -> Unit, enabled: Boolean, bold: Boolean) {
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = if (bold) IosType.BodySemibold else IosType.Body,
            color = if (enabled) Pal.tint else Pal.tertiaryLabel
        )
    }
}

/** Chữ in hoa nhỏ phía trên một nhóm danh sách. */
@Composable
fun IosSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = IosType.Footnote,
        color = Pal.secondaryLabel,
        modifier = modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 22.dp, bottom = 6.dp)
    )
}

/** Chú thích nhỏ phía dưới một nhóm danh sách. */
@Composable
fun IosSectionFooter(text: String, modifier: Modifier = Modifier, color: Color = Pal.secondaryLabel) {
    Text(
        text,
        style = IosType.Footnote,
        color = color,
        modifier = modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 6.dp)
    )
}

/** Nhóm ô bo góc (inset grouped). Các [IosRow] bên trong tự kẻ đường phân cách. */
@Composable
fun IosGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(GroupShape)
            .background(Pal.cell),
        content = content
    )
}

/**
 * Một dòng trong nhóm: biểu tượng (tuỳ chọn), tiêu đề, dòng phụ, phần đuôi và mũi tên ›.
 * [showDivider] = false cho dòng cuối nhóm.
 */
@Composable
fun IosRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = Pal.secondaryLabel,
    titleColor: Color = Pal.label,
    leading: (@Composable () -> Unit)? = null,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    centered: Boolean = false,
    subtitleContent: (@Composable () -> Unit)? = null,
) {
    val clickModifier = when {
        onLongClick != null -> Modifier.iosCombinedClick(onClick ?: {}, onLongClick)
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    Column(modifier.fillMaxWidth().then(clickModifier)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f), horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
                Text(title, style = IosType.Body, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitleContent != null) {
                    subtitleContent()
                } else if (!subtitle.isNullOrEmpty()) {
                    Text(subtitle, style = IosType.Footnote, color = subtitleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (value != null) {
                Spacer(Modifier.width(8.dp))
                Text(value, style = IosType.Body, color = Pal.secondaryLabel, maxLines = 1)
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
            if (chevron) {
                Spacer(Modifier.width(6.dp))
                Text("›", style = IosType.Body.copy(fontSize = 22.sp), color = Pal.tertiaryLabel)
            }
        }
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = if (leading != null) 58.dp else 16.dp)
                    .height(0.5.dp)
                    .background(Pal.separator)
            )
        }
    }
}

/** Ô vuông bo góc màu có chữ viết tắt / ký hiệu (biểu tượng kênh, mục cài đặt). */
@Composable
fun IosBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
) {
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.27f)).background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = Color.White,
            style = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.4f).sp),
            maxLines = 1
        )
    }
}

/** Ô màu của kênh, viết tắt theo tên (ví dụ "Âm thanh – Ánh sáng" → "ÂA"). */
@Composable
fun ChannelBadge(name: String, color: Color, modifier: Modifier = Modifier, size: Dp = 30.dp) {
    IosBadge(channelInitials(name), color, modifier, size)
}

/** Nút kiểu iOS cao 50dp: [filled] = nền xanh chữ trắng, ngược lại nền ô trắng chữ màu. */
@Composable
fun IosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    color: Color = Pal.tint,
    enabled: Boolean = true,
) {
    val bg = when {
        !enabled -> Pal.fill
        filled -> color
        else -> Pal.cell
    }
    val fg = when {
        !enabled -> Pal.secondaryLabel
        filled -> Color.White
        else -> color
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = IosType.BodySemibold, color = fg, textAlign = TextAlign.Center)
    }
}

/** Thanh chọn 2–3 mục kiểu iOS (Segmented control). */
@Composable
fun IosSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Pal.fill)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isSelected) Pal.cell else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = IosType.Footnote.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal),
                    color = Pal.label
                )
            }
        }
    }
}

/**
 * Ô nhập trong nhóm kiểu iOS: chữ nhập ở trên, nhãn nhỏ màu xám bên dưới, nút ⓧ xoá nhanh.
 */
@Composable
fun IosTextFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    showDivider: Boolean = true,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    autoFocus: Boolean = false,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
) {
    val focusRequester = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    if (autoFocus) {
        androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    }
    var fieldValue by rememberEndCursorState(value)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Box {
                    if (fieldValue.text.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, style = IosType.Body, color = Pal.tertiaryLabel)
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = fieldValue,
                        onValueChange = {
                            fieldValue = it
                            if (it.text != value) onValueChange(it.text)
                        },
                        singleLine = true,
                        textStyle = IosType.Body.copy(color = Pal.label),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Pal.tint),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                    )
                }
                Text(label, style = IosType.Caption, color = Pal.secondaryLabel)
            }
            if (value.isNotEmpty()) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(role = Role.Button) { onValueChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Text("ⓧ", style = IosType.Body, color = Pal.tertiaryLabel)
                }
            }
        }
        if (showDivider) {
            Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(Pal.separator))
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Modifier.iosCombinedClick(onClick: () -> Unit, onLongClick: () -> Unit): Modifier =
    this.then(Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick))

/** Khoảng trống chuẩn giữa các nhóm. */
val IosContentPadding = PaddingValues(bottom = 24.dp)
