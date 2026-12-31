package teikengstudio.xmpro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import teikengstudio.xmpro.model.AlbumBrowserSpec
import teikengstudio.xmpro.model.HomeCategory

private val SORT_LABELS = listOf("综合", "最近更新", "最多播放")

/**
 * Secondary 2-column album browser opened from the Home grid icon (全部专辑),
 * "全部专辑 ›", or any subcategory card in the 分类 tab.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AllAlbumsScreen(
    spec: AlbumBrowserSpec,
    state: UiState,
    bottomInset: Dp,
    onBack: () -> Unit,
    onSelectCategory: (Int) -> Unit,
    onSelectSubcategory: (String?) -> Unit,
    onSelectSort: (Int) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onBarsHidden: (Boolean) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    ScrollHideEffect(listState, onBarsHidden)

    val allCategories = remember(state.categoryGroups) {
        state.categoryGroups
            .flatMap { it.categories }
            .distinctBy { it.id }
            .sortedBy { it.id }
    }
    val locked: HomeCategory? = spec.lockedCategory
    val headerTitle = when {
        locked != null && !state.browserSubcategory.isNullOrEmpty() -> "${locked.name} · ${state.browserSubcategory}"
        locked != null -> locked.name
        else -> spec.title
    }

    LaunchedEffect(state.browserCategoryId, state.browserSubcategory, state.browserSort) {
        if (listState.firstVisibleItemIndex > 0) {
            listState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        // Top bar: Back + title + Refresh.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = scheme.onSurface,
                )
            }
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRefresh) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "刷新",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        // Row 1: Category tabs (全部 + categories) or subcategory tabs when locked to one category.
        if (locked != null) {
            val subLabels = remember(locked) { listOf("精选") + locked.subcategories.map { it.name } }
            val selectedSubIdx = if (state.browserSubcategory == null) {
                0
            } else {
                locked.subcategories.indexOfFirst { it.name == state.browserSubcategory }
                    .let { if (it >= 0) it + 1 else 0 }
            }
            UnderlineTabBar(
                tabs = subLabels,
                selectedIndex = selectedSubIdx,
                onSelect = { idx ->
                    onSelectSubcategory(if (idx == 0) null else locked.subcategories[idx - 1].name)
                },
                modifier = Modifier.padding(top = 2.dp),
            )
        } else if (allCategories.isNotEmpty()) {
            val catLabels = remember(allCategories) { listOf("全部") + allCategories.map { it.name } }
            val selectedCatIdx = if (state.browserCategoryId == 0) {
                0
            } else {
                allCategories.indexOfFirst { it.id == state.browserCategoryId }
                    .let { if (it >= 0) it + 1 else 0 }
            }
            UnderlineTabBar(
                tabs = catLabels,
                selectedIndex = selectedCatIdx,
                onSelect = { idx ->
                    onSelectCategory(if (idx == 0) 0 else allCategories[idx - 1].id)
                },
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        // Row 2: Centered 3-tab sort bar (综合 | 最近更新 | 最多播放).
        UnderlineTabBar(
            tabs = SORT_LABELS,
            selectedIndex = (state.browserSort - 1).coerceIn(0, 2),
            onSelect = { idx -> onSelectSort(idx + 1) },
            centered = true,
            compact = true,
            spacing = 32.dp,
            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
        )

        if (state.browserLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }

        state.browserError?.let { err ->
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
            isRefreshing = state.browserLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            val rows = remember(state.browserAlbums) { state.browserAlbums.chunked(2) }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomInset),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(
                    rows,
                    key = { index, pair -> "browser-$index-${pair.first().id}" },
                ) { _, pair ->
                    TwoColumnAlbumRow(
                        albums = pair,
                        statsMap = state.browserStats,
                        onOpenAlbum = onOpenAlbum,
                    )
                }

                if (state.browserHasMore) {
                    item(key = "browser-more") {
                        LaunchedEffect(
                            state.browserPage,
                            state.browserCategoryId,
                            state.browserSubcategory,
                            state.browserSort,
                        ) { onLoadMore() }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.browserLoadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(
                                    "上滑加载更多",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (state.browserAlbums.isNotEmpty()) {
                    item(key = "browser-end") {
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
                } else if (!state.browserLoading && state.browserError == null) {
                    item(key = "browser-empty") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "暂无专辑",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
