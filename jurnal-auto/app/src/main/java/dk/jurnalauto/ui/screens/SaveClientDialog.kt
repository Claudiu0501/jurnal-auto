package dk.jurnalauto.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import dk.jurnalauto.ui.theme.LocalJurnalPalette

@Composable
fun SaveClientDialog(
    trip: TripEntity,
    onDismiss: () -> Unit,
    onSave: (name: String, useEnd: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(trip.purpose.ifBlank { trip.endPlaceName ?: "" }) }
    var useEnd by remember { mutableStateOf(trip.endPlaceName.isNullOrBlank()) }
    val palette = LocalJurnalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.ink,
        textContentColor = palette.ink,
        title = { Text(stringResource(R.string.save_as_client), color = palette.ink) },
        text = {
            Column {
                Text(stringResource(R.string.save_as_client_hint), color = palette.muted)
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
                    RadioButton(
                        selected = !useEnd,
                        onClick = { useEnd = false },
                        colors = RadioButtonDefaults.colors(selectedColor = palette.cobalt, unselectedColor = palette.muted),
                    )
                    Text(stringResource(R.string.start_point) + ": " + (trip.startPlaceName ?: trip.startAddress), color = palette.ink)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = useEnd,
                        onClick = { useEnd = true },
                        colors = RadioButtonDefaults.colors(selectedColor = palette.cobalt, unselectedColor = palette.muted),
                    )
                    Text(stringResource(R.string.end_point) + ": " + (trip.endPlaceName ?: trip.endAddress), color = palette.ink)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onSave(name.trim(), useEnd) },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.save), color = palette.cobalt) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = palette.muted) }
        },
    )
}
