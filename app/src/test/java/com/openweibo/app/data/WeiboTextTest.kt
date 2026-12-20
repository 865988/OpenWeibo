package com.openweibo.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WeiboTextTest {

    @Test
    fun preservesWeiboEmojisWrappedInUrlIconSpan() {
        val html = """
            <span class="url-icon"><img alt="[允悲]" src="https://face.t.sinajs.cn/t4/appstyle/expression/ext/normal/83/2018new_kuxiao_org.png" style="width:1em; height:1em;" /></span><span class="url-icon"><img alt="[喵喵]" src="https://face.t.sinajs.cn/t4/appstyle/expression/ext/normal/7b/2018new_miaomiao_org.png" style="width:1em; height:1em;" /></span>
        """.trimIndent()
        assertEquals("[允悲][喵喵]", WeiboText.plain(html))
    }

    @Test
    fun removesEmptyNonEmojiUrlIconSpans() {
        val html = """<span class="url-icon"><img src="https://h5.sinaimg.cn/upload/2015/09/25/3/timeline_card_small_web_default.png" /></span>网页链接"""
        assertEquals("网页链接", WeiboText.plain(html))
    }

    @Test
    fun preservesInlineViewImageAnchorUrl() {
        val html = """这是为什么呢 <a data-url="https://wx1.sinaimg.cn/large/abc123.jpg" href="https://wx1.sinaimg.cn/large/abc123.jpg"><span class="url-icon"><img src="https://h5.sinaimg.cn/upload/2015/01/21/20/timeline_card_small_photo_default.png" /></span><span class="surl-text">查看图片</span></a>"""
        val parsed = WeiboText.plain(html)
        assertEquals("这是为什么呢 ⟦查看图片|https://wx1.sinaimg.cn/large/abc123.jpg⟧", parsed)
        assertEquals("这是为什么呢 查看图片", WeiboText.displayPlain(parsed))
    }

    @Test
    fun unwrapsSinaurlRedirectForInlineLinks() {
        val html = """<a href="https://weibo.cn/sinaurl?u=https%3A%2F%2Fwx2.sinaimg.cn%2Flarge%2Fxyz.jpg"><span class="surl-text">查看图片</span></a>"""
        val parsed = WeiboText.plain(html)
        assertEquals("⟦查看图片|https://wx2.sinaimg.cn/large/xyz.jpg⟧", parsed)
        assertEquals(true, WeiboText.isLikelyImageUrl("https://wx2.sinaimg.cn/large/xyz.jpg"))
    }
}
