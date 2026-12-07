package com.zzxxzzxxzx.zxlauncher.media_notify

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.android.launcher3.R

/**
 * Lightweight native floating Now Playing Pill for the Home Screen DragLayer.
 * Adheres 100% to Android Material You system dynamic colors and Day/Night mode.
 */
@Keep
class NowPlayingPillOverlayView(context: Context) : LinearLayout(context) {

    private val albumArtView: ImageView
    private val titleView: TextView
    private val artistView: TextView
    private val prevButton: ImageButton
    private val playPauseButton: ImageButton
    private val nextButton: ImageButton

    private val surfaceBg = GradientDrawable()
    private val playButtonBg = GradientDrawable()
    private val albumPlaceholderBg = GradientDrawable()

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val padH = dp(10)
        val padV = dp(7)
        setPadding(padH, padV, padH, padV)
        elevation = dp(6).toFloat()
        clipToPadding = false

        surfaceBg.cornerRadius = dp(999).toFloat()
        background = surfaceBg

        val artSize = dp(36)
        albumPlaceholderBg.shape = GradientDrawable.OVAL
        albumArtView = ImageView(context).apply {
            layoutParams = LayoutParams(artSize, artSize).apply {
                marginEnd = dp(10)
            }
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = albumPlaceholderBg
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            contentDescription = context.getString(R.string.zx_media_open_app)
            setOnClickListener { NowPlayingMediaManager.openMediaApp(context) }
        }
        addView(albumArtView)

        val textColumn = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { NowPlayingMediaManager.openMediaApp(context) }
        }

        titleView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        artistView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        textColumn.addView(titleView)
        textColumn.addView(artistView)
        addView(textColumn)

        val btnSize = dp(32)
        prevButton = createControlButton(
            size = btnSize,
            iconRes = android.R.drawable.ic_media_previous,
            descriptionRes = R.string.zx_media_previous,
        ) { NowPlayingMediaManager.skipToPrevious() }

        playButtonBg.shape = GradientDrawable.OVAL
        playPauseButton = createControlButton(
            size = dp(34),
            iconRes = android.R.drawable.ic_media_play,
            descriptionRes = R.string.zx_media_play,
        ) { NowPlayingMediaManager.togglePlayPause() }.apply {
            background = playButtonBg
            (layoutParams as LayoutParams).apply {
                marginStart = dp(2)
                marginEnd = dp(2)
            }
        }

        nextButton = createControlButton(
            size = btnSize,
            iconRes = android.R.drawable.ic_media_next,
            descriptionRes = R.string.zx_media_next,
        ) { NowPlayingMediaManager.skipToNext() }

        addView(prevButton)
        addView(playPauseButton)
        addView(nextButton)

        applySystemColors()
        visibility = GONE
    }

    private fun createControlButton(
        size: Int,
        iconRes: Int,
        descriptionRes: Int,
        onClick: () -> Unit,
    ): ImageButton {
        val ripple = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
        return ImageButton(context).apply {
            layoutParams = LayoutParams(size, size)
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(6), dp(6), dp(6), dp(6))
            if (ripple.resourceId != 0) {
                setBackgroundResource(ripple.resourceId)
            } else {
                background = null
            }
            contentDescription = context.getString(descriptionRes)
            setOnClickListener { onClick() }
        }
    }

    fun applySystemColors() {
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val bgColor: Int
        val strokeColor: Int
        val primaryText: Int
        val secondaryText: Int
        val accentContainer: Int
        val onAccentContainer: Int

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isNight) {
                bgColor = ContextCompat.getColor(context, android.R.color.system_neutral1_900)
                strokeColor = ContextCompat.getColor(context, android.R.color.system_neutral1_700)
                primaryText = ContextCompat.getColor(context, android.R.color.system_neutral1_50)
                secondaryText = ContextCompat.getColor(context, android.R.color.system_neutral1_300)
                accentContainer = ContextCompat.getColor(context, android.R.color.system_accent1_700)
                onAccentContainer = ContextCompat.getColor(context, android.R.color.system_accent1_50)
            } else {
                bgColor = ContextCompat.getColor(context, android.R.color.system_neutral1_50)
                strokeColor = ContextCompat.getColor(context, android.R.color.system_neutral1_200)
                primaryText = ContextCompat.getColor(context, android.R.color.system_neutral1_900)
                secondaryText = ContextCompat.getColor(context, android.R.color.system_neutral1_600)
                accentContainer = ContextCompat.getColor(context, android.R.color.system_accent1_100)
                onAccentContainer = ContextCompat.getColor(context, android.R.color.system_accent1_900)
            }
        } else {
            bgColor = resolveAttrColor(android.R.attr.colorBackgroundFloating, android.R.color.background_dark)
            strokeColor = resolveAttrColor(android.R.attr.colorControlHighlight, android.R.color.darker_gray)
            primaryText = resolveAttrColor(android.R.attr.textColorPrimary, android.R.color.primary_text_dark)
            secondaryText = resolveAttrColor(android.R.attr.textColorSecondary, android.R.color.secondary_text_dark)
            accentContainer = resolveAttrColor(android.R.attr.colorAccent, android.R.color.holo_blue_light)
            onAccentContainer = primaryText
        }

        surfaceBg.setColor(bgColor)
        surfaceBg.setStroke(dp(1), strokeColor)
        playButtonBg.setColor(accentContainer)
        albumPlaceholderBg.setColor(accentContainer)

        titleView.setTextColor(primaryText)
        artistView.setTextColor(secondaryText)

        prevButton.imageTintList = ColorStateList.valueOf(primaryText)
        nextButton.imageTintList = ColorStateList.valueOf(primaryText)
        playPauseButton.imageTintList = ColorStateList.valueOf(onAccentContainer)
        if (albumArtView.drawable == null) {
            albumArtView.imageTintList = ColorStateList.valueOf(onAccentContainer)
        }
    }

    fun bind(state: NowPlayingState?) {
        if (state == null) {
            visibility = GONE
            return
        }

        applySystemColors()
        titleView.text = state.title
        artistView.text = state.artist
        artistView.visibility = if (state.artist.isBlank()) GONE else VISIBLE

        if (state.albumArt != null) {
            albumArtView.imageTintList = null
            albumArtView.setPadding(0, 0, 0, 0)
            albumArtView.setImageBitmap(state.albumArt)
        } else {
            val pad = dp(8)
            albumArtView.setPadding(pad, pad, pad, pad)
            albumArtView.setImageResource(android.R.drawable.ic_media_play)
            applySystemColors()
        }

        playPauseButton.setImageResource(
            if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
        )
        playPauseButton.contentDescription = context.getString(
            if (state.isPlaying) R.string.zx_media_pause else R.string.zx_media_play,
        )

        if (visibility != VISIBLE) {
            alpha = 0f
            visibility = VISIBLE
            animate().alpha(1f).setDuration(180L).start()
        }
    }

    private fun resolveAttrColor(attr: Int, fallbackRes: Int): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(attr, tv, true)) {
            if (tv.resourceId != 0) ContextCompat.getColor(context, tv.resourceId) else tv.data
        } else {
            ContextCompat.getColor(context, fallbackRes)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()
}
