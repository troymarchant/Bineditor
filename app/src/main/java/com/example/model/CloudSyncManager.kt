package com.example.model

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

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

data class CloudBookmarkRecord(
  val bookmarkId: String = "",
  val userId: String = "",
  val fileName: String = "",
  val offset: Int = 0,
  val label: String = "",
  val note: String = "",
  val timestamp: Long = System.currentTimeMillis(),
)

class CloudSyncManager(private val context: Context) {

  private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

  // Named database ID mandatory per firebase-firestore-android skill
  private val firestore: FirebaseFirestore by lazy {
    val dbId = context.getString(R.string.firestore_database_id)
    FirebaseFirestore.getInstance(dbId)
  }

  val currentUser: FirebaseUser?
    get() = auth.currentUser

  /**
   * Performs interactive Google Sign-In via Jetpack CredentialManager.
   */
  suspend fun signInWithGoogle(): Result<FirebaseUser> {
    return try {
      val credentialManager = CredentialManager.create(context)
      val serverClientId = context.getString(R.string.default_web_client_id)

      val googleIdOption = GetSignInWithGoogleOption.Builder(serverClientId)
        .build()

      val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

      val result = credentialManager.getCredential(context = context, request = request)
      val credential = result.credential

      if (credential is androidx.credentials.CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val authCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        val authResult = auth.signInWithCredential(authCredential).await()
        val user = authResult.user ?: throw IllegalStateException("Firebase user was null after sign in")
        Result.success(user)
      } else {
        Result.failure(IllegalStateException("Unsupported credential type: ${credential.type}"))
      }
    } catch (e: GetCredentialCancellationException) {
      Result.failure(e)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun signOut() {
    auth.signOut()
  }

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
    val user = auth.currentUser ?: return Result.failure(IllegalStateException("User not signed in"))
    val fileId = "file_${fileName.replace(".", "_")}_${data.size}"

    val scalarsText = profile?.scalars?.take(8)?.joinToString(", ") { "${it.title}: ${it.formattedString}" } ?: ""

    val record = CloudBinaryRecord(
      fileId = fileId,
      userId = user.uid,
      fileName = fileName,
      fileSizeBytes = data.size,
      crc32Hex = stats?.crc32Hex ?: "",
      sha256Hex = stats?.sha256Hex ?: "",
      entropy = stats?.entropy ?: 0.0,
      ecmFamily = profile?.ecmFamily ?: "Raw Binary",
      xdfProfileName = profile?.name ?: "",
      scalarsSummary = scalarsText,
      notes = notes,
      updatedAt = System.currentTimeMillis()
    )

    return try {
      firestore.collection("users")
        .document(user.uid)
        .collection("files")
        .document(fileId)
        .set(record, SetOptions.merge())
        .await()

      Result.success(fileId)
    } catch (e: Exception) {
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
    val user = auth.currentUser ?: return Result.failure(IllegalStateException("User not signed in"))
    val bookmarkId = "bm_${offset}_${System.currentTimeMillis()}"

    val record = CloudBookmarkRecord(
      bookmarkId = bookmarkId,
      userId = user.uid,
      fileName = fileName,
      offset = offset,
      label = label,
      note = note,
      timestamp = System.currentTimeMillis()
    )

    return try {
      firestore.collection("users")
        .document(user.uid)
        .collection("bookmarks")
        .document(bookmarkId)
        .set(record)
        .await()
      Result.success(bookmarkId)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  /**
   * Listens to cloud-synced files for the current user.
   */
  fun observeSyncedFiles(): Flow<List<CloudBinaryRecord>> = callbackFlow {
    val user = auth.currentUser
    if (user == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }

    val registration = firestore.collection("users")
      .document(user.uid)
      .collection("files")
      .orderBy("updatedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
      .limit(30)
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          trySend(emptyList())
          return@addSnapshotListener
        }
        val items = snapshot?.documents?.mapNotNull { it.toObject(CloudBinaryRecord::class.java) } ?: emptyList()
        trySend(items)
      }

    awaitClose { registration.remove() }
  }
}
