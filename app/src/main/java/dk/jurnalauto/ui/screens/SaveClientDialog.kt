package dk.jurnalauto.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.data.db.TripEntity

@Composable
fun SaveClientDialog(
    trip: TripEntity,
    onDismiss: () -> Unit,
    onSave: (name: String, useEnd: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(trip.purpose.ifBlank { trip.endPlaceName ?: "" }) }
    var useEnd by remember { mutableStateOf(trip.endPlaceName.isNullOrBlank()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_as_client)) },
        text = {
            Column {
                Text(stringResource(R.string.save_as_client_hint))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.client_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !useEnd, onClick = { useEnd = false })
                    Text(stringResource(R.string.start_point) + ": " + (trip.startPlaceName ?: trip.startAddress))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = useEnd, onClick = { useEnd = true })
                    Text(stringResource(R.string.end_point) + ": " + (trip.endPlaceName ?: trip.endAddress))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onSave(name.trim(), useEnd) },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
