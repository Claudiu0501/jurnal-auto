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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.data.db.PlaceEntity
import dk.jurnalauto.domain.PlaceKind
import dk.jurnalauto.ui.components.IconBadge
import dk.jurnalauto.ui.components.SectionLabel
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.TabularText
import dk.jurnalauto.ui.components.hapticClick
import dk.jurnalauto.ui.components.pressScale
import dk.jurnalauto.ui.components.rememberPressInteraction
import dk.jurnalauto.ui.theme.LocalJurnalPalette

@Composable
fun PlacesScreen(
    places: List<PlaceEntity>,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val palette = LocalJurnalPalette.current
    val clients = places.filter { it.kind == PlaceKind.CLIENT }
    val homes = places.filter { it.kind == PlaceKind.HOME }
    val others = places.filter { it.kind == PlaceKind.OTHER }
    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            val interaction = rememberPressInteraction()
            FloatingActionButton(
                onClick = hapticClick(onClick = onAdd),
                interactionSource = interaction,
                modifier = Modifier.pressScale(interaction).padding(bottom = 8.dp),
                shape = RoundedCornerShape(16.dp),
                containerColor = palette.cobalt,
                contentColor = palette.onCobalt,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.add_place))
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(stringResource(R.string.places_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.ink)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.places_subtitle), color = palette.muted)
            }
            item { SectionLabel(stringResource(R.string.place_client)) }
            if (clients.isEmpty()) item { EmptyHint(stringResource(R.string.no_clients)) }
            items(clients, key = { it.id }) { PlaceRow(it, onOpen) }
            item { SectionLabel(stringResource(R.string.place_home)) }
            if (homes.isEmpty()) item { EmptyHint(stringResource(R.string.no_home)) }
            items(homes, key = { it.id }) { PlaceRow(it, onOpen) }
            item { SectionLabel(stringResource(R.string.place_other)) }
            items(others, key = { it.id }) { PlaceRow(it, onOpen) }
            item { Spacer(Modifier.height(108.dp)) }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(text, color = LocalJurnalPalette.current.muted)
}

@Composable
private fun PlaceRow(place: PlaceEntity, onOpen: (Long) -> Unit) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val open = hapticClick(onClick = { onOpen(place.id) })
    val icon = when (place.kind) {
        PlaceKind.HOME -> Icons.Outlined.Home
        else -> Icons.Outlined.Place
    }
    val tint = when (place.kind) {
        PlaceKind.CLIENT -> palette.emerald
        PlaceKind.HOME -> palette.sky
        PlaceKind.OTHER -> palette.slate
    }
    SoftCard(
        modifier = Modifier
            .pressScale(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = open),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint = tint)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(place.name, fontWeight = FontWeight.SemiBold, color = palette.ink)
                Text(place.address.ifBlank { "%.5f, %.5f".format(place.latitude, place.longitude) }, color = palette.muted)
            }
            TabularText("${place.radiusMeters.toInt()} m", color = palette.muted, style = MaterialTheme.typography.labelLarge)
        }
    }
}
