package com.zzxxzzxxzx.zxlauncher.privacy

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Lock
import java.lang.ref.WeakReference
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import com.zzxxzzxxzx.zxlauncher.ui.cache.rememberCachedAppIcon
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import androidx.compose.ui.graphics.graphicsLayer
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
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        activeInstance = WeakReference(this)
        HiddenSpaceStorage.ensureLoaded(this)
        SecurityLogStorage.ensureLoaded(this)

        setContent {
            LawnchairTheme {
                HiddenSpaceRoot(onClose = { finish() })
            }
        }
    }

    override fun onDestroy() {
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var activeInstance: WeakReference<HiddenSpaceActivity>? = null

        @JvmStatic
        fun closeActiveInstance() {
            activeInstance?.get()?.let { activity ->
                if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.runOnUiThread { activity.finish() }
                }
            }
        }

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
    var isVerifyingPin by remember { mutableStateOf(false) }
    var lockoutRemainingSec by remember {
        mutableIntStateOf(((HiddenSpaceStorage.getRemainingLockoutMs(context) + 999L) / 1000L).toInt())
    }
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lockoutRemainingSec) {
        if (lockoutRemainingSec > 0) {
            delay(1000L)
            lockoutRemainingSec = ((HiddenSpaceStorage.getRemainingLockoutMs(context) + 999L) / 1000L).toInt()
        }
    }

    // Re-lock Hidden Space whenever the Activity stops, screen turns off, or Panic Lock fires.
    ObserveSecurityLifecycle(enableFlagSecure = true) {
        if (requiresGate) {
            unlockState = HiddenSpaceUnlockResult.DENIED
            pinInput = ""
            pinError = false
            autoBiometricLaunched = false
        }
    }

    val biometricLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            HiddenSpaceStorage.clearPinLockout(context)
            lockoutRemainingSec = 0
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
            val isDeviceSecure = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
            if (isDeviceSecure) {
                autoBiometricLaunched = true
                biometricLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                com.zzxxzzxxzx.zxlauncher.ui.m3.SettingsBackButton(
                    onClick = onClose,
                    contentDescription = stringResource(android.R.string.cancel),
                )
                Text(
                    text = stringResource(R.string.zx_hidden_space_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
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
                lockoutRemainingSec = lockoutRemainingSec,
                isVerifyingPin = isVerifyingPin,
                shakeTrigger = shakeTrigger,
                onPinChange = {
                    if (lockoutRemainingSec == 0 && !isVerifyingPin) {
                        pinInput = it.filter(Char::isDigit).take(8)
                        pinError = false
                    }
                },
                onSubmitPin = {
                    if (isVerifyingPin || pinInput.length < 4) return@HiddenSpaceUnlockGate
                    val currentRemaining = ((HiddenSpaceStorage.getRemainingLockoutMs(context) + 999L) / 1000L).toInt()
                    if (currentRemaining > 0) {
                        lockoutRemainingSec = currentRemaining
                        pinError = true
                        shakeTrigger++
                        ZXHaptics.reject(view)
                        return@HiddenSpaceUnlockGate
                    }
                    val submitted = pinInput
                    isVerifyingPin = true
                    coroutineScope.launch {
                        val eval = withContext(Dispatchers.Default) {
                            HiddenSpaceStorage.evaluatePin(context, submitted)
                        }
                        isVerifyingPin = false
                        if (eval == HiddenSpaceUnlockResult.DENIED) {
                            lockoutRemainingSec = ((HiddenSpaceStorage.getRemainingLockoutMs(context) + 999L) / 1000L).toInt()
                            pinError = true
                            pinInput = ""
                            shakeTrigger++
                            ZXHaptics.reject(view)
                        } else {
                            lockoutRemainingSec = 0
                            pinError = false
                            ZXHaptics.confirm(view)
                            unlockState = eval
                        }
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

            val apps by produceState(initialValue = emptyList<InstalledAppItem>(), key1 = targetPackages) {
                value = withContext(Dispatchers.IO) {
                    HiddenSpaceStorage.resolveAppsByPackages(context, targetPackages)
                }
            }
            val securityEntries by SecurityLogStorage.entries.collectAsState()
            val unreadAlertCount = remember(securityEntries, currentUnlockState) {
                if (currentUnlockState == HiddenSpaceUnlockResult.REAL_SPACE) {
                    securityEntries.count { it.unread && it.source != SecurityEventSource.PANIC_LOCK }
                } else {
                    0
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (unreadAlertCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    android.net.Uri.parse("zxlauncher://settings/security-log"),
                                ).apply {
                                    `package` = context.packageName
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GppMaybe,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = stringResource(R.string.zx_security_log_unread_banner, unreadAlertCount),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            if (apps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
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
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
                        HiddenSpaceAppTile(
                            app = app,
                            modifier = Modifier.expressiveEntrance(index = index, staggerDelayMs = 24L),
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HiddenSpaceUnlockGate(
    showPinInput: Boolean,
    showBiometricButton: Boolean,
    pinInput: String,
    pinError: Boolean,
    lockoutRemainingSec: Int,
    isVerifyingPin: Boolean,
    shakeTrigger: Int,
    onPinChange: (String) -> Unit,
    onSubmitPin: () -> Unit,
    onLaunchBiometric: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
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
                .expressiveEntrance(index = 0)
                .offset { IntOffset(shakeOffsetPx.value.roundToInt(), 0) },
            shape = RoundedCornerShape(28.dp),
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
                        .size(60.dp)
                        .expressiveBreathe(minScale = 0.96f, maxScale = 1.05f, durationMs = 2400)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (pinError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (pinError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.zx_hidden_space_unlock_title),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Text(
                    text = stringResource(R.string.zx_hidden_space_unlock_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (showPinInput) {
                    // Expressive spring-popping PIN dots indicator
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 4.dp),
                    ) {
                        val dotCount = maxOf(4, pinInput.length)
                        repeat(dotCount) { idx ->
                            val filled = idx < pinInput.length
                            val dotScale by animateFloatAsState(
                                targetValue = if (filled) 1.25f else 0.85f,
                                animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                                label = "pin_dot_scale_$idx",
                            )
                            val dotColor by animateColorAsState(
                                targetValue = when {
                                    pinError -> MaterialTheme.colorScheme.error
                                    filled -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                                animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                                label = "pin_dot_color_$idx",
                            )
                            val dotCorner by animateDpAsState(
                                targetValue = if (filled) 5.dp else 7.dp,
                                animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                                label = "pin_dot_corner_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .graphicsLayer {
                                        scaleX = dotScale
                                        scaleY = dotScale
                                    }
                                    .clip(RoundedCornerShape(dotCorner))
                                    .background(dotColor),
                            )
                        }
                    }

                    val isLockedOut = lockoutRemainingSec > 0
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = onPinChange,
                        enabled = !isLockedOut && !isVerifyingPin,
                        label = { Text(stringResource(R.string.zx_hidden_space_pin_hint)) },
                        singleLine = true,
                        isError = pinError || isLockedOut,
                        supportingText = when {
                            isLockedOut -> {
                                {
                                    Text(
                                        stringResource(
                                            R.string.zx_hidden_space_pin_lockout,
                                            lockoutRemainingSec,
                                        ),
                                    )
                                }
                            }
                            pinError -> {
                                { Text(stringResource(R.string.zx_hidden_space_pin_invalid)) }
                            }
                            else -> null
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onSubmitPin() }),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val pinBtnInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = onSubmitPin,
                        enabled = !isLockedOut && !isVerifyingPin && pinInput.length >= 4,
                        interactionSource = pinBtnInteraction,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .expressivePressScale(interactionSource = pinBtnInteraction),
                    ) {
                        Text(stringResource(R.string.zx_hidden_space_unlock_pin_btn))
                    }
                }

                if (showBiometricButton) {
                    Spacer(modifier = Modifier.height(2.dp))
                    val bioBtnInteraction = remember { MutableInteractionSource() }
                    FilledTonalButton(
                        onClick = onLaunchBiometric,
                        interactionSource = bioBtnInteraction,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .expressivePressScale(interactionSource = bioBtnInteraction),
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
    modifier: Modifier = Modifier,
) {
    val iconBitmap = rememberCachedAppIcon(
        packageName = app.packageName,
        drawable = app.icon,
        sizeDp = 52.dp,
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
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
