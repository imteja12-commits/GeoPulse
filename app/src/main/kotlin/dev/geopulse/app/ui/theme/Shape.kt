package dev.geopulse.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val GeoPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

object GeoRadius {
    val tile = 10.dp
    val control = 12.dp
    val card = 14.dp
    val sheet = 20.dp
}

object GeoSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val cardPadding = 16.dp
    val heroCardPadding = 20.dp
    val screenHorizontal = 16.dp
    val screenVertical = 16.dp
    val sectionGap = 20.dp
    val minTouchTarget = 48.dp
    val lg = 24.dp
    val xl = 32.dp
    val fabBottomInset = 104.dp
    val maxContentWidth = 760.dp
}
