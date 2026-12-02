package com.openweibo.app.ui.detail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.openweibo.app.data.WeiboEmojiRegistry
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val EMOJI_SPAN_REGEX = Regex("\\[[^\\[\\]\\n]{1,14}\\]")

/**
 * Share-style centered repost menu dialog shown when tapping the repost icon.
 */
@Composable
fun ShareRepostMenuDialog(
    showViewReposts: Boolean,
    onDismiss: () -> Unit,
    onFastRepost: () -> Unit,
    onWriteRepost: () -> Unit,
    onViewReposts: () -> Unit = {},
    onShareSystem: () -> Unit
) {
    val colors = AppTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceRaised)
                .padding(vertical = 8.dp)
        ) {
            ShareDialogActionRow(label = "快转", onClick = onFastRepost)
            ShareDialogActionRow(label = "转发", onClick = onWriteRepost)
            if (showViewReposts) {
                ShareDialogActionRow(label = "查看转发列表", onClick = onViewReposts)
            }
            ShareDialogActionRow(label = "用其他应用分享", onClick = onShareSystem)
        }
    }
}

/**
 * Share-style centered menu dialog shown when tapping a comment row.
 * Shows "删除" only for own comments (or when the current user authored the post).
 */
@Composable
fun ShareCommentMenuDialog(
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onRepostComment: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = AppTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceRaised)
                .padding(vertical = 8.dp)
        ) {
            ShareDialogActionRow(label = "回复", onClick = onReply)
            ShareDialogActionRow(label = "转发", onClick = onRepostComment)
            ShareDialogActionRow(label = "复制", onClick = onCopy)
            if (canDelete) {
                ShareDialogActionRow(label = "删除", onClick = onDelete)
            }
        }
    }
}

@Composable
private fun ShareDialogActionRow(
    label: String,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 15.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            color = colors.text,
            fontSize = 15.5.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

/**
 * Share-style bottom sheet composer for writing a comment, reply, or repost.
 * Uses a native EditText with ImageSpan so selected Weibo emojis render as inline
 * graphics inside the input field while advancing the cursor naturally.
 */
@Composable
fun ShareComposerSheet(
    title: String,
    placeholder: String,
    dualOptionLabel: String,
    value: String,
    onValueChange: (String) -> Unit,
    dualChecked: Boolean,
    onDualCheckedChange: (Boolean) -> Unit,
    allowEmptySubmit: Boolean = false,
    submitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mentionSource = LocalMentionUserSource.current
    val emojiCatalog by WeiboEmojiRegistry.catalog.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    var showEmojiPanel by remember { mutableStateOf(false) }
    var showMentionPicker by remember { mutableStateOf(false) }
    var editTextRef by remember { mutableStateOf<EditText?>(null) }
    val bitmapCache = remember { mutableStateMapOf<String, Bitmap>() }
    var bitmapVersion by remember { mutableIntStateOf(0) }
    val loadingPhrases = remember { mutableSetOf<String>() }
    val accentColorArgb = colors.accent.toArgb()
    val canSend = !submitting && (allowEmptySubmit || value.isNotBlank())

    fun requestEmojiBitmap(phrase: String, url: String) {
        if (bitmapCache.containsKey(phrase) || !loadingPhrases.add(phrase)) return
        scope.launch {
            try {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                if (result is SuccessResult) {
                    val bmp = result.image.toBitmap()
                    bitmapCache[phrase] = bmp
                    bitmapVersion += 1
                }
            } finally {
                loadingPhrases.remove(phrase)
            }
        }
    }

    fun applyEmojiSpans(editText: EditText, editable: Editable) {
        val existingImages = editable.getSpans(0, editable.length, ImageSpan::class.java)
        existingImages.forEach { editable.removeSpan(it) }
        val existingColors = editable.getSpans(0, editable.length, ForegroundColorSpan::class.java)
        existingColors.forEach { editable.removeSpan(it) }

        val textStr = editable.toString()
        Regex("(#[^#\\n]{1,40}#)|(@[\\u4E00-\\u9FA5A-Za-z0-9_-]{1,30})").findAll(textStr).forEach { match ->
            editable.setSpan(
                ForegroundColorSpan(accentColorArgb),
                match.range.first,
                match.range.last + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        val iconPx = (editText.textSize * 1.32f).toInt().coerceAtLeast(24)
        EMOJI_SPAN_REGEX.findAll(textStr).forEach { match ->
            val phrase = match.value
            val url = WeiboEmojiRegistry.urlFor(phrase) ?: return@forEach
            val bmp = bitmapCache[phrase]
            if (bmp != null) {
                val drawable = BitmapDrawable(editText.resources, bmp).apply {
                    setBounds(0, 0, iconPx, iconPx)
                }
                editable.setSpan(
                    ImageSpan(drawable, ImageSpan.ALIGN_BOTTOM),
                    match.range.first,
                    match.range.last + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            } else {
                requestEmojiBitmap(phrase, url)
            }
        }
    }

    fun hideKeyboard(editText: EditText?) {
        val target = editText ?: return
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(target.windowToken, 0)
    }

    fun showKeyboard(editText: EditText?) {
        val target = editText ?: return
        target.showSoftInputOnFocus = true
        target.requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT)
    }

    fun insertAtCursor(token: String, cursorOffsetFromEnd: Int = 0) {
        val et = editTextRef
        if (et == null) {
            if (value.length + token.length <= 140) onValueChange(value + token)
            return
        }
        val editable = et.editableText ?: return
        val start = et.selectionStart.coerceIn(0, editable.length)
        val end = et.selectionEnd.coerceIn(0, editable.length)
        val lo = minOf(start, end)
        val hi = maxOf(start, end)
        if (editable.length - (hi - lo) + token.length > 140) return
        editable.replace(lo, hi, token)
        val targetCursor = (lo + token.length - cursorOffsetFromEnd).coerceIn(0, editable.length)
        et.setSelection(targetCursor)
        applyEmojiSpans(et, editable)
    }

    fun deleteAtCursor() {
        val et = editTextRef
        if (et == null) {
            if (value.isNotEmpty()) onValueChange(value.dropLast(1))
            return
        }
        val editable = et.editableText ?: return
        val start = et.selectionStart.coerceIn(0, editable.length)
        val end = et.selectionEnd.coerceIn(0, editable.length)
        if (start != end) {
            editable.delete(minOf(start, end), maxOf(start, end))
            et.setSelection(minOf(start, end))
            applyEmojiSpans(et, editable)
            return
        }
        if (start <= 0) return
        val before = editable.subSequence(0, start).toString()
        val deleteFrom = if (before.endsWith("]")) {
            val openIdx = before.lastIndexOf('[')
            if (openIdx >= 0 && start - openIdx <= 16) openIdx else start - 1
        } else {
            start - 1
        }
        editable.delete(deleteFrom, start)
        et.setSelection(deleteFrom.coerceIn(0, editable.length))
        applyEmojiSpans(et, editable)
    }

    LaunchedEffect(Unit) {
        WeiboEmojiRegistry.ensureRemoteCatalogLoaded()
    }

    LaunchedEffect(editTextRef) {
        val et = editTextRef ?: return@LaunchedEffect
        delay(80)
        if (!showEmojiPanel) {
            showKeyboard(et)
        }
    }

    LaunchedEffect(bitmapVersion, editTextRef) {
        val et = editTextRef ?: return@LaunchedEffect
        val editable = et.editableText ?: return@LaunchedEffect
        if (editable.isNotEmpty()) {
            val selStart = et.selectionStart.coerceIn(0, editable.length)
            val selEnd = et.selectionEnd.coerceIn(0, editable.length)
            applyEmojiSpans(et, editable)
            et.setSelection(selStart, selEnd)
        }
    }

    Dialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (!submitting) {
                        hideKeyboard(editTextRef)
                        onDismiss()
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .then(if (showEmojiPanel) Modifier else Modifier.imePadding())
                    .navigationBarsPadding()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(colors.surface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = colors.textDim,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { expanded = !expanded },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Outlined.KeyboardArrowDown
                            } else {
                                Icons.Outlined.KeyboardArrowUp
                            },
                            contentDescription = if (expanded) "收起输入区" else "展开输入区",
                            tint = colors.textDim,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Hairline(color = colors.borderSoft)

                val textColorArgb = colors.text.toArgb()
                val hintColorArgb = colors.textFaint.toArgb()
                val latestValue by androidx.compose.runtime.rememberUpdatedState(value)
                val latestOnValueChange by androidx.compose.runtime.rememberUpdatedState(onValueChange)

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(
                            min = if (expanded) 170.dp else 96.dp,
                            max = if (expanded) 260.dp else 150.dp
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    factory = { ctx ->
                        EditText(ctx).apply {
                            background = null
                            gravity = Gravity.TOP or Gravity.START
                            setPadding(0, 0, 0, 0)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                            setLineSpacing(6f, 1f)
                            setTextColor(textColorArgb)
                            setHintTextColor(hintColorArgb)
                            hint = placeholder
                            filters = arrayOf(InputFilter.LengthFilter(140))
                            isFocusable = true
                            isFocusableInTouchMode = true
                            setText(value)
                            setSelection(value.length)
                            applyEmojiSpans(this, editableText)

                            var updating = false
                            addTextChangedListener(object : TextWatcher {
                                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                                override fun afterTextChanged(s: Editable?) {
                                    if (updating || s == null) return
                                    updating = true
                                    try {
                                        applyEmojiSpans(this@apply, s)
                                        val current = s.toString()
                                        if (current != latestValue) {
                                            latestOnValueChange(current)
                                        }
                                    } finally {
                                        updating = false
                                    }
                                }
                            })

                            setOnClickListener {
                                if (showEmojiPanel) {
                                    showEmojiPanel = false
                                    showKeyboard(this)
                                }
                            }
                            editTextRef = this
                        }
                    },
                    update = { et ->
                        et.setTextColor(textColorArgb)
                        et.setHintTextColor(hintColorArgb)
                        et.hint = placeholder
                        et.showSoftInputOnFocus = !showEmojiPanel
                        if (et.text.toString() != value) {
                            et.setText(value)
                            et.setSelection(value.length)
                            applyEmojiSpans(et, et.editableText)
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onDualCheckedChange(!dualChecked) }
                            .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (dualChecked) colors.accent else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (dualChecked) colors.accent else colors.accent.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(4.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dualChecked) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = dualOptionLabel,
                            color = colors.textDim,
                            fontSize = 13.5.sp
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${value.length}/140",
                        color = colors.textFaint,
                        fontSize = 11.5.sp
                    )
                }

                Hairline(color = colors.borderSoft)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SheetToolbarIcon(
                        icon = Icons.Outlined.AlternateEmail,
                        contentDescription = "提及用户",
                        tint = colors.textDim,
                        onClick = {
                            if (mentionSource != null) {
                                showEmojiPanel = false
                                hideKeyboard(editTextRef)
                                showMentionPicker = true
                            } else {
                                insertAtCursor("@")
                            }
                        }
                    )
                    SheetToolbarIcon(
                        icon = Icons.Outlined.Tag,
                        contentDescription = "插入话题",
                        tint = colors.textDim,
                        onClick = { insertAtCursor("##", cursorOffsetFromEnd = 1) }
                    )
                    SheetToolbarIcon(
                        icon = if (showEmojiPanel) {
                            Icons.Outlined.Keyboard
                        } else {
                            Icons.Outlined.SentimentSatisfied
                        },
                        contentDescription = if (showEmojiPanel) "切换键盘" else "微博表情",
                        tint = if (showEmojiPanel) colors.accent else colors.textDim,
                        onClick = {
                            val next = !showEmojiPanel
                            showEmojiPanel = next
                            if (next) {
                                editTextRef?.showSoftInputOnFocus = false
                                hideKeyboard(editTextRef)
                            } else {
                                showKeyboard(editTextRef)
                            }
                        }
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .then(
                                if (canSend) Modifier.clickable {
                                    hideKeyboard(editTextRef)
                                    onSubmit()
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colors.accent,
                                strokeWidth = 1.8.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "发送",
                                tint = if (canSend) colors.accent else colors.textFaint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showEmojiPanel) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                    ) {
                        Hairline(color = colors.borderSoft)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(
                                items = emojiCatalog,
                                key = { it.phrase }
                            ) { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            requestEmojiBitmap(emoji.phrase, emoji.url)
                                            insertAtCursor(emoji.phrase)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = emoji.url,
                                        contentDescription = emoji.phrase,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                        Hairline(color = colors.borderSoft)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceAlt)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "微博表情",
                                color = colors.textDim,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface)
                                    .clickable { deleteAtCursor() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = "删除表情",
                                    tint = colors.textDim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showMentionPicker && mentionSource != null) {
            ShareMentionPickerDialog(
                source = mentionSource,
                onDismiss = {
                    showMentionPicker = false
                    showKeyboard(editTextRef)
                },
                onConfirm = { users ->
                    showMentionPicker = false
                    val text = users.joinToString(" ", postfix = " ") { "@${it.screenName}" }
                    insertAtCursor(text)
                    showKeyboard(editTextRef)
                }
            )
        }
    }
}

@Composable
private fun SheetToolbarIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}
