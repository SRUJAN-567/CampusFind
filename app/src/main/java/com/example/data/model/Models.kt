package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ItemType(val label: String) {
    LOST("Lost"),
    FOUND("Found");

    companion object {
        fun fromRaw(raw: String?): ItemType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LOST
    }
}

enum class ItemStatus(val label: String) {
    OPEN("Open"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): ItemStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class FriendshipStatus {
    PENDING,
    ACCEPTED;

    companion object {
        fun fromRaw(raw: String?): FriendshipStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val username: String = "",
    val displayName: String = "",
    val department: String = "",
    val gradYear: String = "",
    val bio: String = "",
    val avatarBase64: String? = null,
    val campusDomain: String = "",
    val campusVerified: Boolean = false,
    val itemsFoundCount: Long = 0L,
    val itemsReturnedCount: Long = 0L,
    val streakDays: Long = 1L,
    val friendUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsernameLookup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val studentId: String = "",
    val displayName: String = "",
    val department: String = "",
    val avatarBase64: String? = null,
    val campusVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudentLookup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val username: String = "",
    val displayName: String = "",
    val department: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateContactInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val universityEmail: String = "",
    val mobileNumber: String = "",
    val emergencyNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyMilestone(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val completedTasks: List<String> = emptyList(),
    val pointsEarned: Long = 0L,
    val lastVerifiedTask: String = "",
    val lastDetectedObject: String = "",
    val lastAiFeedback: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CampusItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorStudentId: String = "",
    val type: String = "LOST",
    val title: String = "",
    val description: String = "",
    val category: String = "Other",
    val locationName: String = "",
    val photoBase64: String? = null,
    val status: String = "OPEN",
    val campusScope: String = "CAMPUS",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val requesterId: String = "",
    val recipientId: String = "",
    val requesterName: String = "",
    val requesterUsername: String = "",
    val requesterStudentId: String = "",
    val recipientName: String = "",
    val recipientUsername: String = "",
    val recipientStudentId: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val userAId: String = "",
    val userBId: String = "",
    val userAName: String = "",
    val userBName: String = "",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val relatedItemTitle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val participantUids: List<String> = emptyList(),
    val itemRefTitle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AchievementPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorStudentId: String = "",
    val title: String = "",
    val description: String = "",
    val badgeType: String = "HELPER",
    val visibleToUids: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AchievementLike(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val visibleToUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AchievementComment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val text: String = "",
    val visibleToUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CampusZone(
    val name: String,
    val vibeTag: String
)

data class MilestoneChallenge(
    val key: String,
    val title: String,
    val subtitle: String,
    val verificationCriteria: String
)

object CampusDefaults {
    val campusZones = listOf(
        CampusZone("Main Library", "Quiet Commons"),
        CampusZone("Student Union", "Dining & Lounge"),
        CampusZone("Engineering Quad", "Labs & Atrium"),
        CampusZone("Science Hall", "Lecture Wing"),
        CampusZone("Campus Rec Center", "Gym & Lockers"),
        CampusZone("North Dorms", "Courtyard & Cafe")
    )

    val categories = listOf(
        "Electronics",
        "Keys & ID",
        "Bags",
        "Books",
        "Apparel",
        "Accessories",
        "Other"
    )

    val milestoneChallenges = listOf(
        MilestoneChallenge(
            key = "verify_spot",
            title = "Campus Spot Check-In",
            subtitle = "Snap a campus desk, lounge, or study space",
            verificationCriteria = "Photo must show an indoor or outdoor campus environment such as a desk, study table, library, hallway, counter, or building entrance."
        ),
        MilestoneChallenge(
            key = "tag_gear",
            title = "Carry Check (Bottle / Bag / Tech)",
            subtitle = "Verify one everyday item you brought today",
            verificationCriteria = "Photo must clearly show a personal everyday campus item such as a water bottle, backpack, laptop, headphones, notebook, or charger."
        ),
        MilestoneChallenge(
            key = "desk_sweep",
            title = "Clean Desk Sweep",
            subtitle = "Confirm your workspace is clear before leaving",
            verificationCriteria = "Photo must show a table, desk, bench, or workspace area."
        ),
        MilestoneChallenge(
            key = "safe_stash",
            title = "Keys & ID Pocket Check",
            subtitle = "Show keys, lanyard, or card safely secured",
            verificationCriteria = "Photo must show keys, a keychain, a lanyard, a wallet, or an ID/card holder."
        )
    )

    val achievementBadges = listOf(
        "HELPER" to "Good Samaritan",
        "STREAK" to "Daily Streak",
        "FINDER" to "Eagle Eye",
        "COMMUNITY" to "Campus Connector"
    )
}
