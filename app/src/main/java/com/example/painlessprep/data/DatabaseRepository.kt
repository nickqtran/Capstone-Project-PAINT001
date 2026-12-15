package com.example.painlessprep.data

import androidx.room.withTransaction

/**
 * A repository that implements the functions for database operations
 */
class DatabaseRepository(private val db: AppDatabase) {
    private val dao = db.houseDao()

    //Read operations below

    //Get all houses with rooms information
    val housesWithRooms = dao.getAllHousesWithRooms()

    /**
     * Function to get house information
     * @param[id] the house id
     */
    fun house(id: Int) = dao.getHouseWithRooms(id)

    /**
     * Function to get room with windows information
     * @param[id] the room id
     */
    fun room(id: Int) = dao.getRoomWithWindows(id)

    /**
     * Function to get room information
     * @param[roomId] the room id
     */
    fun window(roomId: Int) = dao.getWindows(roomId)


    //Modifying database operations below

    //House Operations

    /**
     * Function to add a house
     * @param[name] name of house that user wants to save
     * @parm[address] address of house that user wants to save
     */
    suspend fun addHouse(name: String, address: String) =
        db.withTransaction {
            // create house and retrieve its ID
            val houseId = dao.insertHouse(
                House(name = name, address = address)
            ).toInt()

            // common house areas (add rooms here to display in dropdown menu)
            val defaultRooms = listOf(
                "Basement",
                "Bathroom 1",
                "Bathroom 2",
                "Bathroom 3",
                "Bathroom 4",
                "Bedroom 1",
                "Bedroom 2",
                "Bedroom 3",
                "Bedroom 4",
                "Entertainment Room",
                "Entryway",
                "Exercise Room",
                "Family Room",
                "Formal Dining",
                "Game Room",
                "Garage",
                "Great Room",
                "Hearth Room",
                "Kitchen",
                "Kitchen Dining",
                "Laundry",
                "Living Room",
                "Master Bedroom",
                "Mud Room",
                "Sitting Room",
                "Three Season Room"
            )

            // automatically create default rooms for the house
            for (roomName in defaultRooms) {
                addRoom(houseId, roomName)
            }

            houseId.toLong()
        }

    /**
     * Function to update a house
     * @param[house] the house entity
     */
    suspend fun updateHouse(house: House) = dao.updateHouse(house)

    /**
     * Function to delete a house
     * @param[house] the house entity
     */
    suspend fun deleteHouse(house: House) = dao.deleteHouse(house)

    //Room Operations
    /**
     * Function to add a room to a house
     * @param[houseId] the house id
     * @parm[roomName] the room name that the user wants to save
     */
    suspend fun addRoom(houseId: Int, roomName: String) =
        dao.insertRoom(RoomEntity(houseId = houseId, roomName = roomName, numberOfWindows = 0))

    /**
     * Function to update a room
     * @param[room] the room entity
     */
    suspend fun updateRoom(room: RoomEntity) = dao.updateRoom(room)

    /**
     * Function to delete a room
     * @param[room] the room entity
     */
    suspend fun deleteRoom(room: RoomEntity) = dao.deleteRoom(room)

    //Window operations

    /**
     * Function to add a window to a room
     * @param[roomId] the room's id
     * @param[windowName] the window's name the user wants to save
     * @param[width] the width of the window
     * @param[height] the height of the window
     */
    suspend fun addWindow(roomId: Int, windowName: String, width: Double, height: Double, paneAmount: Int) =
        db.withTransaction {
            dao.insertWindow(Window(roomId = roomId, windowName = windowName, width = width, height = height, paneAmount = paneAmount))
            dao.setWindowCount(roomId,dao.countWindows(roomId))
        }

    /**
     * Function to update a window
     * @param[window] the window entity
     */
    suspend fun updateWindow(window: Window) = dao.updateWindow(window)

    /**
     * Function to delete a window
     * @param[window] the window entity
     */
    suspend fun deleteWindow(window: Window) =
        db.withTransaction {
            dao.deleteWindow(window)
            dao.setWindowCount(window.roomId,dao.countWindows(window.roomId))
        }

}