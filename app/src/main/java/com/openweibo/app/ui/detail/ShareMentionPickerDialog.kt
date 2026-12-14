package com.openweibo.app.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.data.UserPage
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.components.Avatar
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.theme.AppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

interface MentionUserSource {
    suspend fun loadFollowing(page: Int): UserPage
    suspend fun searchUsers(query: String): List<WeiboUser>
}

val LocalMentionUserSource = staticCompositionLocalOf<MentionUserSource?> { null }

/**
 * Share-style full-screen user picker for @ mentions in comments and reposts.
 * Supports multi-select from following list, instant local filtering, and online search.
 */
@Composable
fun ShareMentionPickerDialog(
    source: MentionUserSource,
    onDismiss: () -> Unit,
    onConfirm: (List<WeiboUser>) -> Unit
) {
    val colors = AppTheme.colors
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    val following = remember { mutableStateListOf<WeiboUser>() }
    val remoteResults = remember { mutableStateListOf<WeiboUser>() }
    val selected = remember { mutableStateListOf<WeiboUser>() }
    var loadingFollowing by remember { mutableStateOf(true) }
    var searchingRemote by remember { mutableStateOf(false) }
    var hasSearchedRemote by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val page1 = source.loadFollowing(1)
            following.addAll(page1.users)
            if (page1.hasMore) {
                runCatching { source.loadFollowing(page1.nextPage) }.onSuccess { page2 ->
                    val existingIds = following.map { it.id }.toHashSet()
                    following.addAll(page2.users.filter { it.id !in existingIds })
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Fall back to empty following list; online search still works.
        } finally {
            loadingFollowing = false
        }
    }

    fun triggerRemoteSearch() {
        val term = query.trim()
        if (term.isBlank() || searchingRemote) return
        searchingRemote = true
        hasSearchedRemote = true
        scope.launch {
            try {
                val users = source.searchUsers(term)
                remoteResults.clear()
                remoteResults.addAll(users)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                remoteResults.clear()
            } finally {
                searchingRemote = false
            }
        }
    }

    fun toggleUser(user: WeiboUser) {
        val idx = selected.indexOfFirst { it.id == user.id && it.screenName == user.screenName }
        if (idx >= 0) {
            selected.removeAt(idx)
        } else {
            selected.add(user)
        }
    }

    val trimmedQuery = query.trim()
    val filteredFollowing = remember(trimmedQuery, following.size) {
        if (trimmedQuery.isBlank()) {
            following.toList()
        } else {
            following.filter {
                it.screenName.contains(trimmedQuery, ignoreCase = true) ||
                    it.description.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        com.openweibo.app.ui.components.SyncDialogSystemBars()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surface)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = colors.text,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "选择用户",
                    color = colors.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = selected.isNotEmpty()) {
                            onConfirm(selected.toList())
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selected.isEmpty()) "确定" else "确定(${selected.size})",
                        color = if (selected.isEmpty()) colors.textFaint else colors.accent,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Hairline(color = colors.borderSoft)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selected.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(end = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        selected.forEach { user ->
                            Avatar(
                                url = user.avatarUrl,
                                name = user.screenName,
                                size = 34.dp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { toggleUser(user) }
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "搜索",
                            color = colors.textFaint,
                            fontSize = 15.5.sp
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            if (it.isBlank()) {
                                remoteResults.clear()
                                hasSearchedRemote = false
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.text,
                            fontSize = 15.5.sp,
                            fontFamily = FontFamily.Default
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerRemoteSearch() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable {
                                query = ""
                                remoteResults.clear()
                                hasSearchedRemote = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "清空",
                            tint = colors.textFaint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(1.dp)
                    .background(colors.accent.copy(alpha = 0.55f))
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(colors.surface)
            ) {
                if (trimmedQuery.isNotEmpty()) {
                    item(key = "remote-search-trigger") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.bg)
                                .clickable(enabled = !searchingRemote) { triggerRemoteSearch() }
                                .padding(vertical = 13.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (searchingRemote) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    color = colors.accent,
                                    strokeWidth = 1.8.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "正在搜索「$trimmedQuery」…",
                                    color = colors.textDim,
                                    fontSize = 14.sp
                                )
                            } else {
                                Text(
                                    text = "在网络上搜索",
                                    color = colors.text,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (hasSearchedRemote && remoteResults.isNotEmpty()) {
                    item(key = "remote-header") {
                        Text(
                            text = "网络搜索结果",
                            color = colors.textFaint,
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.bg)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(
                        items = remoteResults,
                        key = { "remote-${it.id}-${it.screenName}" }
                    ) { user ->
                        val isChecked = selected.any { it.id == user.id && it.screenName == user.screenName }
                        MentionUserRow(
                            user = user,
                            highlight = trimmedQuery,
                            checked = isChecked,
                            showDetails = true,
                            onToggle = { toggleUser(user) }
                        )
                        Hairline(
                            modifier = Modifier.padding(start = 70.dp),
                            color = colors.borderSoft
                        )
                    }
                }

                if (loadingFollowing && following.isEmpty()) {
                    item(key = "following-loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colors.accent,
                                strokeWidth = 1.8.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "正在加载关注列表…",
                                color = colors.textFaint,
                                fontSize = 13.5.sp
                            )
                        }
                    }
                } else if (filteredFollowing.isNotEmpty()) {
                    item(key = "following-header") {
                        Text(
                            text = "关注列表",
                            color = colors.textFaint,
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.bg)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(
                        items = filteredFollowing,
                        key = { "follow-${it.id}-${it.screenName}" }
                    ) { user ->
                        val isChecked = selected.any { it.id == user.id && it.screenName == user.screenName }
                        MentionUserRow(
                            user = user,
                            highlight = trimmedQuery,
                            checked = isChecked,
                            showDetails = trimmedQuery.isNotEmpty(),
                            onToggle = { toggleUser(user) }
                        )
                        Hairline(
                            modifier = Modifier.padding(start = 70.dp),
                            color = colors.borderSoft
                        )
                    }
                } else if (trimmedQuery.isNotEmpty() && !searchingRemote && remoteResults.isEmpty()) {
                    item(key = "empty-hint") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (hasSearchedRemote) "没有找到相关用户" else "关注列表中无匹配，点击上方「在网络上搜索」",
                                color = colors.textFaint,
                                fontSize = 13.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionUserRow(
    user: WeiboUser,
    highlight: String,
    checked: Boolean,
    showDetails: Boolean,
    onToggle: () -> Unit
) {
    val colors = AppTheme.colors
    val styledName = remember(user.screenName, highlight, colors.highlight) {
        buildAnnotatedString {
            append(user.screenName)
            if (highlight.isNotBlank()) {
                val idx = user.screenName.indexOf(highlight, ignoreCase = true)
                if (idx >= 0) {
                    addStyle(
                        style = SpanStyle(color = colors.highlight, fontWeight = FontWeight.SemiBold),
                        start = idx,
                        end = idx + highlight.length
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(
            url = user.avatarUrl,
            name = user.screenName,
            size = 42.dp,
            modifier = Modifier.clip(CircleShape)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = styledName,
                    color = colors.text,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.verified) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "已认证",
                        tint = colors.highlight,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (showDetails) {
                if (user.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = user.description,
                        color = colors.textFaint,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (user.followersCount > 0L) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "粉丝：${TimeUtils.formatCount(user.followersCount.toInt())}",
                        color = colors.textFaint,
                        fontSize = 12.sp
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (checked) colors.accent else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (checked) colors.accent else colors.accent.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(4.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
