package com.spatialmath.hanoi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.spatialmath.hanoi.core.Adventure
import com.spatialmath.hanoi.core.Board

/** A faithful miniature of the actual starting board, not a generic decorative illustration. */
@Composable
internal fun BoardThumbnail(board: Board, modifier: Modifier = Modifier) {
    val colors = listOf(
        KidsColors.diskCoral, KidsColors.sky, KidsColors.diskGold, KidsColors.diskMint,
        KidsColors.trailViolet, KidsColors.violet, KidsColors.peach,
    )
    Canvas(modifier.semantics { contentDescription = "${board.diskCount} 个圆环的局面预览" }) {
        val w = size.width
        val h = size.height
        for (column in 0..2) {
            val x = w * (.18f + column * .32f)
            drawOval(if (column == 2) KidsColors.mint else KidsColors.lilac,
                Offset(x - w * .125f, h * .78f), Size(w * .25f, h * .15f))
            drawRoundRect(KidsColors.pegWood, Offset(x - w * .01f, h * .15f), Size(w * .02f, h * .64f), CornerRadius(w * .01f))
            board.rod(column).forEachIndexed { index, disk ->
                val width = w * (.075f + disk * .027f)
                val y = h * .7f - index * h * .145f
                drawRoundRect(colors[disk - 1].copy(alpha = .20f), Offset(x - width / 2, y + h * .04f), Size(width, h * .125f), CornerRadius(h * .065f))
                drawRoundRect(Brush.verticalGradient(listOf(colors[disk - 1].copy(alpha = .75f), colors[disk - 1])),
                    Offset(x - width / 2, y), Size(width, h * .125f), CornerRadius(h * .065f))
                drawLine(Color.White.copy(alpha = .65f), Offset(x - width * .29f, y + h * .035f), Offset(x + width * .29f, y + h * .035f), h * .015f)
            }
        }
    }
}

@Composable
internal fun IslandProgress(done: Set<Int>, modifier: Modifier = Modifier, total: Int = Adventure.levels.size) {
    val visibleSteps = minOf(total, 12)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(visibleSteps) { index ->
                val threshold = ((index + 1) * total + visibleSteps - 1) / visibleSteps
                Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp))
                    // design-style: design-surface stars-text
                    .background(if (done.size >= threshold) KidsColors.goalGreen else KidsColors.outline)
                    .semantics { contentDescription = "完成 $threshold 关时点亮的成长格" })
            }
        }
        Text("已完成 ${done.size} / $total 关", color = KidsColors.violet, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun IslandHero(title: String, subtitle: String, completed: Int, stars: Int) {
    Column(Modifier.fillMaxWidth()
        // design-style: design-surface best-text
        .background(Brush.linearGradient(listOf(KidsColors.lilac, KidsColors.sky)), RoundedCornerShape(30.dp))
        .padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            StarFriend(Modifier.size(76.dp), celebrating = completed >= Adventure.levels.size)
            Column(Modifier.weight(1f)) {
                Text(title, color = KidsColors.ink, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = KidsColors.muted, fontSize = 20.sp)
            }
            Text("★ $stars", color = KidsColors.violet, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun PlayModeCard(title: String, subtitle: String, fill: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(24.dp))
        // design-style: design-surface free-3
        .background(Brush.verticalGradient(listOf(Color.White, fill)))
        .spatialHoverEffect()
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, color = KidsColors.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(7.dp))
        Text(subtitle, color = KidsColors.muted, fontSize = 19.sp)
    }
}
