package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AgriProject
import com.example.model.CompanySettings
import com.example.model.GrievanceTicket
import com.example.model.MemberProfile
import com.example.model.ProjectTransaction
import com.example.model.ShareTransaction
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.components.formatShortDate
import com.example.ui.strings.AppLang
import com.example.ui.strings.FpoStrings
import com.example.ui.theme.MonoFontFamily

@Composable
fun ReportsAndProfileScreen(
    member: MemberProfile?,
    userContactLabel: String,
    authPhoneNumber: String,
    settings: CompanySettings,
    shareTransactions: List<ShareTransaction>,
    projects: List<AgriProject>,
    projectTransactions: List<ProjectTransaction>,
    grievances: List<GrievanceTicket>,
    isSubmitting: Boolean,
    lang: AppLang,
    strings: FpoStrings,
    onSaveMemberProfile: (String, String, String, String, String, String, Double) -> Unit,
    onSubmitGrievance: (String, String, String) -> Unit,
    onToggleLanguage: () -> Unit,
    onSignOut: () -> Unit
) {
    val defaultPhone = remember(authPhoneNumber) {
        authPhoneNumber.filter { it.isDigit() }.takeLast(10)
    }
    var fullName by remember(member?.fullName) { mutableStateOf(member?.fullName ?: "") }
    var mobile by remember(member?.mobile, defaultPhone) { mutableStateOf(member?.mobile?.ifBlank { defaultPhone } ?: defaultPhone) }
    var village by remember(member?.village) { mutableStateOf(member?.village ?: "") }
    var taluka by remember(member?.taluka) { mutableStateOf(member?.taluka ?: "") }
    var district by remember(member?.district) { mutableStateOf(member?.district ?: "") }
    var aadhaarLast4 by remember(member?.aadhaarLast4) { mutableStateOf(member?.aadhaarLast4 ?: "") }
    var landAcresText by remember(member?.landAcres) {
        mutableStateOf(if (member != null && member.landAcres > 0.0) member.landAcres.toString() else "")
    }

    LaunchedEffect(member) {
        if (member != null) {
            fullName = member.fullName
            mobile = member.mobile.ifBlank { defaultPhone }
            village = member.village
            taluka = member.taluka
            district = member.district
            aadhaarLast4 = member.aadhaarLast4
            landAcresText = if (member.landAcres > 0.0) member.landAcres.toString() else ""
        }
    }

    var ticketSubject by remember { mutableStateOf("") }
    var ticketMessage by remember { mutableStateOf("") }

    val approvedShareTotal = shareTransactions.filter { it.status == "APPROVED" }.sumOf { it.totalAmount }
    val verifiedProjectTotal = projectTransactions.filter { it.status == "VERIFIED" }.sumOf { it.amount }
    val totalFpoProjectTarget = projects.sumOf { it.targetAmount }
    val totalFpoProjectRaised = projects.sumOf { it.raisedAmount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Language & Account Header
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = member?.fullName?.ifBlank { "Farmer Member" } ?: "Farmer Member",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = userContactLabel.ifBlank { "Authenticated Member" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("profile_language_toggle")
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (lang == AppLang.MR) "English" else "मराठी")
                    }
                }
            }
        }

        // Farmer Registration & KYC Form
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.HowToReg, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.memberRegistrationTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (member != null) {
                            StatusPill(member.kycStatus)
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(strings.fullNameLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kyc_full_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = { mobile = it.filter { ch -> ch.isDigit() }.take(10) },
                            label = { Text(strings.mobileLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kyc_mobile_input")
                        )
                        OutlinedTextField(
                            value = aadhaarLast4,
                            onValueChange = { aadhaarLast4 = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text(strings.aadhaarLast4Label) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kyc_aadhaar_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = village,
                            onValueChange = { village = it },
                            label = { Text(strings.villageLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kyc_village_input")
                        )
                        OutlinedTextField(
                            value = taluka,
                            onValueChange = { taluka = it },
                            label = { Text(strings.talukaLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kyc_taluka_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = district,
                            onValueChange = { district = it },
                            label = { Text(strings.districtLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kyc_district_input")
                        )
                        OutlinedTextField(
                            value = landAcresText,
                            onValueChange = { landAcresText = it },
                            label = { Text(strings.landAcresLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kyc_land_input")
                        )
                    }

                    Button(
                        onClick = {
                            val acres = landAcresText.toDoubleOrNull() ?: 0.0
                            onSaveMemberProfile(fullName, mobile, village, taluka, district, aadhaarLast4, acres)
                        },
                        enabled = !isSubmitting && fullName.trim().length >= 2 && mobile.trim().length >= 10 && village.trim().length >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_member_kyc_button")
                    ) {
                        Text(strings.saveRegistration, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Annual Financial Report
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.annualFinancialReportTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    HorizontalDivider()
                    ReportStatRow("Company", settings.companyName)
                    ReportStatRow("Registration No.", settings.registrationNo)
                    ReportStatRow("My Approved Share Capital", formatInr(approvedShareTotal))
                    ReportStatRow("My Verified Project Investment", formatInr(verifiedProjectTotal))
                    ReportStatRow("FPO Projects Total Raised", formatInr(totalFpoProjectRaised))
                    ReportStatRow("FPO Projects Total Target", formatInr(totalFpoProjectTarget))
                }
            }
        }

        // Grievance & Support Desk
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.grievanceSupportTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Helpline: ${settings.helplinePhone}  •  ${settings.supportEmail}\n${settings.officeAddress}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = ticketSubject,
                        onValueChange = { ticketSubject = it },
                        label = { Text(if (lang == AppLang.MR) "विषय" else "Subject") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grievance_subject_input")
                    )
                    OutlinedTextField(
                        value = ticketMessage,
                        onValueChange = { ticketMessage = it },
                        label = { Text(if (lang == AppLang.MR) "संदेश / तक्रार" else "Message / Grievance") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grievance_message_input")
                    )
                    Button(
                        onClick = {
                            onSubmitGrievance("GENERAL", ticketSubject, ticketMessage)
                            if (ticketSubject.trim().length >= 3 && ticketMessage.trim().length >= 5) {
                                ticketSubject = ""
                                ticketMessage = ""
                            }
                        },
                        enabled = !isSubmitting && ticketSubject.trim().length >= 3 && ticketMessage.trim().length >= 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_grievance_button")
                    ) {
                        Text(strings.submitGrievance)
                    }
                }
            }
        }

        if (grievances.isNotEmpty()) {
            items(grievances, key = { it.id }) { ticket ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusPill(ticket.status)
                        }
                        Text(ticket.message, style = MaterialTheme.typography.bodySmall)
                        if (ticket.adminReply.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "FPO Reply: ${ticket.adminReply}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        Text(
                            text = formatShortDate(ticket.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.signOutLabel, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ReportStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
