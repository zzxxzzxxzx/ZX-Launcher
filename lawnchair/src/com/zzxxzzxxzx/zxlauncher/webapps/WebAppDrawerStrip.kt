package com.zzxxzzxxzx.zxlauncher.webapps

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics

/**
 * Compact Material 3 strip displaying Web App shortcuts assigned to the currently selected
 * App Drawer Custom Tab so users can launch them just like regular apps.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WebAppDrawerStrip(
    shortcuts: List<WebAppShortcut>,
    modifier: Modifier = Modifier,
) {
    if (shortcuts.isEmpty()) return

    val context = LocalContext.current
    val view = LocalView.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.webapp_drawer_strip_title),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(shortcuts, key = { it.id }) { shortcut ->
                    val imageBitmap by produceState<ImageBitmap?>(
                        initialValue = null,
                        key1 = shortcut.faviconBase64,
                    ) {
                        value = WebAppIconHelper.decodeFaviconImageBitmap(shortcut.faviconBase64)
                    }
                    val bgColor = if (shortcut.backgroundColorArgb != 0L) {
                        Color(shortcut.backgroundColorArgb)
                    } else {
                        primaryColor
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = {
                                    ZXHaptics.contextClick(view)
                                    val opened = WebAppPinManager.openWebApp(
                                        context = context,
                                        shortcut = shortcut,
                                        toolbarColor = primaryColor.toArgb(),
                                    )
                                    if (!opened) {
                                        Toast.makeText(
                                            context,
                                            R.string.webapp_open_failed,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                                onLongClick = {
                                    ZXHaptics.confirm(view)
                                    val pinResult = WebAppPinManager.pinToHomeScreen(
                                        context = context,
                                        shortcut = shortcut,
                                        fallbackPrimaryColor = primaryColor.toArgb(),
                                    )
                                    val msgRes = if (pinResult == PinShortcutResult.REQUESTED) {
                                        R.string.webapp_pin_requested_toast
                                    } else {
                                        R.string.webapp_pin_fallback_message
                                    }
                                    Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
                                },
                            )
                            .padding(vertical = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bgColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            val resolvedBitmap = imageBitmap
                            if (resolvedBitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                        .padding(3.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        bitmap = resolvedBitmap,
                                        contentDescription = shortcut.label,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = WebAppIconHelper.presetImageVector(shortcut.iconPresetId),
                                    contentDescription = shortcut.label,
                                    tint = onPrimaryColor,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = shortcut.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
