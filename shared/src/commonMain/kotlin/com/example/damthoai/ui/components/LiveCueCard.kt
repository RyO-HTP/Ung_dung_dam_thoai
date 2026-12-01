package com.example.damthoai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.damthoai.data.LiveCue
import com.example.damthoai.ui.theme.Pal

/**
 * Thẻ Live Cue kiểu iOS: nền ô trắng, vạch cam bên trái, nhãn "LIVE CUE · <thời gian>".
 * [onDismiss] = null thì không hiện nút ✕.
 */
@Composable
fun LiveCueCard(
    cue: LiveCue,
    modifier: Modifier = Modifier,
    timeLabel: String = "đang diễn",
    onDismiss: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(10.dp))
            .background(Pal.cell),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(Pal.orange))
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 10.dp, bottom = 10.dp)) {
            Text("LIVE CUE · ${timeLabel.uppercase()}", style = IosType.CaptionBold, color = Pal.orange)
            Spacer(Modifier.height(2.dp))
            if (cue.title.isNotBlank() && cue.title != cue.message) {
                Text(cue.title, style = IosType.Subhead.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Pal.label)
            }
            Text(cue.message, style = IosType.Subhead, color = Pal.label)
        }
        if (onDismiss != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .semantics { contentDescription = "Ẩn Live Cue" }
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text("✕", style = IosType.Subhead, color = Pal.secondaryLabel)
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}
