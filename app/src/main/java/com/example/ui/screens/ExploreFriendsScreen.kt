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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CampusDefaults
import com.example.data.model.CampusItem
import com.example.data.model.Friendship
import com.example.data.model.ItemType
import com.example.data.model.UiState
import com.example.data.model.UsernameLookup
import com.example.ui.components.AvatarCircle
import com.example.ui.components.categoryIcon
import com.example.ui.theme.FoundBadgeGreen
import com.example.ui.theme.LostBadgeRed
import com.example.util.ImageUtils

@Composable
fun ExploreFriendsScreen(
    currentUserId: String,
    itemsState: UiState<List<CampusItem>>,
    friendshipsState: UiState<List<Friendship>>,
    userSearchState: UiState<UsernameLookup?>,
    onSearchUsername: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSendFriendRequest: (String, () -> Unit) -> Unit,
    onAcceptFriendRequest: (Friendship) -> Unit,
    onDeclineFriendRequest: (Friendship) -> Unit,
    onStartChat: (String, String) -> Unit,
    onSelectItem: (CampusItem) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val incomingRequests = friendships.filter { it.status == "PENDING" && it.recipientId == currentUserId }
    val allItems = (itemsState as? UiState.Success)?.data.orEmpty()

    val gridItems = remember(allItems, selectedCategory, searchQuery) {
        val q = searchQuery.trim().removePrefix("@").lowercase()
        allItems.filter { item ->
            (selectedCategory == "All" || item.category == selectedCategory) &&
                (q.isEmpty() ||
                    item.title.lowercase().contains(q) ||
                    item.locationName.lowercase().contains(q) ||
                    item.authorUsername.lowercase().contains(q) ||
                    item.authorName.lowercase().contains(q))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Explore & Find Friends",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Look up any classmate by @username or browse campus drops",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // @username Search Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        if (it.isBlank()) onClearSearch()
                    },
                    placeholder = { Text("@username or item keyword...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = {
                                searchQuery = ""
                                onClearSearch()
                            }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("explore_username_search_input")
                )
                Button(
                    onClick = { onSearchUsername(searchQuery) },
                    enabled = searchQuery.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("find_username_button")
                ) {
                    Text("Find")
                }
            }
        }

        // Live @username lookup result card
        when (userSearchState) {
            UiState.Loading -> item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                }
            }
            is UiState.Error -> item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = userSearchState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            is UiState.Success -> {
                val foundUser = userSearchState.data
                if (foundUser != null) {
                    item {
                        val existingConn = friendships.firstOrNull {
                            it.requesterId == foundUser.userId || it.recipientId == foundUser.userId
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("found_user_card_${foundUser.username}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AvatarCircle(
                                    avatarBase64 = foundUser.avatarBase64,
                                    displayName = foundUser.displayName,
                                    size = 52.dp,
                                    showStoryRing = true
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "@${foundUser.username.ifBlank { foundUser.studentId }}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (foundUser.campusVerified) {
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Filled.Verified,
                                                contentDescription = "Verified campus student",
                                                tint = FoundBadgeGreen,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = foundUser.displayName,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (foundUser.department.isNotBlank()) {
                                        Text(
                                            text = foundUser.department,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (foundUser.userId == currentUserId) {
                                    Text(
                                        text = "You",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else if (existingConn?.status == "ACCEPTED") {
                                    Button(
                                        onClick = { onStartChat(foundUser.userId, foundUser.displayName) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("DM")
                                    }
                                } else if (existingConn?.status == "PENDING") {
                                    Text(
                                        text = "Pending",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Button(
                                        onClick = {
                                            val handle = foundUser.username.ifBlank { foundUser.studentId }
                                            onSendFriendRequest(handle) {}
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("send_friend_request_button")
                                    ) {
                                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            UiState.Idle -> {}
        }

        // Incoming Friend Requests
        if (incomingRequests.isNotEmpty()) {
            item {
                Text(
                    text = "Friend Requests (${incomingRequests.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(incomingRequests, key = { "req_${it.id}" }) { req ->
                val handle = if (req.requesterUsername.isNotBlank()) "@${req.requesterUsername}" else req.requesterStudentId
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AvatarCircle(null, req.requesterName, 44.dp, showStoryRing = true)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.requesterName, style = MaterialTheme.typography.titleSmall)
                            Text(handle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { onAcceptFriendRequest(req) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("accept_friend_${req.id}")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Accept")
                        }
                        IconButton(onClick = { onDeclineFriendRequest(req) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Decline request")
                        }
                    }
                }
            }
        }

        // Category Filter Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("All") + CampusDefaults.categories).forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        // 2-Column Instagram Explore Grid
        if (gridItems.isEmpty()) {
            item {
                Text(
                    text = "No matching campus drops yet. Try searching a @username above to add friends!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
        } else {
            val rows = gridItems.chunked(2)
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { item ->
                        ExploreGridTile(
                            item = item,
                            onClick = { onSelectItem(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreGridTile(
    item: CampusItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(item.photoBase64) { ImageUtils.decodeBase64ToImageBitmap(item.photoBase64) }
    val itemType = ItemType.fromRaw(item.type)
    val accent = if (itemType == ItemType.LOST) LostBadgeRed else FoundBadgeGreen

    Box(
        modifier = modifier
            .aspectRatio(0.92f)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (itemType == ItemType.LOST) {
                        listOf(Color(0xFF3A1630), Color(0xFF6B183B))
                    } else {
                        listOf(Color(0xFF0B3A2E), Color(0xFF136F58))
                    }
                )
            )
            .clickable { onClick() }
            .testTag("explore_tile_${item.id}")
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
        } else {
            Icon(
                imageVector = categoryIcon(item.category),
                contentDescription = item.category,
                tint = Color.White.copy(alpha = 0.28f),
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.Center)
            )
        }

        Surface(
            color = accent,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Text(
                text = itemType.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.locationName,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
