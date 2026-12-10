package app.lawnchair.ui.preferences.components

import android.R as AndroidR
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.ui.ModalBottomSheetContent
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.util.LocalBottomSheetHandler
import app.lawnchair.views.overlay.FullScreenOverlayMode
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import kotlinx.coroutines.launch

val overlayOptions = listOf(
    FullScreenOverlayMode.NONE,
    FullScreenOverlayMode.SUCK_IN,
    FullScreenOverlayMode.FADE_IN,
)

@Composable
fun OverlayHandlerPreference(
    adapter: PreferenceAdapter<FullScreenOverlayMode>,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Animation,
) {
    val scope = rememberCoroutineScope()
    val bottomSheetHandler = LocalBottomSheetHandler.current
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)

    val currentConfig = adapter.state.value

    fun onSelect(option: FullScreenOverlayMode) {
        scope.launch {
            adapter.onChange(option)
        }
    }

    PreferenceTemplate(
        title = { Text(text = label) },
        modifier = modifier,
        icon = icon,
        defaultIcon = Icons.Rounded.Animation,
        description = { Text(text = stringResource(currentConfig.labelRes)) },
        endWidget = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = {
            mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
            bottomSheetHandler.show {
                ModalBottomSheetContent(
                    title = { Text(label) },
                    buttons = {
                        OutlinedButton(
                            onClick = { bottomSheetHandler.hide() },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(text = stringResource(id = AndroidR.string.cancel))
                        }
                    },
                ) {
                    LazyColumn {
                        items(overlayOptions) { option ->
                            val selected = currentConfig == option
                            Surface(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                } else {
                                    Color.Transparent
                                },
                            ) {
                                PreferenceTemplate(
                                    title = { Text(text = stringResource(option.labelRes)) },
                                    onClick = {
                                        mMSDLPlayerWrapper.playToken(MSDLToken.TAP_LOW_EMPHASIS)
                                        bottomSheetHandler.hide()
                                        onSelect(option)
                                    },
                                    startWidget = {
                                        RadioButton(
                                            selected = selected,
                                            onClick = null,
                                        )
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}
