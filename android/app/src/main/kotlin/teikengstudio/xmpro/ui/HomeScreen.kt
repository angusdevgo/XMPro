package teikengstudio.xmpro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import teikengstudio.xmpro.model.Track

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

    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = barsVisible || showingSearch,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                    IconButton(
                        onClick = onRefreshHome,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "刷新首页",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (!showingSearch && state.channels.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 44.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items(state.channels, key = { it.pageId }) { channel ->
                                ChannelTabItem(
                                    selected = channel.pageId == state.channelId,
                                    label = channel.title,
                                    onClick = { onSelectChannel(channel.pageId) },
                                )
                            }
                        }
                        IconButton(
                            onClick = { editingChannels = true },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(36.dp),
                        ) {
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = "编辑频道",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    )
                }
                if (!showingSearch && state.tabs.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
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
        if (state.homeLoading && !showingSearch || state.searching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }
        val error = if (showingSearch) state.searchError else state.homeError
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
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomInset),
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
                    val categoryRows = state.categoryAlbums.chunked(2)
                    itemsIndexed(
                        categoryRows,
                        key = { index, pair -> "cat-row-$index-${pair.first().id}" },
                    ) { _, pair ->
                        AlbumGridRow(
                            pair = pair,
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
                        val novelRows = state.novelAlbums.chunked(2)
                        itemsIndexed(
                            novelRows,
                            key = { index, pair -> "novel-row-$index-${pair.first().id}" },
                        ) { _, pair ->
                            AlbumGridRow(
                                pair = pair,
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
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = when {
                maxWidth >= 840.dp -> 3
                maxWidth >= 560.dp -> 2
                else -> 1
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                for (row in section.albums.chunked(columns)) {
                    Row(Modifier.fillMaxWidth()) {
                        for (album in row) {
                            val index = section.albums.indexOf(album)
                            AlbumCard(
                                album = album,
                                stats = section.stats[album.id],
                                rank = if (section.isRanking) index + 1 else null,
                                modifier = Modifier.weight(1f).padding(4.dp),
                                onClick = { onOpenAlbum(album.id) },
                            )
                        }
                        repeat(columns - row.size) { Box(Modifier.weight(1f).padding(4.dp)) }
                    }
                }
            }
        }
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
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        ) {
                            Text(
                                "%.1f 分".format(score),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (stats?.finished == true) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                        ) {
                            Text(
                                "完结",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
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
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
        // Row 1: Lightweight category strip + compact all-categories icon on the right.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(categories, key = { it.id }) { category ->
                    val selected = category.id == selectedCategory?.id
                    Surface(
                        onClick = { onSelectCategory(category.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        } else {
                            Color.Transparent
                        },
                    ) {
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            IconButton(
                onClick = onOpenAll,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    Icons.Filled.GridView,
                    contentDescription = "全部分类",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        // Row 2: Text-only subcategory strip + compact 热门/最新 toggle on the right.
        val subcategories = selectedCategory?.subcategories.orEmpty()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (subcategories.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.weight(1f),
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
            } else {
                Spacer(Modifier.weight(1f))
            }
            SortSwitchText(sort = sort, onSelectSort = onSelectSort)
        }
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
private fun ChannelTabItem(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = if (selected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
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
        style = MaterialTheme.typography.labelMedium,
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
private fun SortSwitchText(
    sort: Int,
    onSelectSort: (Int) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "热门",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (sort == 1) FontWeight.SemiBold else FontWeight.Normal,
            color = if (sort == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onSelectSort(1) }
                .padding(horizontal = 2.dp, vertical = 4.dp),
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(10.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        )
        Text(
            text = "最新",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (sort == 2) FontWeight.SemiBold else FontWeight.Normal,
            color = if (sort == 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onSelectSort(2) }
                .padding(horizontal = 2.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun AlbumGridRow(
    pair: List<Album>,
    statsMap: Map<String, HomeAlbumStats>,
    onOpenAlbum: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (album in pair) {
            AlbumGridCard(
                album = album,
                stats = statsMap[album.id],
                onClick = { onOpenAlbum(album.id) },
                modifier = Modifier.weight(1f),
            )
        }
        if (pair.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun AlbumGridCard(
    album: Album,
    stats: HomeAlbumStats?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (album.coverUrl != null) {
                    AsyncImage(
                        model = album.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                val hasPlays = stats?.playCount != null && stats.playCount > 0
                val finished = stats?.finished == true
                if (hasPlays || finished) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(38.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.62f),
                                ),
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasPlays) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = count(stats!!.playCount!!),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (finished) {
                            Text(
                                text = "完结",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    album.artist.takeIf { it.isNotEmpty() },
                    album.total.takeIf { it > 0 }?.let { "${it}集" },
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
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
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item(key = "novel-featured") {
                    val selected = selectedSubcategory == null
                    Surface(
                        onClick = { onSelectSubcategory(null) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        } else {
                            Color.Transparent
                        },
                    ) {
                        Text(
                            text = "精选",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                items(subcategories, key = { it.id }) { sub ->
                    val selected = selectedSubcategory == sub.name
                    Surface(
                        onClick = { onSelectSubcategory(sub.name) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        } else {
                            Color.Transparent
                        },
                    ) {
                        Text(
                            text = sub.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            if (selectedSubcategory != null) {
                SortSwitchText(sort = sort, onSelectSort = onSelectSort)
                Spacer(Modifier.width(4.dp))
            }
            IconButton(
                onClick = onOpenAll,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    Icons.Filled.GridView,
                    contentDescription = "全部题材",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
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
