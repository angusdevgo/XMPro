package teikengstudio.xmpro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import teikengstudio.xmpro.model.Comment

/**
 * Read-only comment list for the playing track.
 *
 * Paging is driven from the view model; this only renders what it is given and
 * asks for one more page when the end of the list scrolls into view.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    total: Int,
    comments: List<Comment>,
    loading: Boolean,
    error: String?,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    scope: String = "track",
    canSwitchScope: Boolean = false,
    onSelectScope: (String) -> Unit = {},
    hot: Boolean = true,
    onSelectHot: (Boolean) -> Unit = {},
    repliesMap: Map<String, teikengstudio.xmpro.model.CommentRepliesState> = emptyMap(),
    onToggleReplies: (String) -> Unit = {},
    onLoadMoreReplies: (String) -> Unit = {},
    canPost: Boolean = false,
    signedIn: Boolean = false,
    myUid: String = "",
    submitting: Boolean = false,
    onPostComment: (content: String, parentId: String?) -> Unit = { _, _ -> },
    onDeleteComment: (String) -> Unit = {},
) {
    val state = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var replyTarget by remember(scope) { mutableStateOf<Comment?>(null) }
    var deleteCandidate by remember { mutableStateOf<Comment?>(null) }

    // Ask for the next page as soon as the last comment becomes visible.
    LaunchedEffect(comments.size, hasMore, loading) {
        if (hasMore && !loading && comments.isNotEmpty()) {
            val last = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@LaunchedEffect
            if (last >= comments.size - 2) onLoadMore()
        }
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        val isAlbum = scope == "album"
        val heading = if (isAlbum) "全书评论" else "评论"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (total > 0) "$heading · $total 条" else heading,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                if (loading) {
                    Text(
                        "加载中",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (canSwitchScope || isAlbum) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canSwitchScope) {
                        PillChip(
                            selected = !isAlbum,
                            label = "本集",
                            compact = true,
                            onClick = { onSelectScope("track") },
                        )
                        PillChip(
                            selected = isAlbum,
                            label = "全书",
                            compact = true,
                            onClick = { onSelectScope("album") },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (isAlbum) {
                        PillChip(
                            selected = hot,
                            label = "热门",
                            compact = true,
                            onClick = { onSelectHot(true) },
                        )
                        PillChip(
                            selected = !hot,
                            label = "最新",
                            compact = true,
                            onClick = { onSelectHot(false) },
                        )
                    }
                }
            }

            if (loading && comments.isEmpty()) {
                XmLoadingBanner(modifier = Modifier.padding(vertical = 8.dp))
            }

            if (error != null && comments.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "评论暂时打不开",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        error,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    TextButton(onClick = onRetry, modifier = Modifier.padding(top = 4.dp)) {
                        Text("重试")
                    }
                }
            }

            if (!loading && error == null && comments.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Filled.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        "还没有人评论",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }

            LazyColumn(
                state = state,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                itemsIndexed(comments, key = { index, item -> if (item.id.isEmpty()) "i$index" else item.id }) { _, item ->
                    val canDelete = !isAlbum && signedIn && myUid.isNotEmpty() && item.uid == myUid && item.id.isNotEmpty()
                    CommentRow(
                        comment = item,
                        repliesState = repliesMap[item.id],
                        canReply = canPost && !isAlbum && item.id.isNotEmpty(),
                        canDelete = canDelete,
                        onToggleReplies = { onToggleReplies(item.id) },
                        onLoadMoreReplies = { onLoadMoreReplies(item.id) },
                        onReply = { replyTarget = item },
                        onDelete = { deleteCandidate = item },
                    )
                }
                if (hasMore && comments.isNotEmpty()) {
                    item(key = "more") {
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (loading) "加载中…" else "上滑加载更多",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (canPost && !isAlbum) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                )
                replyTarget?.let { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "回复 @${target.nickname.ifBlank { "听友" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { replyTarget = null },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "取消回复",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 500) draft = it },
                        placeholder = {
                            Text(
                                when {
                                    !signedIn -> "登录后发表评论"
                                    replyTarget != null -> "回复 @${replyTarget!!.nickname.ifBlank { "听友" }}…"
                                    else -> "说点什么…"
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        enabled = signedIn && !submitting,
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val text = draft.trim()
                            if (text.isNotEmpty()) {
                                val pid = replyTarget?.id
                                onPostComment(text, pid)
                                draft = ""
                                replyTarget = null
                            }
                        },
                        enabled = signedIn && !submitting && draft.isNotBlank(),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "发送评论",
                            tint = if (signedIn && draft.isNotBlank() && !submitting) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            },
                        )
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("删除评论") },
            text = { Text("确认删除这条评论吗？删除后不可恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        deleteCandidate = null
                        onDeleteComment(id)
                    },
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun CommentRow(
    comment: Comment,
    repliesState: teikengstudio.xmpro.model.CommentRepliesState?,
    canReply: Boolean,
    canDelete: Boolean,
    onToggleReplies: () -> Unit,
    onLoadMoreReplies: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
) {
    val expanded = repliesState?.expanded == true
    val replyTotal = maxOf(comment.replyCount, repliesState?.total ?: 0, comment.replies.size)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Avatar(comment.avatarUrl, 34)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    comment.nickname.ifBlank { "匿名听友" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (comment.hasTime) {
                    Text(
                        comment.createdAt,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            Text(
                comment.content,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (comment.likes > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            Icons.Filled.FavoriteBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            "${comment.likes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (replyTotal > 0 && comment.id.isNotEmpty()) {
                    Text(
                        if (expanded) "收起回复" else "查看 $replyTotal 条回复",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onToggleReplies)
                            .padding(horizontal = 2.dp, vertical = 1.dp),
                    )
                }
                if (canReply) {
                    Text(
                        "回复",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onReply)
                            .padding(horizontal = 2.dp, vertical = 1.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(26.dp),
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "删除评论",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            if (expanded && repliesState != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        repliesState.items.forEach { reply ->
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        reply.nickname.ifBlank { "听友" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (reply.replyToNickname.isNotEmpty()) {
                                        Text(
                                            " 回复 @${reply.replyToNickname}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                    }
                                    if (reply.hasTime) {
                                        Text(
                                            " · ${reply.createdAt}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                        )
                                    }
                                }
                                Text(
                                    reply.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                        if (repliesState.loading) {
                            Text(
                                "加载回复中…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (repliesState.error != null) {
                            Text(
                                "加载失败：${repliesState.error}（点击重试）",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable(onClick = onToggleReplies),
                            )
                        } else if (repliesState.hasMore) {
                            Text(
                                "展开更多回复",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onLoadMoreReplies)
                                    .padding(vertical = 2.dp),
                            )
                        } else if (repliesState.items.isEmpty()) {
                            Text(
                                "暂无回复",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                comment.replies.firstOrNull()?.let { reply ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clickable(enabled = comment.id.isNotEmpty(), onClick = onToggleReplies),
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(
                                reply.nickname.ifBlank { "听友" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                reply.content,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Avatar(url: String?, size: Int) {
    if (url == null) {
        Box(
            Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        return
    }
    AsyncImage(
        model = url,
        contentDescription = null,
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

/** Speed picker: a continuous slider plus the usual presets. */
@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
@Composable
fun SpeedSheet(
    speed: Float,
    onChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    canScopeToAlbum: Boolean = false,
    isAlbumScoped: Boolean = false,
    onChangeForAlbum: (Float?) -> Unit = {},
) {
    val presets = listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
    var applyToAlbum by remember(isAlbumScoped) { mutableStateOf(isAlbumScoped) }
    val applyValue: (Float) -> Unit = { value ->
        if (canScopeToAlbum && applyToAlbum) onChangeForAlbum(value) else onChange(value)
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "播放速度",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    speedLabel(speed),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (canScopeToAlbum) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { applyToAlbum = false },
                        shape = RoundedCornerShape(50),
                        color = if (!applyToAlbum) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            "全局默认",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!applyToAlbum) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        onClick = { applyToAlbum = true },
                        shape = RoundedCornerShape(50),
                        color = if (applyToAlbum) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            if (isAlbumScoped) "本专辑独立（已生效）" else "仅本专辑",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (applyToAlbum) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            androidx.compose.material3.Slider(
                value = speed,
                onValueChange = { applyValue(it) },
                valueRange = MIN_SPEED..MAX_SPEED,
                // Continuous: the value is snapped to SPEED_STEP on the way in, so
                // tick marks would only add visual noise.
                steps = 0,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Text(
                    "0.5×",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "3.0×",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    val active = kotlin.math.abs(preset - speed) < 0.001f
                    Surface(
                        onClick = { applyValue(preset) },
                        shape = RoundedCornerShape(50),
                        color = if (active) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            speedLabel(preset),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { applyValue(1f) }) { Text("恢复 1.00×") }
                if (canScopeToAlbum && isAlbumScoped) {
                    TextButton(
                        onClick = {
                            applyToAlbum = false
                            onChangeForAlbum(null)
                        },
                    ) { Text("恢复继承全局") }
                }
            }
        }
    }
}

/** `1.0×` for half steps, `1.25×` otherwise. */
private fun speedLabel(value: Float): String {
    val text = if (value * 2f == kotlin.math.round(value * 2f)) "%.1f".format(value) else "%.2f".format(value)
    return "${text}×"
}
