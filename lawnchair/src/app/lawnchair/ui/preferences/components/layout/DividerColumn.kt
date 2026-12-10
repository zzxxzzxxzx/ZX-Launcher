package app.lawnchair.ui.preferences.components.layout

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun DividerColumn(
    modifier: Modifier = Modifier,
    color: Color = Color.Transparent,
    thickness: Dp = 0.dp,
    startIndent: Dp = 0.dp,
    endIndent: Dp = 0.dp,
    dividersToSkip: Int = 0,
    content: @Composable () -> Unit,
) {
    val state = remember { DividersState() }
    val density = LocalDensity.current
    val thicknessPx = with(density) { thickness.toPx() }
    val startIndentPx = with(density) { (startIndent).toPx() }
    val endIndentPx = with(density) { (endIndent).toPx() }
    Layout(
        modifier = modifier
            .drawDividers(state, color, thicknessPx, startIndentPx, endIndentPx),
        content = content,
    ) { measurables, constraints ->
        // Don't constrain child views further, measure them with given constraints
        // List of measured children
        val placeables = measurables.map { measurable ->
            // Measure each children
            measurable.measure(constraints)
        }

        val width = constraints.maxWidth
        val visibleCount = placeables.count { it.height > 0 }
        val dividerCount = (visibleCount - 1 - dividersToSkip).coerceAtLeast(0)
        val dividersHeight = thicknessPx.roundToInt() * dividerCount
        val height = placeables.sumOf { it.height } + dividersHeight

        layout(width, height) {
            val dividerPositions = mutableListOf<Int>()
            // Track the y co-ord we have placed children up to
            var yPosition = 0
            var visibleIndex = 0

            // Place children in the parent layout
            placeables.forEach { placeable ->
                if (placeable.height > 0) {
                    if (visibleIndex > dividersToSkip) {
                        dividerPositions.add(yPosition)
                        yPosition += thicknessPx.roundToInt()
                    }
                    placeable.placeRelative(x = 0, y = yPosition)
                    yPosition += placeable.height
                    visibleIndex++
                } else {
                    placeable.placeRelative(x = 0, y = yPosition)
                }
            }

            state.dividerPositions = dividerPositions
        }
    }
}

private fun Modifier.drawDividers(
    state: DividersState,
    color: Color,
    thickness: Float,
    startIndentPx: Float,
    endIndentPx: Float,
): Modifier {
    return drawBehind {
        state.dividerPositions.forEach { yPos ->
            drawRect(
                color = color,
                topLeft = Offset(startIndentPx, yPos.toFloat()),
                size = Size(size.width - startIndentPx - endIndentPx, thickness),
            )
        }
    }
}

private class DividersState {
    var dividerPositions by mutableStateOf(emptyList<Int>())
}
