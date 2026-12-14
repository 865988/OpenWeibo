package com.openweibo.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeiboParserCommentTest {

    @Test
    fun parseCommentPage_supportsHotFlowChildArrayData() {
        val raw = """
            {
              "ok": 1,
              "total_number": 12,
              "max_id": 987654321,
              "max_id_type": 0,
              "data": [
                {
                  "id": "1001",
                  "text": "楼中楼回复内容",
                  "created_at": "Tue Dec 02 10:00:00 +0800 2026",
                  "like_count": 5,
                  "liked": true,
                  "user": {
                    "id": 42,
                    "screen_name": "测试用户",
                    "profile_image_url": "https://tvax1.sinaimg.cn/test.jpg"
                  }
                }
              ]
            }
        """.trimIndent()

        val page = WeiboParser.parseCommentPage(Json.parseToJsonElement(raw))
        assertEquals(1, page.comments.size)
        assertEquals("1001", page.comments.first().id)
        assertEquals("楼中楼回复内容", page.comments.first().text)
        assertEquals(5, page.comments.first().likeCount)
        assertTrue(page.comments.first().liked)
        assertEquals(12, page.total)
        assertNotNull(page.nextCursor)
        assertEquals("987654321", page.nextCursor?.maxId)
        assertTrue(page.hasMore)
    }

    @Test
    fun parseComment_parsesCommentBadges() {
        val raw = """
            {
              "ok": 1,
              "data": {
                "data": [
                  {
                    "id": "2001",
                    "text": "测试评论",
                    "created_at": "Tue Dec 02 10:00:00 +0800 2026",
                    "comment_badge": [
                      { "name": "钻粉3", "pic_url": "https://h5.sinaimg.cn/upload/diamond.png" },
                      { "name": "金粉4", "pic_url": "https://h5.sinaimg.cn/upload/gold.png" }
                    ],
                    "user": {
                      "id": 99,
                      "screen_name": "测试粉丝",
                      "profile_image_url": "https://tvax1.sinaimg.cn/test.jpg"
                    }
                  }
                ],
                "total_number": 1
              }
            }
        """.trimIndent()

        val page = WeiboParser.parseCommentPage(Json.parseToJsonElement(raw))
        assertEquals(1, page.comments.size)
        val badges = page.comments.first().badges
        assertEquals(2, badges.size)
        assertEquals("钻粉3", badges[0].name)
        assertEquals("金粉4", badges[1].name)
    }

    @Test
    fun parseLikePage_parsesAttitudesShowResponse() {
        val raw = """
            {
              "ok": 1,
              "data": {
                "data": [
                  {
                    "id": 5001,
                    "created_at": "Tue Dec 02 10:00:00 +0800 2026",
                    "user": {
                      "id": 10086,
                      "screen_name": "点赞用户A",
                      "description": "简介内容",
                      "profile_image_url": "https://tvax1.sinaimg.cn/a.jpg",
                      "verified": true
                    }
                  },
                  {
                    "id": 5002,
                    "created_at": "Tue Dec 02 10:05:00 +0800 2026",
                    "user": {
                      "id": 10086,
                      "screen_name": "点赞用户A",
                      "profile_image_url": "https://tvax1.sinaimg.cn/a.jpg"
                    }
                  }
                ],
                "total_number": 192,
                "max": 20
              }
            }
        """.trimIndent()

        val page = WeiboParser.parseLikePage(Json.parseToJsonElement(raw), page = 1)
        assertEquals(1, page.likes.size)
        assertEquals("10086", page.likes.first().user.id)
        assertEquals("点赞用户A", page.likes.first().user.screenName)
        assertEquals("简介内容", page.likes.first().user.description)
        assertTrue(page.likes.first().user.verified)
        assertEquals(192, page.total)
        assertTrue(page.hasMore)
    }
}
