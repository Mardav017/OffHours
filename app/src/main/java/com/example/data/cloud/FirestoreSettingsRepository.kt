package com.example.data.cloud

import android.content.Context
import com.example.core.model.ScheduleSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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

class FirestoreSettingsRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(FirestoreClientProvider.get(context))

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync settings.")

    private fun settingsDoc(uid: String) =
        db.collection("users").document(uid).collection("settings").document("preferences")

    fun observeSettings(): Flow<ScheduleSettings> = flow {
        val uid = requireUserId()
        val docRef = settingsDoc(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        ScheduleSettings()
                    } else {
                        snapshot.toObject(
                            FirestoreSettingsDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.toDomain() ?: ScheduleSettings()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun getSettingsOnce(): ScheduleSettings {
        val uid = auth.currentUser?.uid ?: return ScheduleSettings()
        val docRef = settingsDoc(uid)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) ScheduleSettings()
            else snap.toObject(
                FirestoreSettingsDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.toDomain() ?: ScheduleSettings()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            ScheduleSettings()
        }
    }

    suspend fun saveSettings(settings: ScheduleSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = settingsDoc(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(settings.toCreateMap(uid)).await()
            } else {
                docRef.update(settings.toUpdateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
