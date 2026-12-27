package com.zzxxzzxxzx.zxlauncher.effects

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetRefreshInterval
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSurfaceStyle
import kotlinx.coroutines.launch

/**
 * Confirmation-gated importer for `.zxpreset` / `ZXP1_` / `zxlauncher://import-preset?data=...` recipes.
 * Never applies settings silently on launch.
 */
@Keep
class PresetRecipeImportActivity : ComponentActivity() {

    private var initialInputState by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initialInputState = intent?.data?.toString()
            ?: intent?.getStringExtra(EXTRA_RAW_RECIPE)
            ?: ""

        setContent {
            LawnchairTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    PresetRecipeImportScreen(
                        initialInput = initialInputState,
                        onClose = { finish() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        initialInputState = intent.data?.toString()
            ?: intent.getStringExtra(EXTRA_RAW_RECIPE)
            ?: initialInputState
    }

    companion object {
        const val EXTRA_RAW_RECIPE = "zx_raw_preset_recipe"

        @JvmStatic
        @JvmOverloads
        fun launch(context: Context, rawRecipe: String? = null) {
            runCatching {
                val intent = Intent(context, PresetRecipeImportActivity::class.java).apply {
                    if (!rawRecipe.isNullOrBlank()) {
                        putExtra(EXTRA_RAW_RECIPE, rawRecipe)
                    }
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
            }
        }
    }
}

@Composable
private fun PresetRecipeImportScreen(
    initialInput: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var rawInput by remember(initialInput) { mutableStateOf(initialInput) }
    val decoded = remember(rawInput) { PresetRecipeCodec.decode(rawInput) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            M3TonalIconContainer(
                icon = Icons.Rounded.QrCodeScanner,
                emphasized = true,
            )
            Column {
                Text(
                    text = stringResource(R.string.zx_preset_import_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.zx_preset_import_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        OutlinedTextField(
            value = rawInput,
            onValueChange = { rawInput = it },
            label = { Text(stringResource(R.string.zx_preset_import_input_label)) },
            placeholder = { Text(stringResource(R.string.zx_preset_import_input_hint)) },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        if (rawInput.isNotBlank() && decoded == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.zx_preset_import_invalid),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        if (decoded != null) {
            val surfaceStyle = ZxWidgetSurfaceStyle.fromKey(decoded.ws)
            val refreshLabel = stringResource(WidgetRefreshInterval.fromKey(decoded.wr).labelRes)
            val glowSummary = if (decoded.ge) {
                "${decoded.gs} • ${decoded.gp} • ${decoded.gw}dp"
            } else {
                stringResource(R.string.qs_tile_state_off)
            }
            val blurSummary = if (decoded.be) {
                "${decoded.bi}%"
            } else {
                stringResource(R.string.qs_tile_state_off)
            }

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = decoded.n,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    RecipePreviewRow(
                        icon = Icons.Rounded.AutoAwesome,
                        label = stringResource(R.string.zx_edge_glow_section),
                        value = glowSummary,
                    )
                    RecipePreviewRow(
                        icon = Icons.Rounded.BlurOn,
                        label = stringResource(R.string.background_blur_title),
                        value = blurSummary,
                    )
                    RecipePreviewRow(
                        icon = Icons.Rounded.Widgets,
                        label = stringResource(R.string.zx_widget_style_title),
                        value = stringResource(surfaceStyle.labelRes),
                    )
                    RecipePreviewRow(
                        icon = Icons.Rounded.BatterySaver,
                        label = stringResource(R.string.zx_widget_refresh_interval_title),
                        value = refreshLabel,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) {
                Text(stringResource(android.R.string.cancel))
            }
            Spacer(modifier = Modifier.weight(1f))
            FilledTonalButton(
                onClick = {
                    val recipe = decoded ?: return@FilledTonalButton
                    val mode = PresetRecipeCodec.toPresetMode(recipe)
                    PresetModeManager.saveCustomPreset(context, mode, setActive = false)
                    ZXHaptics.confirm(view)
                    Toast.makeText(
                        context,
                        context.getString(R.string.zx_preset_import_saved_toast, mode.name),
                        Toast.LENGTH_SHORT,
                    ).show()
                    onClose()
                },
                enabled = decoded != null,
            ) {
                Text(stringResource(R.string.zx_preset_import_save_only))
            }
            Button(
                onClick = {
                    val recipe = decoded ?: return@Button
                    val mode = PresetRecipeCodec.toPresetMode(recipe)
                    scope.launch {
                        PresetModeManager.saveCustomPreset(context, mode, setActive = true)
                        PresetModeManager.applyPreset(context, mode)
                        ZXHaptics.confirm(view)
                        Toast.makeText(
                            context,
                            context.getString(R.string.zx_presets_applied_toast, mode.name),
                            Toast.LENGTH_SHORT,
                        ).show()
                        onClose()
                    }
                },
                enabled = decoded != null,
            ) {
                Text(stringResource(R.string.zx_preset_import_apply_btn))
            }
        }
    }
}

@Composable
private fun RecipePreviewRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
