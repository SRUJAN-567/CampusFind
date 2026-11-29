package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AchievementComment
import com.example.data.model.AchievementLike
import com.example.data.model.AchievementPost
import com.example.data.model.CampusDefaults
import com.example.data.model.CampusItem
import com.example.data.model.DailyMilestone
import com.example.data.model.ItemType
import com.example.data.model.MilestoneChallenge
import com.example.data.model.PrivateContactInfo
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.remote.CampusAdsManager
import com.example.data.remote.MilestoneVerificationResult
import com.example.data.repository.CampusFindRepository
import com.example.ui.components.AvatarCircle
import com.example.ui.components.InteractiveActivityChart
import com.example.ui.components.RewardedKarmaCard
import com.example.ui.components.buildLast7DaysChartData
import com.example.ui.components.categoryIcon
import com.example.ui.components.findActivity
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AmberGold
import com.example.ui.theme.FoundBadgeGreen
import com.example.ui.theme.LostBadgeRed
import com.example.ui.theme.StoryRingGradient
import com.example.util.ImageUtils
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProfileAchievementsScreen(
    currentUserId: String,
    todayDateKey: String,
    myProfileState: UiState<PublicProfile?>,
    privateInfoState: UiState<PrivateContactInfo?>,
    campusItemsState: UiState<List<CampusItem>>,
    milestonesState: UiState<List<DailyMilestone>>,
    achievementsState: UiState<List<AchievementPost>>,
    activeCommentsState: UiState<List<AchievementComment>>,
    activeLikesState: UiState<List<AchievementLike>>,
    milestoneVerifyState: UiState<MilestoneVerificationResult?>,
    isBusy: Boolean,
    onUpdateProfile: (
        username: String,
        displayName: String,
        department: String,
        gradYear: String,
        bio: String,
        avatarBase64: String?,
        universityEmail: String,
        mobileNumber: String,
        emergencyNote: String,
        onDone: () -> Unit
    ) -> Unit,
    onVerifyMilestoneWithPhoto: (MilestoneChallenge, Bitmap) -> Unit,
    onResetMilestoneVerify: () -> Unit,
    onPostAchievement: (String, String, String, () -> Unit) -> Unit,
    onToggleLike: (AchievementPost) -> Unit,
    onOpenComments: (String?) -> Unit,
    onAddComment: (AchievementPost, String, () -> Unit) -> Unit,
    onSelectItem: (CampusItem) -> Unit,
    onOpenSettings: () -> Unit,
    onClaimAdRewardBonus: (Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isRewardedAdReady by CampusAdsManager.isRewardedReady.collectAsStateWithLifecycle()
    var showEditProfile by remember { mutableStateOf(false) }
    var showPostAchievement by remember { mutableStateOf(false) }
    var commentTargetPost by remember { mutableStateOf<AchievementPost?>(null) }
    var activeChallengeForVerify by remember { mutableStateOf<MilestoneChallenge?>(null) }
    var profileBodyTab by remember { mutableIntStateOf(0) } // 0 = My Drops Grid, 1 = Achievements

    val profile = (myProfileState as? UiState.Success)?.data
    val privateInfo = (privateInfoState as? UiState.Success)?.data
    val milestones = (milestonesState as? UiState.Success)?.data.orEmpty()
    val todayMilestone = milestones.firstOrNull { it.dateKey == todayDateKey }
    val completedToday = todayMilestone?.completedTasks.orEmpty()
    val allItems = (campusItemsState as? UiState.Success)?.data.orEmpty()
    val myItems = allItems.filter { it.userId == currentUserId }

    val handle = if (!profile?.username.isNullOrBlank()) "@${profile?.username}" else (profile?.studentId ?: "@campus")

    val chartData = remember(milestones, myItems) {
        val ptsMap = milestones.associate { it.dateKey to it.pointsEarned.toInt() }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val itemCountMap = myItems
            .mapNotNull { it.createdAt?.toDate()?.let(fmt::format) }
            .groupingBy { it }
            .eachCount()
        buildLast7DaysChartData(ptsMap, itemCountMap)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Instagram Profile Top Bar (@username + Settings Gear)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = handle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (profile?.campusVerified == true) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified campus student",
                            tint = FoundBadgeGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = "Open settings")
                }
            }
        }

        // Instagram Profile Header (Avatar + Stats + Bio + Action Buttons)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(modifier = Modifier.clickable { showEditProfile = true }) {
                        AvatarCircle(
                            avatarBase64 = profile?.avatarBase64,
                            displayName = profile?.displayName ?: "Student",
                            size = 84.dp,
                            showStoryRing = true
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IgStatCounter(value = myItems.size.toString(), label = "Drops")
                        IgStatCounter(value = (profile?.friendUids?.size ?: 0).toString(), label = "Friends")
                        IgStatCounter(value = "${profile?.streakDays ?: 1L}d", label = "Streak")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = profile?.displayName ?: "Campus Student",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${profile?.department ?: "University"} · ${profile?.gradYear ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    if (!profile?.bio.isNullOrBlank()) {
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showEditProfile = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("edit_profile_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Edit Profile")
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(handle))
                            onShowMessage("Copied $handle")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("share_username_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Handle")
                    }
                }
            }
        }

        // AI Vision Verified Daily Milestones Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(StoryRingGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column {
                                Text("AI Vision Milestones", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Verified live via Gemini Camera AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            color = FoundBadgeGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${completedToday.size}/${CampusDefaults.milestoneChallenges.size} · ${todayMilestone?.pointsEarned ?: 0} pts",
                                style = MaterialTheme.typography.labelSmall,
                                color = FoundBadgeGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val progress = completedToday.size.toFloat() / CampusDefaults.milestoneChallenges.size.toFloat()
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = FoundBadgeGreen,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    CampusDefaults.milestoneChallenges.forEach { challenge ->
                        val isDone = challenge.key in completedToday
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDone) {
                                FoundBadgeGreen.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("milestone_task_${challenge.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.CameraAlt,
                                    contentDescription = if (isDone) "AI Verified" else "Needs AI verification",
                                    tint = if (isDone) FoundBadgeGreen else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = challenge.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = challenge.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isDone) {
                                    Text(
                                        text = "AI Verified",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FoundBadgeGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Button(
                                        onClick = {
                                            onResetMilestoneVerify()
                                            activeChallengeForVerify = challenge
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("verify_milestone_${challenge.key}")
                                    ) {
                                        Text("Verify", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Rewarded Video Ad Boost Card
        item {
            RewardedKarmaCard(
                isAdReady = isRewardedAdReady,
                onWatchRewardedAd = {
                    val activity = context.findActivity()
                    if (activity == null) {
                        onShowMessage("Unable to launch ad from this context.")
                    } else {
                        CampusAdsManager.showRewardedAd(
                            activity = activity,
                            onRewardEarned = { amount -> onClaimAdRewardBonus(amount) },
                            onUnavailable = { reason -> onShowMessage(reason) }
                        )
                    }
                }
            )
        }

        // Interactive 7-Day Activity Chart
        item {
            InteractiveActivityChart(data = chartData)
        }

        // Instagram Profile Body Tabs (My Drops Grid vs Achievements)
        item {
            TabRow(
                selectedTabIndex = profileBodyTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = profileBodyTab == 0,
                    onClick = { profileBodyTab = 0 },
                    icon = { Icon(Icons.Filled.GridOn, contentDescription = "My drops grid") },
                    text = { Text("My Drops (${myItems.size})") }
                )
                Tab(
                    selected = profileBodyTab == 1,
                    onClick = { profileBodyTab = 1 },
                    icon = { Icon(Icons.Filled.EmojiEvents, contentDescription = "Achievements") },
                    text = { Text("Achievements") }
                )
            }
        }

        if (profileBodyTab == 0) {
            if (myItems.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "You haven't posted any Lost or Found drops yet. Tap + in the bottom bar to share one!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                val rows = myItems.chunked(3)
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowItems.forEach { item ->
                            ProfileGridTile(
                                item = item,
                                onClick = { onSelectItem(item) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Achievements & Cheers", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Celebrate wins with your @username squad",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showPostAchievement = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("post_achievement_button")
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Post")
                    }
                }
            }

            when (achievementsState) {
                UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Text(achievementsState.message, color = MaterialTheme.colorScheme.tertiary)
                }
                is UiState.Success -> {
                    if (achievementsState.data.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Post your first milestone! Friends can like and drop hype comments.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(achievementsState.data, key = { it.id }) { post ->
                            val postHandle = if (post.authorUsername.isNotBlank()) "@${post.authorUsername}" else post.authorStudentId
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AvatarCircle(null, post.authorName, 40.dp, showStoryRing = true)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(post.authorName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "$postHandle · ${formatTimestamp(post.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = AmberGold.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = post.badgeType,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AmberGold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Text(post.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = post.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { onToggleLike(post) },
                                            modifier = Modifier.testTag("like_achievement_${post.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (post.likesCount > 0) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                contentDescription = "Like achievement",
                                                tint = if (post.likesCount > 0) LostBadgeRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("${post.likesCount} Likes")
                                        }

                                        TextButton(
                                            onClick = {
                                                onOpenComments(post.id)
                                                commentTargetPost = post
                                            },
                                            modifier = Modifier.testTag("comment_achievement_${post.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Comment,
                                                contentDescription = "View comments",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("${post.commentsCount} Comments")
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
    }

    activeChallengeForVerify?.let { challenge ->
        AiMilestoneVerifySheet(
            challenge = challenge,
            verifyState = milestoneVerifyState,
            onDismiss = {
                activeChallengeForVerify = null
                onResetMilestoneVerify()
            },
            onShowMessage = onShowMessage,
            onSubmitBitmap = { bmp ->
                onVerifyMilestoneWithPhoto(challenge, bmp)
            }
        )
    }

    if (showEditProfile && profile != null) {
        EditProfileModal(
            profile = profile,
            privateInfo = privateInfo,
            isBusy = isBusy,
            onDismiss = { showEditProfile = false },
            onSave = { username, name, dept, year, bio, avatar, email, mobile, note ->
                onUpdateProfile(username, name, dept, year, bio, avatar, email, mobile, note) {
                    showEditProfile = false
                }
            }
        )
    }

    if (showPostAchievement) {
        PostAchievementModal(
            isBusy = isBusy,
            onDismiss = { showPostAchievement = false },
            onSubmit = { title, desc, badge ->
                onPostAchievement(title, desc, badge) {
                    showPostAchievement = false
                }
            }
        )
    }

    commentTargetPost?.let { post ->
        CommentsSheet(
            post = post,
            commentsState = activeCommentsState,
            likesState = activeLikesState,
            onDismiss = {
                commentTargetPost = null
                onOpenComments(null)
            },
            onSendComment = { text, onSent -> onAddComment(post, text, onSent) }
        )
    }
}

@Composable
private fun IgStatCounter(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileGridTile(
    item: CampusItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(item.photoBase64) { ImageUtils.decodeBase64ToImageBitmap(item.photoBase64) }
    val isLost = ItemType.fromRaw(item.type) == ItemType.LOST

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.linearGradient(
                    colors = if (isLost) {
                        listOf(Color(0xFF471632), Color(0xFF832248))
                    } else {
                        listOf(Color(0xFF0D4435), Color(0xFF167B61))
                    }
                )
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(6.dp)
            ) {
                Icon(
                    imageVector = categoryIcon(item.category),
                    contentDescription = item.category,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiMilestoneVerifySheet(
    challenge: MilestoneChallenge,
    verifyState: UiState<MilestoneVerificationResult?>,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSubmitBitmap: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                val bmp = ImageUtils.uriToBitmapForAi(context, uri)
                if (bmp != null) {
                    onSubmitBitmap(bmp)
                } else {
                    onShowMessage("Could not read captured photo. Please try again.")
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = ImageUtils.createCameraImageUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            onShowMessage("Camera permission is needed to snap live verification photos.")
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageUtils.uriToBitmapForAi(context, uri)
                if (bmp != null) {
                    onSubmitBitmap(bmp)
                } else {
                    onShowMessage("Could not decode selected image.")
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(StoryRingGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(challenge.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "AI Vision Check · +25 pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = challenge.verificationCriteria,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (verifyState) {
                UiState.Loading -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                            Column {
                                Text("Gemini AI Vision is scanning...", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Checking photo authenticity & milestone criteria",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = LostBadgeRed.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = LostBadgeRed)
                            Text(verifyState.message, style = MaterialTheme.typography.bodySmall, color = LostBadgeRed)
                        }
                    }
                }
                is UiState.Success -> {
                    val result = verifyState.data
                    if (result != null) {
                        val passed = result.verified
                        Surface(
                            color = if (passed) FoundBadgeGreen.copy(alpha = 0.14f) else AmberGold.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (passed) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (passed) FoundBadgeGreen else AmberGold
                                    )
                                    Text(
                                        text = if (passed) {
                                            "Verified (${result.confidence}% match)"
                                        } else {
                                            "Not Verified Yet (${result.confidence}%)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (passed) FoundBadgeGreen else AmberGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Detected: ${result.detectedObject}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = result.reason,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                UiState.Idle -> {}
            }

            val isVerifiedDone = (verifyState as? UiState.Success)?.data?.verified == true
            if (isVerifiedDone) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = FoundBadgeGreen),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Awesome · Done")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val hasCam = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCam) {
                                val uri = ImageUtils.createCameraImageUri(context)
                                pendingCameraUri = uri
                                takePictureLauncher.launch(uri)
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = verifyState != UiState.Loading,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("ai_verify_camera_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }

                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = verifyState != UiState.Loading,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("ai_verify_gallery_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileModal(
    profile: PublicProfile,
    privateInfo: PrivateContactInfo?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String?, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var username by remember(profile) { mutableStateOf(profile.username) }
    var displayName by remember(profile) { mutableStateOf(profile.displayName) }
    var department by remember(profile) { mutableStateOf(profile.department) }
    var gradYear by remember(profile) { mutableStateOf(profile.gradYear) }
    var bio by remember(profile) { mutableStateOf(profile.bio) }
    var avatarBase64 by remember(profile) { mutableStateOf(profile.avatarBase64) }
    var universityEmail by remember(privateInfo) { mutableStateOf(privateInfo?.universityEmail.orEmpty()) }
    var mobileNumber by remember(privateInfo) { mutableStateOf(privateInfo?.mobileNumber.orEmpty()) }
    var emergencyNote by remember(privateInfo) { mutableStateOf(privateInfo?.emergencyNote.orEmpty()) }

    val normalizedHandle = remember(username) { CampusFindRepository.normalizeUsername(username) }
    val isHandleValid = remember(normalizedHandle) { CampusFindRepository.USERNAME_REGEX.matches(normalizedHandle) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                avatarBase64 = ImageUtils.uriToCompressedBase64(context, uri)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Edit Profile & @username", style = MaterialTheme.typography.headlineSmall)

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AvatarCircle(avatarBase64, displayName, 64.dp, showStoryRing = true)
                OutlinedButton(
                    onClick = {
                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("change_avatar_button")
                ) {
                    Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Change Profile Pic")
                }
            }

            OutlinedTextField(
                value = username,
                onValueChange = { raw ->
                    val filtered = raw.lowercase(Locale.US).filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
                    if (filtered.length <= 24) username = filtered
                },
                label = { Text("Unique @username") },
                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                supportingText = {
                    Text(
                        if (isHandleValid) "Friends can search @$normalizedHandle"
                        else "Use 3–24 lowercase letters, numbers, or _"
                    )
                },
                isError = username.isNotEmpty() && !isHandleValid,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_username_input")
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 60) displayName = it },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_name_input")
            )
            OutlinedTextField(
                value = department,
                onValueChange = { if (it.length <= 60) department = it },
                label = { Text("Major / Department") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = gradYear,
                onValueChange = { if (it.length <= 20) gradYear = it },
                label = { Text("Class / Graduation Year") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 240) bio = it },
                label = { Text("Bio") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = universityEmail,
                onValueChange = { if (it.length <= 120) universityEmail = it },
                label = { Text("Private University Email (.edu)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mobileNumber,
                onValueChange = { if (it.length <= 30) mobileNumber = it },
                label = { Text("Private Recovery Mobile Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = emergencyNote,
                onValueChange = { if (it.length <= 200) emergencyNote = it },
                label = { Text("Private Return Preference Note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(
                        normalizedHandle,
                        displayName,
                        department,
                        gradYear,
                        bio,
                        avatarBase64,
                        universityEmail,
                        mobileNumber,
                        emergencyNote
                    )
                },
                enabled = !isBusy && displayName.isNotBlank() && isHandleValid,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_profile_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Profile")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostAchievementModal(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var badgeType by remember { mutableStateOf(CampusDefaults.achievementBadges.first().first) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Share Campus Win", style = MaterialTheme.typography.headlineSmall)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CampusDefaults.achievementBadges.forEach { (code, label) ->
                    FilterChip(
                        selected = badgeType == code,
                        onClick = { badgeType = code },
                        label = { Text(label) }
                    )
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it },
                label = { Text("Achievement Title") },
                placeholder = { Text("Reunited lost AirPods at Main Library!") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("achievement_title_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 500) description = it },
                label = { Text("Story") },
                placeholder = { Text("Share what happened so your friends can cheer!") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("achievement_desc_input")
            )
            Button(
                onClick = { onSubmit(title, description, badgeType) },
                enabled = !isBusy && title.isNotBlank() && description.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_achievement_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Post to Squad")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsSheet(
    post: AchievementPost,
    commentsState: UiState<List<AchievementComment>>,
    likesState: UiState<List<AchievementLike>>,
    onDismiss: () -> Unit,
    onSendComment: (String, () -> Unit) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentDraft by remember { mutableStateOf("") }
    val likes = (likesState as? UiState.Success)?.data.orEmpty()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(post.title, style = MaterialTheme.typography.titleLarge)
            if (likes.isNotEmpty()) {
                Text(
                    text = "Liked by ${likes.joinToString(", ") { it.authorName }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LostBadgeRed
                )
            }
            when (commentsState) {
                UiState.Loading -> CircularProgressIndicator()
                is UiState.Error -> Text(commentsState.message, color = MaterialTheme.colorScheme.tertiary)
                is UiState.Success -> {
                    if (commentsState.data.isEmpty()) {
                        Text(
                            text = "No comments yet — be the first friend to cheer!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            commentsState.data.forEach { comment ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(comment.authorName, style = MaterialTheme.typography.labelLarge)
                                        Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
                UiState.Idle -> {}
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { if (it.length <= 300) commentDraft = it },
                    placeholder = { Text("Drop a supportive comment...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("comment_input")
                )
                IconButton(
                    onClick = {
                        val txt = commentDraft.trim()
                        if (txt.isNotEmpty()) {
                            onSendComment(txt) { commentDraft = "" }
                        }
                    },
                    enabled = commentDraft.isNotBlank(),
                    modifier = Modifier.size(48.dp).testTag("post_comment_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post comment")
                }
            }
        }
    }
}
