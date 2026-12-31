package teikengstudio.xmpro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import teikengstudio.xmpro.data.AppContainer
import teikengstudio.xmpro.ui.theme.ThemedContent

private enum class Destination { Home, Listening, Settings }

private val navItems = listOf(
    FloatingNavItem("主页", Icons.Filled.Home, Icons.Outlined.Home),
    FloatingNavItem("听书", Icons.Filled.Headphones, Icons.Outlined.Headphones),
    FloatingNavItem("我的", Icons.Filled.Settings, Icons.Outlined.Settings),
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ShellScreen(
    container: AppContainer,
    oledBlack: Boolean,
    onOledBlackChange: (Boolean) -> Unit,
    onThemeModeChange: (String) -> Unit = {},
    onAppearanceChange: (dynamic: Boolean, seed: Int) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val viewModel: MainViewModel = viewModel { MainViewModel(context, container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val saveableHolder = rememberSaveableStateHolder()

    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    var settingsInSubpage by rememberSaveable { mutableStateOf(false) }
    var themeMode by remember { mutableStateOf(viewModel.themeMode()) }
    val snackbar = remember { SnackbarHostState() }

    val selected = Destination.entries[selectedIndex]
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val playerVisible = state.playingTitle != null
    val browserOpen = state.albumBrowser != null
    val userOpen = state.userPage != null || state.userLoading || state.userError != null
    val albumOpen = state.album != null || state.albumLoading || state.albumError != null
    val anySecondaryOpen = browserOpen || userOpen || albumOpen || (selected == Destination.Settings && settingsInSubpage)
    val navVisible = !anySecondaryOpen

    // Bottom room for scrollable lists based on active dock decks.
    val rootContentBottom = navBottom + 78.dp + if (playerVisible) 58.dp else 0.dp
    val secondaryContentBottom = navBottom + if (playerVisible) 80.dp else 20.dp

    // Full-distance GPU-only scroll retract for the unified floating dock.
    var barsHidden by remember { mutableStateOf(false) }
    var dockHeightPx by remember { mutableIntStateOf(260) }
    val dockHideFraction by animateFloatAsState(
        targetValue = if (barsHidden) 1f else 0f,
        animationSpec = if (barsHidden) XmMotion.panelOut() else XmMotion.panelIn(),
        label = "dockHideFraction",
    )

    // Continuous 0f..1f progress driving the interactive full-screen PlayerSheet and backdrop depth.
    val playerProgress = remember { Animatable(if (playerOpen) 1f else 0f) }
    LaunchedEffect(playerOpen) {
        playerProgress.animateTo(
            targetValue = if (playerOpen) 1f else 0f,
            animationSpec = XmMotion.slowSpatial(),
        )
    }

    // Subtle parallax shift for root tabs when any secondary screen slides over them.
    val rootParallax by animateFloatAsState(
        targetValue = if (browserOpen || userOpen || albumOpen) 1f else 0f,
        animationSpec = XmMotion.defaultSpatial(),
        label = "rootParallax",
    )

    LaunchedEffect(Unit) {
        if (state.channels.isEmpty()) viewModel.loadHome()
        viewModel.refreshListening()
        viewModel.refreshBookmarks()
    }

    LaunchedEffect(state.dynamicColor, state.seedColor) {
        onAppearanceChange(state.dynamicColor, state.seedColor)
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        viewModel.dismissMessage()
    }

    LaunchedEffect(selectedIndex, browserOpen, albumOpen, userOpen, playerOpen, settingsInSubpage) {
        barsHidden = false
    }

    LaunchedEffect(selected) {
        if (selected == Destination.Listening) viewModel.refreshHistory()
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                androidx.lifecycle.Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = playerOpen || albumOpen || userOpen || browserOpen || selected != Destination.Home) {
        when {
            playerOpen -> playerOpen = false
            albumOpen -> viewModel.closeAlbum()
            userOpen -> viewModel.closeUser()
            browserOpen -> viewModel.closeAlbumBrowser()
            selected != Destination.Home -> selectedIndex = 0
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val screenHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val screenWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val sheetMounted by remember {
            derivedStateOf { playerOpen || playerProgress.value > 0.005f }
        }
        val showBackdropScrim by remember {
            derivedStateOf { playerProgress.value > 0.005f }
        }

        ThemedContent {
            Box(Modifier.fillMaxSize()) {
                val topInset = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))

                    // Underlying app shell with depth scale + corner morph while PlayerSheet opens/drags.
                    // Reads playerProgress.value strictly inside graphicsLayer so drag/open runs at 0 recompositions.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = playerProgress.value.coerceIn(0f, 1f)
                                val bgScale = 1f - 0.05f * p
                                scaleX = bgScale
                                scaleY = bgScale
                                shape = RoundedCornerShape((20f * p).dp)
                                clip = p > 0.005f
                            }
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        // Layer 0: Primary tabs with SaveableStateHolder + directional Shared-Axis X.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = -screenWidthPx * 0.14f * rootParallax
                                },
                        ) {
                            AnimatedContent(
                                targetState = selected,
                                transitionSpec = {
                                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                    val slidePx = with(density) { 24.dp.roundToPx() }
                                    (slideInHorizontally(XmMotion.contentSwap()) { dir * slidePx } +
                                        fadeIn(XmMotion.overlayIn())) togetherWith
                                        (slideOutHorizontally(XmMotion.overlayOut()) { -dir * slidePx } +
                                            fadeOut(XmMotion.overlayOut()))
                                },
                                label = "tabTransition",
                            ) { destination ->
                                CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                    saveableHolder.SaveableStateProvider(destination.name) {
                                        when (destination) {
                                            Destination.Home -> Box(Modifier.fillMaxSize().then(topInset)) {
                                                HomeScreen(
                                                    state = state,
                                                    bottomInset = rootContentBottom,
                                                    onSearch = viewModel::search,
                                                    onSearchMore = viewModel::searchMore,
                                                    onClearSearch = viewModel::clearSearch,
                                                    onRefreshHome = viewModel::loadHome,
                                                    onOpenAlbum = viewModel::openAlbum,
                                                    onPlay = { viewModel.playInAlbum(it) },
                                                    onSelectChannel = viewModel::selectChannel,
                                                    onSelectTab = viewModel::selectTab,
                                                    onSelectCategory = viewModel::selectCategory,
                                                    onMoveChannel = viewModel::moveChannel,
                                                    onHideChannel = viewModel::hideChannel,
                                                    onShowChannel = viewModel::showChannel,
                                                    onResetChannels = viewModel::resetChannels,
                                                    onSelectRankCluster = viewModel::selectRankCluster,
                                                    onSelectRankCategory = viewModel::selectRankCategory,
                                                    onRefreshRank = viewModel::refreshCurrentRank,
                                                    onPrefetchSubcategoryCovers = viewModel::prefetchSubcategoryCovers,
                                                    onOpenAlbumBrowser = viewModel::openAlbumBrowser,
                                                    onLoadMoreCategory = viewModel::loadMoreCategoryAlbums,
                                                    onBarsHidden = { barsHidden = it },
                                                )
                                            }

                                            Destination.Listening -> Box(Modifier.fillMaxSize().then(topInset)) {
                                                ListeningScreen(
                                                    state = state,
                                                    bottomInset = rootContentBottom,
                                                    onRefresh = viewModel::refreshListening,
                                                    onRefreshHistory = viewModel::refreshHistory,
                                                    onOpenAlbum = viewModel::openAlbum,
                                                    onPlay = { track, positionMs -> viewModel.playInAlbum(track, positionMs) },
                                                    onPlayUpdate = viewModel::playUpdates,
                                                    onUnsubscribe = { viewModel.setSubscribed(it, false) },
                                                    onUnfavorite = { viewModel.setFavorite(it, false) },
                                                    onLoadMoreUpdates = viewModel::loadMoreUpdates,
                                                    onLoadMoreSubscriptions = viewModel::loadMoreSubscriptions,
                                                    onLoadMoreFavorites = viewModel::loadMoreFavorites,
                                                    onRemoveBookmark = viewModel::removeBookmark,
                                                    onDeleteHistory = viewModel::deleteHistory,
                                                    onTabOrder = viewModel::setListeningTabOrder,
                                                    onOpenFollowing = { viewModel.openSocial("following") },
                                                    barsVisible = !barsHidden,
                                                    onBarsHidden = { barsHidden = it },
                                                )
                                            }

                                            Destination.Settings -> SettingsScreen(
                                                state = state,
                                                bottomInset = if (settingsInSubpage) secondaryContentBottom else rootContentBottom,
                                                themeMode = themeMode,
                                                oledBlack = oledBlack,
                                                onSignIn = viewModel::signIn,
                                                onSignOut = viewModel::signOut,
                                                onThemeMode = {
                                                    themeMode = it
                                                    onThemeModeChange(it)
                                                    viewModel.setThemeMode(it)
                                                },
                                                onOledBlack = onOledBlackChange,
                                                onSetPrimary = viewModel::setPrimaryAccount,
                                                onSwitchAccount = viewModel::switchAccount,
                                                onCopyCookie = viewModel::copyCookie,
                                                onRemoveAccount = viewModel::removeAccount,
                                                onQueryQuota = viewModel::queryQuota,
                                                onClaimOnce = viewModel::claimOnce,
                                                onResumeRewards = viewModel::resumeRewards,
                                                onAutoClaim = viewModel::setAutoClaim,
                                                onSyncProfile = { viewModel.syncProfiles(manual = true) },
                                                onRenameAccount = viewModel::renameAccount,
                                                onQuality = viewModel::setQuality,
                                                onEffect = viewModel::setEffect,
                                                onEffectStrength = viewModel::setEffectStrength,
                                                onVolumeBoost = viewModel::setVolumeBoost,
                                                onSkipTrim = viewModel::setSkipTrim,
                                                onDanmakuEnabled = viewModel::setDanmakuEnabled,
                                                onCheckUpdate = viewModel::checkUpdate,
                                                onDownloadUpdate = viewModel::downloadUpdate,
                                                onInstallUpdate = viewModel::installUpdate,
                                                onMirror = viewModel::setUpdateMirror,
                                                onAutoCheckUpdate = viewModel::setAutoCheckUpdate,
                                                onOpenLink = viewModel::openLink,
                                                onDismissUpdate = viewModel::clearUpdateResult,
                                                onDynamicColor = viewModel::setDynamicColor,
                                                onSeedColor = viewModel::setSeedColor,
                                                onOpenSocial = viewModel::openSocial,
                                                onPauseDownload = viewModel::pauseDownload,
                                                onResumeDownload = viewModel::resumeDownload,
                                                onRemoveDownload = viewModel::removeDownload,
                                                onPauseDownloads = viewModel::pauseDownloads,
                                                onResumeDownloads = viewModel::resumeDownloads,
                                                onRemoveDownloads = viewModel::removeDownloads,
                                                onClearDownloads = viewModel::clearFinishedDownloads,
                                                onPlayDownload = { viewModel.play(it) },
                                                onCloseSocial = viewModel::closeSocial,
                                                onOpenUser = viewModel::openUser,
                                                onOpenAlbum = { albumId ->
                                                    viewModel.closeSocial()
                                                    viewModel.openAlbum(albumId)
                                                },
                                                onExportBackup = viewModel::exportBackup,
                                                onImportBackup = viewModel::importBackup,
                                                smsLogin = remember(viewModel) {
                                                    SmsLoginCallbacks(
                                                        captchaId = viewModel.geetestConfig()["captcha_id"] as String,
                                                        sendSms = { mobile, fields, done ->
                                                            viewModel.sendSms(mobile, fields, done)
                                                        },
                                                        verifySms = { challenge, code, primary, done ->
                                                            viewModel.verifySms(challenge, code, primary, done)
                                                        },
                                                        cancel = viewModel::cancelSmsLogin,
                                                    )
                                                },
                                                onSubpageChange = { settingsInSubpage = it },
                                            )
                                        }
                                    }
                                }
                            }

                            if (rootParallax > 0.01f) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.14f * rootParallax)),
                                )
                            }
                        }

                        // Layer 1: Secondary "全部专辑 / 分类专辑" 2-column browser screen.
                        AnimatedVisibility(
                            visible = browserOpen,
                            enter = slideInHorizontally(XmMotion.defaultSpatial()) { it } +
                                fadeIn(XmMotion.overlayIn()),
                            exit = slideOutHorizontally(XmMotion.panelOut()) { it } +
                                fadeOut(XmMotion.overlayOut()),
                        ) {
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                state.albumBrowser?.let { spec ->
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .shadow(12.dp)
                                            .background(MaterialTheme.colorScheme.surface)
                                            .then(topInset),
                                    ) {
                                        AllAlbumsScreen(
                                            spec = spec,
                                            state = state,
                                            bottomInset = secondaryContentBottom,
                                            onBack = viewModel::closeAlbumBrowser,
                                            onSelectCategory = viewModel::selectBrowserCategory,
                                            onSelectSubcategory = viewModel::selectBrowserSubcategory,
                                            onSelectSort = viewModel::selectBrowserSort,
                                            onRefresh = viewModel::refreshBrowserAlbums,
                                            onLoadMore = viewModel::loadMoreBrowserAlbums,
                                            onOpenAlbum = viewModel::openAlbum,
                                            onBarsHidden = { barsHidden = it },
                                        )
                                    }
                                }
                            }
                        }

                        // Layer 2: Anchor homepage overlay (kept in stack when opening an album from it).
                        AnimatedVisibility(
                            visible = userOpen,
                            enter = slideInHorizontally(XmMotion.defaultSpatial()) { it } +
                                fadeIn(XmMotion.overlayIn()),
                            exit = slideOutHorizontally(XmMotion.panelOut()) { it } +
                                fadeOut(XmMotion.overlayOut()),
                        ) {
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .shadow(12.dp)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .then(topInset),
                                ) {
                                    UserScreen(
                                        state = state,
                                        bottomInset = secondaryContentBottom,
                                        onBack = viewModel::closeUser,
                                        onOpenAlbum = viewModel::openAlbum,
                                    )
                                }
                            }
                        }

                        // Layer 3: Album detail screen with Hero cover shared element + parallax push.
                        AnimatedVisibility(
                            visible = albumOpen,
                            enter = slideInHorizontally(XmMotion.defaultSpatial()) { it } +
                                fadeIn(XmMotion.overlayIn()),
                            exit = slideOutHorizontally(XmMotion.panelOut()) { it } +
                                fadeOut(XmMotion.overlayOut()),
                        ) {
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .shadow(14.dp)
                                        .background(MaterialTheme.colorScheme.surface),
                                ) {
                                    AlbumScreen(
                                        state = state,
                                        bottomInset = secondaryContentBottom,
                                        onBack = viewModel::closeAlbum,
                                        onRetry = viewModel::retryAlbum,
                                        onPlay = viewModel::playAlbum,
                                        onResume = viewModel::playAlbumFrom,
                                        onSubscribe = viewModel::setSubscribed,
                                        onSelectRange = viewModel::setAlbumRange,
                                        onDownload = viewModel::downloadTracks,
                                        onOpenComments = viewModel::openAlbumComments,
                                        onBarsHidden = { barsHidden = it },
                                    )
                                }
                            }
                        }

                        // Unified floating bottom dock capsule (auto-collapses nav row on secondary pages).
                        UnifiedBottomDock(
                            items = navItems,
                            selectedIndex = selectedIndex,
                            onItemSelected = { index ->
                                if (Destination.entries[index] != Destination.Home) {
                                    viewModel.closeAlbum()
                                    viewModel.closeAlbumBrowser()
                                }
                                selectedIndex = index
                            },
                            navVisible = navVisible,
                            playerVisible = playerVisible,
                            state = state,
                            positionMs = viewModel.positionMs,
                            onToggle = viewModel::togglePlayback,
                            onStop = viewModel::stopPlayback,
                            onOpenPlayer = { if (state.playingTitle != null) playerOpen = true },
                            onNext = viewModel::next,
                            onPrevious = viewModel::previous,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .onSizeChanged { dockHeightPx = it.height.coerceAtLeast(160) }
                                .graphicsLayer {
                                    val p = playerProgress.value.coerceIn(0f, 1f)
                                    val hideY = dockHeightPx * dockHideFraction
                                    val playerPushY = dockHeightPx * p
                                    translationY = hideY + playerPushY
                                    alpha = ((1f - dockHideFraction * 0.85f) * (1f - p * 1.4f)).coerceIn(0f, 1f)
                                },
                        )

                        SnackbarHost(
                            hostState = snackbar,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = if (navVisible) rootContentBottom else secondaryContentBottom),
                        )

                        if (showBackdropScrim) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        val p = playerProgress.value.coerceIn(0f, 1f)
                                        drawRect(Color.Black.copy(alpha = 0.35f * p))
                                    },
                            )
                        }
                    }

                    // Interactive draggable full-screen PlayerSheet (GPU-only transform, 0 recompositions per drag frame).
                    if (sheetMounted) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = playerProgress.value.coerceIn(0f, 1f)
                                    val topCorner = ((1f - p) * 28f).dp
                                    translationY = (1f - p) * screenHeightPx
                                    shape = RoundedCornerShape(topStart = topCorner, topEnd = topCorner)
                                    clip = topCorner > 0.5.dp
                                }
                                .pointerInput(screenHeightPx) {
                                    val velocityTracker = VelocityTracker()
                                    detectVerticalDragGestures(
                                        onDragStart = { velocityTracker.resetTracking() },
                                        onVerticalDrag = { change, dragAmount ->
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            val next = (playerProgress.value - dragAmount / screenHeightPx)
                                                .coerceIn(0f, 1f)
                                            scope.launch { playerProgress.snapTo(next) }
                                        },
                                        onDragEnd = {
                                            val vy = velocityTracker.calculateVelocity().y
                                            val dismissThresholdPx = with(density) { 850.dp.toPx() }
                                            val shouldDismiss = playerProgress.value < 0.78f || vy > dismissThresholdPx
                                            if (shouldDismiss) {
                                                playerOpen = false
                                                scope.launch {
                                                    playerProgress.animateTo(0f, XmMotion.slowSpatial())
                                                }
                                            } else {
                                                scope.launch {
                                                    playerProgress.animateTo(1f, XmMotion.slowSpatial())
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            scope.launch {
                                                playerProgress.animateTo(
                                                    if (playerOpen) 1f else 0f,
                                                    XmMotion.slowSpatial(),
                                                )
                                            }
                                        },
                                    )
                                },
                        ) {
                            PlayerSheet(
                                state = state,
                                positionMs = viewModel.positionMs,
                                onDismiss = { playerOpen = false },
                                onToggle = viewModel::togglePlayback,
                                onStop = {
                                    viewModel.stopPlayback()
                                    playerOpen = false
                                },
                                onNext = viewModel::next,
                                onPrevious = viewModel::previous,
                                onSkip = viewModel::skipBy,
                                onSeek = viewModel::seekTo,
                                onSpeedChange = viewModel::setSpeed,
                                onAlbumSpeedChange = viewModel::setAlbumSpeed,
                                onQuality = { quality -> viewModel.setQuality(quality, applyImmediately = true) },
                                onEffect = viewModel::setEffect,
                                onEffectStrength = viewModel::setEffectStrength,
                                onVolumeBoost = viewModel::setVolumeBoost,
                                onFavorite = viewModel::toggleFavoriteOfPlaying,
                                isFavorite = state.playing?.let { track -> track.id in state.favoriteIds } == true,
                                onBookmark = viewModel::saveBookmark,
                                onSleepTimer = viewModel::setSleepTimer,
                                onSleepAtTrackEnd = viewModel::setSleepAtTrackEnd,
                                onVolume = viewModel::setVolume,
                                onSelectQueue = { index ->
                                    viewModel.playQueue(state.queue, index)
                                },
                                onQueueRange = viewModel::setQueueRange,
                                onRemoveQueueItem = viewModel::removeFromQueue,
                                onReverseQueue = viewModel::reverseQueue,
                                onOpenAlbum = { albumId ->
                                    playerOpen = false
                                    viewModel.openAlbum(albumId)
                                },
                                onSkipTrim = viewModel::setSkipTrim,
                                onAlbumSkipTrim = viewModel::setAlbumSkipTrim,
                                onClearAlbumSkipOverride = viewModel::clearAlbumSkipOverride,
                                onApplyRecommendedSkipToAlbum = viewModel::applyRecommendedSkipToAlbum,
                                onRefreshSkipRecommendation = viewModel::refreshSkipRecommendation,
                                onToggleEpisodeSkipDisabled = viewModel::toggleEpisodeSkipDisabled,
                                onToggleDanmaku = { viewModel.setDanmakuEnabled(!state.danmakuEnabled) },
                                onDownload = { quality -> state.playing?.let { viewModel.downloadTracks(listOf(it), quality) } },
                                commentsOpen = state.commentsOpen,
                                commentsScope = state.commentsScope,
                                commentsHot = state.commentsHot,
                                comments = state.comments,
                                commentsLoading = state.commentsLoading,
                                commentsError = state.commentsError,
                                commentsTotal = state.commentsTotal,
                                commentsHasMore = state.commentsHasMore,
                                onOpenComments = viewModel::openComments,
                                onCloseComments = viewModel::closeComments,
                                onLoadMoreComments = viewModel::loadMoreComments,
                                onRetryComments = viewModel::retryComments,
                                onSelectCommentsScope = viewModel::setCommentsScope,
                                onSelectCommentsHot = viewModel::setCommentsHot,
                                onToggleCommentReplies = viewModel::toggleCommentReplies,
                                onLoadMoreCommentReplies = viewModel::loadMoreCommentReplies,
                                onPostComment = viewModel::postTrackComment,
                                onDeleteComment = viewModel::deleteTrackComment,
                                onOpenManuscript = viewModel::openManuscript,
                                onCloseManuscript = viewModel::closeManuscript,
                                onRefreshManuscript = viewModel::refreshManuscript,
                                onManuscriptOffsetChange = viewModel::setManuscriptOffsetMs,
                                onManuscriptCopied = { viewModel.notifyMessage("已复制文稿全文") },
                            )
                        }
                    }

                    if (!playerOpen && state.commentsOpen) {
                        val myUid = state.accounts.firstOrNull { it.active }?.uid.orEmpty()
                        CommentsSheet(
                            total = state.commentsTotal,
                            comments = state.comments,
                            loading = state.commentsLoading,
                            error = state.commentsError,
                            hasMore = state.commentsHasMore,
                            onLoadMore = viewModel::loadMoreComments,
                            onRetry = viewModel::retryComments,
                            onDismiss = viewModel::closeComments,
                            scope = state.commentsScope,
                            canSwitchScope = false,
                            hot = state.commentsHot,
                            onSelectHot = viewModel::setCommentsHot,
                            repliesMap = state.commentReplies,
                            onToggleReplies = viewModel::toggleCommentReplies,
                            onLoadMoreReplies = viewModel::loadMoreCommentReplies,
                            canPost = false,
                            signedIn = state.signedIn,
                            myUid = myUid,
                            submitting = state.commentSubmitting,
                            onPostComment = viewModel::postTrackComment,
                            onDeleteComment = viewModel::deleteTrackComment,
                        )
                    }

                    state.socialKind?.let { kind ->
                        SocialSheet(
                            kind = kind,
                            state = state,
                            onDismiss = viewModel::closeSocial,
                            onOpenUser = viewModel::openUser,
                            onOpenAlbum = { albumId ->
                                viewModel.closeSocial()
                                viewModel.openAlbum(albumId)
                            },
                        )
                    }

                    if (state.updatePrompt) {
                        UpdatePromptDialog(
                            tag = state.updatePromptTag ?: "新版本",
                            progress = state.updateProgress,
                            ready = state.updateReady,
                            notes = state.updateNotes,
                            onDownload = viewModel::downloadUpdate,
                            onInstall = viewModel::installUpdate,
                            onDismiss = viewModel::dismissUpdatePrompt,
                        )
                    }
            }
        }
    }
}
