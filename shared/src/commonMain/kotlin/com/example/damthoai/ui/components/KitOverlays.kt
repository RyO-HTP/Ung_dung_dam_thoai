package com.example.damthoai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.DamType
import com.example.damthoai.ui.theme.DialogBg
import com.example.damthoai.ui.theme.GhostBtnBg
import com.example.damthoai.ui.theme.GhostBtnBorder
import com.example.damthoai.ui.theme.PrimaryBrush
import com.example.damthoai.ui.theme.Scrim
import com.example.damthoai.ui.theme.SheetBg
import com.example.damthoai.ui.theme.SheetShape
import com.example.damthoai.ui.theme.TextPrimary
import com.example.damthoai.ui.theme.TextSecondary
import com.example.damthoai.ui.theme.DangerBrush
import com.example.damthoai.ui.theme.DialogShape
import com.example.damthoai.ui.theme.Pal
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.text.style.TextAlign

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KitBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = SheetShape,
        containerColor = Pal.groupedBg,
        scrimColor = Scrim,
        dragHandle = {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Pal.tertiaryLabel)
            )
        },
        content = content
    )
}

/** Hộp thoại kiểu iOS: tiêu đề, mô tả ở giữa; hai nút ngang ngăn bởi đường kẻ mảnh. */
@Composable
fun KitDialog(
    title: String,
    description: String,
    primaryButtonText: String,
    secondaryButtonText: String,
    onPrimaryClick: () -> Unit,
    onDismissRequest: () -> Unit,
    primaryBrush: Brush = PrimaryBrush
) {
    val destructive = primaryBrush == DangerBrush
    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .width(280.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Pal.cell)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(title, color = Pal.label, style = IosType.BodySemibold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(description, color = Pal.label, style = IosType.Footnote, textAlign = TextAlign.Center)
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(Pal.separator))
            Row(Modifier.fillMaxWidth().height(44.dp)) {
                DialogActionButton(secondaryButtonText, onDismissRequest, Modifier.weight(1f), bold = false, color = Pal.tint)
                Box(Modifier.width(0.5.dp).fillMaxHeight().background(Pal.separator))
                DialogActionButton(primaryButtonText, onPrimaryClick, Modifier.weight(1f), bold = true, color = if (destructive) Pal.red else Pal.tint)
            }
        }
    }
}

@Composable
private fun DialogActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    bold: Boolean,
    color: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = modifier.fillMaxHeight().clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = color, style = if (bold) IosType.BodySemibold else IosType.Body)
    }
}

@Preview
@Composable
private fun KitBottomSheetPreview() {
    DamThoaiTheme {
        KitBottomSheet(onDismissRequest = {}) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Tùy chọn kênh", color = TextPrimary, style = DamType.Heading)
                Text("Nội dung bottom sheet", color = TextSecondary, style = DamType.Body)
            }
        }
    }
}

@Preview
@Composable
private fun KitDialogPrimaryPreview() {
    DamThoaiTheme {
        KitDialog(
            title = "Xác nhận thao tác",
            description = "Bạn có chắc chắn muốn tiếp tục?",
            primaryButtonText = "Tiếp tục",
            secondaryButtonText = "Hủy",
            onPrimaryClick = {},
            onDismissRequest = {}
        )
    }
}

@Preview
@Composable
private fun KitDialogDangerPreview() {
    DamThoaiTheme {
        KitDialog(
            title = "Xóa thành viên",
            description = "Thành viên sẽ bị xóa khỏi sự kiện.",
            primaryButtonText = "Xóa",
            secondaryButtonText = "Hủy",
            onPrimaryClick = {},
            onDismissRequest = {},
            primaryBrush = DangerBrush
        )
    }
}
