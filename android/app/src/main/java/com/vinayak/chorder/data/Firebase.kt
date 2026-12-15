package com.vinayak.chorder.data

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.vinayak.chorder.model.SetList
import com.vinayak.chorder.model.Song
import com.vinayak.chorder.model.setFromMap
import com.vinayak.chorder.model.songFromMap
import com.vinayak.chorder.model.toMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "Chorder"

/** Songs live in users/{uid}/songs, laid out the way the website does it. Firestore caches them for offline use. */
class FirestoreSongs(userId: String) : SongRepository {
    private val person = FirebaseFirestore.getInstance().collection("users").document(userId)
    private val collection = person.collection("songs")
    private val setLists = person.collection("setlists")

    override fun songs(): Flow<SongList> = callbackFlow {
        val listener = collection.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) close(error)
            else if (snapshot != null) {
                trySend(
                    SongList(
                        songs = snapshot.documents.map { songFromMap(it.id, it.data.orEmpty()) },
                        waitingToSync = snapshot.metadata.hasPendingWrites(),
                        fromPhone = snapshot.metadata.isFromCache,
                    ),
                )
            }
        }
        awaitClose { listener.remove() }
    }

    // Tasks finish only once the server answers, so they are never awaited: offline that could be hours.
    override fun save(song: Song, onError: () -> Unit) {
        collection.document(song.id).set(song.toMap(), SetOptions.merge())
            .addOnFailureListener { Log.e(TAG, "save refused", it); onError() }
    }

    override fun delete(id: String, onError: () -> Unit) {
        collection.document(id).delete().addOnFailureListener { Log.e(TAG, "delete refused", it); onError() }
    }

    override fun sets(): Flow<List<SetList>> = callbackFlow {
        val listener = setLists.addSnapshotListener { snapshot, error ->
            if (error != null) close(error) else if (snapshot != null) trySend(snapshot.documents.map { setFromMap(it.id, it.data.orEmpty()) })
        }
        awaitClose { listener.remove() }
    }

    override fun save(set: SetList, onError: () -> Unit) {
        setLists.document(set.id).set(set.toMap(), SetOptions.merge()).addOnFailureListener { Log.e(TAG, "set list refused", it); onError() }
    }

    override fun deleteSet(id: String, onError: () -> Unit) {
        setLists.document(id).delete().addOnFailureListener { Log.e(TAG, "delete refused", it); onError() }
    }
}

class GoogleAccounts(context: Context, private val webClientId: String) : Accounts {
    private val auth = FirebaseAuth.getInstance()
    private val credentials = CredentialManager.create(context.applicationContext)
    private val current = MutableStateFlow(auth.currentUser?.toUser())
    override val user = current.asStateFlow()

    init { auth.addAuthStateListener { current.value = it.currentUser?.toUser() } }

    override suspend fun signIn(context: Context): String? = try {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        val google = GoogleIdTokenCredential.createFrom(credentials.getCredential(context, request).credential.data)
        auth.signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "sign-in closed", e)
        null
    } catch (e: NoCredentialException) {
        Log.w(TAG, "no account", e)
        "Add a Google account to this phone, then try again."
    } catch (e: Exception) {
        Log.e(TAG, "sign-in failed", e)
        "Couldn’t sign in. Check your connection and try again."
    }

    override suspend fun signOut() {
        auth.signOut()
        runCatching { credentials.clearCredentialState(ClearCredentialStateRequest()) }
    }

    private fun FirebaseUser.toUser() = User(uid, displayName.orEmpty(), email.orEmpty())
}
