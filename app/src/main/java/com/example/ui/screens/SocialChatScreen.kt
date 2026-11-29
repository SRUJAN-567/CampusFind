package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.Friendship
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.ui.components.AvatarCircle
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.FoundBadgeGreen

@Composable
fun SocialChatScreen(
    currentUserId: String,
    myProfileState: UiState<PublicProfile?>,
    chatsState: UiState<List<ChatThread>>,
    friendshipsState: UiState<List<Friendship>>,
    activeChatThread: ChatThread?,
    activeMessagesState: UiState<List<ChatMessage>>,
    onOpenChat: (ChatThread?) -> Unit,
    onSendMessage: (String, () -> Unit) -> Unit,
    onSendFriendRequest: (String, () -> Unit) -> Unit,
    onAcceptFriendRequest: (Friendship) -> Unit,
    onDeclineOrRemoveFriend: (Friendship) -> Unit,
    onStartChatWithFriend: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    if (activeChatThread != null) {
        BackHandler { onOpenChat(null) }
        ChatDetailView(
            currentUserId = currentUserId,
            thread = activeChatThread,
            messagesState = activeMessagesState,
            onBack = { onOpenChat(null) },
            onSend = onSendMessage
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = DMs, 1 = Squad & @handles
    val myProfile = (myProfileState as? UiState.Success)?.data
    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val pendingIncomingCount = friendships.count { it.status == "PENDING" && it.recipientId == currentUserId }
    val acceptedFriends = friendships.filter { it.status == "ACCEPTED" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (myProfile?.username?.isNotBlank() == true) "@${myProfile.username}" else "Direct Messages",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Quick-DM Friends Carousel (Instagram DM Notes-style row)
        if (acceptedFriends.isNotEmpty() && selectedTab == 0) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(acceptedFriends, key = { "quick_${it.id}" }) { friend ->
                    val isReq = friend.requesterId == currentUserId
                    val friendUid = if (isReq) friend.recipientId else friend.requesterId
                    val friendName = if (isReq) friend.recipientName else friend.requesterName
                    val friendHandle = if (isReq) friend.recipientUsername else friend.requesterUsername
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(66.dp)
                            .clickable { onStartChatWithFriend(friendUid, friendName) }
                    ) {
                        AvatarCircle(null, friendName, 56.dp, showStoryRing = true)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = friendHandle.ifBlank { friendName.substringBefore(" ") },
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("tab_messages"),
                text = { Text("DMs") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("tab_friends"),
                text = {
                    Text(
                        if (pendingIncomingCount > 0) "Friends ($pendingIncomingCount)" else "Add @username"
                    )
                }
            )
        }

        if (selectedTab == 0) {
            ChatsListTab(
                currentUserId = currentUserId,
                chatsState = chatsState,
                onOpenChat = onOpenChat
            )
        } else {
            FriendsDirectoryTab(
                currentUserId = currentUserId,
                myProfile = myProfile,
                friendshipsState = friendshipsState,
                onSendFriendRequest = onSendFriendRequest,
                onAcceptFriendRequest = onAcceptFriendRequest,
                onDeclineOrRemoveFriend = onDeclineOrRemoveFriend,
                onStartChatWithFriend = onStartChatWithFriend,
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun ChatsListTab(
    currentUserId: String,
    chatsState: UiState<List<ChatThread>>,
    onOpenChat: (ChatThread) -> Unit
) {
    when (chatsState) {
        UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(chatsState.message, modifier = Modifier.padding(16.dp))
        }
        is UiState.Success -> {
            if (chatsState.data.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("No DMs yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap any Lost/Found drop or search a @username to slide into secure campus DMs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(chatsState.data, key = { it.id }) { thread ->
                        val peerName = if (thread.userAId == currentUserId) thread.userBName else thread.userAName
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenChat(thread) }
                                .testTag("chat_thread_${thread.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AvatarCircle(avatarBase64 = null, displayName = peerName, size = 48.dp, showStoryRing = true)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = peerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatTimestamp(thread.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!thread.relatedItemTitle.isNullOrBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "Re: ${thread.relatedItemTitle}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = thread.lastMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        UiState.Idle -> {}
    }
}

@Composable
private fun FriendsDirectoryTab(
    currentUserId: String,
    myProfile: PublicProfile?,
    friendshipsState: UiState<List<Friendship>>,
    onSendFriendRequest: (String, () -> Unit) -> Unit,
    onAcceptFriendRequest: (Friendship) -> Unit,
    onDeclineOrRemoveFriend: (Friendship) -> Unit,
    onStartChatWithFriend: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var targetHandle by remember { mutableStateOf("") }

    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val incomingRequests = friendships.filter { it.status == "PENDING" && it.recipientId == currentUserId }
    val outgoingRequests = friendships.filter { it.status == "PENDING" && it.requesterId == currentUserId }
    val acceptedFriends = friendships.filter { it.status == "ACCEPTED" }
    val myHandle = if (!myProfile?.username.isNullOrBlank()) "@${myProfile?.username}" else (myProfile?.studentId ?: "Loading...")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Your @username Share Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AlternateEmail,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                        Column {
                            Text(
                                text = "YOUR CAMPUS HANDLE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                            )
                            Text(
                                text = myHandle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            if (!myProfile?.studentId.isNullOrBlank()) {
                                Text(
                                    text = "ID: ${myProfile?.studentId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(myHandle))
                            onShowMessage("Copied $myHandle")
                        },
                        modifier = Modifier.testTag("copy_student_id_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy username",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Add Friend by @username
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Add Friend by @username", style = MaterialTheme.typography.titleMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = targetHandle,
                            onValueChange = { targetHandle = it },
                            placeholder = { Text("@alex_cs or CF-7K9P2A") },
                            label = { Text("Student @username") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("friend_id_input")
                        )
                        Button(
                            onClick = {
                                onSendFriendRequest(targetHandle) {
                                    targetHandle = ""
                                }
                            },
                            enabled = targetHandle.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("send_friend_request_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add")
                        }
                    }
                }
            }
        }

        if (incomingRequests.isNotEmpty()) {
            item {
                Text("Incoming Requests (${incomingRequests.size})", style = MaterialTheme.typography.titleSmall)
            }
            items(incomingRequests, key = { it.id }) { req ->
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
                            Text(
                                text = handle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                        IconButton(onClick = { onDeclineOrRemoveFriend(req) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Decline")
                        }
                    }
                }
            }
        }

        if (outgoingRequests.isNotEmpty()) {
            item {
                Text("Pending Sent (${outgoingRequests.size})", style = MaterialTheme.typography.titleSmall)
            }
            items(outgoingRequests, key = { it.id }) { req ->
                val handle = if (req.recipientUsername.isNotBlank()) "@${req.recipientUsername}" else req.recipientStudentId
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(req.recipientName, style = MaterialTheme.typography.titleSmall)
                            Text("$handle · Pending", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { onDeclineOrRemoveFriend(req) }) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        item {
            Text("Campus Squad (${acceptedFriends.size})", style = MaterialTheme.typography.titleSmall)
        }

        if (acceptedFriends.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Share your handle ($myHandle) with friends so they can find you, cheer your streaks, and DM directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(acceptedFriends, key = { it.id }) { friend ->
                val isRequester = friend.requesterId == currentUserId
                val friendUid = if (isRequester) friend.recipientId else friend.requesterId
                val friendName = if (isRequester) friend.recipientName else friend.requesterName
                val friendHandle = if (isRequester) {
                    friend.recipientUsername.ifBlank { friend.recipientStudentId }
                } else {
                    friend.requesterUsername.ifBlank { friend.requesterStudentId }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AvatarCircle(null, friendName, 44.dp, showStoryRing = true)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friendName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "@$friendHandle · Friends",
                                style = MaterialTheme.typography.labelSmall,
                                color = FoundBadgeGreen
                            )
                        }
                        Button(
                            onClick = { onStartChatWithFriend(friendUid, friendName) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("DM")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatDetailView(
    currentUserId: String,
    thread: ChatThread,
    messagesState: UiState<List<ChatMessage>>,
    onBack: () -> Unit,
    onSend: (String, () -> Unit) -> Unit
) {
    val peerName = if (thread.userAId == currentUserId) thread.userBName else thread.userAName
    var draft by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to DMs")
                }
                AvatarCircle(null, peerName, 40.dp, showStoryRing = true)
                Column(modifier = Modifier.weight(1f)) {
                    Text(peerName, style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = FoundBadgeGreen,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (!thread.relatedItemTitle.isNullOrBlank()) {
                                "Encrypted · Re: ${thread.relatedItemTitle}"
                            } else {
                                "Encrypted in transit · Campus DM"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Text(
                    text = messagesState.message,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.tertiary
                )
                is UiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(messagesState.data, key = { it.id }) { msg ->
                            val isMine = msg.senderId == currentUserId
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (isMine) 18.dp else 4.dp,
                                        bottomEnd = if (isMine) 4.dp else 18.dp
                                    ),
                                    color = if (isMine) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.widthIn(max = 280.dp)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isMine) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = formatTimestamp(msg.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isMine) {
                                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                UiState.Idle -> {}
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1000) draft = it },
                    placeholder = { Text("Message...") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                IconButton(
                    onClick = {
                        val toSend = draft.trim()
                        if (toSend.isNotEmpty()) {
                            onSend(toSend) { draft = "" }
                        }
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_message_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
