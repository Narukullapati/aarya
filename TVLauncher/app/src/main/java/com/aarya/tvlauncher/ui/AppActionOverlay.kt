package com.aarya.tvlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.aarya.tvlauncher.data.CaptionLang
import com.aarya.tvlauncher.data.ThemeStyle
import com.aarya.tvlauncher.overlay.CaptionService
import com.aarya.tvlauncher.model.TvApp
import com.aarya.tvlauncher.util.rememberDrawablePainter

/** Centered action sheet shown on long-press of an app tile. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AppActionOverlay(
    app: TvApp,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val initialFocus = remember { FocusRequester() }
    val P = LocalPalette.current
    LaunchedEffect(Unit) { initialFocus.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(340.dp)
                .background(P.tileFocused, RoundedCornerShape(18.dp))
                .border(1.dp, P.muted.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                .padding(24.dp),
        ) {
            Image(
                painter = rememberDrawablePainter(app.icon),
                contentDescription = app.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = app.label,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(20.dp))
            ActionButton(
                text = if (isFavorite) "Remove from Favorites" else "Pin to Favorites",
                onClick = { onToggleFavorite(); onDismiss() },
                modifier = Modifier.focusRequester(initialFocus),
            )
            ActionButton(
                text = "App Info",
                onClick = { onOpenAppInfo(); onDismiss() },
            )
            ActionButton(text = "Cancel", onClick = onDismiss)
        }
    }
}

/** Centered dropdown-style menu listing all available themes. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ThemeMenu(
    current: ThemeStyle,
    onSelect: (ThemeStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val initialFocus = remember { FocusRequester() }
    val P = LocalPalette.current
    LaunchedEffect(Unit) { initialFocus.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(300.dp)
                .background(P.tileFocused, RoundedCornerShape(18.dp))
                .border(1.dp, P.muted.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                .padding(24.dp),
        ) {
            Text(text = "Theme", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            ThemeStyle.entries.forEachIndexed { index, style ->
                ActionButton(
                    text = if (style == current) "●  ${style.label}" else style.label,
                    onClick = { onSelect(style); onDismiss() },
                    modifier = if (index == 0) Modifier.focusRequester(initialFocus) else Modifier,
                )
            }
            ActionButton(text = "Cancel", onClick = onDismiss)
        }
    }
}

/** Centered menu for caption language selection / turning captions off. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CaptionMenu(
    current: CaptionLang,
    onSelectLang: (CaptionLang) -> Unit,
    onTurnOff: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val initialFocus = remember { FocusRequester() }
    val P = LocalPalette.current
    LaunchedEffect(Unit) { initialFocus.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(300.dp)
                .background(P.tileFocused, RoundedCornerShape(18.dp))
                .border(1.dp, P.muted.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                .padding(24.dp),
        ) {
            Text(text = "Captions", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            CaptionLang.entries.forEachIndexed { index, lang ->
                ActionButton(
                    text = if (lang == current) "●  ${lang.label}" else lang.label,
                    onClick = { onSelectLang(lang); onDismiss() },
                    modifier = if (index == 0) Modifier.focusRequester(initialFocus) else Modifier,
                )
            }
            if (CaptionService.running) {
                ActionButton(text = "Captions Off", onClick = { onTurnOff(); onDismiss() })
            }
            ActionButton(text = "Cancel", onClick = onDismiss)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val P = LocalPalette.current
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        colors = ButtonDefaults.colors(
            containerColor = P.tile,
            contentColor = P.text,
            focusedContainerColor = P.accent,
            focusedContentColor = P.onAccent,
        ),
    ) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
