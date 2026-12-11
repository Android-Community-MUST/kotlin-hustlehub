package must.kdroiders.hustlehub.ui.features.map.presentation.view.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import must.kdroiders.hustlehub.sharedComposables.CompactProBadge
import must.kdroiders.hustlehub.ui.features.map.domain.model.MapPin
import must.kdroiders.hustlehub.ui.features.service.domain.model.ServiceAvailability
import must.kdroiders.hustlehub.ui.features.service.domain.model.ServiceCategory
import must.kdroiders.hustlehub.ui.theme.HustleActiveGreen
import must.kdroiders.hustlehub.ui.theme.HustleOfflineGray
import must.kdroiders.hustlehub.ui.theme.HustleWarningAmber
import kotlin.math.*

@Composable
fun ProviderMarkerContent(
    pin: MapPin,
    compact: Boolean = false,
) {
    val (icon, neonColor) = getCategoryIconAndColor(pin.category)
    val baseColor = neonColor

    val proGoldColor = Color(0xFFFFB300)
    val outerBorderColor = if (pin.isPro) proGoldColor.copy(alpha = 0.55f) else neonColor.copy(alpha = 0.35f)
    val innerBorderColor = if (pin.isPro) proGoldColor else neonColor
    val outerBorderWidth = if (pin.isPro) 4.dp else 3.dp

    val pillBgColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
    val titleTextColor = MaterialTheme.colorScheme.onSurface
    val subtitleTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    if (compact) {
        val statusColor = when (pin.availability) {
            ServiceAvailability.AVAILABLE -> HustleActiveGreen
            ServiceAvailability.BUSY -> HustleWarningAmber
            ServiceAvailability.OFFLINE -> HustleOfflineGray
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .border(2.5.dp, outerBorderColor, CircleShape)
                        .background(pillBgColor, CircleShape)
                        .border(1.5.dp, innerBorderColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = innerBorderColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(10.dp)
                        .background(statusColor, CircleShape)
                        .border(1.5.dp, pillBgColor, CircleShape),
                )
            }
            Box(
                modifier = Modifier
                    .offset(y = (-3).dp)
                    .size(8.dp)
                    .graphicsLayer(rotationZ = 45f)
                    .background(pillBgColor)
                    .border(1.5.dp, innerBorderColor),
            )
        }
        return
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(IntrinsicSize.Max),
    ) {
        Row(
            modifier = Modifier
                .border(
                    width = outerBorderWidth,
                    color = outerBorderColor,
                    shape = RoundedCornerShape(26.dp),
                ).background(
                    color = pillBgColor,
                    shape = RoundedCornerShape(24.dp),
                ).border(
                    width = 1.5.dp,
                    color = innerBorderColor,
                    shape = RoundedCornerShape(24.dp),
                ).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(
                        color = (if (pin.isPro) proGoldColor else baseColor).copy(alpha = 0.25f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (pin.isPro) proGoldColor else neonColor,
                    modifier = Modifier.size(14.dp),
                )
            }

            Column(
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = pin.providerName,
                        color = titleTextColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (pin.isPro) {
                        CompactProBadge(isVisible = true)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = pin.category.label,
                        color = subtitleTextColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "•",
                        color = subtitleTextColor,
                        fontSize = 9.sp,
                    )
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = String.format(java.util.Locale.US, "%.1f", pin.averageRating),
                        color = titleTextColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .offset(y = (-2).dp)
                .size(10.dp)
                .graphicsLayer(rotationZ = 45f)
                .background(pillBgColor)
                .border(
                    width = 1.5.dp,
                    color = innerBorderColor,
                ),
        )
    }
}

fun getCategoryIconAndColor(category: ServiceCategory): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> {
    return must.kdroiders.hustlehub.sharedComposables
        .getCategoryIconAndColor(category)
}

@Composable
fun MapControlFloatingButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), CircleShape)
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

fun checkLocationPermission(context: Context): Boolean {
    val fineLocation = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    val coarseLocation = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    return fineLocation || coarseLocation
}

fun calculateDistanceMeters(
    lat1: Double,
    lng1: Double,
    lat2: Double,
    lng2: Double,
): Double {
    val r = 6371000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLng / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return r * c
}

fun formatDistance(meters: Double): String {
    return if (meters < 1000.0) {
        "${kotlin.math.round(meters).toInt()}m away"
    } else {
        val km = meters / 1000.0
        String.format(java.util.Locale.US, "%.1fkm away", km)
    }
}
