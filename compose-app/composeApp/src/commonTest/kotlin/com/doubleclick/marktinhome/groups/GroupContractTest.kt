package com.doubleclick.marktinhome.groups

import com.doubleclick.data.json
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.PostMediaType
import com.doubleclick.domain.model.group.Reaction
import com.doubleclick.domain.model.group.ReactionSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The groups DTOs as the Spring backend sends them (GroupDto, PostDto, ReactionSummaryDto). */
class GroupContractTest {

    private val json = json()

    private val groupBody = """
        {"status":"success","data":{"id":1,"name":"Cairo Sellers","details":"Cairo sellers swap tips.",
        "imageUrl":null,"coverUrl":"/files/cover.jpg","owner":{"id":2,"name":"Seller","imageUrl":null},
        "createdAt":"2026-12-26T00:00:14.554Z","postCount":3,"isOwner":true,"shareUrl":"marktinhome://group/1"},"message":""}
    """.trimIndent()

    private val postBody = """
        {"status":"success","data":{"id":3,"groupId":1,"author":{"id":2,"name":"Seller","imageUrl":null},
        "body":"Look what arrived today.","media":[{"url":"/files/a.jpg","type":"IMAGE"},{"url":"/files/b.mp4","type":"VIDEO"}],
        "createdAt":"2026-12-26T00:03:14.554Z","updatedAt":"2026-12-26T00:04:14.554Z","edited":true,"reactionCount":2,
        "myReaction":null,"commentCount":5,"canEdit":true,"canDelete":true,"shareUrl":"marktinhome://group/1/post/3"},"message":""}
    """.trimIndent()

    @Test
    fun decodesGroupAndPost() {
        val group = json.decodeFromString(ApiBaseResponse.serializer(Group.serializer()), groupBody).data!!
        assertEquals(1L, group.id)
        assertEquals("Cairo Sellers", group.name)
        assertEquals("Cairo sellers swap tips.", group.details)
        assertNull(group.imageUrl)
        assertEquals("/files/cover.jpg", group.coverUrl)
        assertEquals(2L, group.owner.id)
        assertEquals("Seller", group.owner.name)
        assertEquals("2026-12-26T00:00:14.554Z", group.createdAt)
        assertEquals(3, group.postCount)
        assertEquals(true, group.isOwner)
        assertEquals("marktinhome://group/1", group.shareUrl)

        val post = json.decodeFromString(ApiBaseResponse.serializer(Post.serializer()), postBody).data!!
        assertEquals(3L, post.id)
        assertEquals(1L, post.groupId)
        assertEquals(2L, post.author.id)
        assertEquals("Look what arrived today.", post.body)
        assertEquals(listOf("/files/a.jpg", "/files/b.mp4"), post.media.map { it.url })
        assertEquals(listOf(PostMediaType.IMAGE, PostMediaType.VIDEO), post.media.map { it.type })
        assertEquals("2026-12-26T00:04:14.554Z", post.updatedAt)
        assertEquals(true, post.edited)
        assertEquals(2, post.reactionCount)
        assertNull(post.myReaction)
        assertEquals(5, post.commentCount)
        assertEquals(true, post.canEdit)
        assertEquals(true, post.canDelete)
        assertEquals("marktinhome://group/1/post/3", post.shareUrl)
    }

    @Test
    fun knownReactionDecodes() {
        val post = json.decodeFromString(
            ApiBaseResponse.serializer(Post.serializer()),
            postBody.replace("\"myReaction\":null", "\"myReaction\":\"HAHA\"")
        ).data!!
        assertEquals(Reaction.HAHA, post.myReaction)
    }

    @Test
    fun unknownReactionBecomesNull() {
        val post = json.decodeFromString(
            ApiBaseResponse.serializer(Post.serializer()),
            postBody.replace("\"myReaction\":null", "\"myReaction\":\"CLAP\"")
        ).data!!
        assertNull(post.myReaction)
        assertEquals(3L, post.id)

        val summary = json.decodeFromString(
            ApiBaseResponse.serializer(ReactionSummary.serializer()),
            """{"status":"success","data":{"reactionCount":4,"myReaction":"CLAP"},"message":""}"""
        ).data!!
        assertNull(summary.myReaction)
        assertEquals(4, summary.reactionCount)
    }

    @Test
    fun unknownMediaTypeBecomesUnknown() {
        val post = json.decodeFromString(
            ApiBaseResponse.serializer(Post.serializer()),
            postBody.replace("\"type\":\"VIDEO\"", "\"type\":\"AUDIO\"")
        ).data!!
        // Never shown as a (broken) photo: the card skips or labels it.
        assertEquals(listOf(PostMediaType.IMAGE, PostMediaType.UNKNOWN), post.media.map { it.type })
        assertEquals("/files/b.mp4", post.media[1].url)
    }
}
