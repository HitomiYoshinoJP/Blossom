package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.BrandFitEntry
import com.example.data.model.FitScanRecord
import com.example.data.model.UserFitProfile
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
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

class FitPassportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUserProfile(userId: String): Flow<UserFitProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserFitProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeFitScans(userId: String): Flow<List<FitScanRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/fitScans"
        emitAll(
            db.collection("users").document(userId).collection("fitScans")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FitScanRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<FitScanRecord> { it.pinned }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBrandDiary(userId: String): Flow<List<BrandFitEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/brandDiary"
        emitAll(
            db.collection("users").document(userId).collection("brandDiary")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BrandFitEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(profile: UserFitProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val safeHeight = profile.heightCm.coerceIn(120.0, 220.0)
            val safeName = profile.displayName.trim().take(60)
            val safeCurrentSize = profile.currentBraSize.trim().take(16)
            val safeConcerns = profile.fitConcerns.map { it.trim().take(140) }.distinct().take(8)

            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = mapOf<String, Any>(
                    "displayName" to safeName,
                    "heightCm" to safeHeight,
                    "unitSystem" to profile.unitSystem,
                    "preferredRegion" to profile.preferredRegion,
                    "currentBraSize" to safeCurrentSize,
                    "fitConcerns" to safeConcerns,
                    "frameAnatomy" to profile.frameAnatomy,
                    "hrtStage" to profile.hrtStage,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "heightCm" to safeHeight,
                    "unitSystem" to profile.unitSystem,
                    "preferredRegion" to profile.preferredRegion,
                    "currentBraSize" to safeCurrentSize,
                    "fitConcerns" to safeConcerns,
                    "frameAnatomy" to profile.frameAnatomy,
                    "hrtStage" to profile.hrtStage,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveFitScan(scan: FitScanRecord): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/fitScans"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("fitScans").document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "usSize" to scan.usSize.trim().take(12).ifBlank { "34C" },
                "ukSize" to scan.ukSize.trim().take(12).ifBlank { "34C" },
                "euSize" to scan.euSize.trim().take(12).ifBlank { "75C" },
                "frSize" to scan.frSize.trim().take(12).ifBlank { "90C" },
                "auSize" to scan.auSize.trim().take(12).ifBlank { "12C" },
                "jpSize" to scan.jpSize.trim().take(12).ifBlank { "C75" },
                "sisterSizeUp" to scan.sisterSizeUp.trim().take(12).ifBlank { "36B" },
                "sisterSizeDown" to scan.sisterSizeDown.trim().take(12).ifBlank { "32D" },
                "bandInches" to scan.bandInches.coerceIn(24.0, 56.0),
                "bustInches" to scan.bustInches.coerceIn(26.0, 70.0),
                "underbustCm" to scan.underbustCm.coerceIn(58.0, 145.0),
                "overbustCm" to scan.overbustCm.coerceIn(65.0, 180.0),
                "confidenceScore" to scan.confidenceScore.coerceIn(0L, 100L),
                "captureMode" to scan.captureMode,
                "breastShape" to scan.breastShape,
                "projectionLevel" to scan.projectionLevel,
                "rootWidth" to scan.rootWidth,
                "fullnessBalance" to scan.fullnessBalance,
                "aiSummary" to scan.aiSummary.trim().take(1200).ifBlank { "AI sizing analysis completed." },
                "recommendedStyles" to scan.recommendedStyles.map { it.trim().take(140) }.filter { it.isNotEmpty() }.take(6),
                "fitDiagnosisNotes" to scan.fitDiagnosisNotes.map { it.trim().take(140) }.filter { it.isNotEmpty() }.take(6),
                "cvQualitySummary" to scan.cvQualitySummary.trim().take(300),
                "userNotes" to scan.userNotes.trim().take(500),
                "pinned" to scan.pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFitScanNotesAndPin(
        scanId: String,
        userNotes: String? = null,
        pinned: Boolean? = null,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/fitScans/$scanId"
        return try {
            val uid = requireUserId()
            require(scanId.isNotBlank()) { "Scan ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("fitScans").document(scanId)
            docPath = docRef.path
            val updateMap = buildMap<String, Any> {
                if (userNotes != null) put("userNotes", userNotes.trim().take(500))
                if (pinned != null) put("pinned", pinned)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFitScan(scanId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/fitScans/$scanId"
        return try {
            val uid = requireUserId()
            require(scanId.isNotBlank()) { "Scan ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("fitScans").document(scanId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addBrandEntry(entry: BrandFitEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/brandDiary"
        return try {
            val uid = requireUserId()
            val brand = entry.brandName.trim().take(60)
            val style = entry.styleName.trim().take(80)
            val size = entry.sizeTried.trim().take(12)
            require(brand.isNotEmpty()) { "Brand name is required." }
            require(style.isNotEmpty()) { "Style name is required." }
            require(size.length >= 2) { "Size tried must be at least 2 characters." }

            val docRef = db.collection("users").document(uid).collection("brandDiary").document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "brandName" to brand,
                "styleName" to style,
                "sizeTried" to size,
                "bandFit" to entry.bandFit,
                "cupFit" to entry.cupFit,
                "comfortRating" to entry.comfortRating.coerceIn(1L, 5L),
                "notes" to entry.notes.trim().take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBrandEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/brandDiary/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Entry ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("brandDiary").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
