package com.aarya.tvlauncher.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.aarya.tvlauncher.data.AppRepository
import com.aarya.tvlauncher.data.FavoritesStore
import com.aarya.tvlauncher.data.ThemeStyle
import com.aarya.tvlauncher.model.TvApp
import com.aarya.tvlauncher.overlay.OverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LauncherScreen() {
    val context = LocalContext.current
    val favoritesStore = remember { FavoritesStore(context) }
    var apps by remember { mutableStateOf<List<TvApp>>(emptyList()) }
    var actionTarget by remember { mutableStateOf<TvApp?>(null) }
    var themeMenuOpen by remember { mutableStateOf(false) }
    var captionMenuOpen by remember { mutableStateOf(false) }
    val initialFocus = remember { FocusRequester() }

    // Keep the floating top-right logo alive whenever we have overlay permission.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) ensureLogoOverlay(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { AppRepository.loadTvApps(context) }
    }
    LaunchedEffect(apps) {
        runCatching { initialFocus.requestFocus() }
    }

    val favorites = apps.filter { favoritesStore.isFavorite(it.key) }

    TvLauncherTheme(favoritesStore.themeStyle) {
        val palette = LocalPalette.current
        Box(Modifier.fillMaxSize().background(palette.background)) {
            if (palette.bgImage != 0) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(palette.bgImage),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (palette.aurora) {
                AuroraBackground()
            }
            when (favoritesStore.themeStyle) {
                ThemeStyle.CLASSIC -> ClassicHome(
                    apps = apps,
                    favorites = favorites,
                    initialFocus = initialFocus,
                    onLaunch = { it.launch(context) },
                    onLongPress = { actionTarget = it },
                    onCycleTheme = { themeMenuOpen = true },
                    onCaptions = { captionMenuOpen = true },
                )
                else -> GoogleTvHome(
                    apps = apps,
                    favorites = favorites,
                    initialFocus = initialFocus,
                    onLaunch = { it.launch(context) },
                    onLongPress = { actionTarget = it },
                    onCycleTheme = { themeMenuOpen = true },
                    onCaptions = { captionMenuOpen = true },
                )
            }

            actionTarget?.let { app ->
                AppActionOverlay(
                    app = app,
                    isFavorite = favoritesStore.isFavorite(app.key),
                    onToggleFavorite = { favoritesStore.toggle(app.key) },
                    onOpenAppInfo = { openAppInfo(context, app) },
                    onDismiss = { actionTarget = null },
                )
            }

            if (themeMenuOpen) {
                ThemeMenu(
                    current = favoritesStore.themeStyle,
                    onSelect = { favoritesStore.setTheme(it) },
                    onDismiss = { themeMenuOpen = false },
                )
            }

            if (captionMenuOpen) {
                CaptionMenu(
                    current = favoritesStore.captionLang,
                    onSelectLang = { lang ->
                        favoritesStore.setCaptionLanguage(lang)
                        if (!com.aarya.tvlauncher.overlay.CaptionService.running) {
                            (context as? com.aarya.tvlauncher.MainActivity)?.toggleCaptions()
                        }
                    },
                    onTurnOff = {
                        (context as? com.aarya.tvlauncher.MainActivity)?.toggleCaptions()
                    },
                    onDismiss = { captionMenuOpen = false },
                )
            }
        }
    }
}

@Composable
private fun ClassicHome(
    apps: List<TvApp>,
    favorites: List<TvApp>,
    initialFocus: FocusRequester,
    onLaunch: (TvApp) -> Unit,
    onLongPress: (TvApp) -> Unit,
    onCycleTheme: () -> Unit,
    onCaptions: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        StatusBar(onCycleTheme = onCycleTheme, onCaptions = onCaptions)
        CreditMarquee()

        SectionLabel("Favorites")
        if (favorites.isEmpty()) {
            Text(
                text = "Long-press an app below to pin it here",
                fontSize = 15.sp,
                color = LocalPalette.current.muted,
                modifier = Modifier.padding(horizontal = 36.dp, vertical = 12.dp),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 36.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(favorites, key = { _, app -> app.key }) { index, app ->
                    AppTile(
                        app = app,
                        onClick = { onLaunch(app) },
                        onLongClick = { onLongPress(app) },
                        modifier = Modifier
                            .width(176.dp)
                            .height(120.dp)
                            .then(
                                if (index == 0) {
                                    Modifier.focusRequester(initialFocus)
                                } else {
                                    Modifier
                                }
                            ),
                    )
                }
            }
        }

        MoviesSection()

        SectionLabel("All Apps")
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            contentPadding = PaddingValues(
                start = 36.dp, end = 36.dp, top = 8.dp, bottom = 32.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            itemsIndexed(apps, key = { _, app -> app.key }) { index, app ->
                AppTile(
                    app = app,
                    onClick = { onLaunch(app) },
                    onLongClick = { onLongPress(app) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .then(
                            if (index == 0 && favorites.isEmpty()) {
                                Modifier.focusRequester(initialFocus)
                            } else {
                                Modifier
                            }
                        ),
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        color = LocalPalette.current.muted,
        modifier = Modifier.padding(start = 36.dp, top = 12.dp, bottom = 6.dp),
    )
}

private var overlayPermissionPrompted = false
private var captionConsentAsked = false

private fun ensureLogoOverlay(context: Context) {
    // Captions stay sticky: if left on, re-arm them (one consent prompt per session).
    val prefs = context.applicationContext
        .getSharedPreferences("launcher_state", Context.MODE_PRIVATE)
    if (prefs.getBoolean("captions_on", false) &&
        !com.aarya.tvlauncher.overlay.CaptionService.running &&
        !captionConsentAsked
    ) {
        captionConsentAsked = true
        (context as? com.aarya.tvlauncher.MainActivity)?.startCaptionsFlow()
    }

    // Reset the overlay's session traffic counters each time the launcher opens.
    context.applicationContext
        .getSharedPreferences("launcher_state", Context.MODE_PRIVATE)
        .edit()
        .putLong("traffic_base_rx", android.net.TrafficStats.getTotalRxBytes())
        .putLong("traffic_base_tx", android.net.TrafficStats.getTotalTxBytes())
        .apply()
    if (Settings.canDrawOverlays(context)) {
        ContextCompat.startForegroundService(
            context, Intent(context, OverlayService::class.java),
        )
    } else if (!overlayPermissionPrompted) {
        overlayPermissionPrompted = true
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun TvApp.launch(context: Context) {
    try {
        context.startActivity(launchIntent())
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Can't launch $label", Toast.LENGTH_SHORT).show()
    }
}

private fun openAppInfo(context: Context, app: TvApp) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${app.componentName.packageName}"),
    )
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "App info not available", Toast.LENGTH_SHORT).show()
    }
}
