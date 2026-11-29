package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FpoRepository
import com.example.model.AgriProject
import com.example.model.AuditLog
import com.example.model.CompanySettings
import com.example.model.GrievanceTicket
import com.example.model.MemberProfile
import com.example.model.ProjectTransaction
import com.example.model.ShareTransaction
import com.example.model.UserAccount
import com.example.ui.strings.AppLang
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class FpoViewModel(
    private val repository: FpoRepository,
    private val currentUserId: String,
    private val firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isAdminMode = MutableStateFlow(false)
    val isAdminMode: StateFlow<Boolean> = _isAdminMode.asStateFlow()

    private val _langOverride = MutableStateFlow<AppLang?>(null)
    val currentLang: StateFlow<AppLang> = _langOverride.asStateFlow().let { overrideFlow ->
        overrideFlow.map { it ?: AppLang.MR }
            .stateIn(viewModelScope, SharingStarted.Eagerly, AppLang.MR)
    }

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val userAccountState: StateFlow<UiState<UserAccount?>> =
        repository.observeUserAccount(currentUserId).toUiState("user account")

    val companySettingsState: StateFlow<UiState<CompanySettings>> =
        repository.observeCompanySettings().toUiState("company settings")

    val memberProfileState: StateFlow<UiState<MemberProfile?>> =
        repository.observeMemberProfile(currentUserId).toUiState("member profile")

    val myShareTransactionsState: StateFlow<UiState<List<ShareTransaction>>> =
        repository.observeMyShareTransactions(currentUserId).toUiState("share transactions")

    val publishedProjectsState: StateFlow<UiState<List<AgriProject>>> =
        repository.observePublishedProjects().toUiState("projects")

    val myProjectTransactionsState: StateFlow<UiState<List<ProjectTransaction>>> =
        repository.observeMyProjectTransactions(currentUserId).toUiState("project investments")

    val myGrievancesState: StateFlow<UiState<List<GrievanceTicket>>> =
        repository.observeMyGrievances(currentUserId).toUiState("grievances")

    // Admin-only reactive streams: never attached unless isAdmin resolves true
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allMembersState: StateFlow<UiState<List<MemberProfile>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllMembers().map { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .unwrapFirestoreErrors("all members")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allShareTransactionsState: StateFlow<UiState<List<ShareTransaction>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllShareTransactions().map { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .unwrapFirestoreErrors("all share transactions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allProjectsAdminState: StateFlow<UiState<List<AgriProject>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllProjects().map { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .unwrapFirestoreErrors("all projects")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allProjectTransactionsState: StateFlow<UiState<List<ProjectTransaction>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllProjectTransactions().map { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .unwrapFirestoreErrors("all project transactions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allGrievancesState: StateFlow<UiState<List<GrievanceTicket>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllGrievances().map { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .unwrapFirestoreErrors("all grievances")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAuditLogs().map { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .unwrapFirestoreErrors("audit logs")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    init {
        viewModelScope.launch {
            if (firebaseUser != null) {
                repository.ensureUserProfile(firebaseUser)
                val admin = repository.checkIsAdmin(firebaseUser)
                _isAdmin.value = admin
                if (admin) {
                    repository.adminBootstrapOfficialFpoDefaults()
                }
            }
        }
        viewModelScope.launch {
            userAccountState.collect { state ->
                if (state is UiState.Success && state.data != null && _langOverride.value == null) {
                    _langOverride.value = AppLang.fromCode(state.data.preferredLang)
                }
            }
        }
    }

    fun toggleLanguage() {
        val next = if (currentLang.value == AppLang.MR) AppLang.EN else AppLang.MR
        _langOverride.value = next
        viewModelScope.launch {
            repository.updatePreferredLanguage(next.code)
        }
    }

    fun setAdminMode(enabled: Boolean) {
        if (_isAdmin.value) {
            _isAdminMode.value = enabled
        }
    }

    fun saveMemberProfile(
        fullName: String,
        mobile: String,
        village: String,
        taluka: String,
        district: String,
        aadhaarLast4: String,
        landAcres: Double,
        onSuccess: () -> Unit = {}
    ) {
        launchAction(
            successMsg = if (currentLang.value == AppLang.MR) "सभासद माहिती जतन झाली!" else "Member registration saved!",
            onSuccess = onSuccess
        ) {
            repository.saveMemberProfile(fullName, mobile, village, taluka, district, aadhaarLast4, landAcres)
        }
    }

    fun submitSharePurchase(
        memberName: String,
        memberNumber: String,
        sharesCount: Long,
        sharePrice: Long,
        minShares: Long,
        paymentMode: String,
        utrReference: String,
        onSuccess: () -> Unit = {}
    ) {
        launchAction(
            successMsg = if (currentLang.value == AppLang.MR) "शेअर खरेदी विनंती पाठवली!" else "Share purchase request submitted!",
            onSuccess = onSuccess
        ) {
            repository.submitSharePurchase(memberName, memberNumber, sharesCount, sharePrice, minShares, paymentMode, utrReference)
        }
    }

    fun submitProjectInvestment(
        project: AgriProject,
        memberName: String,
        amount: Long,
        paymentRef: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        launchAction(
            successMsg = if (currentLang.value == AppLang.MR) "प्रकल्प गुंतवणूक नोंदवली!" else "Project investment submitted!",
            onSuccess = onSuccess
        ) {
            repository.submitProjectInvestment(project, memberName, amount, paymentRef, notes)
        }
    }

    fun submitGrievance(
        memberName: String,
        category: String,
        subject: String,
        message: String,
        onSuccess: () -> Unit = {}
    ) {
        launchAction(
            successMsg = if (currentLang.value == AppLang.MR) "तक्रार / चौकशी नोंदवली!" else "Grievance submitted!",
            onSuccess = onSuccess
        ) {
            repository.submitGrievance(memberName, category, subject, message)
        }
    }

    // --- Admin Actions ---

    fun adminBootstrapCatalog() {
        launchAction("FPO catalog & settings initialized.") {
            repository.adminBootstrapOfficialFpoDefaults()
        }
    }

    fun adminUpdateCompanySettings(
        sharePrice: Long,
        minShares: Long,
        registrationNo: String,
        helplinePhone: String,
        supportEmail: String,
        officeAddress: String
    ) {
        launchAction("Company share policy updated (Min $minShares shares = ₹${sharePrice * minShares}).") {
            repository.adminUpdateCompanySettings(sharePrice, minShares, registrationNo, helplinePhone, supportEmail, officeAddress)
        }
    }

    fun adminReviewMemberKyc(member: MemberProfile, approve: Boolean, assignedNumber: String) {
        launchAction(if (approve) "Member KYC approved." else "Member KYC rejected.") {
            repository.adminReviewMemberKyc(member, approve, assignedNumber)
        }
    }

    fun adminReviewShareTransaction(tx: ShareTransaction, approve: Boolean, remarks: String) {
        launchAction(if (approve) "Share payment approved & certificate issued." else "Share payment rejected.") {
            repository.adminReviewShareTransaction(tx, approve, remarks)
        }
    }

    fun adminVerifyProjectTransaction(ptx: ProjectTransaction, verify: Boolean, notes: String) {
        launchAction(if (verify) "Project entry verified." else "Project entry rejected.") {
            repository.adminVerifyProjectTransaction(ptx, verify, notes)
        }
    }

    fun adminAddProjectAccountEntry(project: AgriProject, txType: String, amount: Long, paymentRef: String, notes: String) {
        launchAction("Account ledger entry saved.") {
            repository.adminAddProjectAccountEntry(project, txType, amount, paymentRef, notes)
        }
    }

    fun adminCreateProject(
        titleEn: String,
        titleMr: String,
        category: String,
        descriptionEn: String,
        descriptionMr: String,
        targetAmount: Long,
        minInvestment: Long,
        expectedReturnLabel: String,
        utilizationSummary: String,
        onSuccess: () -> Unit = {}
    ) {
        launchAction("New agri project published.", onSuccess) {
            repository.adminCreateProject(titleEn, titleMr, category, descriptionEn, descriptionMr, targetAmount, minInvestment, expectedReturnLabel, utilizationSummary)
        }
    }

    fun adminResolveGrievance(ticketId: String, reply: String) {
        launchAction("Grievance marked resolved.") {
            repository.adminResolveGrievance(ticketId, reply)
        }
    }

    private fun launchAction(
        successMsg: String,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = block()
                res.onSuccess {
                    _events.tryEmit(successMsg)
                    onSuccess()
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Operation failed")
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .unwrapFirestoreErrors(label)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun <T> Flow<UiState<T>>.unwrapFirestoreErrors(label: String): Flow<UiState<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
        }

    private companion object {
        const val TAG = "FpoViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
