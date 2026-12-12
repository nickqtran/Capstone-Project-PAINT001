/**
 * Creates the Jobs screen for the Painless Prep app.
 * Handles project creation, management, and displays project information.
 */

package com.example.painlessprep.ui

import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.painlessprep.viewmodel.DatabaseViewModel
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.round
import com.example.painlessprep.processor.PricingUtils

private val BackgroundColor = Color(0xFFF0EEED)
private val PrimaryColor = Color(0xFF002856)
private val TextColor = Color(0xFF202124)
private val SecondaryColor = Color(0xFF636569)
private val BorderColor = Color(0xFFE2E0D8)

/**
 * Represents a project's information that is displayed on the Jobs screen.
 *
 * @property[id] The unique identifier of a project.
 * @property[name] The name of a project.
 * @property[address] The address associated with a project.
 * @property[windows] The total number of windows in a project.
 * @property[status] The current status of a project.
 * @property[estimate] The estimated total cost of a project.
 * @property[shipping] The shipping information for a project.
 */
private data class Job(
    val id: Int,
    val name: String,
    val address: String = "",
    val windows: Int,
    val status: String,
    val estimate: Double,
    val shipping: String = ""
)

/**
 * Displays the Jobs screen and allows users to create, view, and select projects. Retrieves project data from
 * the database and calculates estimated cost of each project.
 *
 * @param[onProjectClick] Callback for when a project is selected, passes the unique identifier of the selected project.
 * @param[databaseViewModel] The ViewModel used to retrieve and create projects.
 */
@Composable
fun JobsScreen(onProjectClick: (Int) -> Unit = {}, databaseViewModel: DatabaseViewModel = viewModel()) {
    var searchQuery by remember { mutableStateOf("") }

    val housesState = databaseViewModel.housesWithRooms
        .collectAsState(initial = emptyList())
    val houses = housesState.value

    // creates the dialog for "measure a house"
    var showCreateProjectDialog by remember { mutableStateOf(false)}

    // stores the new house name and address
    var newProjectName by remember {mutableStateOf("")}
    var newProjectAddress by remember {mutableStateOf("")}
    
    val jobs = houses.map { houseWithRooms -> Job(
            id = houseWithRooms.house.id,
            name = houseWithRooms.house.name,
            address = houseWithRooms.house.address,
            windows = houseWithRooms.rooms.sumOf { room -> room.windows.size},
            estimate = houseWithRooms.rooms.sumOf { room -> room.windows.sumOf { window -> PricingUtils.calculateWindowCost(window.height, window.width) * window.paneAmount } }.let{round(it * 100) / 100.0 },
            status = "Draft"
    )}

    // filter projects by name or address using search
    val filteredJobs = jobs.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
                it.address.contains(searchQuery, ignoreCase = true)
    }

    // group draft and paid projects into separate categories
    val draftJobs = filteredJobs.filter { it.status == "Draft" }
    val orderedJobs = filteredJobs.filter { it.status == "Paid" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundColor)
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 48.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        // header
                        Text(
                            text = "PAINLESS PREP",
                            color = PrimaryColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "Jobs",
                            color = TextColor,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.White, CircleShape)
                            .border(1.dp, BorderColor, CircleShape)
                            .clickable { },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("♙", fontSize = 27.sp, color = TextColor)
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .background(
                            Color.White,
                            RoundedCornerShape(14.dp)
                        )
                        .border(
                            1.dp,
                            BorderColor,
                            RoundedCornerShape(14.dp)
                        )
                        .padding(17.dp)
                ) {
                    // search bar
                    if (searchQuery.isEmpty()) {
                        Text(
                            "Search jobs or addresses",
                            color = Color.Gray,
                            fontSize = 16.sp
                        )
                    }

                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(
                            color = TextColor,
                            fontSize = 16.sp
                        )
                    )
                }
            }

            if (draftJobs.isNotEmpty()) {
                item {
                    SectionTitle("In progress")
                }

                items(draftJobs) { job ->
                    JobCard(job, onClick = { onProjectClick(job.id) })
                }
            }

            if (orderedJobs.isNotEmpty()) {
                item {
                    SectionTitle("Ordered")
                }

                items(orderedJobs) { job ->
                    JobCard(job, onClick = { onProjectClick(job.id) })
                }
            }

            if (filteredJobs.isEmpty()) {
                item {
                    Text(
                        "No jobs found",
                        color = SecondaryColor,
                        modifier = Modifier.padding(top = 20.dp)
                    )
                }
            }
        }

        // opens the project creation dialog
        Button(
            onClick = {
                newProjectName = ""
                newProjectAddress = ""
                showCreateProjectDialog = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .height(58.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryColor
            )
        ) {
            Text(
                "⊞  Create a Project",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        BottomNavigationBar()
    }

    // displays the project creation dialog
    if (showCreateProjectDialog) {
        AlertDialog(
            onDismissRequest = { showCreateProjectDialog = false },
            title = {
                Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Create New Project",
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = {
                            showCreateProjectDialog = false
                        }
                    ) {
                        Text(
                            text = "✕",
                            fontSize = 22.sp,
                            color = SecondaryColor
                        )
                    }
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = newProjectName,
                        onValueChange = { newProjectName = it },
                        label = { Text("Project Name") },
                        placeholder = { Text("e.g Smith's House (large blue house)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newProjectAddress,
                        onValueChange = { newProjectAddress = it },
                        label = { Text("Address") },
                        placeholder = { Text("e.g. 123 Maple Street") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = newProjectName.trim()
                        val address = newProjectAddress.trim()

                        if (name.isNotEmpty()) {
                            databaseViewModel.addHouse(
                                name = name,
                                address = address
                            )
                            searchQuery = ""
                            newProjectName = ""
                            newProjectAddress = ""
                            showCreateProjectDialog = false
                        }
                    },
                    enabled = newProjectName.isNotBlank() // add "&& newProjectAddress.isNotBlank()" to enable both field requirements
                ) {
                    Text("Create", color = PrimaryColor)
                }
            },
        )
    }
}

/**
 *  Displays the formatted heading for a category of jobs.
 *
 *  @param[title] The text displayed as the section heading.
 */
@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = SecondaryColor,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}

/**
 * Displays a selectable project card that portrays project name,
 * address, status, window count, and estimated cost information.
 *
 * @param[job] The project information to display.
 * @param[onClick] Callback for when the project card is selected by the user.
 */
@Composable
private fun JobCard(job: Job, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(
            1.dp,
            BorderColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = job.name,    // project name
                    color = TextColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                StatusBadge(job.status)
            }

            if (job.address.isNotEmpty()) {
                Text(
                    text = job.address,     // project address
                    color = SecondaryColor,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (job.status == "Draft") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text(
                        "${job.windows} windows",
                        color = TextColor,
                        fontSize = 15.sp
                    )
                    Text(
                        "Est. $${job.estimate}",
                        color = SecondaryColor,
                        fontSize = 15.sp
                    )
                }
            } else {
                Text(
                    text = "${job.windows} windows · ${job.shipping}",
                    color = SecondaryColor,
                    fontSize = 15.sp,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

/**
 * Displays a badge that represents the current status of a project.
 *
 * @param[status] The project status displayed within the badge.
 */
@Composable
private fun StatusBadge(status: String) {
    val isDraft = status == "Draft"

    Box(
        modifier = Modifier
            .background(
                if (isDraft) Color(0xFFFBE8DD)
                else Color(0xFFDBF3FA),
                RoundedCornerShape(50)
            )
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = status,
            color = if (isDraft) Color(0xFF934018)
            else Color(0xFF002856),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Displays the bottom navigation bar containing Jobs, Orders, and Account navigation.
 * The BottomNavBar does not have any functionality implemented currently.
 */
@Composable
private fun BottomNavigationBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {

        // bottom navigation bar (no functionality yet)
        NavigationItem("▦", "Jobs", true)
        NavigationItem("▱", "Orders", false)
        NavigationItem("♙", "Account", false)
    }
}

/**
 * Displays the items in the bottom navigation bar.
 * Highlights the selected item using primary color and bold text.
 * Navigation functionality is not currently implemented.
 *
 * @param[symbol] The symbol displayed above the label
 * @param[label] The name of the navigation item.
 * @param[selected] Whether the navigation item is selected.
 */
@Composable
private fun RowScope.NavigationItem(
    symbol: String,
    label: String,
    selected: Boolean
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clickable { },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            symbol,
            fontSize = 25.sp,
            color = if (selected) PrimaryColor else SecondaryColor
        )
        Text(
            label,
            fontSize = 13.sp,
            color = if (selected) PrimaryColor else SecondaryColor,
            fontWeight = if (selected) FontWeight.Bold
            else FontWeight.Normal
        )
    }
}

/**
 * Provides a quick preview of the Jobs screen in Android Studio.
 */
@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun JobsScreenPreview() {
    JobsScreen()
}
