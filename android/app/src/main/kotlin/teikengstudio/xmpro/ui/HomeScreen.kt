package teikengstudio.xmpro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import teikengstudio.xmpro.model.Album
import teikengstudio.xmpro.model.AlbumBrowserSpec
import teikengstudio.xmpro.model.HomeAlbumStats
import teikengstudio.xmpro.model.HomeCategory
import teikengstudio.xmpro.model.HomeChannel
import teikengstudio.xmpro.model.HomeSection
import teikengstudio.xmpro.model.Track

private val HOME_TOP_TABS = listOf("精选", "分类", "排行")

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: UiState,
    bottomInset: Dp,
    onSearch: (String, String) -> Unit,
    onSearchMore: () -> Unit,
    onClearSearch: () -> Unit,
    onRefreshHome: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onPlay: (Track) -> Unit,
    onSelectChannel: (Int) -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectCategory: (Int) -> Unit = {},
    onMoveChannel: (Int, Int) -> Unit = { _, _ -> },
    onHideChannel: (Int) -> Unit = {},
    onShowChannel: (Int) -> Unit = {},
    onResetChannels: () -> Unit = {},
    onSelectRankCluster: (String) -> Unit = {},
    onSelectRankCategory: (String) -> Unit = {},
    onRefreshRank: () -> Unit = {},
    onPrefetchSubcategoryCovers: (HomeCategory) -> Unit = {},
    onOpenAlbumBrowser: (AlbumBrowserSpec) -> Unit = {},
    onLoadMoreCategory: () -> Unit = {},
    onBarsHidden: (Boolean) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val pagerState = rememberPagerState(pageCount = { HOME_TOP_TABS.size })
    var query by remember { mutableStateOf(state.query) }
    var editingChannels by remember { mutableStateOf(false) }
    val showingSearch = state.query.isNotEmpty()

    val allCategories = remember(state.categoryGroups) {
        state.categoryGroups.flatMap { it.categories }.distinctBy { it.id }
    }
    val visibleCategories = remember(state.visibleCategories, allCategories) {
        state.visibleCategories.ifEmpty { allCategories }
    }

    LaunchedEffect(state.query) {
        if (state.query.isEmpty() && query.isNotEmpty()) query = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        // 1. Clean editorial header: "发现好声音" + search capsule + ⊞ All Albums + ↻ Refresh.
        Text(
            text = "发现好声音",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 10.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CapsuleSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索专辑、声音、主播",
                onClear = {
                    query = ""
                    onClearSearch()
                },
                onSearch = {
                    keyboard?.hide()
                    if (query.isNotBlank()) onSearch(query.trim(), state.searchKind)
                },
                modifier = Modifier.weight(1f),
            )
            if (showingSearch) {
                TextButton(
                    onClick = {
                        keyboard?.hide()
                        query = ""
                        onClearSearch()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("取消", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                IconButton(
                    onClick = { onOpenAlbumBrowser(AlbumBrowserSpec(title = "全部专辑", initialCategoryId = 0)) },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        Icons.Outlined.GridView,
                        contentDescription = "全部专辑",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (pagerState.currentPage == 0) {
                    IconButton(
                        onClick = onRefreshHome,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "刷新",
                            tint = scheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // 2. Centered primary navigation: 精选 | 分类 | 排行 (or search type switch while searching).
        AnimatedContent(
            targetState = showingSearch,
            transitionSpec = { fadeIn(XmMotion.overlayIn()) togetherWith fadeOut(XmMotion.overlayOut()) },
            label = "homeHeaderTabs",
        ) { isSearch ->
            if (isSearch) {
                UnderlineTabBar(
                    tabs = listOf("专辑", "声音"),
                    selectedIndex = if (state.searchKind == "album") 0 else 1,
                    onSelect = { idx ->
                        onSearch(state.query, if (idx == 0) "album" else "track")
                    },
                    centered = true,
                    compact = true,
                    spacing = 36.dp,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            } else {
                UnderlineTabBar(
                    tabs = HOME_TOP_TABS,
                    selectedIndex = pagerState.currentPage,
                    onSelect = { index ->
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                    centered = true,
                    spacing = 32.dp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                )
            }
        }

        // 3. Body: Search results OR 3-page HorizontalPager (精选 | 分类 | 排行).
        if (showingSearch) {
            SearchResultsBody(
                state = state,
                bottomInset = bottomInset,
                onOpenAlbum = onOpenAlbum,
                onPlay = onPlay,
                onSearchMore = onSearchMore,
                onBarsHidden = onBarsHidden,
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
            ) { page ->
                when (page) {
                    0 -> DiscoverFeaturedTab(
                        state = state,
                        bottomInset = bottomInset,
                        onRefresh = onRefreshHome,
                        onSelectChannel = onSelectChannel,
                        onSelectTab = onSelectTab,
                        onEditChannels = { editingChannels = true },
                        onOpenAlbum = onOpenAlbum,
                        onOpenRankingTab = { scope.launch { pagerState.animateScrollToPage(2) } },
                        onOpenAllAlbums = {
                            onOpenAlbumBrowser(AlbumBrowserSpec(title = "全部专辑", initialCategoryId = 0))
                        },
                        onLoadMoreCategory = onLoadMoreCategory,
                        onBarsHidden = onBarsHidden,
                    )

                    1 -> DiscoverCategoryTab(
                        state = state,
                        categories = visibleCategories,
                        bottomInset = bottomInset,
                        onSelectCategory = onSelectCategory,
                        onPrefetchCovers = onPrefetchSubcategoryCovers,
                        onOpenBrowser = onOpenAlbumBrowser,
                        onRefresh = onRefreshHome,
                        onBarsHidden = onBarsHidden,
                    )

                    else -> DiscoverRankingTab(
                        state = state,
                        bottomInset = bottomInset,
                        onSelectCluster = onSelectRankCluster,
                        onSelectCategory = onSelectRankCategory,
                        onRefresh = onRefreshRank,
                        onOpenAlbum = onOpenAlbum,
                        onBarsHidden = onBarsHidden,
                    )
                }
            }
        }
    }

    if (editingChannels) {
        ChannelEditorSheet(
            visible = state.channels,
            hidden = state.hiddenChannels,
            onMove = onMoveChannel,
            onHide = onHideChannel,
            onShow = onShowChannel,
            onReset = onResetChannels,
            onDismiss = { editingChannels = false },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverFeaturedTab(
    state: UiState,
    bottomInset: Dp,
    onRefresh: () -> Unit,
    onSelectChannel: (Int) -> Unit,
    onSelectTab: (Int) -> Unit,
    onEditChannels: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenRankingTab: () -> Unit,
    onOpenAllAlbums: () -> Unit,
    onLoadMoreCategory: () -> Unit,
    onBarsHidden: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    ScrollHideEffect(listState, onBarsHidden)

    Column(Modifier.fillMaxSize()) {
        // Channel pill row: 推荐 | 小说 | 相声评书 | 儿童 | 历史… (210ms rounded corner morph).
        if (state.channels.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(state.channels, key = { it.pageId }) { channel ->
                    MorphChannelChip(
                        selected = channel.pageId == state.channelId,
                        label = channel.title,
                        onClick = { onSelectChannel(channel.pageId) },
                        onLongClick = onEditChannels,
                    )
                }
            }
        }
        if (state.tabs.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(state.tabs, key = { it.tabId }) { tab ->
                    val active = tab.tabId == state.tabId
                    val color by animateColorAsState(
                        targetValue = if (active) scheme.primary else scheme.onSurfaceVariant,
                        animationSpec = XmMotion.morph(),
                        label = "subTabColor",
                    )
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = color,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectTab(tab.tabId) }
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (state.homeLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }
        state.homeError?.let { err ->
            Surface(
                color = scheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    err,
                    color = scheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = state.homeLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = bottomInset),
            ) {
                val hasServerRanking = state.sections.any { it.isRanking }
                val isFirstChannel = state.channels.firstOrNull()?.pageId == state.channelId || state.channelId == 2
                if (!hasServerRanking && isFirstChannel && state.clusterRankAlbums.isNotEmpty()) {
                    item(key = "fallback-rank-hdr") {
                        SectionHeaderRow(
                            title = "排行榜 · 全站热播榜",
                            actionLabel = "完整榜单",
                            onAction = onOpenRankingTab,
                        )
                    }
                    val topFive = state.clusterRankAlbums.take(5)
                    itemsIndexed(
                        topFive,
                        key = { idx, album -> "fallback-rank-$idx-${album.id}" },
                    ) { index, album ->
                        FeaturedRankingCardRow(
                            rank = index + 1,
                            album = album,
                            onClick = { onOpenAlbum(album.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }

                val shownIds = mutableSetOf<String>()
                if (state.sections.isNotEmpty()) {
                    state.sections.forEachIndexed { secIndex, section ->
                        section.albums.forEach { shownIds.add(it.id) }
                        if (section.isRanking) {
                            item(key = "sec-hdr-$secIndex-${section.title}") {
                                SectionHeaderRow(
                                    title = "排行榜 · ${section.title}",
                                    actionLabel = "完整榜单",
                                    onAction = onOpenRankingTab,
                                )
                            }
                            itemsIndexed(
                                section.albums,
                                key = { idx, album -> "sec-rank-$secIndex-$idx-${album.id}" },
                            ) { index, album ->
                                FeaturedRankingCardRow(
                                    rank = index + 1,
                                    album = album,
                                    onClick = { onOpenAlbum(album.id) },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                            }
                        } else {
                            item(key = "sec-hdr-$secIndex-${section.title}") {
                                SectionHeaderRow(
                                    title = section.title,
                                    actionLabel = "全部专辑",
                                    onAction = onOpenAllAlbums,
                                )
                            }
                            val pairs = section.albums.chunked(2)
                            itemsIndexed(
                                pairs,
                                key = { rowIdx, pair -> "sec-grid-$secIndex-$rowIdx-${pair.first().id}" },
                            ) { _, pair ->
                                TwoColumnAlbumRow(
                                    albums = pair,
                                    statsMap = section.stats,
                                    onOpenAlbum = onOpenAlbum,
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                            }
                        }
                    }
                }

                val extraAlbums = state.categoryAlbums.filter { it.id !in shownIds }
                if (extraAlbums.isNotEmpty()) {
                    item(key = "more-featured-hdr") {
                        SectionHeaderRow(
                            title = if (state.sections.isEmpty()) "精彩推荐" else "更多推荐",
                            actionLabel = "全部专辑",
                            onAction = onOpenAllAlbums,
                        )
                    }
                    val pairs = extraAlbums.chunked(2)
                    itemsIndexed(
                        pairs,
                        key = { rowIdx, pair -> "extra-grid-$rowIdx-${pair.first().id}" },
                    ) { _, pair ->
                        TwoColumnAlbumRow(
                            albums = pair,
                            statsMap = state.categoryAlbumStats,
                            onOpenAlbum = onOpenAlbum,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }
                    if (state.categoryHasMore) {
                        item(key = "extra-more") {
                            LaunchedEffect(
                                state.categoryPage,
                                state.selectedCategoryId,
                                state.selectedSubcategory,
                                state.categorySort,
                            ) { onLoadMoreCategory() }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.categoryLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        "上滑加载更多",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverCategoryTab(
    state: UiState,
    categories: List<HomeCategory>,
    bottomInset: Dp,
    onSelectCategory: (Int) -> Unit,
    onPrefetchCovers: (HomeCategory) -> Unit,
    onOpenBrowser: (AlbumBrowserSpec) -> Unit,
    onRefresh: () -> Unit,
    onBarsHidden: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    ScrollHideEffect(listState, onBarsHidden)

    if (categories.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (state.homeLoading) {
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.4.dp)
            } else {
                Text("暂无分类数据", color = scheme.onSurfaceVariant)
            }
        }
        return
    }

    val selectedIndex = categories.indexOfFirst { it.id == state.selectedCategoryId }.coerceAtLeast(0)
    val selectedCategory = categories[selectedIndex]

    LaunchedEffect(selectedCategory.id) {
        onPrefetchCovers(selectedCategory)
    }

    Column(Modifier.fillMaxSize()) {
        UnderlineTabBar(
            tabs = remember(categories) { categories.map { it.name } },
            selectedIndex = selectedIndex,
            onSelect = { idx -> onSelectCategory(categories[idx].id) },
            compact = true,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "cat-title-${selectedCategory.id}") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedCategory.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "刷新",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // "✨ {分类名}精选" featured pill button matching reference recording.
            item(key = "cat-featured-${selectedCategory.id}") {
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        onOpenBrowser(
                            AlbumBrowserSpec(
                                title = selectedCategory.name,
                                initialCategoryId = selectedCategory.id,
                                lockedCategory = selectedCategory,
                                initialSubcategory = null,
                            ),
                        )
                    },
                    interactionSource = interaction,
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.primaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .expressivePress(interaction, pressedScale = 0.96f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${selectedCategory.name}精选",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Subcategory wide cards with representative thumbnail covers.
            items(selectedCategory.subcategories, key = { "${selectedCategory.id}-${it.id}" }) { sub ->
                val coverUrl = state.subcategoryCovers["${selectedCategory.id}:${sub.name}"]
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        onOpenBrowser(
                            AlbumBrowserSpec(
                                title = sub.name,
                                initialCategoryId = selectedCategory.id,
                                lockedCategory = selectedCategory,
                                initialSubcategory = sub.name,
                            ),
                        )
                    },
                    interactionSource = interaction,
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressivePress(interaction, pressedScale = 0.98f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (coverUrl != null) {
                            Cover(url = coverUrl, size = 46)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(scheme.primaryContainer.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = sub.name.take(1),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.primary,
                                )
                            }
                        }
                        Text(
                            text = sub.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp),
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverRankingTab(
    state: UiState,
    bottomInset: Dp,
    onSelectCluster: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onBarsHidden: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    ScrollHideEffect(listState, onBarsHidden)

    val clusters = state.rankClusters
    val activeCluster = clusters.firstOrNull { it.clusterCode == state.selectedRankClusterCode }
        ?: clusters.firstOrNull()
    val categories = activeCluster?.categories.orEmpty()
    val activeCatIndex = categories.indexOfFirst { it.categoryCode == state.selectedRankCategoryCode }.coerceAtLeast(0)
    val activeClusterIndex = clusters.indexOfFirst { it.clusterCode == activeCluster?.clusterCode }.coerceAtLeast(0)

    LaunchedEffect(state.selectedRankClusterCode, state.selectedRankCategoryCode) {
        if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
    }

    Column(Modifier.fillMaxSize()) {
        // Row 1: Channel dimension (全站 | 有声书 | 相声评书 | 儿童…).
        if (categories.isNotEmpty()) {
            UnderlineTabBar(
                tabs = remember(categories) { categories.map { it.title } },
                selectedIndex = activeCatIndex,
                onSelect = { idx -> onSelectCategory(categories[idx].categoryCode) },
                compact = true,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        // Row 2: Ranking cluster dimension (热播 | 新品 | 畅销 | 口碑…).
        if (clusters.isNotEmpty()) {
            UnderlineTabBar(
                tabs = remember(clusters) { clusters.map { it.shortTitle } },
                selectedIndex = activeClusterIndex,
                onSelect = { idx -> onSelectCluster(clusters[idx].clusterCode) },
                compact = true,
                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
            )
        }
        if (state.clusterRankLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }
        state.clusterRankError?.let { err ->
            Surface(
                color = scheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    err,
                    color = scheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = state.clusterRankLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "rank-heading-${activeCluster?.clusterCode}") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = activeCluster?.title ?: "热播榜",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "刷新榜单",
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                itemsIndexed(
                    state.clusterRankAlbums,
                    key = { idx, album -> "crank-${state.selectedRankClusterCode}-${state.selectedRankCategoryCode}-$idx-${album.id}" },
                ) { index, album ->
                    FullRankingCardRow(
                        rank = index + 1,
                        album = album,
                        stats = state.clusterRankStats[album.id],
                        onClick = { onOpenAlbum(album.id) },
                    )
                }
                if (state.clusterRankAlbums.isEmpty() && !state.clusterRankLoading && state.clusterRankError == null) {
                    item(key = "rank-empty") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 56.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("暂无榜单数据", color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultsBody(
    state: UiState,
    bottomInset: Dp,
    onOpenAlbum: (String) -> Unit,
    onPlay: (Track) -> Unit,
    onSearchMore: () -> Unit,
    onBarsHidden: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    ScrollHideEffect(listState, onBarsHidden)

    Column(Modifier.fillMaxSize()) {
        if (state.searching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }
        state.searchError?.let { err ->
            Surface(
                color = scheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    err,
                    color = scheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomInset),
            verticalArrangement = Arrangement.spacedBy(if (state.searchKind == "album") 12.dp else 4.dp),
        ) {
            if (state.searchKind == "album") {
                val pairs = state.albums.chunked(2)
                itemsIndexed(pairs, key = { idx, pair -> "search-album-$idx-${pair.first().id}" }) { _, pair ->
                    TwoColumnAlbumRow(
                        albums = pair,
                        statsMap = emptyMap(),
                        onOpenAlbum = onOpenAlbum,
                    )
                }
            } else {
                items(state.tracks, key = { "search-track-${it.id}" }) { track ->
                    TrackRow(track = track, onPlay = { onPlay(track) })
                }
            }
            if (state.searchMore) {
                item(key = "search-more") {
                    LaunchedEffect(state.searchPage, state.searchKind) { onSearchMore() }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.searchLoadingMore) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else {
                            Text(
                                "上滑加载更多",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (state.tracks.isNotEmpty() || state.albums.isNotEmpty()) {
                item(key = "search-end") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "没有更多了",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** 01..09 rounded low-elevation ranking row inside 精选. */
@Composable
private fun FeaturedRankingCardRow(
    rank: Int,
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val rankColor = if (rank <= 3) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.72f)
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .expressivePress(interaction, pressedScale = 0.98f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "%02d".format(rank),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = rankColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(26.dp),
            )
            Cover(
                url = album.coverUrl,
                size = 50,
                modifier = Modifier.sharedAlbumCover(album.id),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (album.artist.isNotEmpty()) {
                    Text(
                        text = album.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

/** Full ranking card row inside the 排行 tab (rank + 58dp cover + title + artist + stats). */
@Composable
private fun FullRankingCardRow(
    rank: Int,
    album: Album,
    stats: HomeAlbumStats?,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val rankColor = if (rank <= 3) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.72f)
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .expressivePress(interaction, pressedScale = 0.98f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = rank.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = rankColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(24.dp),
            )
            Cover(
                url = album.coverUrl,
                size = 58,
                modifier = Modifier.sharedAlbumCover(album.id),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (album.artist.isNotEmpty()) {
                    Text(
                        text = album.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                val meta = buildList {
                    stats?.playCount?.takeIf { it > 0 }?.let { add("${count(it)}播放") }
                    stats?.score?.let { add("%.1f分".format(it)) }
                    if (album.total > 0) add("${album.total}集")
                    if (stats?.finished == true) add("完结")
                }.joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

/** Generous 2-column album grid row shared by 精选, 搜索, and 全部专辑. */
@Composable
fun TwoColumnAlbumRow(
    albums: List<Album>,
    statsMap: Map<String, HomeAlbumStats>,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (album in albums) {
            TwoColumnAlbumCard(
                album = album,
                stats = statsMap[album.id],
                onClick = { onOpenAlbum(album.id) },
                modifier = Modifier.weight(1f),
            )
        }
        if (albums.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun TwoColumnAlbumCard(
    album: Album,
    stats: HomeAlbumStats?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val context = LocalContext.current
    Column(
        modifier = modifier
            .expressivePress(interaction, pressedScale = 0.97f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .sharedAlbumCover(album.id)
                .clip(RoundedCornerShape(14.dp))
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (album.coverUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(album.coverUrl)
                        .crossfade(160)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 19.sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = album.artist.ifEmpty { " " },
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
        val leftMeta = buildList {
            if (album.total > 0) add("${album.total} 集")
            stats?.playCount?.takeIf { it > 0 }?.let { add("${count(it)} 播放") }
            if (stats?.finished == true) add("完结")
        }.joinToString(" · ")
        if (leftMeta.isNotEmpty() || stats?.score != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = leftMeta,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                stats?.score?.let { score ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(start = 6.dp),
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = "%.1f".format(score),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.primary,
                        )
                    }
                }
            }
        }
    }
}

/** Channel chip with 210ms corner morph (12dp -> 18dp) and color transition. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MorphChannelChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val corner by animateDpAsState(
        targetValue = if (selected) 18.dp else 10.dp,
        animationSpec = XmMotion.morph(),
        label = "channelCorner",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else Color.Transparent,
        animationSpec = XmMotion.morph(),
        label = "channelBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = XmMotion.morph(),
        label = "channelFg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.Transparent else scheme.outlineVariant.copy(alpha = 0.65f),
        animationSpec = XmMotion.morph(),
        label = "channelBorder",
    )
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = Modifier
            .expressivePress(interaction, pressedScale = 0.94f)
            .clip(shape)
            .background(bg)
            .border(0.8.dp, borderColor, shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
            maxLines = 1,
        )
    }
}

/** Retracts the floating chrome once the list leaves its first row. */
@Composable
fun ScrollHideEffect(
    state: androidx.compose.foundation.lazy.LazyListState,
    onBarsHidden: (Boolean) -> Unit,
) {
    LaunchedEffect(state) {
        var anchor = 0
        androidx.compose.runtime.snapshotFlow {
            state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            val position = index * 100_000 + offset
            when {
                index == 0 && offset <= 24 -> {
                    anchor = 0
                    onBarsHidden(false)
                }

                position > anchor + 120 -> {
                    anchor = position
                    onBarsHidden(true)
                }

                position < anchor - 120 -> {
                    anchor = position
                    onBarsHidden(false)
                }
            }
        }
    }
}

@Composable
fun CapsuleSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier
            .height(44.dp)
            .border(0.8.dp, scheme.outlineVariant.copy(alpha = 0.65f), shape),
        shape = shape,
        color = scheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(9.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (onSearch != null) ImeAction.Search else ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = { onSearch?.invoke() },
                        onDone = { onSearch?.invoke() },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (value.isNotEmpty() && onClear != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "清空",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PillChip(
    selected: Boolean,
    label: String,
    compact: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else scheme.surfaceContainerLow,
        animationSpec = XmMotion.morph(),
        label = "pillBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = XmMotion.morph(),
        label = "pillFg",
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 20.dp else 12.dp,
        animationSpec = XmMotion.morph(),
        label = "pillCorner",
    )
    val shape = RoundedCornerShape(corner)
    val body = @Composable {
        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 6.dp else 8.dp,
            ),
        )
    }
    val modifier = Modifier
        .expressivePress(interaction, pressedScale = 0.94f)
        .clip(shape)
        .background(bg)
        .then(
            if (onLongClick == null) {
                Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
            } else {
                Modifier.combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
            },
        )
    Box(modifier = modifier, contentAlignment = Alignment.Center) { body() }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ChannelEditorSheet(
    visible: List<HomeChannel>,
    hidden: List<HomeChannel>,
    onMove: (Int, Int) -> Unit,
    onHide: (Int) -> Unit,
    onShow: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "编辑频道",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "长按精选页频道胶囊可随时打开",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onReset) { Text("恢复默认") }
        }
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            itemsIndexed(visible) { index, channel ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            (index + 1).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        channel.title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                    )
                    IconButton(
                        onClick = { onMove(channel.pageId, -1) },
                        enabled = index > 0,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "前移", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { onMove(channel.pageId, 1) },
                        enabled = index < visible.lastIndex,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "后移", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { onHide(channel.pageId) },
                        enabled = visible.size > 1,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "隐藏", modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (hidden.isNotEmpty()) {
                item {
                    Text(
                        "已隐藏",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(hidden, key = { "hidden-${it.pageId}" }) { channel ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            channel.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        )
                        TextButton(onClick = { onShow(channel.pageId) }) { Text("恢复") }
                    }
                }
            }
        }
    }
}

@Composable
fun Cover(url: String?, size: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(url)
            .crossfade(160)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
fun TrackRow(track: Track, onPlay: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onPlay,
        interactionSource = interaction,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .expressivePress(interaction, pressedScale = 0.98f),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(track.coverUrl, 48)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    track.title.ifEmpty { track.number },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        track.artist.takeIf { it.isNotEmpty() },
                        formatDuration(track.duration),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            FilledTonalIconButton(
                onClick = onPlay,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "播放",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

fun formatDuration(seconds: Double): String {
    if (!seconds.isFinite() || seconds <= 0) return "--:--"
    val total = seconds.toInt()
    val hours = total / 3600
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, (total % 3600) / 60, total % 60)
    } else {
        "%d:%02d".format(total / 60, total % 60)
    }
}

fun count(value: Long): String = when {
    value >= 100_000_000L -> "%.1f亿".format(value / 100_000_000.0)
    value >= 10_000L -> "%.1f万".format(value / 10_000.0)
    else -> value.toString()
}

fun count(value: Int): String = count(value.toLong())
