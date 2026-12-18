package teikengstudio.xmpro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import teikengstudio.xmpro.model.Album
import teikengstudio.xmpro.model.HomeAlbumStats
import teikengstudio.xmpro.model.HomeCategory
import teikengstudio.xmpro.model.HomeCategoryGroup
import teikengstudio.xmpro.model.HomeChannel
import teikengstudio.xmpro.model.HomeSection
import teikengstudio.xmpro.model.HomeSubcategory
import teikengstudio.xmpro.model.RANKING_CHANNEL_ID
import teikengstudio.xmpro.model.RankingListInfo
import teikengstudio.xmpro.model.Track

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
    onSelectSubcategory: (String?) -> Unit = {},
    onSelectCategorySort: (Int) -> Unit = {},
    onLoadMoreCategory: () -> Unit = {},
    onMoveCategory: (Int, Int) -> Unit = { _, _ -> },
    onHideCategory: (Int) -> Unit = {},
    onShowCategory: (Int) -> Unit = {},
    onResetCategories: () -> Unit = {},
    onSelectNovelSubcategory: (String?) -> Unit = {},
    onSelectNovelSort: (Int) -> Unit = {},
    onLoadMoreNovel: () -> Unit = {},
    onSelectRanking: (String) -> Unit = {},
    onLoadMoreRanking: () -> Unit = {},
    onMoveChannel: (Int, Int) -> Unit = { _, _ -> },
    onHideChannel: (Int) -> Unit = {},
    onShowChannel: (Int) -> Unit = {},
    onResetChannels: () -> Unit = {},
    barsVisible: Boolean = true,
    onBarsHidden: (Boolean) -> Unit = {},
) {
    var editingChannels by remember { mutableStateOf(false) }
    var pickingCategory by remember { mutableStateOf(false) }
    var pickingNovelSub by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    ScrollHideEffect(listState, onBarsHidden)
    var query by remember { mutableStateOf(state.query) }
    val keyboard = LocalSoftwareKeyboardController.current
    val showingSearch = state.query.isNotEmpty()
    val allCategories = remember(state.categoryGroups) {
        state.categoryGroups.flatMap { it.categories }
    }
    val visibleCategories = remember(state.visibleCategories, allCategories) {
        state.visibleCategories.ifEmpty { allCategories }
    }
    val selectedCategory = remember(visibleCategories, allCategories, state.selectedCategoryId) {
        visibleCategories.firstOrNull { it.id == state.selectedCategoryId }
            ?: allCategories.firstOrNull { it.id == state.selectedCategoryId }
            ?: visibleCategories.firstOrNull()
    }
    val novelSubcategories = remember(allCategories) {
        val raw = allCategories.firstOrNull { it.id == 3 }?.subcategories.orEmpty()
        val priority = listOf(
            "言情", "悬疑", "都市", "幻想", "武侠", "历史",
            "男生最爱", "女生最爱", "仙侠幻想", "都市重生", "悬疑推理",
            "历史纵横", "古风言情", "宫闱宅斗", "三体科幻", "出版小说",
            "热门小说", "免费精选",
        )
        val byName = raw.associateBy { it.name }
        val head = priority.mapNotNull { byName[it] }
        val headNames = head.mapTo(mutableSetOf()) { it.name }
        head + raw.filter { it.name !in headNames }
    }
    val isRecommend = state.channelId == 2 ||
        state.channels.firstOrNull { it.pageId == state.channelId }?.title == "推荐"
    val isNovel = state.channelId == 22 ||
        state.channels.firstOrNull { it.pageId == state.channelId }?.title == "小说"
    val isRankingChannel = state.channelId == RANKING_CHANNEL_ID

    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.25f

    Column(
        Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        AnimatedVisibility(
            visible = barsVisible || showingSearch || searchExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column {
                if (showingSearch || searchExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CapsuleSearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = "搜索专辑或声音",
                            onClear = {
                                query = ""
                                onClearSearch()
                            },
                            onSearch = {
                                keyboard?.hide()
                                onSearch(query, state.searchKind)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                keyboard?.hide()
                                query = ""
                                searchExpanded = false
                                if (showingSearch) onClearSearch()
                            },
                        ) {
                            Text("取消", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    // Clean editorial top bar: left-aligned large tabs + right search & tune icons.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items(state.channels, key = { it.pageId }) { channel ->
                                EditorialTopTab(
                                    selected = channel.pageId == state.channelId,
                                    label = channel.title,
                                    onClick = { onSelectChannel(channel.pageId) },
                                )
                            }
                            item(key = "ranking-channel") {
                                EditorialTopTab(
                                    selected = isRankingChannel,
                                    label = "排行",
                                    onClick = { onSelectChannel(RANKING_CHANNEL_ID) },
                                )
                            }
                        }
                        IconButton(
                            onClick = { searchExpanded = true },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = "搜索",
                                tint = scheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = { editingChannels = true },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = "编辑频道",
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
                if (!showingSearch && !searchExpanded && state.tabs.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(state.tabs, key = { it.tabId }) { tab ->
                            InlineFilterTab(
                                selected = tab.tabId == state.tabId && (!isNovel || state.novelSubcategory == null),
                                label = tab.title,
                                onClick = {
                                    if (isNovel) onSelectNovelSubcategory(null)
                                    onSelectTab(tab.tabId)
                                },
                            )
                        }
                    }
                }
                if (showingSearch) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(listOf("album" to "专辑", "track" to "声音")) { (kind, label) ->
                            PillChip(
                                selected = state.searchKind == kind,
                                label = label,
                                compact = true,
                                onClick = { onSearch(state.query, kind) },
                            )
                        }
                    }
                }
            }
        }
        if ((state.homeLoading || (isRankingChannel && state.rankingLoading)) && !showingSearch || state.searching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }
        val error = when {
            showingSearch -> state.searchError
            isRankingChannel -> state.rankingError
            else -> state.homeError
        }
        if (error != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    error,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        PullToRefreshBox(
            isRefreshing = (state.homeLoading || (isRankingChannel && state.rankingLoading)) && !showingSearch,
            onRefresh = { if (!showingSearch) onRefreshHome() },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(top = 2.dp, bottom = bottomInset),
            ) {
            if (showingSearch) {
                if (state.searchKind == "album") {
                    items(state.albums, key = { "album-${it.id}" }) { album ->
                        AlbumCard(
                            album = album,
                            stats = null,
                            rank = null,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                            onClick = { onOpenAlbum(album.id) },
                        )
                    }
                } else {
                    items(state.tracks, key = { "track-${it.id}" }) { track ->
                        TrackRow(
                            track = track,
                            onPlay = { onPlay(track) },
                        )
                    }
                }
                if (state.searchMore) {
                    item(key = "search-more") {
                        // Compose only builds the footer once the list has been
                        // scrolled to its end, which is exactly the moment to ask
                        // for the next page.
                        LaunchedEffect(state.searchPage, state.searchKind) { onSearchMore() }
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.searchLoadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(
                                    "上滑加载更多",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (state.tracks.isNotEmpty() || state.albums.isNotEmpty()) {
                    item(key = "search-end") {
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "没有更多了",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (isRankingChannel) {
                if (state.rankings.isNotEmpty()) {
                    item(key = "ranking-header") {
                        RankingDiscoveryHeader(
                            rankings = state.rankings,
                            selectedKey = state.selectedRankingKey,
                            total = state.rankingTotal,
                            onSelectRanking = onSelectRanking,
                        )
                    }
                }
                itemsIndexed(
                    state.rankingAlbums,
                    key = { _, album -> "rank-${state.selectedRankingKey}-${album.id}" },
                ) { index, album ->
                    CompactAlbumRow(
                        album = album,
                        stats = state.rankingAlbumStats[album.id],
                        rank = index + 1,
                        onClick = { onOpenAlbum(album.id) },
                    )
                }
                if (state.rankingHasMore) {
                    item(key = "ranking-more") {
                        LaunchedEffect(state.rankingPage, state.selectedRankingKey) {
                            onLoadMoreRanking()
                        }
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.rankingLoadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(
                                    "上滑加载更多",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (state.rankingAlbums.isNotEmpty()) {
                    item(key = "ranking-end") {
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "已显示全部 ${state.rankingAlbums.size} 部上榜专辑",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                if (isRecommend && visibleCategories.isNotEmpty()) {
                    item(key = "category-header") {
                        CategoryDiscoveryHeader(
                            categories = visibleCategories,
                            selectedCategory = selectedCategory,
                            selectedSubcategory = state.selectedSubcategory,
                            sort = state.categorySort,
                            loading = state.categoryLoading,
                            onSelectCategory = onSelectCategory,
                            onSelectSubcategory = onSelectSubcategory,
                            onSelectSort = onSelectCategorySort,
                            onOpenAll = { pickingCategory = true },
                        )
                    }
                    val featuredAlbums = state.categoryAlbums.take(6)
                    val gridAlbums = if (state.categoryAlbums.size > 6) {
                        state.categoryAlbums.drop(6)
                    } else {
                        state.categoryAlbums
                    }
                    if (featuredAlbums.isNotEmpty()) {
                        item(key = "featured-carousel") {
                            FeaturedCarouselSection(
                                title = selectedCategory?.name?.let { "${it}精选好书" } ?: "爆款精选",
                                albums = featuredAlbums,
                                onOpenAlbum = onOpenAlbum,
                            )
                        }
                    }
                    val embeddedRankings = state.rankingAlbums.ifEmpty {
                        state.categoryAlbums.take(5)
                    }.take(5)
                    if (embeddedRankings.isNotEmpty()) {
                        item(key = "embedded-ranking-card") {
                            EmbeddedRankingCard(
                                title = "有声书热播榜",
                                albums = embeddedRankings,
                                statsMap = if (state.rankingAlbums.isNotEmpty()) {
                                    state.rankingAlbumStats
                                } else {
                                    state.categoryAlbumStats
                                },
                                onOpenAlbum = onOpenAlbum,
                                onOpenFullRanking = { onSelectChannel(RANKING_CHANNEL_ID) },
                            )
                        }
                    }
                    if (gridAlbums.isNotEmpty()) {
                        item(key = "grid-section-title") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = state.selectedSubcategory?.let { "$it · 推荐" } ?: "精选推荐",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                SortToggleChip(sort = state.categorySort, onSelectSort = onSelectCategorySort)
                            }
                        }
                    }
                    val categoryRows = gridAlbums.chunked(3)
                    itemsIndexed(
                        categoryRows,
                        key = { rowIndex, row -> "cat-row-$rowIndex-${row.first().id}" },
                    ) { _, row ->
                        CleanAlbumGridRow(
                            albums = row,
                            statsMap = state.categoryAlbumStats,
                            onOpenAlbum = onOpenAlbum,
                        )
                    }
                    if (state.categoryHasMore) {
                        item(key = "category-more") {
                            LaunchedEffect(
                                state.categoryPage,
                                state.selectedCategoryId,
                                state.selectedSubcategory,
                                state.categorySort,
                            ) { onLoadMoreCategory() }
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.categoryLoadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(
                                        "上滑加载更多",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else if (state.categoryAlbums.isNotEmpty()) {
                        item(key = "category-end") {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "没有更多了",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (isNovel && novelSubcategories.isNotEmpty()) {
                    item(key = "novel-category-header") {
                        NovelCategoryHeader(
                            subcategories = novelSubcategories,
                            selectedSubcategory = state.novelSubcategory,
                            sort = state.novelSort,
                            loading = state.novelLoading,
                            onSelectSubcategory = onSelectNovelSubcategory,
                            onSelectSort = onSelectNovelSort,
                            onOpenAll = { pickingNovelSub = true },
                        )
                    }
                    if (state.novelSubcategory != null) {
                        val novelRows = state.novelAlbums.chunked(3)
                        itemsIndexed(
                            novelRows,
                            key = { rowIndex, row -> "novel-row-$rowIndex-${row.first().id}" },
                        ) { _, row ->
                            CleanAlbumGridRow(
                                albums = row,
                                statsMap = state.novelAlbumStats,
                                onOpenAlbum = onOpenAlbum,
                            )
                        }
                        if (state.novelHasMore) {
                            item(key = "novel-more") {
                                LaunchedEffect(
                                    state.novelPage,
                                    state.novelSubcategory,
                                    state.novelSort,
                                ) { onLoadMoreNovel() }
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (state.novelLoadingMore) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Text(
                                            "上滑加载更多",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else if (state.novelAlbums.isNotEmpty()) {
                            item(key = "novel-end") {
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "没有更多了",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(state.sections, key = { index, section -> "sec-$index-${section.title}" }) { _, section ->
                            SectionBlock(section, onOpenAlbum)
                        }
                    }
                } else {
                    itemsIndexed(state.sections, key = { index, section -> "sec-$index-${section.title}" }) { _, section ->
                        SectionBlock(section, onOpenAlbum)
                    }
                }
            }
        }
        }
    }

    if (pickingNovelSub && novelSubcategories.isNotEmpty()) {
        NovelSubcategorySheet(
            subcategories = novelSubcategories,
            selected = state.novelSubcategory,
            onSelect = { name ->
                pickingNovelSub = false
                onSelectNovelSubcategory(name)
            },
            onDismiss = { pickingNovelSub = false },
        )
    }

    if (pickingCategory && state.categoryGroups.isNotEmpty()) {
        CategoryPickerSheet(
            groups = state.categoryGroups,
            visible = visibleCategories,
            hidden = state.hiddenCategories,
            selectedId = selectedCategory?.id ?: 0,
            onSelect = { id ->
                pickingCategory = false
                onSelectCategory(id)
            },
            onMove = onMoveCategory,
            onHide = onHideCategory,
            onShow = onShowCategory,
            onReset = onResetCategories,
            onDismiss = { pickingCategory = false },
        )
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

/** Retracts the floating chrome once the list leaves its first row. */
@Composable
private fun ScrollHideEffect(
    state: androidx.compose.foundation.lazy.LazyListState,
    onBarsHidden: (Boolean) -> Unit,
) {
    androidx.compose.runtime.LaunchedEffect(state) {
        var anchor = 0
        androidx.compose.runtime.snapshotFlow {
            state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            val position = index * 100_000 + offset
            when {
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
    Surface(
        modifier = modifier.height(38.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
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
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
    val color = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val body = @Composable {
        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 6.dp else 8.dp,
            ),
        )
    }
    // A plain Surface cannot hold both callbacks, so the long press path swaps
    // the clickable receiver; without a long press the Surface keeps its own.
    if (onLongClick == null) {
        Surface(onClick = onClick, shape = CircleShape, color = color) { body() }
    } else {
        Surface(
            shape = CircleShape,
            color = color,
            modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        ) {
            body()
        }
    }
}

/**
 * Lets the user reorder and remove header channels. Hidden channels stay in the
 * list so they can be restored without leaving the sheet.
 */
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
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "编辑频道",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "用箭头调整顺序，点叉号从顶部移除",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onReset) { Text("恢复默认") }
        }
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            itemsIndexed(visible) { index, channel ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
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
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    IconButton(
                        onClick = { onMove(channel.pageId, -1) },
                        enabled = index > 0,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowUp,
                            contentDescription = "前移",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onMove(channel.pageId, 1) },
                        enabled = index < visible.lastIndex,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = "后移",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onHide(channel.pageId) },
                        enabled = visible.size > 1,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "隐藏",
                            modifier = Modifier.size(18.dp),
                        )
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
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            channel.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        )
                        TextButton(onClick = { onShow(channel.pageId) }) { Text("恢复") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionBlock(section: HomeSection, onOpenAlbum: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (section.isRanking) "排行榜 · ${section.title}" else section.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (section.isRanking) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Text(
                        "TOP ${section.albums.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (section.isRanking) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                section.albums.forEachIndexed { index, album ->
                    CompactAlbumRow(
                        album = album,
                        stats = section.stats[album.id],
                        rank = index + 1,
                        onClick = { onOpenAlbum(album.id) },
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                for (row in section.albums.chunked(3)) {
                    CleanAlbumGridRow(
                        albums = row,
                        statsMap = section.stats,
                        onOpenAlbum = onOpenAlbum,
                    )
                }
            }
        }
    }
}

/** Borderless 3-column album grid row modeled after clean high-density editorial shelves. */
@Composable
private fun CleanAlbumGridRow(
    albums: List<Album>,
    statsMap: Map<String, HomeAlbumStats>,
    onOpenAlbum: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (album in albums) {
            CleanAlbumTile(
                album = album,
                stats = statsMap[album.id],
                modifier = Modifier.weight(1f),
                onClick = { onOpenAlbum(album.id) },
            )
        }
        repeat(3 - albums.size) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CleanAlbumTile(
    album: Album,
    stats: HomeAlbumStats?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (album.coverUrl != null) {
                AsyncImage(
                    model = album.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(28.dp),
                )
            }
            stats?.playCount?.let { plays ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        "▶ ${count(plays)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = album.artist.ifEmpty { if (album.total > 0) "${album.total} 集" else " " },
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            minLines = 1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumCard(
    album: Album,
    stats: HomeAlbumStats?,
    rank: Int?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val coverSize = if (rank == null) 84 else 68
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box {
                Cover(album.coverUrl, coverSize)
                if (rank != null) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(topStart = 12.dp, bottomEnd = 10.dp))
                            .background(
                                if (rank <= 3) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "$rank",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (rank <= 3) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
                stats?.playCount?.let { plays ->
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            "▶ ${count(plays)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    album.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (album.artist.isNotEmpty()) {
                    Text(
                        album.artist,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                if (rank == null && album.intro.isNotEmpty()) {
                    Text(
                        album.intro,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    stats?.score?.let { score ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                        ) {
                            Text(
                                "%.1f 分".format(score),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (stats?.finished == true) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                "完结",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    val details = buildList {
                        if (album.total > 0) add("${album.total} 集")
                        if (rank != null) stats?.playCount?.let { add("${count(it)} 播放") }
                        stats?.subscribeCount?.let { add("${count(it)} 订阅") }
                    }
                    if (details.isNotEmpty()) {
                        Text(
                            details.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Cover(url: String?, size: Int) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
fun TrackRow(track: Track, onPlay: () -> Unit) {
    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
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

@Composable
private fun CategoryDiscoveryHeader(
    categories: List<HomeCategory>,
    selectedCategory: HomeCategory?,
    selectedSubcategory: String?,
    sort: Int,
    loading: Boolean,
    onSelectCategory: (Int) -> Unit,
    onSelectSubcategory: (String?) -> Unit,
    onSelectSort: (Int) -> Unit,
    onOpenAll: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp)) {
        val subcategories = selectedCategory?.subcategories.orEmpty()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left: borderless clean category selector + horizontal category/subcategory strip.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Black,
                                0.88f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                LazyRow(
                    contentPadding = PaddingValues(end = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(categories, key = { it.id }) { category ->
                        InlineFilterTab(
                            selected = category.id == selectedCategory?.id && selectedSubcategory == null,
                            label = category.name,
                            onClick = { onSelectCategory(category.id) },
                        )
                    }
                }
            }
            IconButton(
                onClick = onOpenAll,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = "全部与管理分类",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (subcategories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item(key = "sub-all") {
                    InlineFilterTab(
                        selected = selectedSubcategory == null,
                        label = "全部",
                        onClick = { onSelectSubcategory(null) },
                    )
                }
                items(subcategories, key = { it.id }) { sub ->
                    InlineFilterTab(
                        selected = selectedSubcategory == sub.name,
                        label = sub.name,
                        onClick = { onSelectSubcategory(sub.name) },
                    )
                }
            }
        }
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }
    }
}

/** Left-aligned editorial top tab: bold dark when selected, muted medium when inactive. */
@Composable
private fun EditorialTopTab(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = label,
        style = if (selected) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.72f),
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    )
}

/** Horizontal hero carousel with large rounded covers and soft bottom gradient caption. */
@Composable
private fun FeaturedCarouselSection(
    title: String,
    albums: List<Album>,
    onOpenAlbum: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(albums, key = { "hero-${it.id}" }) { album ->
                Box(
                    modifier = Modifier
                        .size(176.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(scheme.surfaceContainerHigh)
                        .clickable { onOpenAlbum(album.id) },
                ) {
                    if (album.coverUrl != null) {
                        AsyncImage(
                            model = album.coverUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(36.dp).align(Alignment.Center),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.76f),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = album.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (album.artist.isNotEmpty()) {
                            Text(
                                text = album.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Embedded rounded Top-5 chart card on the Discover feed with direct jump to full rankings. */
@Composable
private fun EmbeddedRankingCard(
    title: String,
    albums: List<Album>,
    statsMap: Map<String, HomeAlbumStats>,
    onOpenAlbum: (String) -> Unit,
    onOpenFullRanking: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "完整榜单 >",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenFullRanking)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                albums.forEachIndexed { index, album ->
                    CompactAlbumRow(
                        album = album,
                        stats = statsMap[album.id],
                        rank = index + 1,
                        onClick = { onOpenAlbum(album.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelTabItem(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.25f
    val bubbleShape = CircleShape
    val bubbleModifier = if (selected) {
        val fill = if (isDark) {
            Brush.verticalGradient(
                listOf(
                    scheme.primaryContainer.copy(alpha = 0.88f),
                    scheme.primaryContainer.copy(alpha = 0.72f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    scheme.primaryContainer.copy(alpha = 0.96f),
                    scheme.primaryContainer.copy(alpha = 0.78f),
                ),
            )
        }
        val rim = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.26f else 0.90f),
                scheme.primary.copy(alpha = 0.22f),
            ),
        )
        Modifier
            .clip(bubbleShape)
            .background(fill)
            .border(0.75.dp, rim, bubbleShape)
    } else {
        Modifier.clip(bubbleShape)
    }
    Box(
        modifier = bubbleModifier
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun InlineFilterTab(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
    )
}

@Composable
private fun SortToggleChip(
    sort: Int,
    onSelectSort: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onSelectSort(if (sort == 1) 2 else 1) }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = if (sort == 1) "热门" else "最新",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Icon(
            Icons.Filled.SwapVert,
            contentDescription = "切换排序",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun RankingDiscoveryHeader(
    rankings: List<RankingListInfo>,
    selectedKey: String?,
    total: Int,
    onSelectRanking: (String) -> Unit,
) {
    val selected = rankings.firstOrNull { it.key == selectedKey } ?: rankings.firstOrNull()
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.90f to Color.Black,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            items(rankings, key = { it.key }) { item ->
                PillChip(
                    selected = item.key == selected?.key,
                    label = item.title,
                    compact = true,
                    onClick = { onSelectRanking(item.key) },
                )
            }
        }
        if (selected != null && (selected.subtitle.isNotEmpty() || total > 0)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected.subtitle.isNotEmpty()) {
                    Text(
                        text = selected.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (total > 0) {
                    Text(
                        text = "TOP $total",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactAlbumRow(
    album: Album,
    stats: HomeAlbumStats?,
    rank: Int? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (rank != null) {
            val rankColor = when (rank) {
                1 -> scheme.primary
                2, 3 -> scheme.primary.copy(alpha = 0.78f)
                else -> scheme.onSurfaceVariant.copy(alpha = 0.72f)
            }
            Text(
                text = rank.toString(),
                modifier = Modifier.width(24.dp),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = rankColor,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (album.coverUrl != null) {
                AsyncImage(
                    model = album.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = buildList {
                album.artist.takeIf { it.isNotEmpty() }?.let { add(it) }
                album.total.takeIf { it > 0 }?.let { add("${it}集") }
                if (stats?.finished == true) add("完结")
            }.joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        stats?.playCount?.takeIf { it > 0 }?.let { plays ->
            Text(
                text = count(plays),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategoryPickerSheet(
    groups: List<HomeCategoryGroup>,
    visible: List<HomeCategory>,
    hidden: List<HomeCategory>,
    selectedId: Int,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onHide: (Int) -> Unit,
    onShow: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var managing by remember { mutableStateOf(false) }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (managing) "管理分类" else "全部分类",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (managing) "箭头调整顺序，叉号隐藏，下方点选重新添加"
                    else "已显示 ${visible.size} 个 · 隐藏 ${hidden.size} 个",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (managing) {
                TextButton(onClick = onReset) { Text("恢复默认") }
            }
            TextButton(onClick = { managing = !managing }) {
                Text(if (managing) "完成" else "管理")
            }
        }
        if (managing) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                itemsIndexed(visible, key = { _, cat -> "vis-${cat.id}" }) { index, category ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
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
                            category.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        )
                        IconButton(
                            onClick = { onMove(category.id, -1) },
                            enabled = index > 0,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = "前移",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { onMove(category.id, 1) },
                            enabled = index < visible.lastIndex,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "后移",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { onHide(category.id) },
                            enabled = visible.size > 1,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "隐藏",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (hidden.isNotEmpty()) {
                    item(key = "hidden-header") {
                        Text(
                            "已隐藏分类（点选重新添加）",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
                        )
                    }
                    item(key = "hidden-chips") {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (cat in hidden) {
                                PillChip(
                                    selected = false,
                                    label = "+ ${cat.name}",
                                    onClick = { onShow(cat.id) },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(groups, key = { it.id }) { group ->
                    Column(Modifier.fillMaxWidth()) {
                        Text(
                            group.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (cat in group.categories) {
                                PillChip(
                                    selected = cat.id == selectedId,
                                    label = cat.name,
                                    onClick = { onSelect(cat.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Unused import guard for colours referenced by previews. */
private val transparent = Color.Transparent

@Composable
private fun NovelCategoryHeader(
    subcategories: List<HomeSubcategory>,
    selectedSubcategory: String?,
    sort: Int,
    loading: Boolean,
    onSelectSubcategory: (String?) -> Unit,
    onSelectSort: (Int) -> Unit,
    onOpenAll: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                onClick = onOpenAll,
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = selectedSubcategory ?: "全部题材",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = "全部题材",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Black,
                                0.86f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                LazyRow(
                    contentPadding = PaddingValues(end = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item(key = "novel-featured") {
                        InlineFilterTab(
                            selected = selectedSubcategory == null,
                            label = "精选",
                            onClick = { onSelectSubcategory(null) },
                        )
                    }
                    items(subcategories, key = { it.id }) { sub ->
                        InlineFilterTab(
                            selected = selectedSubcategory == sub.name,
                            label = sub.name,
                            onClick = { onSelectSubcategory(sub.name) },
                        )
                    }
                }
            }
            if (selectedSubcategory != null) {
                SortToggleChip(sort = sort, onSelectSort = onSelectSort)
            }
        }
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NovelSubcategorySheet(
    subcategories: List<HomeSubcategory>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "小说全部题材",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                "共 ${subcategories.size} 个",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        ) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PillChip(
                        selected = selected == null,
                        label = "精选",
                        onClick = { onSelect(null) },
                    )
                    for (sub in subcategories) {
                        PillChip(
                            selected = selected == sub.name,
                            label = sub.name,
                            onClick = { onSelect(sub.name) },
                        )
                    }
                }
            }
        }
    }
}
