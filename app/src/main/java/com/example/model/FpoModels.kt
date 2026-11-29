package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class KycStatus {
    PENDING, APPROVED, REJECTED;
    companion object {
        fun fromRaw(raw: String?): KycStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class ShareTxStatus {
    PENDING, APPROVED, REJECTED;
    companion object {
        fun fromRaw(raw: String?): ShareTxStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class PaymentMode {
    UPI, BANK_TRANSFER, CASH_RECEIPT;
    companion object {
        fun fromRaw(raw: String?): PaymentMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UPI
    }
}

enum class ProjectStatus {
    ACTIVE, COMPLETED, UPCOMING;
    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class ProjectTxType {
    INVESTMENT, EXPENSE, REVENUE;
    companion object {
        fun fromRaw(raw: String?): ProjectTxType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INVESTMENT
    }
}

enum class ProjectTxStatus {
    PENDING, VERIFIED, REJECTED;
    companion object {
        fun fromRaw(raw: String?): ProjectTxStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class GrievanceStatus {
    OPEN, RESOLVED;
    companion object {
        fun fromRaw(raw: String?): GrievanceStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "farmer",
    val preferredLang: String = "mr",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberNumber: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val village: String = "",
    val taluka: String = "",
    val district: String = "",
    val aadhaarLast4: String = "",
    val landAcres: Double = 0.0,
    val totalShares: Long = 0L,
    val totalInvestedAmount: Long = 0L,
    val kycStatus: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanySettings(
    @DocumentId val id: String = "",
    val companyName: String = "MAHARUDRA FARMER PRODUCER COMPANY LIMITED",
    val sharePrice: Long = 100L,
    val minShares: Long = 10L,
    val registrationNo: String = "CIN-U01100MH2026PTC000125",
    val helplinePhone: String = "+91 98000 00125",
    val supportEmail: String = "support@maharudrafpo.in",
    val officeAddress: String = "Krishi Bhavan, Taluka Agro Market Yard, Maharashtra",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShareTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val memberNumber: String = "",
    val sharesCount: Long = 0L,
    val sharePrice: Long = 100L,
    val totalAmount: Long = 0L,
    val paymentMode: String = "UPI",
    val utrReference: String = "",
    val receiptNumber: String = "",
    val certificateNumber: String = "",
    val status: String = "PENDING",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgriProject(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleMr: String = "",
    val category: String = "SEEDS",
    val descriptionEn: String = "",
    val descriptionMr: String = "",
    val targetAmount: Long = 0L,
    val raisedAmount: Long = 0L,
    val minInvestment: Long = 500L,
    val expectedReturnLabel: String = "",
    val utilizationSummary: String = "",
    val status: String = "ACTIVE",
    val published: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val memberName: String = "",
    val txType: String = "INVESTMENT",
    val amount: Long = 0L,
    val paymentRef: String = "",
    val notes: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GrievanceTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val subject: String = "",
    val message: String = "",
    val category: String = "GENERAL",
    val status: String = "OPEN",
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
