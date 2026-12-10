package com.zzxxzzxxzx.zxlauncher.privacy

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.applock.AppLockManager
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlin.math.roundToInt

/**
 * Hidden Space & Decoy Mode Activity.
 * - Biometric auth or Master PIN opens the real hidden apps.
 * - Decoy PIN opens an identical-looking Decoy Space containing only ordinary decoy apps.
 */
@Keep
class HiddenSpaceActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HiddenSpaceStorage.ensureLoaded(this)

        setContent {
            LawnchairTheme {
                HiddenSpaceRoot(onClose = { finish() })
            }
        }
    }

    companion object {
        @JvmStatic
        fun launch(context: Context) {
            runCatching {
                val intent = Intent(context, HiddenSpaceActivity::class.java).apply {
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
private fun HiddenSpaceRoot(
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val config by HiddenSpaceStorage.state.collectAsState()

    val hasAnyPin = config.masterPinHash.isNotEmpty() || config.decoyPinHash.isNotEmpty()
    val requiresGate = config.requireBiometric || hasAnyPin

    var unlockState by remember(requiresGate) {
        mutableStateOf(
            if (requiresGate) HiddenSpaceUnlockResult.DENIED else HiddenSpaceUnlockResult.REAL_SPACE,
        )
    }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var autoBiometricLaunched by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Re-lock Hidden Space whenever the Activity goes to background or screen turns off.
    DisposableEffect(lifecycleOwner, requiresGate) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && requiresGate) {
                unlockState = HiddenSpaceUnlockResult.DENIED
                pinInput = ""
                pinError = false
                autoBiometricLaunched = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val biometricLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            ZXHaptics.confirm(view)
            unlockState = HiddenSpaceUnlockResult.REAL_SPACE
        } else {
            ZXHaptics.reject(view)
        }
    }

    LaunchedEffect(config.requireBiometric, hasAnyPin, unlockState) {
        if (unlockState == HiddenSpaceUnlockResult.DENIED &&
            config.requireBiometric &&
            !hasAnyPin &&
            !autoBiometricLaunched
        ) {
            autoBiometricLaunched = true
            biometricLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(android.R.string.cancel),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = stringResource(R.string.zx_hidden_space_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = unlockState,
            transitionSpec = {
                (scaleIn(
                    initialScale = 0.92f,
                    animationSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                ) + fadeIn(
                    animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                )) togetherWith (scaleOut(
                    targetScale = 0.96f,
                    animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                ) + fadeOut(
                    animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                ))
            },
            label = "hidden_space_unlock_transition",
        ) { currentUnlockState ->
        if (currentUnlockState == HiddenSpaceUnlockResult.DENIED) {
            HiddenSpaceUnlockGate(
                showPinInput = hasAnyPin,
                showBiometricButton = config.requireBiometric,
                pinInput = pinInput,
                pinError = pinError,
                shakeTrigger = shakeTrigger,
                onPinChange = {
                    pinInput = it.filter(Char::isDigit).take(8)
                    pinError = false
                },
                onSubmitPin = {
                    val eval = HiddenSpaceStorage.evaluatePin(context, pinInput)
                    if (eval == HiddenSpaceUnlockResult.DENIED) {
                        pinError = true
                        shakeTrigger++
                        ZXHaptics.reject(view)
                    } else {
                        pinError = false
                        ZXHaptics.confirm(view)
                        unlockState = eval
                    }
                },
                onLaunchBiometric = {
                    ZXHaptics.contextClick(view)
                    biometricLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
            )
        } else {
            val targetPackages = when (currentUnlockState) {
                HiddenSpaceUnlockResult.REAL_SPACE -> config.hiddenPackages
                HiddenSpaceUnlockResult.DECOY_SPACE -> config.decoyPackages - config.hiddenPackages
                HiddenSpaceUnlockResult.DENIED -> emptySet()
            }

            val apps = remember(targetPackages) {
                HiddenSpaceStorage.resolveAppsByPackages(context, targetPackages)
            }

            if (apps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.zx_hidden_space_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        HiddenSpaceAppTile(
                            app = app,
                            onClick = {
                                ZXHaptics.clockTick(view)
                                val appContext = context.applicationContext
                                val launchIntent = appContext.packageManager
                                    .getLaunchIntentForPackage(app.packageName)
                                if (launchIntent != null) {
                                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    AppLockManager.launchWithAppLock(appContext, app.packageName) {
                                        runCatching { appContext.startActivity(launchIntent) }
                                    }
                                    onClose()
                                }
                            },
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun HiddenSpaceUnlockGate(
    showPinInput: Boolean,
    showBiometricButton: Boolean,
    pinInput: String,
    pinError: Boolean,
    shakeTrigger: Int,
    onPinChange: (String) -> Unit,
    onSubmitPin: () -> Unit,
    onLaunchBiometric: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val shakeOffsetPx = remember { Animatable(0f) }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0 && expressiveEnabled) {
            shakeOffsetPx.snapTo(0f)
            val offsets = listOf(-28f, 26f, -18f, 12f, 0f)
            for (target in offsets) {
                shakeOffsetPx.animateTo(
                    targetValue = target,
                    animationSpec = ZXMotionSpecs.expressiveShakeSpring(),
                )
            }
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(shakeOffsetPx.value.roundToInt(), 0) },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.zx_hidden_space_unlock_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Text(
                    text = stringResource(R.string.zx_hidden_space_unlock_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (showPinInput) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = onPinChange,
                        label = { Text(stringResource(R.string.zx_hidden_space_pin_hint)) },
                        singleLine = true,
                        isError = pinError,
                        supportingText = if (pinError) {
                            { Text(stringResource(R.string.zx_hidden_space_pin_invalid)) }
                        } else {
                            null
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onSubmitPin() }),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = onSubmitPin,
                        enabled = pinInput.length >= 4,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(stringResource(R.string.zx_hidden_space_unlock_pin_btn))
                    }
                }

                if (showBiometricButton) {
                    Spacer(modifier = Modifier.height(2.dp))
                    FilledTonalButton(
                        onClick = onLaunchBiometric,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(20.dp),
                        )
                        Text(stringResource(R.string.zx_hidden_space_unlock_biometric_btn))
                    }
                }
            }
        }
    }
}

@Composable
private fun HiddenSpaceAppTile(
    app: InstalledAppItem,
    onClick: () -> Unit,
) {
    val iconBitmap = remember(app.packageName) {
        runCatching { app.icon?.toBitmap(128, 128)?.asImageBitmap() }.getOrNull()
    }
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .expressivePressScale(
                interactionSource = interactionSource,
                pressedScale = ZXMotionSpecs.PRESS_SCALE_TILE,
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = app.label,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = app.label,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
