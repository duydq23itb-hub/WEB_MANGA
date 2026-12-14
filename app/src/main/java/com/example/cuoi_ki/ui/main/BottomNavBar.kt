package com.example.cuoi_ki.ui.main

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon

private val NavBarColor = Color(0xFF0A112C)

private data class NavItem(val label: String, val iconUrl: String)

private val navItems = listOf(
    NavItem("Trang chủ", AssetLinks.NAV_HOME),
    NavItem("Đề xuất", AssetLinks.NAV_RECOMMEND),
    NavItem("Thư viện", AssetLinks.NAV_LIBRARY),
    NavItem("Trang cá nhân", AssetLinks.NAV_PROFILE)
)

// ---- Kích thước (dp) ----
private val BarHeight = 62.dp          // chiều cao thanh hình chữ nhật
private val Overhang = 22.dp           // phần vòng tròn nhô lên trên thanh
private val CircleSize = 44.dp         // đường kính vòng tròn
private val CircleTop = 6.dp           // vòng tròn cách đỉnh vùng vẽ
private val BarCorner = 18.dp          // bo góc thanh
private val NotchHalfWidth = 40.dp     // nửa bề rộng miệng chỗ khuyết
private val NotchDepth = 36.dp         // độ sâu chỗ khuyết

/**
 * Thanh điều hướng dưới: hình chữ nhật bo góc, tab đang chọn nằm trong vòng tròn
 * và thanh bị khuyết tròn quanh vòng tròn. Chọn tab khác thì cả hai trượt tới đó.
 */
@Composable
fun BottomNavBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(BarHeight + Overhang)
    ) {
        val tabWidth = maxWidth / navItems.size
        val targetCenter = tabWidth * selectedIndex + tabWidth / 2

        // Vị trí tâm vòng tròn + chỗ khuyết (chuyển động mượt khi đổi tab)
        val centerX by animateDpAsState(
            targetValue = targetCenter,
            animationSpec = spring(
                dampingRatio = 0.75f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "notchCenter"
        )

        // 1) Nền thanh có chỗ khuyết
        Canvas(modifier = Modifier.fillMaxSize()) {
            val top = Overhang.toPx()
            val cx = centerX.toPx()
            val halfW = NotchHalfWidth.toPx()
            val depth = NotchDepth.toPx()
            val corner = BarCorner.toPx()

            val barPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = top,
                        right = size.width,
                        bottom = size.height,
                        cornerRadius = CornerRadius(corner, corner)
                    )
                )
            }

            // Hình "cái bát" sẽ bị cắt khỏi thanh
            val notchPath = Path().apply {
                moveTo(cx - halfW, top - 4.dp.toPx())
                lineTo(cx - halfW, top)
                cubicTo(
                    cx - halfW + 18.dp.toPx(), top,
                    cx - 26.dp.toPx(), top + depth,
                    cx, top + depth
                )
                cubicTo(
                    cx + 26.dp.toPx(), top + depth,
                    cx + halfW - 18.dp.toPx(), top,
                    cx + halfW, top
                )
                lineTo(cx + halfW, top - 4.dp.toPx())
                close()
            }

            val result = Path.combine(PathOperation.Difference, barPath, notchPath)
            drawPath(path = result, color = NavBarColor)
        }

        // 2) Các tab (icon + chữ). Tab đang chọn ẩn đi vì đã nằm trong vòng tròn
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(BarHeight)
        ) {
            navItems.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val alpha by animateFloatAsState(
                    targetValue = if (selected) 0f else 1f,
                    label = "tabAlpha"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(index) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    RemoteIcon(
                        url = item.iconUrl,
                        size = 24.dp,
                        modifier = Modifier.alpha(alpha),
                        contentDescription = item.label
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.label,
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alpha(alpha)
                    )
                }
            }
        }

        // 3) Vòng tròn chứa icon của tab đang chọn
        Box(
            modifier = Modifier
                .offset(x = centerX - CircleSize / 2, y = CircleTop)
                .size(CircleSize)
                .clip(CircleShape)
                .background(NavBarColor),
            contentAlignment = Alignment.Center
        ) {
            RemoteIcon(
                url = navItems[selectedIndex].iconUrl,
                size = 24.dp,
                contentDescription = navItems[selectedIndex].label
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF3D578D, widthDp = 375)
@Composable
private fun BottomNavBarPreview() {
    BottomNavBar(selectedIndex = 1, onSelect = {})
}