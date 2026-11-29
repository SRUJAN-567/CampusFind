package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AchievementComment
import com.example.data.model.AchievementLike
import com.example.data.model.AchievementPost
import com.example.data.model.CampusItem
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.DailyMilestone
import com.example.data.model.Friendship
import com.example.data.model.MilestoneChallenge
import com.example.data.model.PrivateContactInfo
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.model.UsernameLookup
import com.example.data.remote.MilestoneVerificationResult
import com.example.data.remote.MilestoneVisionAgent
import com.example.data.repository.CampusFindRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CampusFindViewModel(
    private val repository: CampusFindRepository,
    val currentUserId: String,
    private val visionAgent: MilestoneVisionAgent = MilestoneVisionAgent(),
    initialUniversityEmail: String = "",
    initialMobileNumber: String = ""
) : ViewModel() {

    private companion object {
        const val TAG = "CampusFindVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _activeChatThread = MutableStateFlow<ChatThread?>(null)
    val activeChatThread: StateFlow<ChatThread?> = _activeChatThread.asStateFlow()

    private val _activePostForComments = MutableStateFlow<String?>(null)

    private val _userSearchState = MutableStateFlow<UiState<UsernameLookup?>>(UiState.Idle)
    val userSearchState: StateFlow<UiState<UsernameLookup?>> = _userSearchState.asStateFlow()

    private val _milestoneVerifyState = MutableStateFlow<UiState<MilestoneVerificationResult?>>(UiState.Idle)
    val milestoneVerifyState: StateFlow<UiState<MilestoneVerificationResult?>> = _milestoneVerifyState.asStateFlow()

    private val _verifyingTaskKey = MutableStateFlow<String?>(null)
    val verifyingTaskKey: StateFlow<String?> = _verifyingTaskKey.asStateFlow()

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val myProfileState: StateFlow<UiState<PublicProfile?>> =
        repository.observeMyProfile(currentUserId).toUiStateFlow("profile")

    val privateInfoState: StateFlow<UiState<PrivateContactInfo?>> =
        repository.observePrivateInfo(currentUserId).toUiStateFlow("private info")

    val campusItemsState: StateFlow<UiState<List<CampusItem>>> =
        repository.observeCampusItems(currentUserId).toUiStateFlow("campus items")

    val friendshipsState: StateFlow<UiState<List<Friendship>>> =
        repository.observeFriendships(currentUserId).toUiStateFlow("friendships")

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeChats(currentUserId).toUiStateFlow("chats")

    val achievementsState: StateFlow<UiState<List<AchievementPost>>> =
        repository.observeAchievements(currentUserId).toUiStateFlow("achievements")

    val milestonesState: StateFlow<UiState<List<DailyMilestone>>> =
        repository.observeMilestones(currentUserId).toUiStateFlow("milestones")

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatThread.flatMapLatest { thread ->
            if (thread == null || thread.id.isBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeMessages(thread.id, currentUserId)
            }
        }.toUiStateFlow("messages")

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeCommentsState: StateFlow<UiState<List<AchievementComment>>> =
        _activePostForComments.flatMapLatest { postId ->
            if (postId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeAchievementComments(postId, currentUserId)
            }
        }.toUiStateFlow("comments")

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeLikesState: StateFlow<UiState<List<AchievementLike>>> =
        _activePostForComments.flatMapLatest { postId ->
            if (postId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeAchievementLikes(postId, currentUserId)
            }
        }.toUiStateFlow("likes")

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(
                preferredUniversityEmail = initialUniversityEmail,
                preferredMobile = initialMobileNumber
            ).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to initialize student profile"
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun openChatThread(thread: ChatThread?) {
        _activeChatThread.value = thread
    }

    fun openCommentsForPost(postId: String?) {
        _activePostForComments.value = postId
    }

    fun clearUserSearch() {
        _userSearchState.value = UiState.Idle
    }

    fun resetMilestoneVerifyState() {
        _milestoneVerifyState.value = UiState.Idle
        _verifyingTaskKey.value = null
    }

    fun todayDateKey(): String = repository.todayDateKey()

    fun searchStudentByUsername(query: String) {
        viewModelScope.launch {
            _userSearchState.value = UiState.Loading
            repository.lookupStudentByUsernameOrId(query)
                .onSuccess { result ->
                    _userSearchState.value = UiState.Success(result)
                }
                .onFailure { err ->
                    _userSearchState.value = UiState.Error(err.localizedMessage ?: "Student not found")
                }
        }
    }

    fun reportItem(
        type: String,
        title: String,
        description: String,
        category: String,
        locationName: String,
        photoBase64: String?,
        onSuccess: () -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.createCampusItem(
                myProfile = profile,
                type = type,
                title = title,
                description = description,
                category = category,
                locationName = locationName,
                photoBase64 = photoBase64
            ).onSuccess {
                _statusMessage.value = "${if (type == "LOST") "Lost" else "Found"} drop posted to feed"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not post item"
            }
            _isBusy.value = false
        }
    }

    fun resolveItem(item: CampusItem) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.resolveCampusItem(item).onSuccess {
                _statusMessage.value = "Marked \"${item.title}\" as Reunited!"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to update item"
            }
            _isBusy.value = false
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCampusItem(itemId).onSuccess {
                _statusMessage.value = "Post removed"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to remove post"
            }
            _isBusy.value = false
        }
    }

    fun sendFriendRequest(targetQuery: String, onSuccess: () -> Unit = {}) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.sendFriendRequest(profile, targetQuery).onSuccess { label ->
                _statusMessage.value = "Friend request sent to $label"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not send friend request"
            }
            _isBusy.value = false
        }
    }

    fun acceptFriendRequest(friendship: Friendship) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.acceptFriendRequest(friendship).onSuccess {
                _statusMessage.value = "You and ${friendship.requesterName} are now Campus Friends!"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not accept request"
            }
            _isBusy.value = false
        }
    }

    fun declineOrRemoveFriend(friendship: Friendship) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.removeOrDeclineFriendship(friendship).onSuccess {
                _statusMessage.value = "Connection updated"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not update connection"
            }
            _isBusy.value = false
        }
    }

    fun startChatWithUser(
        otherUserId: String,
        otherUserName: String,
        relatedItemTitle: String? = null,
        onThreadReady: (ChatThread) -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        if (otherUserId == currentUserId) {
            _statusMessage.value = "This is your own post"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.getOrCreateChatThread(profile, otherUserId, otherUserName, relatedItemTitle)
                .onSuccess { thread ->
                    _activeChatThread.value = thread
                    onThreadReady(thread)
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Could not open DM"
                }
            _isBusy.value = false
        }
    }

    fun sendMessage(text: String, itemRefTitle: String? = null, onSent: () -> Unit = {}) {
        val thread = _activeChatThread.value ?: return
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendChatMessage(thread, profile, text, itemRefTitle).onSuccess {
                onSent()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to send message"
            }
        }
    }

    fun updateProfile(
        username: String,
        displayName: String,
        department: String,
        gradYear: String,
        bio: String,
        avatarBase64: String?,
        universityEmail: String,
        mobileNumber: String,
        emergencyNote: String,
        onSuccess: () -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(
                currentProfile = profile,
                usernameRaw = username,
                displayName = displayName,
                department = department,
                gradYear = gradYear,
                bio = bio,
                avatarBase64 = avatarBase64,
                universityEmail = universityEmail,
                mobileNumber = mobileNumber,
                emergencyNote = emergencyNote
            ).onSuccess {
                _statusMessage.value = "Profile saved"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to update profile"
            }
            _isBusy.value = false
        }
    }

    fun postAchievement(
        title: String,
        description: String,
        badgeType: String,
        onSuccess: () -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        val friendships = (friendshipsState.value as? UiState.Success)?.data.orEmpty()
        val acceptedFriendUids = friendships
            .filter { it.status == "ACCEPTED" }
            .map { if (it.requesterId == currentUserId) it.recipientId else it.requesterId }
        val allFriends = (profile.friendUids + acceptedFriendUids).distinct()

        viewModelScope.launch {
            _isBusy.value = true
            repository.createAchievementPost(
                myProfile = profile,
                friendUids = allFriends,
                title = title,
                description = description,
                badgeType = badgeType
            ).onSuccess {
                _statusMessage.value = "Achievement shared with your campus squad!"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not post achievement"
            }
            _isBusy.value = false
        }
    }

    fun toggleLike(post: AchievementPost) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.toggleAchievementLike(post, profile).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not update like"
            }
        }
    }

    fun addComment(post: AchievementPost, text: String, onSuccess: () -> Unit = {}) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.addAchievementComment(post, profile, text).onSuccess {
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not post comment"
            }
        }
    }

    fun verifyMilestoneWithPhoto(challenge: MilestoneChallenge, bitmap: Bitmap) {
        val milestones = (milestonesState.value as? UiState.Success)?.data.orEmpty()
        val today = todayDateKey()
        val current = milestones.firstOrNull { it.dateKey == today }

        viewModelScope.launch {
            _verifyingTaskKey.value = challenge.key
            _milestoneVerifyState.value = UiState.Loading
            try {
                val result = visionAgent.verifyMilestonePhoto(
                    taskTitle = challenge.title,
                    verificationCriteria = challenge.verificationCriteria,
                    bitmap = bitmap
                )
                if (result.verified) {
                    repository.completeMilestoneWithAiVerification(
                        taskKey = challenge.key,
                        detectedObject = result.detectedObject,
                        aiFeedback = result.reason,
                        currentMilestone = current
                    ).onSuccess {
                        _milestoneVerifyState.value = UiState.Success(result)
                        _statusMessage.value = "AI verified ${challenge.title}! +25 pts"
                    }.onFailure { err ->
                        _milestoneVerifyState.value = UiState.Error(
                            err.localizedMessage ?: "Verified, but failed to save milestone."
                        )
                    }
                } else {
                    _milestoneVerifyState.value = UiState.Success(result)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI milestone verification failed", e)
                _milestoneVerifyState.value = UiState.Error(
                    e.localizedMessage ?: "AI verification failed. Check your connection and try again."
                )
            }
        }
    }

    fun claimAdRewardBonus(bonusPoints: Int) {
        val milestones = (milestonesState.value as? UiState.Success)?.data.orEmpty()
        val today = todayDateKey()
        val current = milestones.firstOrNull { it.dateKey == today }

        viewModelScope.launch {
            repository.awardAdRewardPoints(
                bonusPoints = bonusPoints.toLong(),
                currentMilestone = current
            ).onSuccess { total ->
                _statusMessage.value = "Bonus +$bonusPoints Karma added! Today's total: $total pts"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not save bonus points."
            }
        }
    }
}
