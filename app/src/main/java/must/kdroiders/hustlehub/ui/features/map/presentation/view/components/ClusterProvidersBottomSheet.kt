package must.kdroiders.hustlehub.ui.features.map.presentation.view.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.android.gms.maps.model.LatLng
import must.kdroiders.hustlehub.R
import must.kdroiders.hustlehub.sharedComposables.CompactProBadge
import must.kdroiders.hustlehub.ui.features.map.domain.model.MapPin
import must.kdroiders.hustlehub.ui.features.map.domain.util.distanceMeters
import must.kdroiders.hustlehub.ui.features.service.domain.model.ServiceAvailability
import must.kdroiders.hustlehub.ui.theme.HustleActiveGreen
import must.kdroiders.hustlehub.ui.theme.HustleOfflineGray
import must.kdroiders.hustlehub.ui.theme.HustleWarningAmber
import java.util.Locale

private enum class ClusterSortMode {
    NEAREST,
    TOP_RATED,
}

@Composable
fun ClusterProvidersSheetContent(
    title: String,
    pins: List<MapPin>,
    userLocation: LatLng?,
    onSelectPin: (MapPin) -> Unit,
    onMessageProvider: (providerId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sortMode by remember { mutableStateOf(ClusterSortMode.NEAREST) }

    val sortedPins = remember(pins, sortMode, userLocation) {
        val withDistances = pins.map { pin ->
            val dist = pin.distanceMeters ?: userLocation?.let {
                distanceMeters(it.latitude, it.longitude, pin.lat, pin.lng)
            }
            pin to dist
        }
        when (sortMode) {
            ClusterSortMode.NEAREST -> withDistances.sortedWith(
                compareByDescending<Pair<MapPin, Double?>> { it.first.isPro }
                    .thenBy(nullsLast()) { it.second }
                    .thenByDescending { it.first.averageRating },
            )
            ClusterSortMode.TOP_RATED -> withDistances.sortedWith(
                compareByDescending<Pair<MapPin, Double?>> { it.first.averageRating }
                    .thenByDescending { it.first.isPro }
                    .thenBy(nullsLast()) { it.second },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = sortMode == ClusterSortMode.NEAREST,
                    onClick = { sortMode = ClusterSortMode.NEAREST },
                    label = { Text(stringResource(R.string.map_sort_nearest)) },
                )
                FilterChip(
                    selected = sortMode == ClusterSortMode.TOP_RATED,
                    onClick = { sortMode = ClusterSortMode.TOP_RATED },
                    label = { Text(stringResource(R.string.map_sort_top_rated)) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            items(sortedPins, key = { it.first.serviceId }) { (pin, distMeters) ->
                ClusterProviderRow(
                    pin = pin,
                    distanceMeters = distMeters,
                    onClick = { onSelectPin(pin) },
                    onMessageClick = { onMessageProvider(pin.providerId) },
                )
            }
        }
    }
}

@Composable
private fun ClusterProviderRow(
    pin: MapPin,
    distanceMeters: Double?,
    onClick: () -> Unit,
    onMessageClick: () -> Unit,
) {
    val (categoryIcon, categoryColor) = getCategoryIconAndColor(pin.category)
    val statusColor = when (pin.availability) {
        ServiceAvailability.AVAILABLE -> HustleActiveGreen
        ServiceAvailability.BUSY -> HustleWarningAmber
        ServiceAvailability.OFFLINE -> HustleOfflineGray
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            if (pin.providerPhotoUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(categoryColor.copy(alpha = 0.18f))
                        .border(1.5.dp, categoryColor.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = categoryIcon,
                        contentDescription = null,
                        tint = categoryColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                AsyncImage(
                    model = pin.providerPhotoUrl,
                    contentDescription = pin.providerName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, categoryColor.copy(alpha = 0.5f), CircleShape),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .background(statusColor, CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = pin.providerName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (pin.isPro) {
                    CompactProBadge(isVisible = true)
                }
            }

            Text(
                text = pin.serviceTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = pin.category.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = categoryColor,
                    modifier = Modifier
                        .background(categoryColor.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = HustleWarningAmber,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", pin.averageRating),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (distanceMeters != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = formatDistanceLabel(distanceMeters),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        IconButton(onClick = onMessageClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Chat,
                contentDescription = stringResource(R.string.cd_chat_with_provider, pin.providerName),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun formatDistanceLabel(meters: Double): String =
    if (meters < 1000.0) {
        "${meters.toInt()}m"
    } else {
        String.format(Locale.US, "%.1fkm", meters / 1000.0)
    }
