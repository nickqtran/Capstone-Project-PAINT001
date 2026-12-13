package com.example.painlessprep.viewmodel
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.painlessprep.data.*
import kotlinx.coroutines.launch

/**
 * ViewModel class that handles database operations for the frontend of the app, these functions are described in the DatabaseRepository class file
 */
class DatabaseViewModel (application: Application) : AndroidViewModel(application) {
    private val DatabaseRepo = DatabaseRepository(AppDatabase.get(application))

    //Read operations
    val housesWithRooms = DatabaseRepo.housesWithRooms
    fun house(id: Int) = DatabaseRepo.house(id)
    fun room(id: Int) = DatabaseRepo.room(id)
    fun window(roomId: Int) = DatabaseRepo.window(roomId)

    //House operations
    fun addHouse(name: String, address: String) = viewModelScope.launch {
        DatabaseRepo.addHouse(name, address)
    }
    fun updateHouse(house: House) = viewModelScope.launch {
        DatabaseRepo.updateHouse(house)
    }
    fun deleteHouse(house: House) = viewModelScope.launch {
        DatabaseRepo.deleteHouse(house)
    }

    //Room Operations
    fun addRoom(houseId: Int, roomName: String, onSaved: (Int) -> Unit = {}) = viewModelScope.launch {
        val roomId = DatabaseRepo.addRoom(houseId, roomName).toInt()    // callback to room
        onSaved(roomId)
    }
    fun updateRoom(room: RoomEntity) = viewModelScope.launch {
        DatabaseRepo.updateRoom(room)
    }
    fun deleteRoom(room: RoomEntity) = viewModelScope.launch {
        DatabaseRepo.deleteRoom(room)
    }
    //Window operations
    fun addWindow(roomId: Int, windowName: String, width: Double, height: Double, panes: Int, onSaved: () -> Unit = {}) = viewModelScope.launch {
        DatabaseRepo.addWindow(roomId, windowName, width, height, panes)
        onSaved()
    }

    fun updateWindow(window: Window) = viewModelScope.launch {
        DatabaseRepo.updateWindow(window)
    }

    fun deleteWindow(window: Window) = viewModelScope.launch {
        DatabaseRepo.deleteWindow(window)
    }
}