package com.aarya.tvlauncher.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import androidx.compose.foundation.BorderStroke
import com.aarya.tvlauncher.R
import com.aarya.tvlauncher.data.IptvMovie
import com.aarya.tvlauncher.data.IptvRepository
import com.aarya.tvlauncher.model.TvApp
import com.aarya.tvlauncher.util.rememberDrawablePainter
import com.aarya.tvlauncher.util.rememberUrlPainter

private enum class HomeTab { HOME, APPS }

/** Google TV–style home: avatar + nav pills, hero banner, wide favorites, round app icons. */
@Composable
fun GoogleTvHome(
    apps: List<TvApp>,
    favorites: List<TvApp>,
    initialFocus: FocusRequester,
    onLaunch: (TvApp) -> Unit,
    onLongPress: (TvApp) -> Unit,
    onCycleTheme: () -> Unit,
    onCaptions: () -> Unit,
) {
    var tab by remember { mutableStateOf(HomeTab.HOME) }
    var focusedApp by remember { mutableStateOf<TvApp?>(null) }

    Column(Modifier.fillMaxSize()) {
        GoogleTvTopBar(
            tab = tab,
            onTab = { tab = it },
            onCycleTheme = onCycleTheme,
            onCaptions = onCaptions,
        )
        CreditMarquee()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                HomeTab.HOME -> HomeContent(
                    apps = apps,
                    favorites = favorites,
                    heroApp = focusedApp ?: favorites.firstOrNull() ?: apps.firstOrNull(),
                    initialFocus = initialFocus,
                    onLaunch = onLaunch,
                    onLongPress = onLongPress,
                    onFocused = { focusedApp = it },
                )
                HomeTab.APPS -> AppsContent(
                    apps = apps,
                    initialFocus = initialFocus,
                    onLaunch = onLaunch,
                    onLongPress = onLongPress,
                )
            }
        }
    }
}

@Composable
private fun GoogleTvTopBar(
    tab: HomeTab,
    onTab: (HomeTab) -> Unit,
    onCycleTheme: () -> Unit,
    onCaptions: () -> Unit,
) {
    val context = LocalContext.current
    val P = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = "Profile",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(P.tile, CircleShape),
        )
        Spacer(Modifier.width(16.dp))
        NavPill("Home", selected = tab == HomeTab.HOME) { onTab(HomeTab.HOME) }
        Spacer(Modifier.width(8.dp))
        NavPill("Apps", selected = tab == HomeTab.APPS) { onTab(HomeTab.APPS) }
        Spacer(Modifier.weight(1f))
        NetworkIndicator()
        Spacer(Modifier.width(14.dp))
        Button(
            onClick = onCycleTheme,
            colors = ButtonDefaults.colors(
                containerColor = P.tile,
                focusedContainerColor = P.accent,
                focusedContentColor = P.onAccent,
            ),
        ) { Text("Theme", fontSize = 14.sp) }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = { context.startActivity(Intent(Settings.ACTION_SETTINGS)) },
            colors = ButtonDefaults.colors(
                containerColor = P.tile,
                focusedContainerColor = P.accent,
                focusedContentColor = P.onAccent,
            ),
        ) { Text("Settings", fontSize = 14.sp) }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onCaptions,
            colors = ButtonDefaults.colors(
                containerColor = P.tile,
                focusedContainerColor = P.accent,
                focusedContentColor = P.onAccent,
            ),
        ) {
            Text(
                if (com.aarya.tvlauncher.overlay.CaptionService.active.value) {
                    "Captions ●"
                } else {
                    "Captions"
                },
                fontSize = 14.sp,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NavPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val P = LocalPalette.current
    Button(
        onClick = onClick,
        colors = ButtonDefaults.colors(
            containerColor = if (selected) P.text else Color.Transparent,
            contentColor = if (selected) P.background else P.text,
            focusedContainerColor = P.accent,
            focusedContentColor = P.onAccent,
        ),
    ) {
        Text(text, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun HomeContent(
    apps: List<TvApp>,
    favorites: List<TvApp>,
    heroApp: TvApp?,
    initialFocus: FocusRequester,
    onLaunch: (TvApp) -> Unit,
    onLongPress: (TvApp) -> Unit,
    onFocused: (TvApp) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        HeroBanner(heroApp)

        SectionHeader("Top picks for you")
        if (favorites.isEmpty()) {
            Text(
                text = "Long-press an app to pin it here",
                fontSize = 14.sp,
                color = LocalPalette.current.muted,
                modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 36.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(favorites, key = { _, app -> app.key }) { index, app ->
                    WideAppCard(
                        app = app,
                        onClick = { onLaunch(app) },
                        onLongClick = { onLongPress(app) },
                        modifier = Modifier
                            .size(width = 204.dp, height = 116.dp)
                            .onFocusChanged { if (it.isFocused) onFocused(app) }
                            .then(if (index == 0) Modifier.focusRequester(initialFocus) else Modifier),
                    )
                }
            }
        }

        MoviesSection()

        SectionHeader("Your apps")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            // Fixed height — otherwise the Column's leftover space squashes the tiles.
            modifier = Modifier.fillMaxWidth().height(140.dp),
        ) {
            itemsIndexed(apps, key = { _, app -> app.key }) { index, app ->
                CircleAppIcon(
                    app = app,
                    onClick = { onLaunch(app) },
                    onLongClick = { onLongPress(app) },
                    modifier = Modifier
                        .onFocusChanged { if (it.isFocused) onFocused(app) }
                        .then(
                            if (index == 0 && favorites.isEmpty()) {
                                Modifier.focusRequester(initialFocus)
                            } else Modifier
                        ),
                )
            }
        }
    }
}

@Composable
internal fun MoviesSection() {
    if (!IptvRepository.configured()) return
    val movies by produceState<List<IptvMovie>>(emptyList()) {
        value = runCatching {
            IptvRepository.loadNewMovies(40) { partial -> value = partial }
        }
            .onFailure { android.util.Log.w("TVLauncher", "VOD fetch failed", it) }
            .getOrDefault(emptyList())
    }
    if (movies.isEmpty()) return
    SectionHeader("New movies")
    LazyRow(
        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().height(210.dp),
    ) {
        itemsIndexed(movies, key = { _, m -> m.streamId }) { _, movie ->
            MovieCard(movie = movie, modifier = Modifier.size(width = 118.dp, height = 172.dp))
        }
    }
}

/** Portrait poster card — opens the stream in a video player on click. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun MovieCard(movie: IptvMovie, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val P = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    val poster = rememberUrlPainter(movie.icon)
    Card(
        onClick = {
            val uri = Uri.parse(movie.streamUrl())
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*"))
            }.onFailure {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }
        },
        modifier = modifier,
        shape = CardDefaults.shape(shape = shape),
        colors = CardDefaults.colors(
            containerColor = P.tile,
            focusedContainerColor = P.tileFocused,
        ),
        scale = CardDefaults.scale(focusedScale = 1.08f),
        border = CardDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, P.accent), shape = shape),
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            if (poster != null) {
                Image(
                    painter = poster,
                    contentDescription = movie.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                        )
                    )
            )
            Text(
                text = movie.name,
                fontSize = 12.sp,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun AppsContent(
    apps: List<TvApp>,
    initialFocus: FocusRequester,
    onLaunch: (TvApp) -> Unit,
    onLongPress: (TvApp) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        contentPadding = PaddingValues(start = 36.dp, end = 36.dp, top = 8.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(apps, key = { _, app -> app.key }) { index, app ->
            CircleAppIcon(
                app = app,
                onClick = { onLaunch(app) },
                onLongClick = { onLongPress(app) },
                modifier = if (index == 0) Modifier.focusRequester(initialFocus) else Modifier,
            )
        }
    }
}

@Composable
private fun HeroBanner(app: TvApp?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 8.dp)
            .height(170.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(LocalPalette.current.tile),
    ) {
        if (app != null) {
            Image(
                painter = rememberDrawablePainter(app.icon),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                    )
                )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
            Text(text = "Featured", fontSize = 12.sp, color = LocalPalette.current.accent, fontWeight = FontWeight.SemiBold)
            Text(
                text = app?.label ?: "TV Launcher",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                text = "Focus an app to preview · long-press for options",
                fontSize = 13.sp,
                color = MutedTextColor,
            )
        }
    }
}

/** Wide 16:9-ish card (banner art) used in the "Top picks" row. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun WideAppCard(
    app: TvApp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val P = LocalPalette.current
    Card(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        shape = CardDefaults.shape(shape = shape),
        colors = CardDefaults.colors(
            containerColor = P.tile,
            focusedContainerColor = P.tileFocused,
        ),
        scale = CardDefaults.scale(focusedScale = 1.06f),
        border = CardDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, P.accent), shape = shape),
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            Image(
                painter = rememberDrawablePainter(app.icon),
                contentDescription = app.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                        )
                    )
            )
            Text(
                text = app.label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

/** Rounded-square icon + label below — Google TV "Your apps" style. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CircleAppIcon(
    app: TvApp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val P = LocalPalette.current
    val tileShape = RoundedCornerShape(20.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(112.dp)) {
        Card(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = modifier.size(92.dp),
            shape = CardDefaults.shape(shape = tileShape),
            colors = CardDefaults.colors(
                containerColor = P.tile,
                focusedContainerColor = P.tileFocused,
            ),
            scale = CardDefaults.scale(focusedScale = 1.12f),
            border = CardDefaults.border(
                focusedBorder = Border(BorderStroke(2.5.dp, P.accent), shape = tileShape),
            ),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Image(
                    painter = rememberDrawablePainter(app.icon),
                    contentDescription = app.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(58.dp),
                )
            }
        }
        Text(
            text = app.label,
            fontSize = 13.sp,
            color = LocalPalette.current.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        color = LocalPalette.current.text,
        modifier = Modifier.padding(start = 36.dp, top = 14.dp, bottom = 4.dp),
    )
}
