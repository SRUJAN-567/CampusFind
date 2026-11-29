package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AchievementComment
import com.example.data.model.AchievementLike
import com.example.data.model.AchievementPost
import com.example.data.model.CampusItem
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.DailyMilestone
import com.example.data.model.Friendship
import com.example.data.model.PrivateContactInfo
import com.example.data.model.PublicProfile
import com.example.data.model.StudentLookup
import com.example.data.model.UsernameLookup
import com.example.data.remote.OperationType
import com.example.data.remote.extractCampusDomain
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.isUniversityEmail
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CampusFindRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")

        fun normalizeUsername(raw: String): String =
            raw.trim().removePrefix("@").lowercase(Locale.US)
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun generateStudentId(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
        val chars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        val code = buildString {
            for (i in 0 until 6) {
                val idx = (digest[i].toInt() and 0xFF) % chars.length
                append(chars[idx])
            }
        }
        return "CF-$code"
    }

    private fun generateDefaultUsername(displayName: String, uid: String): String {
        val base = displayName
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(16)
            .ifBlank { "student" }
        val suffix = uid.lowercase(Locale.US).filter { it in 'a'..'z' || it in '0'..'9' }.take(4).ifBlank { "01" }
        val combined = "${base}_$suffix".take(24)
        return if (combined.length >= 3) combined else "cf_${suffix}1".take(24)
    }

    fun todayDateKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    fun observeMyProfile(uid: String): Flow<PublicProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "publicProfiles/$uid"
        emitAll(
            db.collection("publicProfiles").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observePrivateInfo(uid: String): Flow<PrivateContactInfo?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/private/info"
        emitAll(
            db.collection("users").document(uid).collection("private").document("info")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PrivateContactInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeCampusItems(uid: String): Flow<List<CampusItem>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "campusItems"
        emitAll(
            db.collection("campusItems")
                .whereEqualTo("campusScope", "CAMPUS")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CampusItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeFriendships(uid: String): Flow<List<Friendship>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "friendships"
        emitAll(
            db.collection("friendships")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeChats(uid: String): Flow<List<ChatThread>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(chatId: String, uid: String): Flow<List<ChatMessage>> = flow {
        require(uid.isNotBlank() && chatId.isNotBlank()) { "IDs must not be blank" }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAchievements(uid: String): Flow<List<AchievementPost>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "achievements"
        emitAll(
            db.collection("achievements")
                .whereArrayContains("visibleToUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AchievementPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAchievementComments(postId: String, uid: String): Flow<List<AchievementComment>> = flow {
        require(uid.isNotBlank() && postId.isNotBlank()) { "IDs must not be blank" }
        val path = "achievements/$postId/comments"
        emitAll(
            db.collection("achievements").document(postId).collection("comments")
                .whereArrayContains("visibleToUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AchievementComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAchievementLikes(postId: String, uid: String): Flow<List<AchievementLike>> = flow {
        require(uid.isNotBlank() && postId.isNotBlank()) { "IDs must not be blank" }
        val path = "achievements/$postId/likes"
        emitAll(
            db.collection("achievements").document(postId).collection("likes")
                .whereArrayContains("visibleToUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AchievementLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMilestones(uid: String): Flow<List<DailyMilestone>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/milestones"
        emitAll(
            db.collection("users").document(uid).collection("milestones")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DailyMilestone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun ensureProfileExists(
        preferredUniversityEmail: String = "",
        preferredMobile: String = ""
    ): Result<PublicProfile> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = currentUser.uid
        val profileRef = db.collection("publicProfiles").document(uid)
        return try {
            val snap = profileRef.get().await()
            if (snap.exists()) {
                val existingProfile = snap.toObject(
                    PublicProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )!!

                // Backfill username for profiles created prior to @username rollout
                if (existingProfile.username.isBlank()) {
                    val generatedHandle = generateDefaultUsername(existingProfile.displayName, uid)
                    val usernameRef = db.collection("usernames").document(generatedHandle)
                    val existingHandleSnap = usernameRef.get().await()
                    val finalHandle = if (!existingHandleSnap.exists() || existingHandleSnap.getString("userId") == uid) {
                        generatedHandle
                    } else {
                        "cf_${uid.lowercase(Locale.US).take(8)}".take(24)
                    }
                    db.collection("usernames").document(finalHandle).set(
                        mutableMapOf<String, Any?>(
                            "userId" to uid,
                            "username" to finalHandle,
                            "studentId" to existingProfile.studentId,
                            "displayName" to existingProfile.displayName.ifBlank { "Student" }.take(60),
                            "department" to existingProfile.department.take(60),
                            "avatarBase64" to existingProfile.avatarBase64?.takeIf { it.isNotBlank() && it.length <= 250_000 },
                            "campusVerified" to existingProfile.campusVerified,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null } as Map<String, Any>
                    ).await()
                    profileRef.update(
                        mapOf(
                            "username" to finalHandle,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                if (preferredUniversityEmail.isNotBlank() || preferredMobile.isNotBlank()) {
                    val privateRef = db.collection("users").document(uid).collection("private").document("info")
                    val privateSnap = privateRef.get().await()
                    if (privateSnap.exists()) {
                        val updates = mutableMapOf<String, Any>(
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (preferredUniversityEmail.isNotBlank()) {
                            updates["universityEmail"] = preferredUniversityEmail.trim().take(120)
                        }
                        if (preferredMobile.isNotBlank()) {
                            updates["mobileNumber"] = preferredMobile.trim().take(30)
                        }
                        privateRef.update(updates).await()
                    }
                    if (preferredUniversityEmail.isNotBlank() && isUniversityEmail(preferredUniversityEmail)) {
                        profileRef.update(
                            mapOf(
                                "campusDomain" to extractCampusDomain(preferredUniversityEmail).take(60),
                                "campusVerified" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                return Result.success(existingProfile)
            }

            val studentId = generateStudentId(uid)
            val safeName = (currentUser.displayName?.takeIf { it.isNotBlank() }
                ?: currentUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Campus Student").take(60)
            val defaultUsername = generateDefaultUsername(safeName, uid)
            val emailToUse = preferredUniversityEmail.trim().ifBlank { currentUser.email.orEmpty() }.take(120)
            val verified = isUniversityEmail(emailToUse)
            val domain = extractCampusDomain(emailToUse).take(60)

            val profilePayload = mapOf(
                "userId" to uid,
                "studentId" to studentId,
                "username" to defaultUsername,
                "displayName" to safeName,
                "department" to "Undergraduate Studies",
                "gradYear" to "Class of 2027",
                "bio" to "Keeping campus gear safe and reunited.",
                "campusDomain" to domain,
                "campusVerified" to verified,
                "itemsFoundCount" to 0L,
                "itemsReturnedCount" to 0L,
                "streakDays" to 1L,
                "friendUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            profileRef.set(profilePayload).await()

            val usernamePayload = mapOf(
                "userId" to uid,
                "username" to defaultUsername,
                "studentId" to studentId,
                "displayName" to safeName,
                "department" to "Undergraduate Studies",
                "campusVerified" to verified,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("usernames").document(defaultUsername).set(usernamePayload).await()

            val lookupPayload = mapOf(
                "userId" to uid,
                "studentId" to studentId,
                "username" to defaultUsername,
                "displayName" to safeName,
                "department" to "Undergraduate Studies",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("studentIds").document(studentId).set(lookupPayload).await()

            val privatePayload = mapOf(
                "userId" to uid,
                "universityEmail" to emailToUse,
                "mobileNumber" to preferredMobile.trim().take(30),
                "emergencyNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("private").document("info")
                .set(privatePayload).await()

            val created = profileRef.get().await().toObject(
                PublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: PublicProfile(userId = uid, studentId = studentId, username = defaultUsername, displayName = safeName)

            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "publicProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        currentProfile: PublicProfile,
        usernameRaw: String,
        displayName: String,
        department: String,
        gradYear: String,
        bio: String,
        avatarBase64: String?,
        universityEmail: String,
        mobileNumber: String,
        emergencyNote: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(uid == currentProfile.userId) { "Unauthorized profile update" }
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty" }

            val cleanUsername = normalizeUsername(usernameRaw)
            require(USERNAME_REGEX.matches(cleanUsername)) {
                "Username must be 3–24 characters using lowercase letters, numbers, or underscores"
            }

            val oldUsername = normalizeUsername(currentProfile.username)
            val newUsernameRef = db.collection("usernames").document(cleanUsername)
            val existingUsernameSnap = newUsernameRef.get().await()
            if (existingUsernameSnap.exists()) {
                val ownerUid = existingUsernameSnap.getString("userId")
                if (!ownerUid.isNullOrBlank() && ownerUid != uid) {
                    return Result.failure(IllegalArgumentException("@$cleanUsername is already taken by another student"))
                }
            }

            val cleanEmail = universityEmail.trim().take(120)
            val verified = isUniversityEmail(cleanEmail)
            val domain = extractCampusDomain(cleanEmail).take(60)
            val safeAvatar = avatarBase64?.takeIf { it.isNotBlank() && it.length <= 250_000 }

            val publicUpdates = mutableMapOf<String, Any>(
                "username" to cleanUsername,
                "displayName" to cleanName,
                "department" to department.trim().take(60),
                "gradYear" to gradYear.trim().take(20),
                "bio" to bio.trim().take(240),
                "campusDomain" to domain,
                "campusVerified" to verified,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeAvatar != null) {
                publicUpdates["avatarBase64"] = safeAvatar
            }
            db.collection("publicProfiles").document(uid).update(publicUpdates).await()

            // Upsert /usernames/{cleanUsername}
            if (existingUsernameSnap.exists()) {
                val lookupUpdates = mutableMapOf<String, Any>(
                    "studentId" to currentProfile.studentId.take(24),
                    "displayName" to cleanName,
                    "department" to department.trim().take(60),
                    "campusVerified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeAvatar != null) {
                    lookupUpdates["avatarBase64"] = safeAvatar
                }
                newUsernameRef.update(lookupUpdates).await()
            } else {
                val lookupCreate = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "username" to cleanUsername,
                    "studentId" to currentProfile.studentId.take(24),
                    "displayName" to cleanName,
                    "department" to department.trim().take(60),
                    "avatarBase64" to safeAvatar,
                    "campusVerified" to verified,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                newUsernameRef.set(lookupCreate).await()
            }

            // Release old username handle if changed
            if (oldUsername.isNotBlank() && oldUsername != cleanUsername) {
                runCatching {
                    val oldSnap = db.collection("usernames").document(oldUsername).get().await()
                    if (oldSnap.exists() && oldSnap.getString("userId") == uid) {
                        oldSnap.reference.delete().await()
                    }
                }
            }

            if (currentProfile.studentId.isNotBlank()) {
                runCatching {
                    db.collection("studentIds").document(currentProfile.studentId).update(
                        mapOf(
                            "username" to cleanUsername,
                            "displayName" to cleanName,
                            "department" to department.trim().take(60),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val privateRef = db.collection("users").document(uid).collection("private").document("info")
            val privateSnap = privateRef.get().await()
            if (privateSnap.exists()) {
                privateRef.update(
                    mapOf(
                        "universityEmail" to cleanEmail,
                        "mobileNumber" to mobileNumber.trim().take(30),
                        "emergencyNote" to emergencyNote.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "universityEmail" to cleanEmail,
                        "mobileNumber" to mobileNumber.trim().take(30),
                        "emergencyNote" to emergencyNote.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "publicProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun lookupStudentByUsernameOrId(queryRaw: String): Result<UsernameLookup> {
        val trimmed = queryRaw.trim()
        return try {
            requireUserId()
            require(trimmed.isNotEmpty()) { "Enter a @username or Student ID" }

            val normalizedHandle = normalizeUsername(trimmed)
            if (USERNAME_REGEX.matches(normalizedHandle)) {
                val snap = db.collection("usernames").document(normalizedHandle).get().await()
                if (snap.exists()) {
                    val entry = snap.toObject(UsernameLookup::class.java)
                    if (entry != null) return Result.success(entry)
                }
            }

            // Fallback lookup by CF-XXXXXX Student ID
            val upperId = trimmed.uppercase(Locale.US)
            if (upperId.matches(Regex("^CF-[A-Z0-9]+$"))) {
                val sidSnap = db.collection("studentIds").document(upperId).get().await()
                if (sidSnap.exists()) {
                    val sid = sidSnap.toObject(StudentLookup::class.java)
                    if (sid != null) {
                        return Result.success(
                            UsernameLookup(
                                id = sid.username.ifBlank { sid.studentId },
                                userId = sid.userId,
                                username = sid.username,
                                studentId = sid.studentId,
                                displayName = sid.displayName,
                                department = sid.department
                            )
                        )
                    }
                }
            }

            Result.failure(NoSuchElementException("No student found matching @$normalizedHandle"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$trimmed")
            Result.failure(e)
        }
    }

    suspend fun createCampusItem(
        myProfile: PublicProfile,
        type: String,
        title: String,
        description: String,
        category: String,
        locationName: String,
        photoBase64: String?
    ): Result<Unit> {
        var docPath = "campusItems"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanLocation = locationName.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Item title is required" }
            require(cleanLocation.isNotEmpty()) { "Campus spot is required" }
            require(type == "LOST" || type == "FOUND") { "Invalid item type" }

            val docRef = db.collection("campusItems").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "authorName" to myProfile.displayName.ifBlank { "Student" }.take(60),
                "authorUsername" to myProfile.username.takeIf { USERNAME_REGEX.matches(it) },
                "authorStudentId" to myProfile.studentId.ifBlank { generateStudentId(uid) }.take(24),
                "type" to type,
                "title" to cleanTitle,
                "description" to description.trim().take(600),
                "category" to category.trim().ifBlank { "Other" }.take(40),
                "locationName" to cleanLocation,
                "photoBase64" to photoBase64?.takeIf { it.isNotBlank() && it.length <= 250_000 },
                "status" to "OPEN",
                "campusScope" to "CAMPUS",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()

            if (type == "FOUND") {
                db.collection("publicProfiles").document(uid).update(
                    mapOf(
                        "itemsFoundCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveCampusItem(item: CampusItem): Result<Unit> {
        val docPath = "campusItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Item ID required" }
            require(item.userId == uid) { "Only the item poster can mark it resolved" }
            db.collection("campusItems").document(item.id).update(
                mapOf(
                    "status" to "RESOLVED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("publicProfiles").document(uid).update(
                mapOf(
                    "itemsReturnedCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCampusItem(itemId: String): Result<Unit> {
        val docPath = "campusItems/$itemId"
        return try {
            requireUserId()
            require(itemId.isNotBlank()) { "Item ID required" }
            db.collection("campusItems").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequest(
        myProfile: PublicProfile,
        targetQueryRaw: String
    ): Result<String> {
        val lookupResult = lookupStudentByUsernameOrId(targetQueryRaw)
        val target = lookupResult.getOrElse { return Result.failure(it) }
        return try {
            val uid = requireUserId()
            val targetUid = target.userId
            require(targetUid != uid) { "You cannot send a friend request to yourself" }

            val sortedUids = listOf(uid, targetUid).sorted()
            val friendshipId = "${sortedUids[0]}_${sortedUids[1]}"
            val friendRef = db.collection("friendships").document(friendshipId)
            val existingSnap = friendRef.get().await()
            if (existingSnap.exists()) {
                val status = existingSnap.getString("status") ?: "PENDING"
                return if (status == "ACCEPTED") {
                    Result.failure(IllegalStateException("You are already friends with ${target.displayName}"))
                } else {
                    Result.failure(IllegalStateException("A friend request with ${target.displayName} is already pending"))
                }
            }

            val payload = mutableMapOf<String, Any?>(
                "memberUids" to sortedUids,
                "requesterId" to uid,
                "recipientId" to targetUid,
                "requesterName" to myProfile.displayName.ifBlank { "Student" }.take(60),
                "requesterUsername" to myProfile.username.takeIf { USERNAME_REGEX.matches(it) },
                "requesterStudentId" to myProfile.studentId.ifBlank { generateStudentId(uid) }.take(24),
                "recipientName" to target.displayName.ifBlank { "Student" }.take(60),
                "recipientUsername" to target.username.takeIf { USERNAME_REGEX.matches(it) },
                "recipientStudentId" to target.studentId.ifBlank { "CF-CAMPUS" }.take(24),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            friendRef.set(payload).await()
            val label = if (target.username.isNotBlank()) "@${target.username}" else target.displayName
            Result.success(label)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "friendships/${target.userId}")
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(friendship: Friendship): Result<Unit> {
        val docPath = "friendships/${friendship.id}"
        return try {
            val uid = requireUserId()
            require(friendship.recipientId == uid) { "Only the recipient can accept this request" }
            db.collection("friendships").document(friendship.id).update(
                mapOf(
                    "status" to "ACCEPTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val otherUid = friendship.requesterId
            db.collection("publicProfiles").document(uid).update(
                mapOf(
                    "friendUids" to FieldValue.arrayUnion(otherUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val ownPosts = db.collection("achievements")
                .whereArrayContains("visibleToUids", uid)
                .get()
                .await()
            for (doc in ownPosts.documents) {
                if (doc.getString("userId") == uid) {
                    doc.reference.update(
                        mapOf(
                            "visibleToUids" to FieldValue.arrayUnion(otherUid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeOrDeclineFriendship(friendship: Friendship): Result<Unit> {
        val docPath = "friendships/${friendship.id}"
        return try {
            val uid = requireUserId()
            db.collection("friendships").document(friendship.id).delete().await()
            val otherUid = if (friendship.requesterId == uid) friendship.recipientId else friendship.requesterId
            db.collection("publicProfiles").document(uid).update(
                mapOf(
                    "friendUids" to FieldValue.arrayRemove(otherUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getOrCreateChatThread(
        myProfile: PublicProfile,
        otherUserId: String,
        otherUserName: String,
        relatedItemTitle: String? = null
    ): Result<ChatThread> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sorted = listOf(uid, otherUserId).sorted()
        val chatId = "${sorted[0]}_${sorted[1]}"
        val chatRef = db.collection("chats").document(chatId)
        return try {
            require(otherUserId.isNotBlank() && otherUserId != uid) { "Invalid chat recipient" }
            val snap = chatRef.get().await()
            if (snap.exists()) {
                val existingThread = snap.toObject(
                    ChatThread::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )!!
                if (!relatedItemTitle.isNullOrBlank()) {
                    chatRef.update(
                        mapOf(
                            "relatedItemTitle" to relatedItemTitle.take(100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.success(existingThread)
            }

            val userAIsMe = sorted[0] == uid
            val userAName = if (userAIsMe) myProfile.displayName else otherUserName
            val userBName = if (userAIsMe) otherUserName else myProfile.displayName

            val payload = mutableMapOf<String, Any?>(
                "participantUids" to sorted,
                "userAId" to sorted[0],
                "userBId" to sorted[1],
                "userAName" to userAName.ifBlank { "Student" }.take(60),
                "userBName" to userBName.ifBlank { "Student" }.take(60),
                "lastMessage" to (relatedItemTitle?.let { "Started chat about $it" } ?: "Started a conversation"),
                "lastSenderId" to uid,
                "relatedItemTitle" to relatedItemTitle?.takeIf { it.isNotBlank() }?.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            chatRef.set(payload).await()
            val created = chatRef.get().await().toObject(
                ChatThread::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: ChatThread(
                id = chatId,
                participantUids = sorted,
                userAId = sorted[0],
                userBId = sorted[1],
                userAName = userAName,
                userBName = userBName
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun sendChatMessage(
        chatThread: ChatThread,
        myProfile: PublicProfile,
        text: String,
        itemRefTitle: String? = null
    ): Result<Unit> {
        val chatPath = "chats/${chatThread.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            val msgRef = db.collection("chats").document(chatThread.id).collection("messages").document()

            val msgPayload = mutableMapOf<String, Any?>(
                "senderId" to uid,
                "senderName" to myProfile.displayName.ifBlank { "Student" }.take(60),
                "text" to cleanText,
                "participantUids" to chatThread.participantUids,
                "itemRefTitle" to itemRefTitle?.takeIf { it.isNotBlank() }?.take(100),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(msgPayload).await()

            val threadUpdate = mutableMapOf<String, Any?>(
                "lastMessage" to cleanText.take(500),
                "lastSenderId" to uid,
                "relatedItemTitle" to (itemRefTitle ?: chatThread.relatedItemTitle)?.takeIf { it.isNotBlank() }?.take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("chats").document(chatThread.id).update(threadUpdate).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, chatPath)
            Result.failure(e)
        }
    }

    suspend fun createAchievementPost(
        myProfile: PublicProfile,
        friendUids: List<String>,
        title: String,
        description: String,
        badgeType: String
    ): Result<Unit> {
        var docPath = "achievements"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanDesc = description.trim().take(500)
            require(cleanTitle.isNotEmpty() && cleanDesc.isNotEmpty()) {
                "Title and story are required"
            }
            val visibleUids = (listOf(uid) + friendUids).distinct().take(100)
            val docRef = db.collection("achievements").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "authorName" to myProfile.displayName.ifBlank { "Student" }.take(60),
                "authorUsername" to myProfile.username.takeIf { USERNAME_REGEX.matches(it) },
                "authorStudentId" to myProfile.studentId.ifBlank { generateStudentId(uid) }.take(24),
                "title" to cleanTitle,
                "description" to cleanDesc,
                "badgeType" to badgeType.ifBlank { "HELPER" }.take(40),
                "visibleToUids" to visibleUids,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleAchievementLike(
        post: AchievementPost,
        myProfile: PublicProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val likeRef = db.collection("achievements").document(post.id).collection("likes").document(uid)
        val postRef = db.collection("achievements").document(post.id)
        return try {
            val likeSnap = likeRef.get().await()
            if (likeSnap.exists()) {
                likeRef.delete().await()
                val nextCount = (post.likesCount - 1L).coerceAtLeast(0L)
                postRef.update(
                    mapOf(
                        "likesCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val visibleUids = post.visibleToUids.ifEmpty { listOf(post.userId, uid).distinct() }
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "authorName" to myProfile.displayName.ifBlank { "Student" }.take(60),
                        "visibleToUids" to visibleUids,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                postRef.update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "achievements/${post.id}/likes/$uid")
            Result.failure(e)
        }
    }

    suspend fun addAchievementComment(
        post: AchievementPost,
        myProfile: PublicProfile,
        text: String
    ): Result<Unit> {
        val commentPath = "achievements/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(300)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty" }
            val visibleUids = post.visibleToUids.ifEmpty { listOf(post.userId, uid).distinct() }
            val commentRef = db.collection("achievements").document(post.id).collection("comments").document()
            commentRef.set(
                mapOf(
                    "userId" to uid,
                    "authorName" to myProfile.displayName.ifBlank { "Student" }.take(60),
                    "text" to cleanText,
                    "visibleToUids" to visibleUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("achievements").document(post.id).update(
                mapOf(
                    "commentsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentPath)
            Result.failure(e)
        }
    }

    suspend fun completeMilestoneWithAiVerification(
        taskKey: String,
        detectedObject: String,
        aiFeedback: String,
        currentMilestone: DailyMilestone?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val dateKey = todayDateKey()
        val ref = db.collection("users").document(uid).collection("milestones").document(dateKey)
        return try {
            val existingTasks = currentMilestone?.completedTasks ?: emptyList()
            val alreadyDone = taskKey in existingTasks
            val updatedTasks = (existingTasks + taskKey).distinct().take(10)
            val existingPoints = currentMilestone?.pointsEarned ?: 0L
            val points = if (alreadyDone) {
                existingPoints.coerceAtLeast(updatedTasks.size * 25L).coerceAtMost(1000L)
            } else {
                maxOf(existingPoints + 25L, updatedTasks.size * 25L).coerceAtMost(1000L)
            }
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "completedTasks" to updatedTasks,
                        "pointsEarned" to points,
                        "lastVerifiedTask" to taskKey.take(60),
                        "lastDetectedObject" to detectedObject.take(100),
                        "lastAiFeedback" to aiFeedback.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "completedTasks" to updatedTasks,
                        "pointsEarned" to points,
                        "lastVerifiedTask" to taskKey.take(60),
                        "lastDetectedObject" to detectedObject.take(100),
                        "lastAiFeedback" to aiFeedback.take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/milestones/$dateKey")
            Result.failure(e)
        }
    }

    suspend fun awardAdRewardPoints(
        bonusPoints: Long,
        currentMilestone: DailyMilestone?
    ): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val dateKey = todayDateKey()
        val ref = db.collection("users").document(uid).collection("milestones").document(dateKey)
        return try {
            val safeBonus = bonusPoints.coerceIn(1L, 100L)
            val existingTasks = currentMilestone?.completedTasks ?: emptyList()
            val snap = ref.get().await()
            val currentPts = if (snap.exists()) (snap.getLong("pointsEarned") ?: 0L) else (currentMilestone?.pointsEarned ?: 0L)
            val updatedPts = (currentPts + safeBonus).coerceAtMost(1000L)
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "pointsEarned" to updatedPts,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "completedTasks" to existingTasks,
                        "pointsEarned" to updatedPts,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(updatedPts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/milestones/$dateKey")
            Result.failure(e)
        }
    }
}
