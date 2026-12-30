package com.xucenh.harmona.rooms

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomMembersTest {
    @Test
    fun ordersSelfOwnerThenOthersStably() {
        val members = listOf(
            RoomMember("4", "dave"),
            RoomMember("2", "bob"),
            RoomMember("1", "alice"),
            RoomMember("3", "carol"),
        )
        assertEquals(
            listOf("alice", "bob", "dave", "carol"),
            orderRoomMembers(members, selfId = "1", ownerId = "2").map { it.name },
        )
        assertEquals(
            listOf("alice", "dave", "bob", "carol"),
            orderRoomMembers(members, selfId = "1", ownerId = "1").map { it.name },
        )
        assertEquals(
            listOf("dave", "bob", "alice", "carol"),
            orderRoomMembers(members, selfId = null, ownerId = null).map { it.name },
        )
    }
}
