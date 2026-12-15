package com.example.painlessprep.ui



import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.painlessprep.data.RoomEntity
import com.example.painlessprep.data.Window
import com.example.painlessprep.model.WindowData

/**
 * This is a dialog box that pops up when user clicks "Capture"
 * @param[width] the width of the window
 * @param[height] the height of the window
 * @param[panes] the number of panes in the window
 * @param[onSave] a callback that saves the window data
 * @param[onDismiss] a callback that dismisses the dialog box
 */
@Composable
fun CaptureDialogBox(
    width: Double,
    height: Double,
    panes: Int,
    onSave: (windowName: String, paneAmount: Int) -> Unit,
    onDismiss: () -> Unit
){
    var windowName by remember {mutableStateOf("")}
    var paneInput by remember { mutableStateOf(panes.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {Text("Save Window")},
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)){
                OutlinedTextField(
                    value = windowName,
                    onValueChange = {windowName = it},
                    label = {Text("Window Name")},
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)){
                    OutlinedTextField(
                        value = width.toString(),
                        onValueChange = {},
                        readOnly = true,
                        label = {Text("Width")},
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = height.toString(),
                        onValueChange = {},
                        readOnly = true,
                        label = {Text("Height")},
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paneInput,
                        onValueChange = { paneInput = it },
                        label = {Text("Panes")},
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = windowName.isNotBlank(),
                onClick = {
                    onSave(windowName.trim(), paneInput.toIntOrNull() ?: 1)
                    onDismiss()
                }
            ){Text("Save")}
        },
        dismissButton = { TextButton(onClick = onDismiss){Text("Cancel")} }
    )
}
/*@Preview(showBackground = true)
@Composable
private fun CaptureDialogBoxPreview(){
    MaterialTheme{
        CaptureDialogBox(
            width = 36.0,
            height = 48.0,
            panes = 1,
            onSave = { _-> },
            onDismiss = {}
        )
    }
}*/