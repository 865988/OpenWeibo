package com.openweibo.app.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openweibo.app.data.FontSizeScale
import com.openweibo.app.data.RefreshSoundStyle
import com.openweibo.app.data.Session
import com.openweibo.app.data.ThemeMode
import com.openweibo.app.data.ThemePreset
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.ui.components.Avatar
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.OutlineButton
import com.openweibo.app.ui.components.ScreenHeader
import com.openweibo.app.ui.components.SectionLabel
import com.openweibo.app.ui.components.SettingRow
import com.openweibo.app.ui.components.appPanel
import com.openweibo.app.ui.theme.AppTheme
import com.openweibo.app.ui.theme.MorandiPresets
import com.openweibo.app.ui.theme.monoStyle

@Composable
fun AccountScreen(
    session: Session,
    themeMode: ThemeMode,
    themePreset: ThemePreset = ThemePreset.Dynamic,
    onThemePresetChange: (ThemePreset) -> Unit = {},
    fontSizeScale: FontSizeScale = FontSizeScale.Standard,
    onFontSizeScaleChange: (FontSizeScale) -> Unit = {},
    currentVersion: String,
    latestVersion: String? = null,
    checkingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    mutedCount: Int = 0,
    onClearMuted: () -> Unit = {},
    mutedKeywords: List<String> = emptyList(),
    onAddMutedKeyword: (String) -> Unit = {},
    onRemoveMutedKeyword: (String) -> Unit = {},
    onClearMutedKeywords: () -> Unit = {},
    cacheSizeLabel: String = "",
    onClearCache: () -> Unit = {},
    refreshSoundEnabled: Boolean = true,
    onRefreshSoundChange: (Boolean) -> Unit = {},
    refreshSoundStyle: RefreshSoundStyle = RefreshSoundStyle.WaterDrop,
    onRefreshSoundStyleChange: (RefreshSoundStyle) -> Unit = {},
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    var confirmLogout by remember { mutableStateOf(false) }
    var showKeywordsDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .align(Alignment.TopCenter)
        ) {
            ScreenHeader(
                title = "我的",
                subtitle = "账号与外观设置"
            )
            Hairline()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                ProfilePanel(
                    session = session,
                    onOpenProfile = onOpenProfile,
                    onOpenFollowers = onOpenFollowers,
                    onOpenFollowing = onOpenFollowing
                )
                Spacer(Modifier.height(22.dp))
                SectionLabel("外观与阅读")
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .appPanel()
                ) {
                    SettingRow(
                        title = "深色模式",
                        subtitle = "支持 Android 16 动态取色与莫兰迪主题色，切换立即生效",
                        trailing = { ValueTag(themeModeLabel(themeMode)) }
                    )
                    Hairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeModeOption(
                            label = "跟随系统",
                            selected = themeMode == ThemeMode.System,
                            onClick = { onThemeModeChange(ThemeMode.System) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeModeOption(
                            label = "开启",
                            selected = themeMode == ThemeMode.Dark,
                            onClick = { onThemeModeChange(ThemeMode.Dark) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeModeOption(
                            label = "关闭",
                            selected = themeMode == ThemeMode.Light,
                            onClick = { onThemeModeChange(ThemeMode.Light) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Hairline()
                    SettingRow(
                        title = "主题配色",
                        subtitle = "莫兰迪低饱和配色方案，保持高对比清爽卡片阅读",
                        trailing = { ValueTag(themePreset.label) }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 15.dp, end = 15.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePreset.entries.chunked(3).forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowPresets.forEach { preset ->
                                    ThemePresetOption(
                                        preset = preset,
                                        selected = themePreset == preset,
                                        onClick = { onThemePresetChange(preset) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    Hairline()
                    SettingRow(
                        title = "阅读字号",
                        subtitle = "调节微博正文、评论与个人主页的全局阅读字号",
                        trailing = { ValueTag(fontSizeScale.label) }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 15.dp, end = 15.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FontSizeScale.entries.forEach { scale ->
                            ThemeModeOption(
                                label = scale.label,
                                selected = fontSizeScale == scale,
                                onClick = { onFontSizeScaleChange(scale) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Hairline()
                    SettingRow(
                        title = "信息流排序",
                        subtitle = "严格按微博发布时间倒序合并，不插入推荐内容",
                        trailing = { ValueTag("时间倒序") }
                    )
                    Hairline()
                    SettingRow(
                        title = "刷新音效",
                        subtitle = if (refreshSoundEnabled) {
                            "当前：${refreshSoundStyle.label} · 点击下方音效可试听切换，静音模式下自动关闭"
                        } else {
                            "刷新完成时播放提示音，静音模式下自动关闭"
                        },
                        onClick = { onRefreshSoundChange(!refreshSoundEnabled) },
                        trailing = {
                            androidx.compose.material3.Switch(
                                checked = refreshSoundEnabled,
                                onCheckedChange = onRefreshSoundChange,
                                colors = com.openweibo.app.ui.components.appSwitchColors()
                            )
                        }
                    )
                    AnimatedVisibility(visible = refreshSoundEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 15.dp, end = 15.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RefreshSoundStyle.entries.chunked(3).forEach { rowStyles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowStyles.forEach { style ->
                                        ThemeModeOption(
                                            label = style.label,
                                            selected = refreshSoundStyle == style,
                                            onClick = { onRefreshSoundStyleChange(style) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Hairline()
                    SettingRow(
                        title = "原图保存",
                        subtitle = "保存微博提供的最高清版本，不进行二次压缩",
                        trailing = { ValueTag("原图") }
                    )
                    Hairline()
                    SettingRow(
                        title = "保存位置",
                        subtitle = "图片保存至 Pictures/OpenWeibo，视频保存至 Movies/OpenWeibo",
                        trailing = { ValueTag("系统相册") }
                    )
                    Hairline()
                    SettingRow(
                        title = "图片与数据缓存",
                        subtitle = "点击一键清理图片内存缓存与磁盘缓存，不影响登录状态",
                        onClick = onClearCache,
                        trailing = { ValueTag(cacheSizeLabel.ifBlank { "清理" }) }
                    )
                }

                Spacer(Modifier.height(22.dp))
                SectionLabel("账号与会话")
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .appPanel()
                ) {
                    SettingRow(
                        title = "登录状态",
                        subtitle = "UID ${session.uid}",
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.success)
                                )
                                Spacer(Modifier.width(6.dp))
                                MonoLabel("已连接", color = colors.textDim, size = 11.5)
                            }
                        }
                    )
                    Hairline()
                    SettingRow(
                        title = "会话存储",
                        subtitle = "Android Keystore · AES-GCM 加密，仅保存在本机",
                        trailing = {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = colors.textFaint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    Hairline()
                    SettingRow(
                        title = "我的关注",
                        subtitle = "查看你关注的账号，支持分页浏览",
                        onClick = onOpenFollowing,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MonoLabel(
                                    TimeUtils.formatCount(session.followingCount),
                                    size = 12
                                )
                                Spacer(Modifier.width(5.dp))
                                Icon(
                                    Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textFaint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                    Hairline()
                    SettingRow(
                        title = "我的粉丝",
                        subtitle = "查看关注你的账号，支持分页浏览",
                        onClick = onOpenFollowers,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MonoLabel(
                                    TimeUtils.formatCount(session.followersCount),
                                    size = 12
                                )
                                Spacer(Modifier.width(5.dp))
                                Icon(
                                    Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textFaint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                    Hairline()
                    SettingRow(
                        title = "我的收藏",
                        subtitle = "查看你收藏过的微博，支持分页浏览与取消收藏",
                        onClick = onOpenFavorites,
                        trailing = {
                            Icon(
                                Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = colors.textFaint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    Hairline()
                    SettingRow(
                        title = "关键词屏蔽",
                        subtitle = if (mutedKeywords.isEmpty()) {
                            "添加不想看到的关键词或话题，自动从信息流隐藏"
                        } else {
                            "已屏蔽 ${mutedKeywords.size} 个关键词/话题，点击管理"
                        },
                        onClick = { showKeywordsDialog = true },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (mutedKeywords.isNotEmpty()) {
                                    ValueTag("${mutedKeywords.size}")
                                    Spacer(Modifier.width(4.dp))
                                }
                                Icon(
                                    Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textFaint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                    if (mutedCount > 0) {
                        Hairline()
                        SettingRow(
                            title = "已屏蔽作者",
                            subtitle = "已隐藏 $mutedCount 位作者的微博，点击全部解除屏蔽",
                            onClick = onClearMuted,
                            trailing = { ValueTag("清空") }
                        )
                    }
                    Hairline()
                    SettingRow(
                        title = "退出登录",
                        subtitle = "清除本机保存的微博会话 Cookie 与 WebView 缓存",
                        onClick = { confirmLogout = true },
                        danger = true,
                        trailing = {
                            Icon(
                                Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = colors.danger.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                Spacer(Modifier.height(22.dp))
                SectionLabel("关于")
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .appPanel()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "OpenWeibo",
                                color = colors.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(8.dp))
                            ValueTag("v$currentVersion")
                            Spacer(Modifier.weight(1f))
                            ValueTag("Android 16+")
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "简洁、现代的第三方微博阅读客户端。采用 Material 3 动态取色与系统原生字体；所有内容直接来自微博接口，登录凭证加密保存在本机。",
                            color = colors.textFaint,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp
                        )
                    }
                    Hairline()
                    SettingRow(
                        title = "检查更新",
                        subtitle = when {
                            checkingUpdate -> "正在连接 GitHub Releases…"
                            !latestVersion.isNullOrBlank() -> "发现新版本 v$latestVersion，点击查看更新说明并下载"
                            else -> "从 GitHub Releases 检查最新版本并跳转浏览器下载"
                        },
                        onClick = if (checkingUpdate) null else onCheckUpdate,
                        trailing = {
                            if (checkingUpdate) {
                                ValueTag("检查中…")
                            } else if (!latestVersion.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.danger)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    ValueTag("v$latestVersion")
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Outlined.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.textFaint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textFaint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }

    if (confirmLogout) {
        LogoutDialog(
            onDismiss = { confirmLogout = false },
            onConfirm = {
                confirmLogout = false
                onLogout()
            }
        )
    }

    if (showKeywordsDialog) {
        MutedKeywordsDialog(
            keywords = mutedKeywords,
            onAdd = onAddMutedKeyword,
            onRemove = onRemoveMutedKeyword,
            onClearAll = onClearMutedKeywords,
            onDismiss = { showKeywordsDialog = false }
        )
    }
}

@Composable
private fun ProfilePanel(
    session: Session,
    onOpenProfile: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .appPanel()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(
                url = session.avatarUrl,
                name = session.screenName,
                size = 58.dp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenProfile)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = session.screenName,
                        color = colors.text,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onOpenProfile)
                    )
                    if (session.verified) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "已认证",
                            tint = colors.highlight,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MonoLabel("UID ${session.uid}", size = 9)
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(colors.textFaint)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "微博会话已连接",
                        color = colors.textFaint,
                        fontSize = 10.5.sp
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(5.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                MonoLabel("LOCAL", size = 7.5, color = colors.textDim)
            }
        }
        if (session.description.isNotBlank()) {
            Spacer(Modifier.height(13.dp))
            Text(
                text = session.description,
                color = colors.textDim,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            ProfileStat(
                label = "粉丝",
                value = TimeUtils.formatCount(session.followersCount),
                onClick = onOpenFollowers
            )
            ProfileStat(
                label = "关注",
                value = TimeUtils.formatCount(session.followingCount),
                onClick = onOpenFollowing
            )
            ProfileStat(
                label = "微博",
                value = TimeUtils.formatCount(session.statusesCount),
                onClick = onOpenProfile
            )
        }
    }
}

@Composable
private fun ProfileStat(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    val colors = AppTheme.colors
    Column(
        modifier = if (onClick != null) {
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 2.dp, vertical = 2.dp)
        } else {
            Modifier
        }
    ) {
        Text(
            text = value,
            color = colors.text,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(2.dp))
        MonoLabel(label, color = colors.textFaint, size = 8.5)
    }
}

@Composable
private fun ValueTag(text: String) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.surfaceAlt)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = monoStyle(11, letterSpacing = 0.2),
            color = colors.textDim,
            maxLines = 1
        )
    }
}

@Composable
private fun ThemeModeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.surfaceAlt)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textDim,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun ThemePresetOption(
    preset: ThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(10.dp)
    val (swatchA, swatchB) = MorandiPresets.swatchFor(preset)
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(if (selected) colors.accent else colors.surfaceAlt)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.borderSoft,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(swatchA, swatchB)
                    )
                )
                .border(
                    width = 0.8.dp,
                    color = if (selected) Color.White.copy(alpha = 0.75f) else colors.border,
                    shape = CircleShape
                )
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = preset.label,
            color = if (selected) colors.onAccent else colors.textDim,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.System -> "跟随系统"
    ThemeMode.Dark -> "已开启"
    ThemeMode.Light -> "已关闭"
}

@Composable
private fun LogoutDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val colors = AppTheme.colors
    BackHandler(onBack = onDismiss)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .padding(28.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .appPanel(color = colors.surfaceRaised)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.dangerSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Text(
                        text = "退出当前账号？",
                        color = colors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "这只会清除本机保存的微博登录会话，不会影响你的微博账号或已发布的内容。退出后需要重新登录才能查看关注时间线。",
                    color = colors.textFaint,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlineButton(
                        label = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.danger)
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "退出登录",
                            color = colors.onDanger,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MutedKeywordsDialog(
    keywords: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    var input by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .border(0.5.dp, colors.border, RoundedCornerShape(18.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(20.dp)
            ) {
                Text(
                    text = "关键词与话题屏蔽",
                    color = colors.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "包含这些关键词的微博（含转发内容和作者名）将自动从首页信息流中隐藏。",
                    color = colors.textFaint,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = {
                            Text(
                                text = "输入关键词或 #话题#",
                                fontSize = 13.sp,
                                color = colors.textFaint
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accent)
                            .clickable {
                                val trimmed = input.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAdd(trimmed)
                                    input = ""
                                }
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "添加",
                            color = colors.onAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (keywords.isEmpty()) {
                    Text(
                        text = "暂未添加屏蔽词",
                        color = colors.textFaint,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        keywords.forEach { kw ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surfaceAlt)
                                    .border(0.5.dp, colors.border, RoundedCornerShape(16.dp))
                                    .clickable { onRemove(kw) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = kw,
                                    color = colors.text,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "×",
                                    color = colors.textFaint,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (keywords.isNotEmpty()) {
                        OutlineButton(
                            label = "全部清空",
                            onClick = onClearAll,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlineButton(
                        label = "完成",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

