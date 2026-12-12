package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FavouritePlace
import com.example.model.PlaceReview
import com.example.model.StudyPlace
import com.example.model.ValidationRules
import com.example.ui.components.AmenityBadgesRow
import com.example.ui.components.formatDistanceLabel
import com.example.ui.theme.ChivoMonoFontFamily
import com.example.ui.theme.LocalExtendedColors
import java.util.Locale

@Composable
fun PlaceDetailsFavouritesScreen(
    isDetailsMode: Boolean,
    onModeChange: (Boolean) -> Unit,
    selectedPlace: StudyPlace,
    distanceKm: Double,
    favourites: List<FavouritePlace>,
    reviews: List<PlaceReview>,
    syncErrorMessage: String?,
    userEmail: String,
    currentUserId: String,
    activeStudySpotId: String,
    resolveFavouritePlace: (FavouritePlace) -> StudyPlace,
    computeLiveDistance: (StudyPlace) -> Double,
    onBackToPlaces: () -> Unit,
    onSelectPlaceFromFavs: (StudyPlace, Double) -> Unit,
    onToggleFavourite: (StudyPlace, Double) -> Unit,
    onSubmitReview: (String, Int, String, () -> Unit, (String) -> Unit) -> Unit,
    onDeleteReview: (String, String) -> Unit,
    onSetActiveStudySpot: (StudyPlace) -> Unit,
    onOpenReviewManagement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler {
        onBackToPlaces()
    }

    var selectedStars by remember { mutableIntStateOf(4) }
    var reviewText by remember { mutableStateOf("") }
    var reviewError by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    val isSaved = favourites.any { it.placeId == selectedPlace.id }
    val isActiveTimerSpot = activeStudySpotId == selectedPlace.id

    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth >= 720.dp
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top Contextual Bar + Segmented Switcher
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        IconButton(
                            onClick = onBackToPlaces,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("back_to_places_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Nearby Study Places",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Text(
                        text = "Spot Details & Saved",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )

                    Surface(
                        shape = CircleShape,
                        color = if (isSaved) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        IconButton(
                            onClick = { onToggleFavourite(selectedPlace, distanceKm) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bookmark_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isSaved) "Remove from Favourites" else "Save to Favourites",
                                tint = if (isSaved) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }

                // Segmented Switcher
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SegmentedTabButton(
                            label = "Details & Reviews",
                            selected = isDetailsMode,
                            onClick = { onModeChange(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_details_reviews"),
                        )
                        SegmentedTabButton(
                            label = "My Favourites (${favourites.size})",
                            selected = !isDetailsMode,
                            onClick = { onModeChange(false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_my_favourites"),
                        )
                    }
                }
            }

            if (!syncErrorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = syncErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            if (isDetailsMode) {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1.25f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            PlaceSummaryCard(
                                place = selectedPlace,
                                distanceKm = distanceKm,
                                reviewCountExtra = reviews.size,
                                isSaved = isSaved,
                                isActiveTimerSpot = isActiveTimerSpot,
                                onToggleFavourite = { onToggleFavourite(selectedPlace, distanceKm) },
                                onSetActiveStudySpot = { onSetActiveStudySpot(selectedPlace) },
                            )
                            ReviewFormCard(
                                selectedStars = selectedStars,
                                reviewText = reviewText,
                                reviewError = reviewError,
                                submitting = submitting,
                                onStarsChange = { selectedStars = it },
                                onTextChange = { text ->
                                    val clamped = text.take(ValidationRules.MAX_REVIEW_LEN)
                                    reviewText = clamped
                                    if (reviewError != null && clamped.trim().length >= ValidationRules.MIN_REVIEW_LEN) {
                                        reviewError = null
                                    }
                                },
                                onSubmit = {
                                    val trimmed = reviewText.trim()
                                    if (trimmed.length < ValidationRules.MIN_REVIEW_LEN) {
                                        reviewError = "Please write at least ${ValidationRules.MIN_REVIEW_LEN} characters before posting."
                                    } else {
                                        reviewError = null
                                        submitting = true
                                        onSubmitReview(
                                            selectedPlace.id,
                                            selectedStars,
                                            trimmed,
                                            {
                                                submitting = false
                                                reviewText = ""
                                            },
                                            { err ->
                                                submitting = false
                                                reviewError = err
                                            },
                                        )
                                    }
                                },
                            )
                        }

                        ReviewsListColumn(
                            placeName = selectedPlace.name,
                            reviews = reviews,
                            currentUserId = currentUserId,
                            onDeleteReview = { revId -> onDeleteReview(selectedPlace.id, revId) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    PlaceSummaryCard(
                        place = selectedPlace,
                        distanceKm = distanceKm,
                        reviewCountExtra = reviews.size,
                        isSaved = isSaved,
                        isActiveTimerSpot = isActiveTimerSpot,
                        onToggleFavourite = { onToggleFavourite(selectedPlace, distanceKm) },
                        onSetActiveStudySpot = { onSetActiveStudySpot(selectedPlace) },
                    )
                    ReviewFormCard(
                        selectedStars = selectedStars,
                        reviewText = reviewText,
                        reviewError = reviewError,
                        submitting = submitting,
                        onStarsChange = { selectedStars = it },
                        onTextChange = { text ->
                            val clamped = text.take(ValidationRules.MAX_REVIEW_LEN)
                            reviewText = clamped
                            if (reviewError != null && clamped.trim().length >= ValidationRules.MIN_REVIEW_LEN) {
                                reviewError = null
                            }
                        },
                        onSubmit = {
                            val trimmed = reviewText.trim()
                            if (trimmed.length < ValidationRules.MIN_REVIEW_LEN) {
                                reviewError = "Please write at least ${ValidationRules.MIN_REVIEW_LEN} characters before posting."
                            } else {
                                reviewError = null
                                submitting = true
                                onSubmitReview(
                                    selectedPlace.id,
                                    selectedStars,
                                    trimmed,
                                    {
                                        submitting = false
                                        reviewText = ""
                                    },
                                    { err ->
                                        submitting = false
                                        reviewError = err
                                    },
                                )
                            }
                        },
                    )
                    ReviewsListColumn(
                        placeName = selectedPlace.name,
                        reviews = reviews,
                        currentUserId = currentUserId,
                        onDeleteReview = { revId -> onDeleteReview(selectedPlace.id, revId) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                // My Favourites View
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Synced to $userEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${favourites.size} Saved Spots",
                            fontFamily = ChivoMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenReviewManagement,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("manage_reviews_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RateReview,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("My Reviews", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (favourites.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = "No Saved Study Spots Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Bookmark libraries and quiet cafés from Study Spots to access them quickly.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = onBackToPlaces,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Explore Abbottabad Spots", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        favourites.forEach { fav ->
                            val matchedPlace = resolveFavouritePlace(fav)
                            val liveDistance = computeLiveDistance(matchedPlace)
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column {
                                    Image(
                                        painter = painterResource(matchedPlace.imageRes),
                                        contentDescription = fav.placeName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp),
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = fav.placeName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = String.format(
                                                    Locale.US,
                                                    "%s · %.1f ★ · %s",
                                                    formatDistanceLabel(liveDistance),
                                                    fav.rating,
                                                    fav.highlight,
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        OutlinedButton(
                                            onClick = { onSelectPlaceFromFavs(matchedPlace, liveDistance) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("Open", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaceSummaryCard(
    place: StudyPlace,
    distanceKm: Double,
    reviewCountExtra: Int,
    isSaved: Boolean,
    isActiveTimerSpot: Boolean,
    onToggleFavourite: () -> Unit,
    onSetActiveStudySpot: () -> Unit,
) {
    val extendedColors = LocalExtendedColors.current

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            Image(
                painter = painterResource(place.imageRes),
                contentDescription = "${place.name} study spot photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${place.categoryLabel} · ${place.address}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatDistanceLabel(distanceKm),
                        fontFamily = ChivoMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (place.isOpenNow) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                ) {
                    Text(
                        text = if (place.isOpenNow) "Open Now · ${place.openUntil}" else "Currently Closed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (place.isOpenNow) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                AmenityBadgesRow(place = place)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = extendedColors.amber,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (place.rating > 0.0) String.format(Locale.US, "%.1f", place.rating) else "—",
                        fontFamily = ChivoMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (reviewCountExtra == 0) {
                            "(No student reviews yet)"
                        } else {
                            "($reviewCountExtra student review${if (reviewCountExtra == 1) "" else "s"})"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onToggleFavourite,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isSaved) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.BookmarkAdded else Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSaved) "Saved" else "Save", style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = onSetActiveStudySpot,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("study_here_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isActiveTimerSpot) "Focus Here (Active)" else "Start Focus Session Here",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewFormCard(
    selectedStars: Int,
    reviewText: String,
    reviewError: String?,
    submitting: Boolean,
    onStarsChange: (Int) -> Unit,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val extendedColors = LocalExtendedColors.current

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Rate & Review This Spot",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (1..5).forEach { star ->
                    val filled = star <= selectedStars
                    IconButton(
                        onClick = { onStarsChange(star) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = "$star star${if (star > 1) "s" else ""}",
                            tint = if (filled) extendedColors.amber else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = reviewText,
                onValueChange = onTextChange,
                label = { Text("Your Review (Required)") },
                placeholder = {
                    Text("Share Wi-Fi speed, outlet availability, and noise level...")
                },
                minLines = 3,
                maxLines = 5,
                isError = reviewError != null,
                supportingText = reviewError?.let { err ->
                    { Text(err, color = MaterialTheme.colorScheme.error) }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("review_text_input"),
            )

            Button(
                onClick = onSubmit,
                enabled = !submitting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("post_review_button"),
            ) {
                Text(
                    text = if (submitting) "Posting..." else "Post Review",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ReviewsListColumn(
    placeName: String,
    reviews: List<PlaceReview>,
    currentUserId: String,
    onDeleteReview: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extendedColors = LocalExtendedColors.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Student Reviews",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (reviews.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = "No student reviews yet for $placeName. Be the first to review!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            reviews.forEach { rev ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rev.authorName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1f ★", rev.rating),
                                    fontFamily = ChivoMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extendedColors.amber,
                                )
                                if (rev.authorUid == currentUserId) {
                                    IconButton(
                                        onClick = { onDeleteReview(rev.id) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete your review",
                                            tint = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = rev.comment,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
