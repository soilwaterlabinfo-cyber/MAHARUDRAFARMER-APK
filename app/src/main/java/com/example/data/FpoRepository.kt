package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AgriProject
import com.example.model.AuditLog
import com.example.model.CompanySettings
import com.example.model.GrievanceTicket
import com.example.model.MemberProfile
import com.example.model.ProjectTransaction
import com.example.model.ShareTransaction
import com.example.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class FpoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "soilwaterlab.info@gmail.com"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isBootstrappedAdmin(user: FirebaseUser?): Boolean {
        return user != null &&
            user.isEmailVerified &&
            user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun <T> safeSnapshotErrorCatch(
        uid: String,
        operationType: OperationType,
        path: String
    ): suspend kotlinx.coroutines.flow.FlowCollector<T>.(Throwable) -> Unit = { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureUserProfile(user: FirebaseUser, preferredLang: String = "mr"): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val role = if (isBootstrappedAdmin(user)) "admin" else "farmer"
                val displayName = user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                    ?: user.phoneNumber?.takeIf { it.isNotBlank() }
                    ?: "Farmer Member"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(100),
                    "email" to (user.email ?: "").take(150),
                    "role" to role,
                    "preferredLang" to preferredLang,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(user: FirebaseUser?): Boolean {
        if (user == null) return false
        if (isBootstrappedAdmin(user)) return true
        return try {
            val adminDoc = db.collection("admins").document(user.uid).get().await()
            adminDoc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotErrorCatch(uid, OperationType.GET, path))
        )
    }

    suspend fun updatePreferredLanguage(lang: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val validUid = requireUserId()
            require(lang == "mr" || lang == "en") { "Unsupported language" }
            db.collection("users").document(validUid)
                .update(
                    mapOf(
                        "preferredLang" to lang,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCompanySettings(): Flow<CompanySettings> = flow {
        val uid = requireUserId()
        val path = "companySettings/default"
        emitAll(
            db.collection("companySettings").document("default")
                .snapshots()
                .map { snap ->
                    snap.toObject(CompanySettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: CompanySettings()
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.GET, path))
        )
    }

    fun observeMemberProfile(userId: String): Flow<MemberProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "members/$uid"
        emitAll(
            db.collection("members").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(MemberProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotErrorCatch(uid, OperationType.GET, path))
        )
    }

    suspend fun saveMemberProfile(
        fullName: String,
        mobile: String,
        village: String,
        taluka: String,
        district: String,
        aadhaarLast4: String,
        landAcres: Double
    ): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "members/$uidPreview"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanMobile = mobile.trim().filter { it.isDigit() }
            val cleanVillage = village.trim()
            val cleanTaluka = taluka.trim()
            val cleanDistrict = district.trim()
            val cleanAadhaar = aadhaarLast4.trim().filter { it.isDigit() }.take(4)

            require(cleanName.length in 2..120) { "Full name must be 2 to 120 characters." }
            require(cleanMobile.length in 10..15) { "Enter a valid 10-digit mobile number." }
            require(cleanVillage.length in 2..100) { "Village name must be at least 2 characters." }
            require(landAcres in 0.0..10000.0) { "Land acres must be between 0 and 10,000." }

            val docRef = db.collection("members").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = mutableMapOf<String, Any>(
                    "fullName" to cleanName,
                    "mobile" to cleanMobile,
                    "village" to cleanVillage,
                    "taluka" to cleanTaluka.take(100),
                    "district" to cleanDistrict.take(100),
                    "aadhaarLast4" to cleanAadhaar,
                    "landAcres" to landAcres,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "memberNumber" to "",
                    "fullName" to cleanName,
                    "mobile" to cleanMobile,
                    "village" to cleanVillage,
                    "taluka" to cleanTaluka.take(100),
                    "district" to cleanDistrict.take(100),
                    "aadhaarLast4" to cleanAadhaar,
                    "landAcres" to landAcres,
                    "totalShares" to 0L,
                    "totalInvestedAmount" to 0L,
                    "kycStatus" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
                appendAuditLog(
                    actorUid = uid,
                    actorName = cleanName,
                    action = "MEMBER_REGISTER",
                    entityType = "members",
                    entityId = uid,
                    summary = "New farmer membership registration submitted ($cleanVillage)"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeMyShareTransactions(userId: String): Flow<List<ShareTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "shareTransactions"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ShareTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    suspend fun submitSharePurchase(
        memberName: String,
        memberNumber: String,
        sharesCount: Long,
        sharePrice: Long,
        minShares: Long,
        paymentMode: String,
        utrReference: String
    ): Result<Unit> {
        val path = "shareTransactions"
        return try {
            val uid = requireUserId()
            val cleanName = memberName.trim().ifBlank {
                auth.currentUser?.displayName ?: "Farmer Member"
            }.take(120)
            val cleanUtr = utrReference.trim()
            require(sharesCount >= minShares) { "Minimum $minShares shares required." }
            require(sharesCount <= 100000L) { "Share quantity exceeds maximum limit." }
            require(cleanUtr.length in 2..64) { "Enter a valid UTR / payment reference (2-64 chars)." }
            require(paymentMode in listOf("UPI", "BANK_TRANSFER", "CASH_RECEIPT")) { "Invalid payment mode." }

            val totalAmount = sharesCount * sharePrice
            val docRef = db.collection(path).document()
            val payload = mapOf(
                "userId" to uid,
                "memberName" to cleanName,
                "memberNumber" to memberNumber.take(32),
                "sharesCount" to sharesCount,
                "sharePrice" to sharePrice,
                "totalAmount" to totalAmount,
                "paymentMode" to paymentMode,
                "utrReference" to cleanUtr,
                "receiptNumber" to "",
                "certificateNumber" to "",
                "status" to "PENDING",
                "remarks" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            appendAuditLog(
                actorUid = uid,
                actorName = cleanName,
                action = "SHARE_PURCHASE_REQUEST",
                entityType = "shareTransactions",
                entityId = docRef.id,
                summary = "Requested $sharesCount shares (₹$totalAmount) via $paymentMode"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observePublishedProjects(): Flow<List<AgriProject>> = flow {
        val uid = requireUserId()
        val path = "projects"
        emitAll(
            db.collection(path)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AgriProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    fun observeMyProjectTransactions(userId: String): Flow<List<ProjectTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "projectTransactions"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProjectTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    suspend fun submitProjectInvestment(
        project: AgriProject,
        memberName: String,
        amount: Long,
        paymentRef: String,
        notes: String
    ): Result<Unit> {
        val path = "projectTransactions"
        return try {
            val uid = requireUserId()
            val cleanRef = paymentRef.trim()
            val cleanName = memberName.trim().ifBlank { "Farmer Member" }.take(120)
            require(project.id.isNotBlank()) { "Project ID is required." }
            require(amount >= project.minInvestment && amount >= 100L) {
                "Minimum investment for this project is ₹${project.minInvestment}."
            }
            require(cleanRef.length in 2..64) { "Enter a valid payment reference (2-64 chars)." }

            val docRef = db.collection(path).document()
            val payload = mapOf(
                "userId" to uid,
                "projectId" to project.id,
                "projectTitle" to project.titleEn.take(150),
                "memberName" to cleanName,
                "txType" to "INVESTMENT",
                "amount" to amount,
                "paymentRef" to cleanRef,
                "notes" to notes.trim().take(300),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            appendAuditLog(
                actorUid = uid,
                actorName = cleanName,
                action = "PROJECT_INVESTMENT",
                entityType = "projectTransactions",
                entityId = docRef.id,
                summary = "Submitted ₹$amount investment for ${project.titleEn}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMyGrievances(userId: String): Flow<List<GrievanceTicket>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "grievances"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GrievanceTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    suspend fun submitGrievance(
        memberName: String,
        category: String,
        subject: String,
        message: String
    ): Result<Unit> {
        val path = "grievances"
        return try {
            val uid = requireUserId()
            val cleanSubject = subject.trim()
            val cleanMessage = message.trim()
            val cleanName = memberName.trim().ifBlank { "Farmer Member" }.take(120)
            require(cleanSubject.length in 3..120) { "Subject must be 3 to 120 characters." }
            require(cleanMessage.length in 5..800) { "Message must be 5 to 800 characters." }

            val docRef = db.collection(path).document()
            val payload = mapOf(
                "userId" to uid,
                "memberName" to cleanName,
                "subject" to cleanSubject,
                "message" to cleanMessage,
                "category" to category.take(50),
                "status" to "OPEN",
                "adminReply" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Streams & Mutations ---

    fun observeAllMembers(): Flow<List<MemberProfile>> = flow {
        val uid = requireUserId()
        val path = "members"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemberProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    fun observeAllShareTransactions(): Flow<List<ShareTransaction>> = flow {
        val uid = requireUserId()
        val path = "shareTransactions"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ShareTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    fun observeAllProjects(): Flow<List<AgriProject>> = flow {
        val uid = requireUserId()
        val path = "projects"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AgriProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    fun observeAllProjectTransactions(): Flow<List<ProjectTransaction>> = flow {
        val uid = requireUserId()
        val path = "projectTransactions"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    fun observeAllGrievances(): Flow<List<GrievanceTicket>> = flow {
        val uid = requireUserId()
        val path = "grievances"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GrievanceTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        val path = "auditLogs"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch(safeSnapshotErrorCatch(uid, OperationType.LIST, path))
        )
    }

    suspend fun adminBootstrapOfficialFpoDefaults(): Result<Unit> {
        val path = "companySettings/default"
        return try {
            val uid = requireUserId()
            val settingsRef = db.collection("companySettings").document("default")
            val existingSettings = settingsRef.get().await()
            if (!existingSettings.exists()) {
                val defaults = CompanySettings()
                settingsRef.set(
                    mapOf(
                        "companyName" to defaults.companyName,
                        "sharePrice" to defaults.sharePrice,
                        "minShares" to defaults.minShares,
                        "registrationNo" to defaults.registrationNo,
                        "helplinePhone" to defaults.helplinePhone,
                        "supportEmail" to defaults.supportEmail,
                        "officeAddress" to defaults.officeAddress,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val existingProjects = db.collection("projects").limit(1).get().await()
            if (existingProjects.isEmpty) {
                val batch = db.batch()
                val seedProjects = listOf(
                    mapOf(
                        "id" to "proj_seeds_fertilizer",
                        "titleEn" to "Seeds & Fertilizer Supply",
                        "titleMr" to "बी-बियाणे व खत व्यवसाय",
                        "category" to "SEEDS",
                        "descriptionEn" to "Collective procurement of certified seeds, bio-fertilizers, and micronutrients at fair member rates.",
                        "descriptionMr" to "सभासद शेतकऱ्यांसाठी प्रमाणित बी-बियाणे, खते व सूक्ष्म अन्नद्रव्यांची रास्त दरात उपलब्धता.",
                        "targetAmount" to 500000L,
                        "raisedAmount" to 0L,
                        "minInvestment" to 500L,
                        "expectedReturnLabel" to "10-14% Annual Patronage",
                        "utilizationSummary" to "70% input procurement, 20% village depot logistics, 10% quality testing.",
                        "status" to "ACTIVE",
                        "published" to true,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    mapOf(
                        "id" to "proj_agri_trading",
                        "titleEn" to "Agri Produce Trading",
                        "titleMr" to "कृषी माल खरेदी-विक्री",
                        "category" to "TRADING",
                        "descriptionEn" to "Direct MSP & mandi aggregation of soybean, pulses, and grains eliminating middlemen.",
                        "descriptionMr" to "सोयाबीन, तूर, हरभरा व धान्याची थेट खरेदी-विक्री करून शेतकऱ्यांना योग्य बाजारभाव.",
                        "targetAmount" to 1000000L,
                        "raisedAmount" to 0L,
                        "minInvestment" to 1000L,
                        "expectedReturnLabel" to "Direct Price Benefit + Bonus",
                        "utilizationSummary" to "80% procurement working capital, 15% grading & weighing, 5% market transport.",
                        "status" to "ACTIVE",
                        "published" to true,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    mapOf(
                        "id" to "proj_warehouse_storage",
                        "titleEn" to "Warehouse & Godown Unit",
                        "titleMr" to "वेअरहाऊस व गोदाम प्रकल्प",
                        "category" to "WAREHOUSE",
                        "descriptionEn" to "Scientific grain storage and pledge-loan readiness so farmers never sell in distress.",
                        "descriptionMr" to "शेतमाल साठवणुकीसाठी आधुनिक गोदाम व तारण कर्ज सुविधा.",
                        "targetAmount" to 1500000L,
                        "raisedAmount" to 0L,
                        "minInvestment" to 1000L,
                        "expectedReturnLabel" to "12% Rental Surplus Share",
                        "utilizationSummary" to "75% civil & racking infrastructure, 15% moisture control, 10% insurance & security.",
                        "status" to "ACTIVE",
                        "published" to true,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    mapOf(
                        "id" to "proj_agro_processing",
                        "titleEn" to "Agro Processing & Dal Mill",
                        "titleMr" to "कृषी प्रक्रिया उद्योग",
                        "category" to "PROCESSING",
                        "descriptionEn" to "Value-added pulse milling, cleaning, grading, and branded retail packaging.",
                        "descriptionMr" to "डाळ मिल, स्वच्छता व ग्रेडिंग युनिटद्वारे शेतमालाचे मूल्यवर्धन व ब्रँडेड पॅकेजिंग.",
                        "targetAmount" to 1200000L,
                        "raisedAmount" to 0L,
                        "minInvestment" to 1000L,
                        "expectedReturnLabel" to "14-16% Value-Add Margin",
                        "utilizationSummary" to "65% machinery setup, 25% packaging line, 10% FSSAI compliance.",
                        "status" to "ACTIVE",
                        "published" to true,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    mapOf(
                        "id" to "proj_organic_carbon",
                        "titleEn" to "Organic Farming & Carbon Credits",
                        "titleMr" to "सेंद्रिय शेती व कार्बन क्रेडिट उपक्रम",
                        "category" to "ORGANIC",
                        "descriptionEn" to "Regenerative farming certification, organic input kits, and soil carbon credit revenue sharing.",
                        "descriptionMr" to "सेंद्रिय शेती प्रमाणीकरण, जैविक निविष्ठा व कार्बन क्रेडिटद्वारे अतिरिक्त उत्पन्न.",
                        "targetAmount" to 600000L,
                        "raisedAmount" to 0L,
                        "minInvestment" to 500L,
                        "expectedReturnLabel" to "Carbon Credit Payout + Premium",
                        "utilizationSummary" to "50% soil testing & MRV audit, 35% bio-input kits, 15% farmer training.",
                        "status" to "ACTIVE",
                        "published" to true,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                seedProjects.forEach { projMap ->
                    val docId = projMap["id"] as String
                    val payload = projMap.filterKeys { it != "id" }
                    batch.set(db.collection("projects").document(docId), payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateCompanySettings(
        sharePrice: Long,
        minShares: Long,
        registrationNo: String,
        helplinePhone: String,
        supportEmail: String,
        officeAddress: String
    ): Result<Unit> {
        val path = "companySettings/default"
        return try {
            val uid = requireUserId()
            require(sharePrice in 10L..10000L) { "Share price must be between ₹10 and ₹10,000." }
            require(minShares in listOf(1L, 5L, 10L, 20L, 50L)) { "Minimum shares must be 1, 5, 10, 20, or 50." }

            val docRef = db.collection("companySettings").document("default")
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "companyName" to "MAHARUDRA FARMER PRODUCER COMPANY LIMITED",
                        "sharePrice" to sharePrice,
                        "minShares" to minShares,
                        "registrationNo" to registrationNo.trim().take(64),
                        "helplinePhone" to helplinePhone.trim().take(20),
                        "supportEmail" to supportEmail.trim().take(120),
                        "officeAddress" to officeAddress.trim().take(250),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "companyName" to "MAHARUDRA FARMER PRODUCER COMPANY LIMITED",
                        "sharePrice" to sharePrice,
                        "minShares" to minShares,
                        "registrationNo" to registrationNo.trim().take(64),
                        "helplinePhone" to helplinePhone.trim().take(20),
                        "supportEmail" to supportEmail.trim().take(120),
                        "officeAddress" to officeAddress.trim().take(250),
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            appendAuditLog(
                actorUid = uid,
                actorName = auth.currentUser?.displayName ?: "Admin",
                action = "SETTINGS_UPDATE",
                entityType = "companySettings",
                entityId = "default",
                summary = "Updated share policy: ₹$sharePrice/share, min $minShares shares (₹${sharePrice * minShares})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReviewMemberKyc(
        member: MemberProfile,
        approve: Boolean,
        assignedNumber: String
    ): Result<Unit> {
        val path = "members/${member.id}"
        return try {
            val uid = requireUserId()
            val newStatus = if (approve) "APPROVED" else "REJECTED"
            val finalNumber = if (approve) {
                assignedNumber.trim().ifBlank {
                    "MRF-${(100 + (member.id.hashCode().let { kotlin.math.abs(it) % 900 })).toString().padStart(5, '0')}"
                }.take(32)
            } else {
                member.memberNumber
            }

            db.collection("members").document(member.id)
                .update(
                    mapOf(
                        "kycStatus" to newStatus,
                        "memberNumber" to finalNumber,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            appendAuditLog(
                actorUid = uid,
                actorName = auth.currentUser?.displayName ?: "Admin",
                action = "KYC_$newStatus",
                entityType = "members",
                entityId = member.id,
                summary = "Member ${member.fullName} KYC $newStatus ($finalNumber)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReviewShareTransaction(
        tx: ShareTransaction,
        approve: Boolean,
        remarks: String
    ): Result<Unit> {
        val path = "shareTransactions/${tx.id}"
        return try {
            val uid = requireUserId()
            val newStatus = if (approve) "APPROVED" else "REJECTED"
            val suffix = tx.id.takeLast(6).uppercase()
            val receiptNo = if (approve) tx.receiptNumber.ifBlank { "REC-2026-$suffix" } else ""
            val certNo = if (approve) tx.certificateNumber.ifBlank { "MRF-CERT-$suffix" } else ""

            val memberRef = db.collection("members").document(tx.userId)
            val memberSnap = memberRef.get().await()
            val resolvedMemberNumber = if (memberSnap.exists()) {
                val existingNum = memberSnap.getString("memberNumber").orEmpty()
                existingNum.ifBlank {
                    if (approve) "MRF-${kotlin.math.abs(tx.userId.hashCode() % 90000 + 10000)}" else ""
                }
            } else {
                tx.memberNumber
            }

            val batch = db.batch()
            val txRef = db.collection("shareTransactions").document(tx.id)
            batch.update(
                txRef,
                mapOf(
                    "status" to newStatus,
                    "receiptNumber" to receiptNo,
                    "certificateNumber" to certNo,
                    "memberNumber" to resolvedMemberNumber,
                    "remarks" to remarks.trim().take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approve && memberSnap.exists()) {
                val memberUpdates = mutableMapOf<String, Any>(
                    "totalShares" to FieldValue.increment(tx.sharesCount),
                    "totalInvestedAmount" to FieldValue.increment(tx.totalAmount),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (memberSnap.getString("memberNumber").isNullOrBlank() && resolvedMemberNumber.isNotBlank()) {
                    memberUpdates["memberNumber"] = resolvedMemberNumber
                    memberUpdates["kycStatus"] = "APPROVED"
                }
                batch.update(memberRef, memberUpdates)
            }
            batch.commit().await()

            appendAuditLog(
                actorUid = uid,
                actorName = auth.currentUser?.displayName ?: "Admin",
                action = "SHARE_$newStatus",
                entityType = "shareTransactions",
                entityId = tx.id,
                summary = "Share Tx ${tx.sharesCount} shares (₹${tx.totalAmount}) for ${tx.memberName}: $newStatus"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminVerifyProjectTransaction(
        ptx: ProjectTransaction,
        verify: Boolean,
        notes: String
    ): Result<Unit> {
        val path = "projectTransactions/${ptx.id}"
        return try {
            val uid = requireUserId()
            val newStatus = if (verify) "VERIFIED" else "REJECTED"
            val batch = db.batch()
            batch.update(
                db.collection("projectTransactions").document(ptx.id),
                mapOf(
                    "status" to newStatus,
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (verify && ptx.txType == "INVESTMENT") {
                batch.update(
                    db.collection("projects").document(ptx.projectId),
                    mapOf(
                        "raisedAmount" to FieldValue.increment(ptx.amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            appendAuditLog(
                actorUid = uid,
                actorName = auth.currentUser?.displayName ?: "Admin",
                action = "PROJECT_TX_$newStatus",
                entityType = "projectTransactions",
                entityId = ptx.id,
                summary = "${ptx.txType} ₹${ptx.amount} on ${ptx.projectTitle}: $newStatus"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminAddProjectAccountEntry(
        project: AgriProject,
        txType: String,
        amount: Long,
        paymentRef: String,
        notes: String
    ): Result<Unit> {
        val path = "projectTransactions"
        return try {
            val uid = requireUserId()
            require(txType in listOf("EXPENSE", "REVENUE")) { "Must be EXPENSE or REVENUE." }
            require(amount >= 100L) { "Amount must be at least ₹100." }
            val docRef = db.collection(path).document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "projectId" to project.id,
                    "projectTitle" to project.titleEn.take(150),
                    "memberName" to (auth.currentUser?.displayName ?: "FPO Accounts"),
                    "txType" to txType,
                    "amount" to amount,
                    "paymentRef" to paymentRef.trim().ifBlank { "VCH-${System.currentTimeMillis() % 100000}" }.take(64),
                    "notes" to notes.trim().take(300),
                    "status" to "VERIFIED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                actorUid = uid,
                actorName = auth.currentUser?.displayName ?: "Admin",
                action = "ACCOUNT_$txType",
                entityType = "projectTransactions",
                entityId = docRef.id,
                summary = "Logged $txType ₹$amount for ${project.titleEn}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminCreateProject(
        titleEn: String,
        titleMr: String,
        category: String,
        descriptionEn: String,
        descriptionMr: String,
        targetAmount: Long,
        minInvestment: Long,
        expectedReturnLabel: String,
        utilizationSummary: String
    ): Result<Unit> {
        val path = "projects"
        return try {
            val uid = requireUserId()
            require(titleEn.trim().length >= 2 && titleMr.trim().length >= 2) { "Enter both English & Marathi titles." }
            require(targetAmount >= 1000L) { "Target amount must be at least ₹1,000." }
            val docRef = db.collection(path).document()
            docRef.set(
                mapOf(
                    "titleEn" to titleEn.trim().take(120),
                    "titleMr" to titleMr.trim().take(120),
                    "category" to category.take(40),
                    "descriptionEn" to descriptionEn.trim().take(600),
                    "descriptionMr" to descriptionMr.trim().take(600),
                    "targetAmount" to targetAmount,
                    "raisedAmount" to 0L,
                    "minInvestment" to minInvestment.coerceAtLeast(100L),
                    "expectedReturnLabel" to expectedReturnLabel.trim().take(100),
                    "utilizationSummary" to utilizationSummary.trim().take(300),
                    "status" to "ACTIVE",
                    "published" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                actorUid = uid,
                actorName = auth.currentUser?.displayName ?: "Admin",
                action = "PROJECT_CREATE",
                entityType = "projects",
                entityId = docRef.id,
                summary = "Published project: $titleEn (Target ₹$targetAmount)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveGrievance(ticketId: String, reply: String): Result<Unit> {
        val path = "grievances/$ticketId"
        return try {
            val uid = requireUserId()
            require(reply.trim().isNotBlank()) { "Enter a reply message." }
            db.collection("grievances").document(ticketId)
                .update(
                    mapOf(
                        "status" to "RESOLVED",
                        "adminReply" to reply.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            appendAuditLog(
                actorUid = uid,
                actorName = auth.currentUser?.displayName ?: "Admin",
                action = "GRIEVANCE_RESOLVED",
                entityType = "grievances",
                entityId = ticketId,
                summary = "Resolved grievance ticket $ticketId"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun appendAuditLog(
        actorUid: String,
        actorName: String,
        action: String,
        entityType: String,
        entityId: String,
        summary: String
    ) {
        try {
            db.collection("auditLogs").document().set(
                mapOf(
                    "actorUid" to actorUid.take(128),
                    "actorName" to actorName.ifBlank { "Member" }.take(120),
                    "action" to action.take(60),
                    "entityType" to entityType.take(60),
                    "entityId" to entityId.take(128),
                    "summary" to summary.take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "auditLogs")
        }
    }
}
