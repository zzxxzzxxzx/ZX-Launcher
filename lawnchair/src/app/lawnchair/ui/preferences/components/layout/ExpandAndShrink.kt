package app.lawnchair.ui.preferences.components.layout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

/**
 * Animates the appearance and disappearance of [content] via Material 3 Expressive
 * spatial spring expanding and shrinking transitions.
 * @param visible Defines whether the content should be visible
 * @param content Content to appear or disappear based on the value of [visible]
 */
@Composable
fun ExpandAndShrink(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(
            animationSpec = ZXMotionSpecs.defaultSpatialSpec(
                enabled = expressiveEnabled,
                durationScale = durationScale,
                visibilityThreshold = IntSize(1, 1),
            ),
        ) + fadeIn(
            animationSpec = ZXMotionSpecs.fastEffectsSpec(
                enabled = expressiveEnabled,
                durationScale = durationScale,
            ),
        ),
        exit = shrinkVertically(
            animationSpec = ZXMotionSpecs.fastSpatialSpec(
                enabled = expressiveEnabled,
                durationScale = durationScale,
                visibilityThreshold = IntSize(1, 1),
            ),
        ) + fadeOut(
            animationSpec = ZXMotionSpecs.fastEffectsSpec(
                enabled = expressiveEnabled,
                durationScale = durationScale,
            ),
        ),
        content = content,
        modifier = modifier,
    )
}
