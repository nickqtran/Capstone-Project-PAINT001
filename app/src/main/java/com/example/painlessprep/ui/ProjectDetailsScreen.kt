package com.example.painlessprep.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.painlessprep.viewmodel.DatabaseViewModel
import com.example.painlessprep.processor.PricingUtils
import androidx.compose.material3.ExposedDropdownMenuAnchorType

private val PrimaryColor = Color(0xFF002856)
private val BackgroundColor = Color(0xFFF0EEED)
@OptIn(ExperimentalMaterial3Api::class)     // material3.* dropdown menu
@Composable
fun ProjectDetailsScreen(
    houseId: Int,
    databaseViewModel: DatabaseViewModel,
    onBack: () -> Unit,
    onAddWindow: (Int) -> Unit
) {
    // update and view houses and their related rooms/windows
    val houseFlow = remember(houseId, databaseViewModel) {
        databaseViewModel.house(houseId)
    }

    val project by houseFlow.collectAsState(initial = null)

    // room creation/deletion dialogs
    var showRoomDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var roomName by remember { mutableStateOf("") }

    // house rename dialog
    var showRenameHouse by remember { mutableStateOf(false) }

    // room navigation dropdown
    var roomMenuExpanded by remember { mutableStateOf(false) }
    var selectedRoomId by rememberSaveable(houseId) { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundColor)
    ) {
        // back button
        TextButton(
            onClick = { onBack() },
            modifier = Modifier.padding(
                start = 12.dp,
                top = 42.dp,
                bottom = 12.dp
            ),
            colors = ButtonDefaults.textButtonColors(contentColor = PrimaryColor)
        ) {
            // back arrow
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Jobs")
        }



        if (project == null) {
            Text(
                text = "Loading project...",
                modifier = Modifier.padding(20.dp)
            )
        } else {
            val currentProject = project!!
            // automatically select the first available room
            LaunchedEffect(currentProject.rooms) {
                if (currentProject.rooms.none { it.room.id == selectedRoomId }) {
                    selectedRoomId = currentProject.rooms.firstOrNull()?.room?.id
                }
            }

            // retrieve the currently selected room
            val selectedRoomData = currentProject.rooms.find {
                it.room.id == selectedRoomId
            }
            // display selected project information
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // project name, address, and rooms
                item {
                    // project name with edit button
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            text = currentProject.house.name,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        SmallEditButton(
                            contentDescription = "Rename project ${currentProject.house.name}",
                            onClick = { showRenameHouse = true }
                        )
                    }

                    if (currentProject.house.address.isNotBlank()) {
                        Text(currentProject.house.address)
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "${currentProject.rooms.size} rooms",
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // dropdown for switching between rooms in a project
                    ExposedDropdownMenuBox(
                        expanded = roomMenuExpanded,
                        onExpandedChange = { roomMenuExpanded = it }
                    ) {
                        // display the currently selected room
                        OutlinedTextField(
                            value = selectedRoomData?.room?.roomName ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Room") },
                            placeholder = { Text("Select a room") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(
                                    expanded = roomMenuExpanded
                                )
                            },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )

                        // display the dropdown menu when expanded
                        ExposedDropdownMenu(
                            expanded = roomMenuExpanded,
                            onDismissRequest = { roomMenuExpanded = false }
                        ) {
                            // option to create additional rooms
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "+ Add New Room",
                                        color = PrimaryColor
                                    )
                                },
                                onClick = {
                                    // close the dropdown menu and reset room name input
                                    roomMenuExpanded = false
                                    roomName = ""
                                    // open dialog for new room creation
                                    showRoomDialog = true
                                }
                            )

                            // separate add room option from existing rooms
                            HorizontalDivider()

                            // display all available rooms
                            currentProject.rooms.forEach { roomData ->
                                DropdownMenuItem(
                                    text = { Text(roomData.room.roomName) },
                                    onClick = {
                                        // update selected room and close dropdown
                                        selectedRoomId = roomData.room.id
                                        roomMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // display rooms and corresponding windows
                items(
                    currentProject.rooms.filter {
                        it.room.id == selectedRoomId
                    },
                    key = {it.room.id}
                ) { roomData ->
                    // each room manages its own deletion
                    var confirmRoomDelete by remember { mutableStateOf(false) }
                    var showRenameRoom by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // room name and deletion
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = roomData.room.roomName,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    SmallEditButton(
                                        contentDescription = "Rename room ${roomData.room.roomName}",
                                        onClick = { showRenameRoom = true }
                                    )
                                }
                                IconButton(onClick = { confirmRoomDelete = true }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Delete room ${roomData.room.roomName}",
                                        tint = Color.Red
                                    )
                                }
                            }

                            Text(
                                text = "${roomData.windows.size} windows",
                                color = Color.Gray
                            )

                            // display all windows for a room
                            roomData.windows.forEach { window ->
                                key(window.id) {
                                    var confirmWindowDelete by remember { mutableStateOf(false) }
                                    var showRenameWindow by remember { mutableStateOf(false) }
                                    HorizontalDivider()

                                    // window name and deletion
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = window.windowName,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            SmallEditButton(
                                                contentDescription = "Rename window ${window.windowName}",
                                                onClick = { showRenameWindow = true }
                                            )
                                        }
                                        IconButton(onClick = { confirmWindowDelete = true }) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete window ${window.windowName}",
                                                tint = Color.Red
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Width: ${window.width} | Height: ${window.height} | Pane Amount: ${window.paneAmount}",
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )

                                    Text(
                                        text = "Estimated Price: $${PricingUtils.calculateWindowCost(window.height, window.width) * window.paneAmount}",
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )

                                    if (showRenameWindow) {
                                        RenameDialog(
                                            title = "Rename Window",
                                            label = "Window Name",
                                            currentName = window.windowName,
                                            onConfirm = { newName ->
                                                databaseViewModel.updateWindow(window.copy(windowName = newName))
                                                showRenameWindow = false
                                            },
                                            onDismiss = { showRenameWindow = false }
                                        )
                                    }

                                    if (confirmWindowDelete) {
                                        ConfirmDeleteDialog(
                                            title = "Delete Window?",
                                            message = "Delete '${window.windowName}'? This cannot be undone.",
                                            onConfirm = {
                                                databaseViewModel.deleteWindow(window)
                                                confirmWindowDelete = false
                                            },
                                            onDismiss = { confirmWindowDelete = false }
                                        )
                                    }
                                }
                            }

                            // TODO: connect this part so it passes the room id to camera screen
                            OutlinedButton(
                                onClick = {
                                    onAddWindow(roomData.room.id)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("+ Add Window")
                            }
                        }
                    }

                    if (showRenameRoom) {
                        RenameDialog(
                            title = "Rename Room",
                            label = "Room Name",
                            currentName = roomData.room.roomName,
                            onConfirm = { newName ->
                                databaseViewModel.updateRoom(roomData.room.copy(roomName = newName))
                                showRenameRoom = false
                            },
                            onDismiss = { showRenameRoom = false }
                        )
                    }

                    if (confirmRoomDelete) {
                        ConfirmDeleteDialog(
                            title = "Delete Room?",
                            message = "Delete '${roomData.room.roomName}' and all its windows? This cannot be undone.",
                            onConfirm = {
                                databaseViewModel.deleteRoom(roomData.room)
                                confirmRoomDelete = false
                            },
                            onDismiss = { confirmRoomDelete = false }
                        )
                    }
                }

                // confirmation dialog before deleting a project
                item {
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = {
                            showDeleteDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.Red
                        )
                    ) {
                        Text("Delete Project")
                    }
                }
            }
        }
    }

    // dialog for creating a new room
    if (showRoomDialog) {
        AlertDialog(
            onDismissRequest = { showRoomDialog = false },
            title = { Text("Create Room") },
            text = {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it },
                    label = { Text("Room Name") },
                    placeholder = { Text("e.g. Guest Bedroom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = roomName.isNotBlank(),
                    onClick = {
                        databaseViewModel.addRoom(houseId, roomName.trim()) { roomId ->
                            selectedRoomId = roomId
                            showRoomDialog = false
                        }
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRoomDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // dialog for renaming the project
    if (showRenameHouse && project != null) {
        val houseToRename = project!!.house
        RenameDialog(
            title = "Rename Project",
            label = "Project Name",
            currentName = houseToRename.name,
            onConfirm = { newName ->
                databaseViewModel.updateHouse(houseToRename.copy(name = newName))
                showRenameHouse = false
            },
            onDismiss = { showRenameHouse = false }
        )
    }

    // confirmation dialog for project deletion
    if (showDeleteDialog && project != null) {
        val houseToDelete = project!!.house

        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
            },
            title = {
                Text("Delete Project?")
            },
            text = {
                Text(
                    "Are you sure you want to delete '${houseToDelete.name}'? " +
                            "This will permanently delete the project and all its rooms and windows."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        databaseViewModel.deleteHouse(houseToDelete)
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = Color.Red
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

// confirmation dialog for deleting room/window
@Composable
private fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = Color.Red)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// small pencil button shown next to a project, room, or window name
@Composable
private fun SmallEditButton(
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(32.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = contentDescription,
            tint = Color.Gray,
            modifier = Modifier.size(18.dp)
        )
    }
}

// dialog for renaming a project/room/window, pre-filled with the current name
@Composable
private fun RenameDialog(
    title: String,
    label: String,
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by rememberSaveable(currentName) { mutableStateOf(currentName) }
    val trimmed = newName.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                // can't save an empty name or an unchanged one
                enabled = trimmed.isNotEmpty() && trimmed != currentName,
                onClick = { onConfirm(trimmed) }
            ) {
                Text("Save", color = PrimaryColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}