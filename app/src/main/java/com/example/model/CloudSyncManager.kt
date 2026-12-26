package com.example.model

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

enum class FirestoreOperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

@Keep
@IgnoreExtraProperties
data class CloudBinaryRecord(
  val fileId: String = "",
  val userId: String = "",
  val fileName: String = "",
  val fileSizeBytes: Int = 0,
  val crc32Hex: String = "",
  val sha256Hex: String = "",
  val entropy: Double = 0.0,
  val ecmFamily: String = "",
  val xdfProfileName: String = "",
  val scalarsSummary: String = "",
  val notes: String = "",
  val updatedAt: Long = System.currentTimeMillis(),
)

@Keep
@IgnoreExtraProperties
data class CloudBookmarkRecord(
  val bookmarkId: String = "",
  val userId: String = "",
  val fileName: String = "",
  val offset: Int = 0,
  val label: String = "",
  val note: String = "",
  val timestamp: Long = System.currentTimeMillis(),
)

@Keep
@IgnoreExtraProperties
data class ProMemberRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val username: String = "",
  val email: String = "",
  val displayName: String? = null,
  val productId: String = PlayBillingManager.PRO_PRODUCT_ID,
  val orderId: String = "",
  val purchaseTokenHash: String = "",
  val proActive: Boolean = false,
  val purchaseStateLabel: String = "PURCHASED",
  val purchasedAtMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

private tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

class CloudSyncManager(private val context: Context) {

  companion object {
    const val ADMIN_EMAIL = "troymarchant127@gmail.com"
    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_.\\-]{3,30}$")

    fun isValidProUsername(username: String): Boolean {
      return USERNAME_REGEX.matches(username.trim())
    }

    fun defaultUsernameFromEmail(email: String?, fallbackUid: String): String {
      val localPart = email?.substringBefore('@')
        ?.replace(Regex("[^a-zA-Z0-9_.\\-]"), "_")
        ?.trim('_', '.', '-')
        .orEmpty()
      val base = if (localPart.length >= 3) localPart else "pro_${fallbackUid.take(8)}"
      return base.take(30)
    }

    fun sha256Hex(raw: String): String {
      val digest = MessageDigest.getInstance("SHA-256")
        .digest(raw.toByteArray(Charsets.UTF_8))
      return digest.joinToString("") { "%02x".format(it) }
    }
  }

  private val appContext = context.applicationContext
  private val auth: FirebaseAuth by lazy { Firebase.auth }

  // Named database ID mandatory per firebase-firestore-android skill
  private val firestore: FirebaseFirestore by lazy {
    val dbId = appContext.getString(R.string.firestore_database_id)
    FirebaseFirestore.getInstance(dbId)
  }

  val currentUser: FirebaseUser?
    get() = auth.currentUser

  val isCurrentUserVerifiedAdmin: Boolean
    get() {
      val user = auth.currentUser ?: return false
      return user.email.equals(ADMIN_EMAIL, ignoreCase = false) && user.isEmailVerified
    }

  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun handleFirestoreError(
    exception: Throwable,
    operationType: FirestoreOperationType,
    path: String?,
  ): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

    val user = auth.currentUser
    val providerInfoList = user?.providerData?.map { provider ->
      JSONObject().apply {
        put("providerId", provider.providerId)
        put("email", provider.email)
      }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
      put("userId", user?.uid)
      put("email", user?.email)
      put("emailVerified", user?.isEmailVerified)
      put("tenantId", user?.tenantId)
      put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
      put("error", rootError.message ?: rootError.toString())
      put("operationType", operationType.value)
      put("path", path)
      put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
  }

  /**
   * Performs interactive Google Sign-In via Jetpack CredentialManager (GetSignInWithGoogleOption).
   */
  suspend fun signInWithGoogle(): Result<FirebaseUser> {
    val activity = context.findActivity()
      ?: return Result.failure(IllegalStateException("Unable to launch Google Sign-In without an Activity context"))

    val clientId = try {
      val resId = appContext.resources.getIdentifier(
        "default_web_client_id",
        "string",
        appContext.packageName
      )
      if (resId == 0) {
        return Result.failure(IllegalStateException("Google Sign-In configuration missing: default_web_client_id not found"))
      }
      appContext.getString(resId)
    } catch (_: Exception) {
      return Result.failure(IllegalStateException("Google Sign-In configuration missing: default_web_client_id not found"))
    }

    return try {
      val credentialManager = CredentialManager.create(appContext)
      val googleIdOption = GetSignInWithGoogleOption.Builder(clientId).build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

      val result = credentialManager.getCredential(context = activity, request = request)
      val credential = result.credential

      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val authCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        val authResult = auth.signInWithCredential(authCredential).await()
        val user = authResult.user ?: throw IllegalStateException("Firebase user was null after sign in")
        upsertUserProfile(user)
        Result.success(user)
      } else {
        Result.failure(IllegalStateException("Unsupported credential type: ${credential.type}"))
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      Result.failure(e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      Result.failure(e)
    }
  }

  private suspend fun upsertUserProfile(user: FirebaseUser) {
    val path = "users/${user.uid}"
    try {
      val docRef = firestore.collection("users").document(user.uid)
      val existing = docRef.get().await()
      val payload = mutableMapOf<String, Any?>(
        "email" to user.email,
        "displayName" to user.displayName,
        "photoUrl" to user.photoUrl?.toString(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!existing.exists()) {
        payload["userId"] = user.uid
        docRef.set(payload.filterValues { it != null }).await()
      } else {
        docRef.update(payload.filterValues { it != null }).await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, FirestoreOperationType.WRITE, path)
    }
  }

  suspend fun signOutSafely() {
    withContext(NonCancellable) {
      try {
        CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        auth.signOut()
      }
    }
  }

  fun signOut() {
    auth.signOut()
  }

  // --- PRO MEMBERS DATABASE (/pro_members/{userId}) ---

  /**
   * Registers or refreshes the signed-in user's verified Pro Member record in Firestore.
   * Requires an active verified Google Play Billing purchase order & token hash.
   */
  suspend fun syncProMemberRecord(
    username: String,
    orderId: String,
    purchaseTokenHash: String,
    purchasedAtMs: Long,
    productId: String = PlayBillingManager.PRO_PRODUCT_ID,
  ): Result<ProMemberRecord> {
    var docPath = "pro_members/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val user = auth.currentUser
        ?: throw IllegalStateException("Sign in with Google first to save your Pro member record.")
      val uid = user.uid.takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("Authenticated user ID is missing.")

      val cleanUsername = username.trim()
      require(isValidProUsername(cleanUsername)) {
        "Username must be 3-30 characters using letters, digits, '_', '.', or '-'."
      }
      val cleanOrderId = orderId.trim()
      require(cleanOrderId.length in 6..128) {
        "Verified Google Play Order ID is required to activate Pro database access."
      }
      val cleanTokenHash = purchaseTokenHash.trim()
      require(cleanTokenHash.matches(Regex("^[a-fA-F0-9]{64}$"))) {
        "Verified purchase digest is required."
      }
      require(productId == PlayBillingManager.PRO_PRODUCT_ID) {
        "Unsupported product SKU: $productId"
      }
      val cleanEmail = user.email?.takeIf { it.isNotBlank() } ?: "$uid@google-account.local"
      val safePurchasedAt = purchasedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()

      val docRef = firestore.collection("pro_members").document(uid)
      docPath = docRef.path
      val existingSnap = docRef.get().await()

      if (!existingSnap.exists()) {
        val createPayload = mapOf(
          "userId" to uid,
          "username" to cleanUsername,
          "email" to cleanEmail,
          "displayName" to user.displayName,
          "productId" to productId,
          "orderId" to cleanOrderId,
          "purchaseTokenHash" to cleanTokenHash,
          "proActive" to true,
          "purchaseStateLabel" to "PURCHASED",
          "purchasedAtMs" to safePurchasedAt,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        docRef.set(createPayload).await()
      } else {
        val updatePayload = mapOf(
          "username" to cleanUsername,
          "displayName" to user.displayName,
          "email" to cleanEmail,
          "productId" to productId,
          "orderId" to cleanOrderId,
          "purchaseTokenHash" to cleanTokenHash,
          "proActive" to true,
          "purchaseStateLabel" to "PURCHASED",
          "purchasedAtMs" to safePurchasedAt,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        docRef.update(updatePayload).await()
      }

      val saved = docRef.get().await()
        .toObject(ProMemberRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?: ProMemberRecord(
          id = uid,
          userId = uid,
          username = cleanUsername,
          email = cleanEmail,
          displayName = user.displayName,
          productId = productId,
          orderId = cleanOrderId,
          purchaseTokenHash = cleanTokenHash,
          proActive = true,
          purchaseStateLabel = "PURCHASED",
          purchasedAtMs = safePurchasedAt,
        )
      Result.success(saved)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, FirestoreOperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  /**
   * Updates only the Pro Member's chosen username handle on their existing Firestore record.
   */
  suspend fun updateProMemberUsername(username: String): Result<Unit> {
    var docPath = "pro_members/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val user = auth.currentUser
        ?: throw IllegalStateException("Sign in with Google first.")
      val uid = requireUserId()
      val cleanUsername = username.trim()
      require(isValidProUsername(cleanUsername)) {
        "Username must be 3-30 characters using letters, digits, '_', '.', or '-'."
      }
      val docRef = firestore.collection("pro_members").document(uid)
      docPath = docRef.path
      val updates = mapOf(
        "username" to cleanUsername,
        "displayName" to user.displayName,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      docRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, FirestoreOperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  /**
   * Deletes the current user's Pro Member record from Firestore (account data removal).
   */
  suspend fun deleteOwnProMemberRecord(): Result<Unit> {
    var docPath = "pro_members/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val docRef = firestore.collection("pro_members").document(uid)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, FirestoreOperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  fun observeOwnProMemberRecord(): Flow<ProMemberRecord?> = flow {
    val uid = requireUserId()
    val path = "pro_members/$uid"
    emitAll(
      firestore.collection("pro_members").document(uid)
        .snapshots(MetadataChanges.EXCLUDE)
        .map { snapshot ->
          if (!snapshot.exists()) null
          else snapshot.toObject(ProMemberRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, FirestoreOperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeAllProMembersForAdmin(): Flow<List<ProMemberRecord>> = flow {
    val uid = requireUserId()
    if (!isCurrentUserVerifiedAdmin) {
      emit(emptyList())
      return@flow
    }
    val path = "pro_members"
    emitAll(
      firestore.collection("pro_members")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .limit(100)
        .snapshots(MetadataChanges.EXCLUDE)
        .map { snapshot ->
          snapshot.toObjects(ProMemberRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, FirestoreOperationType.LIST, path)
          }
          throw error
        }
    )
  }

  // --- BINARY METADATA & BOOKMARK CLOUD SYNC ---

  /**
   * Syncs active binary file metadata, CRC32, hashes, and scalars summary to Firestore.
   */
  suspend fun syncBinaryMetadata(
    fileName: String,
    data: ByteArray,
    stats: BinaryStats?,
    profile: XdfProfile?,
    notes: String = "",
  ): Result<String> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/files"
    return try {
      val uid = requireUserId()
      val cleanFileId = "file_${fileName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}_${data.size}".take(120)

      val scalarsText = profile?.scalars?.take(8)?.joinToString(", ") { "${it.title}: ${it.formattedString}" } ?: ""

      val record = CloudBinaryRecord(
        fileId = cleanFileId,
        userId = uid,
        fileName = fileName.take(255),
        fileSizeBytes = data.size,
        crc32Hex = stats?.crc32Hex ?: "",
        sha256Hex = stats?.sha256Hex ?: "",
        entropy = stats?.entropy ?: 0.0,
        ecmFamily = profile?.ecmFamily ?: "Raw Binary",
        xdfProfileName = profile?.name?.take(160) ?: "",
        scalarsSummary = scalarsText.take(4000),
        notes = notes.take(4000),
        updatedAt = System.currentTimeMillis()
      )

      val docRef = firestore.collection("users")
        .document(uid)
        .collection("files")
        .document(cleanFileId)
      docPath = docRef.path
      docRef.set(record, SetOptions.merge()).await()

      Result.success(cleanFileId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, FirestoreOperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  /**
   * Syncs a user bookmark to cloud Firestore.
   */
  suspend fun syncBookmark(
    fileName: String,
    offset: Int,
    label: String,
    note: String,
  ): Result<String> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks"
    return try {
      val uid = requireUserId()
      val bookmarkId = "bm_${offset}_${System.currentTimeMillis()}"

      val record = CloudBookmarkRecord(
        bookmarkId = bookmarkId,
        userId = uid,
        fileName = fileName.take(255),
        offset = offset.coerceAtLeast(0),
        label = label.ifBlank { "Bookmark" }.take(200),
        note = note.take(2000),
        timestamp = System.currentTimeMillis()
      )

      val docRef = firestore.collection("users")
        .document(uid)
        .collection("bookmarks")
        .document(bookmarkId)
      docPath = docRef.path
      docRef.set(record).await()
      Result.success(bookmarkId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, FirestoreOperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  /**
   * Listens to cloud-synced files for the current user.
   */
  fun observeSyncedFiles(): Flow<List<CloudBinaryRecord>> = callbackFlow {
    val user = auth.currentUser
    if (user == null || user.uid.isBlank()) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }

    val path = "users/${user.uid}/files"
    val registration = firestore.collection("users")
      .document(user.uid)
      .collection("files")
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .limit(30)
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          handleFirestoreError(error, FirestoreOperationType.LIST, path)
          close(error)
          return@addSnapshotListener
        }
        val items = snapshot?.documents?.mapNotNull { it.toObject(CloudBinaryRecord::class.java) } ?: emptyList()
        trySend(items)
      }

    awaitClose { registration.remove() }
  }
}
