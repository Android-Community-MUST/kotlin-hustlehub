package must.kdroiders.hustlehub.ui.features.admin.presentation.view.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeviceUnknown
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import must.kdroiders.hustlehub.sharedComposables.HustleButton
import must.kdroiders.hustlehub.sharedComposables.HustleButtonVariant
import must.kdroiders.hustlehub.sharedComposables.HustleTextField
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.AppFeedbackRemoteDto

@Composable
fun AdminFeedbackTab(
    feedbackList: List<AppFeedbackRemoteDto>,
    isLoading: Boolean,
    onUpdateStatus: (id: String, status: String, adminNotes: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var resolvingFeedback by remember { mutableStateOf<AppFeedbackRemoteDto?>(null) }
    var resolveNotes by remember { mutableStateOf("") }

    resolvingFeedback?.let { feedback ->
        AlertDialog(
            onDismissRequest = {
                resolvingFeedback = null
                resolveNotes = ""
            },
            title = {
                Text(
                    text = "Resolve Feedback",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Add optional resolution notes for this feedback item:")
                    HustleTextField(
                        value = resolveNotes,
                        onValueChange = { resolveNotes = it },
                        label = "Admin Resolution Notes",
                        placeholder = "e.g. Bug patched in v1.0.4, contacted user...",
                        singleLine = false,
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateStatus(feedback.id, "RESOLVED", resolveNotes.ifBlank { null })
                        resolvingFeedback = null
                        resolveNotes = ""
                    },
                    enabled = !isLoading,
                ) {
                    Text("Mark Resolved", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        resolvingFeedback = null
                        resolveNotes = ""
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (feedbackList.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Default.RateReview,
                contentDescription = null,
                modifier = Modifier.height(64.dp).width(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No App Feedback Yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Negative ratings and private feedback submitted by students will appear here for review.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                FeedbackSummaryCard(feedbackList = feedbackList)
            }

            items(feedbackList, key = { it.id }) { item ->
                FeedbackCard(
                    item = item,
                    isLoading = isLoading,
                    onMarkInReview = {
                        onUpdateStatus(item.id, "IN_REVIEW", null)
                    },
                    onOpenResolveDialog = {
                        resolvingFeedback = item
                    },
                )
            }
        }
    }
}

@Composable
private fun FeedbackSummaryCard(feedbackList: List<AppFeedbackRemoteDto>) {
    val totalCount = feedbackList.size
    val negativeCount = feedbackList.count { it.rating <= 3 }
    val avgRating = if (totalCount > 0) feedbackList.map { it.rating }.average() else 0.0

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$totalCount",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Total Entries",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$negativeCount",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (negativeCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Ratings ≤ 3★",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format("%.1f★", avgRating),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (avgRating >= 4.0) Color(0xFF4CAF50) else Color(0xFFFFA000),
                )
                Text(
                    text = "Average Rating",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun FeedbackCard(
    item: AppFeedbackRemoteDto,
    isLoading: Boolean,
    onMarkInReview: () -> Unit,
    onOpenResolveDialog: () -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(item.rating) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFB300),
                            modifier = Modifier.height(18.dp).width(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${item.rating}/5",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                SuggestionChip(
                    onClick = {},
                    label = { Text(item.category) },
                )
            }

            item.userName?.let { name ->
                Text(
                    text = "From: $name (${item.userEmail ?: "No email"})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (!item.comment.isNullOrBlank()) {
                Text(
                    text = item.comment,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.DeviceUnknown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.height(14.dp).width(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "App: ${item.appVersion ?: "N/A"} • Device: ${item.deviceInfo ?: "N/A"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!item.adminNotes.isNullOrBlank()) {
                Text(
                    text = "Admin Notes: ${item.adminNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Status: ${item.status}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )

                if (item.status == "NEW") {
                    HustleButton(
                        text = "In Review",
                        onClick = onMarkInReview,
                        icon = Icons.Default.HourglassTop,
                        variant = HustleButtonVariant.Outlined,
                    )
                }

                if (item.status != "RESOLVED") {
                    HustleButton(
                        text = "Resolve",
                        onClick = onOpenResolveDialog,
                        icon = Icons.Default.CheckCircle,
                        variant = HustleButtonVariant.Primary,
                    )
                }
            }
        }
    }
}

