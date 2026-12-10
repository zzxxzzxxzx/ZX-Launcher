package app.lawnchair.ui.preferences.components.layout

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.util.addIf
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsMaxWidth
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import kotlinx.coroutines.awaitCancellation

@Composable
fun PreferenceColumn(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    scrollState: ScrollState? = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    NestedScrollStretch(
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                verticalArrangement = verticalArrangement,
                horizontalAlignment = horizontalAlignment,
                modifier = Modifier
                    .widthIn(max = M3SettingsMaxWidth)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .addIf(scrollState != null) {
                        this
                            .verticalScroll(scrollState!!)
                    }
                    .padding(contentPadding)
                    .padding(
                        top = M3SettingsTokens.ContentTopPadding,
                        bottom = M3SettingsTokens.ContentBottomPadding,
                    ),
                content = content,
            )
        }
    }
}

@Composable
fun PreferenceLazyColumn(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isChild: Boolean = false,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    if (!enabled) {
        LaunchedEffect(key1 = null) {
            state.scroll(scrollPriority = MutatePriority.PreventUserInput) {
                awaitCancellation()
            }
        }
    }
    val layoutDirection = LocalLayoutDirection.current
    val effectiveContentPadding = if (isChild) {
        contentPadding
    } else {
        PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            end = contentPadding.calculateEndPadding(layoutDirection),
            top = contentPadding.calculateTopPadding() + M3SettingsTokens.ContentTopPadding,
            bottom = contentPadding.calculateBottomPadding() + M3SettingsTokens.ContentBottomPadding,
        )
    }
    NestedScrollStretch(
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = M3SettingsMaxWidth)
                    .fillMaxWidth()
                    .addIf(!isChild) {
                        fillMaxHeight()
                    },
                contentPadding = effectiveContentPadding,
                state = state,
                content = content,
            )
        }
    }
}
