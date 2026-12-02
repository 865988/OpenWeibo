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
}
