package dev.geopulse.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val GeoPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object GeoSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val cardPadding = 20.dp
    val screenHorizontal = 20.dp
    val screenVertical = 20.dp
    val sectionGap = 24.dp
    val lg = 24.dp
    val xl = 32.dp
    val fabBottomInset = 112.dp
    val maxContentWidth = 760.dp
}
