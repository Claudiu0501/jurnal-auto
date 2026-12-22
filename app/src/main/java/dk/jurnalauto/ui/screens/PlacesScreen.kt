package dk.jurnalauto.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.data.db.PlaceEntity
import dk.jurnalauto.domain.PlaceKind
import dk.jurnalauto.ui.components.SoftCard

@Composable
fun PlacesScreen(
    places: List<PlaceEntity>,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val clients = places.filter { it.kind == PlaceKind.CLIENT }
    val homes = places.filter { it.kind == PlaceKind.HOME }
    val others = places.filter { it.kind == PlaceKind.OTHER }
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.add_place))
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(stringResource(R.string.places_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.places_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { SectionTitle(stringResource(R.string.place_client)) }
            if (clients.isEmpty()) item { EmptyHint(stringResource(R.string.no_clients)) }
            items(clients, key = { it.id }) { PlaceRow(it, onOpen) }
            item { SectionTitle(stringResource(R.string.place_home)) }
            if (homes.isEmpty()) item { EmptyHint(stringResource(R.string.no_home)) }
            items(homes, key = { it.id }) { PlaceRow(it, onOpen) }
            item { SectionTitle(stringResource(R.string.place_other)) }
            items(others, key = { it.id }) { PlaceRow(it, onOpen) }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun EmptyHint(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PlaceRow(place: PlaceEntity, onOpen: (Long) -> Unit) {
    SoftCard(Modifier.clickable { onOpen(place.id) }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(place.name, fontWeight = FontWeight.SemiBold)
                Text(place.address.ifBlank { "%.5f, %.5f".format(place.latitude, place.longitude) }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${place.radiusMeters.toInt()} m", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
