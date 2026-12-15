package com.example.painlessprep.data

import androidx.room.Embedded
import androidx.room.Relation

/**
 * Relation classes that let Room (the database library) load parent row together with its children in one query
 *
 * -RoomWithwindows loads one room plus all of its windows
 * -HouseWithRooms loads one house with all of its rooms
 */
data class RoomWithWindows(
    @Embedded val room: RoomEntity,
    @Relation(parentColumn = "room_id", entityColumn = "room_id")
    val windows: List<Window>
)

data class HouseWithRooms(
    @Embedded val house: House,
    @Relation(parentColumn = "house_id", entityColumn = "house_id", entity = RoomEntity::class)
    val rooms: List<RoomWithWindows>
)