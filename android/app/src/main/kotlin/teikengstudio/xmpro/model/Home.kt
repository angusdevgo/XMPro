package teikengstudio.xmpro.model

import androidx.compose.runtime.Immutable

/** Built-in virtual channel id for the full official rankings tab. */
const val RANKING_CHANNEL_ID = -100

/** A home channel ("推荐", "小说", …) shown as a top tab. */
data class HomeChannel(val pageId: Int, val title: String)

/** Metadata for one official Ximalaya album ranking list (e.g. "有声书每日TOP100"). */
data class RankingListInfo(
    val id: Int,
    val key: String,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
)

/** One channel dimension under a ranking cluster (e.g. 全站 / 有声书 / 相声评书 / 儿童). */
data class RankCategoryTab(
    val categoryCode: String,
    val title: String,
    val rankId: Int = 0,
)

/** One ranking cluster (e.g. 热播榜 / 新品榜 / 畅销榜 / 口碑榜) and its channel tabs. */
data class RankClusterTab(
    val clusterCode: String,
    val title: String,
    val shortTitle: String,
    val categories: List<RankCategoryTab>,
)

/** Route spec for the secondary "全部专辑 / 分类专辑" 2-column browser screen. */
data class AlbumBrowserSpec(
    val title: String = "全部专辑",
    val initialCategoryId: Int = 0,
    val lockedCategory: HomeCategory? = null,
    val initialSubcategory: String? = null,
)

/** A secondary tab inside one channel. */
data class HomeTab(val tabId: Int, val title: String)

@Immutable
data class HomeAlbumStats(
    val score: Double? = null,
    val playCount: Long? = null,
    val subscribeCount: Int? = null,
    val finished: Boolean = false,
)

@Immutable
class HomeSection(
    val title: String,
    val albums: List<Album>,
    val isRanking: Boolean = false,
    val stats: Map<String, HomeAlbumStats> = emptyMap(),
)

@Immutable
class HomeContent(
    val sections: List<HomeSection>,
    val tabs: List<HomeTab> = emptyList(),
)

/** One subcategory tag inside a main category (e.g. "文学", "悬疑"). */
data class HomeSubcategory(val id: Int, val name: String)

/** One main category (e.g. "有声书", "相声评书") with its subcategories. */
data class HomeCategory(
    val id: Int,
    val name: String,
    val subcategories: List<HomeSubcategory> = emptyList(),
)

/** Top-level category group (e.g. "有声小说", "娱乐", "知识"). */
data class HomeCategoryGroup(
    val id: Int,
    val name: String,
    val categories: List<HomeCategory>,
)

/** One page of albums from a category browse query. */
@Immutable
class CategoryAlbumPage(
    val albums: List<Album>,
    val stats: Map<String, HomeAlbumStats>,
    val total: Int,
    val hasMore: Boolean,
)

/** One subscribed album plus its newest episode and unread count. */
@Immutable
class SubscriptionItem(
    val album: Album,
    val latestTitle: String,
    val unreadCount: Int,
    val updatedAt: Long,
)

@Immutable
class SubscriptionPage(
    val items: List<SubscriptionItem>,
    val hasMore: Boolean,
)

@Immutable
class FavoritePage(
    val items: List<Track>,
    val hasMore: Boolean,
)

/** A newly published episode in the "listening updates" feed. */
@Immutable
class UpdateItem(
    val track: Track,
    val publishedAt: Long,
)

@Immutable
class UpdatePage(
    val items: List<UpdateItem>,
    val hasMore: Boolean,
    val nextTimeline: Long?,
)

/** One cloud listening record: where playback stopped for a track. */
@Immutable
class HistoryRecord(
    val track: Track,
    val positionSeconds: Double,
    val updatedAt: Long,
)
