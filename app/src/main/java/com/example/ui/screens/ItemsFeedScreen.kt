package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CampusDefaults
import com.example.data.model.CampusItem
import com.example.data.model.ItemStatus
import com.example.data.model.ItemType
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.ui.components.AvatarCircle
import com.example.ui.components.CampusPostMedia
import com.example.ui.components.SponsoredNativeFeedAd
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.FoundBadgeGreen
import com.example.ui.theme.LostBadgeRed
import com.example.ui.theme.StoryRingGradient

@Composable
fun ItemsFeedScreen(
    currentUserId: String,
    myProfileState: UiState<PublicProfile?>,
    itemsState: UiState<List<CampusItem>>,
    showResolvedInFeed: Boolean,
    onSelectItem: (CampusItem) -> Unit,
    onOpenReportSheet: (String) -> Unit,
    onChatWithPoster: (CampusItem) -> Unit,
    onOpenExplore: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenProfile: () -> Unit
) {
    var selectedTypeFilter by remember { mutableStateOf("ALL") } // ALL, LOST, FOUND
    var selectedCategory by remember { mutableStateOf("All") }

    val myProfile = (myProfileState as? UiState.Success)?.data
    val allItems = (itemsState as? UiState.Success)?.data.orEmpty()
    val visibleBase = remember(allItems, showResolvedInFeed) {
        if (showResolvedInFeed) allItems else allItems.filter { it.status == "OPEN" }
    }
    val lostCount = visibleBase.count { it.type == "LOST" }
    val foundCount = visibleBase.count { it.type == "FOUND" }

    val filteredItems = remember(visibleBase, selectedTypeFilter, selectedCategory) {
        visibleBase.filter { item ->
            (selectedTypeFilter == "ALL" || item.type == selectedTypeFilter) &&
                (selectedCategory == "All" || item.category == selectedCategory)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Instagram-style Top App Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(StoryRingGradient)
                    )
                    Text(
                        text = "CampusFind",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onOpenReportSheet("LOST") },
                        modifier = Modifier.testTag("add_item_feed_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddBox,
                            contentDescription = "New drop",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onOpenMessages,
                        modifier = Modifier.testTag("top_dm_shortcut")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Direct messages",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Horizontal Stories Bar (Your AI Streak + Recent Campus Drops)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clickable { onOpenProfile() }
                            .testTag("story_my_streak")
                    ) {
                        Box {
                            AvatarCircle(
                                avatarBase64 = myProfile?.avatarBase64,
                                displayName = myProfile?.displayName ?: "You",
                                size = 62.dp,
                                showStoryRing = true
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(22.dp)
                                    .align(Alignment.BottomEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "AI Streak",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                items(visibleBase.take(8), key = { "story_${it.id}" }) { storyItem ->
                    val label = storyItem.authorUsername.ifBlank { storyItem.authorName.substringBefore(" ") }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clickable { onSelectItem(storyItem) }
                    ) {
                        AvatarCircle(
                            avatarBase64 = null,
                            displayName = storyItem.authorName,
                            size = 62.dp,
                            showStoryRing = storyItem.status == "OPEN"
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "@$label",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Segmented Lost / Found Pills + Category Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTypeFilter == "ALL",
                        onClick = { selectedTypeFilter = "ALL" },
                        label = { Text("For You (${visibleBase.size})") },
                        modifier = Modifier.testTag("tab_all_items")
                    )
                    FilterChip(
                        selected = selectedTypeFilter == "LOST",
                        onClick = { selectedTypeFilter = "LOST" },
                        label = { Text("Lost ($lostCount)") },
                        modifier = Modifier.testTag("tab_lost_items"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LostBadgeRed.copy(alpha = 0.16f),
                            selectedLabelColor = LostBadgeRed
                        )
                    )
                    FilterChip(
                        selected = selectedTypeFilter == "FOUND",
                        onClick = { selectedTypeFilter = "FOUND" },
                        label = { Text("Found ($foundCount)") },
                        modifier = Modifier.testTag("tab_found_items"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FoundBadgeGreen.copy(alpha = 0.16f),
                            selectedLabelColor = FoundBadgeGreen
                        )
                    )
                    CampusDefaults.categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) "All" else cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        }

        when (itemsState) {
            UiState.Loading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = itemsState.message,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (filteredItems.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_items),
                                contentDescription = "No drops yet",
                                modifier = Modifier
                                    .fillMaxWidth(0.8f)
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(20.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                text = "Feed is quiet right now",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Drop a lost or found item photo or find friends by @username in Explore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onOpenReportSheet("LOST") },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Post Drop")
                                }
                                Button(
                                    onClick = onOpenExplore,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Explore @users")
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(filteredItems, key = { _, item -> item.id }) { index, item ->
                        InstagramFeedPostCard(
                            item = item,
                            isMine = item.userId == currentUserId,
                            onSelectItem = { onSelectItem(item) },
                            onChatWithPoster = { onChatWithPoster(item) }
                        )
                        if ((index + 1) % 3 == 0 || (filteredItems.size in 1..2 && index == filteredItems.lastIndex)) {
                            SponsoredNativeFeedAd()
                        }
                    }
                }
            }
            UiState.Idle -> {}
        }
    }
}

@Composable
private fun InstagramFeedPostCard(
    item: CampusItem,
    isMine: Boolean,
    onSelectItem: () -> Unit,
    onChatWithPoster: () -> Unit
) {
    val handle = if (item.authorUsername.isNotBlank()) "@${item.authorUsername}" else item.authorStudentId
    val itemType = ItemType.fromRaw(item.type)
    val itemStatus = ItemStatus.fromRaw(item.status)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectItem() }
            .padding(vertical = 4.dp)
            .testTag("campus_item_card_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Post Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                AvatarCircle(
                    avatarBase64 = null,
                    displayName = item.authorName,
                    size = 38.dp,
                    showStoryRing = itemStatus == ItemStatus.OPEN
                )
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = handle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified campus student",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "${item.locationName} · ${item.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onSelectItem) {
                Icon(Icons.Filled.MoreHoriz, contentDescription = "Post options")
            }
        }

        // Edge-to-Edge Photo / Editorial Card
        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
            CampusPostMedia(item = item, height = 270.dp)
        }

        // Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isMine) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clickable { onChatWithPoster() }
                            .testTag("dm_from_card_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (itemType == ItemType.LOST) "I Found This" else "Claim / DM",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.clickable { onSelectItem() }
                    ) {
                        Text(
                            text = "Manage Your Drop",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Text(
                text = formatTimestamp(item.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Caption Block
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append("$handle ")
                }
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(item.title)
                }
                if (item.description.isNotBlank()) {
                    append(" — ${item.description}")
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
}
