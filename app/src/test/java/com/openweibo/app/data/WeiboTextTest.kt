package com.openweibo.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WeiboTextTest {

    @Test
    fun plainStripsScriptsAndPreservesEmojiAltAndBreaks() {
        val html = "<p>你好<img alt=\"[微笑]\" src=\"x.png\"/><br/>世界<script>alert(1)</script></p>"
        assertEquals("你好[微笑]\n世界", WeiboText.plain(html))
    }

    @Test
    fun plainRemovesTrailingExpandFullTextMarker() {
        val html = "这是一段正文内容 展开全文"
        assertEquals("这是一段正文内容", WeiboText.plain(html))
    }

    @Test
    fun sourceLabelRemovesPrefixAndFallsBack() {
        assertEquals("Pixel 9 Pro", WeiboText.sourceLabel("<a href=\"#\">来自 Pixel 9 Pro</a>"))
        assertEquals("微博", WeiboText.sourceLabel(""))
    }
}
