package app.lawnchair.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.components.layout.BottomSpacer
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ModalBottomSheetContent(
    buttons: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    content: @Composable (() -> Unit)? = null,
) {
    val contentPadding = Modifier.padding(start = 20.dp, top = 14.dp, end = 20.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .safeDrawingPadding(),
    ) {
        title?.let {
            Box(
                modifier = Modifier
                    .padding(start = 20.dp, end = 20.dp)
                    .expressiveEntrance(index = 0, slideDistanceDp = 10.dp),
            ) {
                val textStyle = MaterialTheme.typography.headlineSmallEmphasized
                ProvideTextStyle(textStyle, title)
            }
        }
        text?.let {
            Box(
                modifier = contentPadding.expressiveEntrance(index = 1, slideDistanceDp = 12.dp),
            ) {
                val textStyle = MaterialTheme.typography.bodyMedium
                ProvideTextStyle(textStyle, text)
            }
        }
        content?.let {
            Box(
                modifier = Modifier
                    .padding(top = if (title != null || text != null) 16.dp else 0.dp)
                    .expressiveEntrance(index = 1, slideDistanceDp = 14.dp),
            ) {
                content()
            }
        }
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .fillMaxWidth()
                .expressiveEntrance(index = 2, slideDistanceDp = 10.dp),
        ) {
            buttons()
            BottomSpacer()
        }
    }
}
