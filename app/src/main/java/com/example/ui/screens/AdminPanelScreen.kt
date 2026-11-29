package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.model.AuditLog
import com.example.model.CompanySettings
import com.example.model.GrievanceTicket
import com.example.model.MemberProfile
import com.example.model.ProjectTransaction
import com.example.model.ShareTransaction
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    settings: CompanySettings,
    members: List<MemberProfile>,
    shareTransactions: List<ShareTransaction>,
    projects: List<AgriProject>,
    projectTransactions: List<ProjectTransaction>,
    grievances: List<GrievanceTicket>,
    auditLogs: List<AuditLog>,
    isSubmitting: Boolean,
    onBootstrapDefaults: () -> Unit,
    onReviewMemberKyc: (MemberProfile, Boolean, String) -> Unit,
    onReviewShareTx: (ShareTransaction, Boolean, String) -> Unit,
    onVerifyProjectTx: (ProjectTransaction, Boolean, String) -> Unit,
    onAddProjectLedgerEntry: (AgriProject, String, Long, String, String) -> Unit,
    onCreateProject: (String, String, String, String, String, Long, Long, String, String) -> Unit,
    onUpdateSettings: (Long, Long, String, String, String, String) -> Unit,
    onResolveGrievance: (String, String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Overview",
        "Farmers (${members.count { it.kycStatus == "PENDING" }})",
        "Payments (${shareTransactions.count { it.status == "PENDING" }})",
        "Projects & Accounts",
        "Policy & Support"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal) },
                    modifier = Modifier.testTag("admin_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> AdminOverviewTab(
                settings = settings,
                members = members,
                shareTransactions = shareTransactions,
                projects = projects,
                grievances = grievances,
                auditLogs = auditLogs,
                isSubmitting = isSubmitting,
                onBootstrapDefaults = onBootstrapDefaults
            )
            1 -> AdminFarmersTab(
                members = members,
                isSubmitting = isSubmitting,
                onReviewMemberKyc = onReviewMemberKyc
            )
            2 -> AdminSharePaymentsTab(
                shareTransactions = shareTransactions,
                isSubmitting = isSubmitting,
                onReviewShareTx = onReviewShareTx
            )
            3 -> AdminProjectsAccountsTab(
                projects = projects,
                projectTransactions = projectTransactions,
                isSubmitting = isSubmitting,
                onVerifyProjectTx = onVerifyProjectTx,
                onAddProjectLedgerEntry = onAddProjectLedgerEntry,
                onCreateProject = onCreateProject
            )
            4 -> AdminPolicyAndSupportTab(
                settings = settings,
                grievances = grievances,
                isSubmitting = isSubmitting,
                onUpdateSettings = onUpdateSettings,
                onResolveGrievance = onResolveGrievance
            )
        }
    }
}

@Composable
private fun AdminOverviewTab(
    settings: CompanySettings,
    members: List<MemberProfile>,
    shareTransactions: List<ShareTransaction>,
    projects: List<AgriProject>,
    grievances: List<GrievanceTicket>,
    auditLogs: List<AuditLog>,
    isSubmitting: Boolean,
    onBootstrapDefaults: () -> Unit
) {
    val totalShareCapital = shareTransactions.filter { it.status == "APPROVED" }.sumOf { it.totalAmount }
    val pendingShareAmount = shareTransactions.filter { it.status == "PENDING" }.sumOf { it.totalAmount }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard("Approved Share Capital", formatInr(totalShareCapital), Modifier.weight(1f))
                AdminKpiCard("Pending Payments", formatInr(pendingShareAmount), Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard("Registered Farmers", "${members.size}", Modifier.weight(1f))
                AdminKpiCard("Active Projects", "${projects.size}", Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard("Pending KYC", "${members.count { it.kycStatus == "PENDING" }}", Modifier.weight(1f))
                AdminKpiCard("Open Grievances", "${grievances.count { it.status == "OPEN" }}", Modifier.weight(1f))
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Policy: ₹${settings.sharePrice}/Share • Min ${settings.minShares} Shares (${formatInr(settings.sharePrice * settings.minShares)})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (projects.isEmpty()) {
                        Button(
                            onClick = onBootstrapDefaults,
                            enabled = !isSubmitting,
                            modifier = Modifier.testTag("admin_seed_catalog_button")
                        ) {
                            Text("Initialize Official 5 FPO Projects & Settings")
                        }
                    }
                }
            }
        }
        item {
            Text("Recent Audit Logs (व्यवहार इतिहास)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(auditLogs.take(15), key = { it.id }) { log ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                    Text("Actor: ${log.actorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AdminFarmersTab(
    members: List<MemberProfile>,
    isSubmitting: Boolean,
    onReviewMemberKyc: (MemberProfile, Boolean, String) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (members.isEmpty()) {
            item { Text("No farmer registrations yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(members, key = { it.id }) { member ->
            var memberNoInput by remember(member.id, member.memberNumber) {
                mutableStateOf(member.memberNumber.ifBlank { "MRF-${(101 + members.indexOf(member)).toString().padStart(5, '0')}" })
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${member.village}, ${member.taluka} • ${member.mobile}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Shares: ${member.totalShares} (${formatInr(member.totalInvestedAmount)}) • Land: ${member.landAcres} ac", style = MaterialTheme.typography.labelSmall)
                        }
                        StatusPill(member.kycStatus)
                    }
                    OutlinedTextField(
                        value = memberNoInput,
                        onValueChange = { memberNoInput = it },
                        label = { Text("Member Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onReviewMemberKyc(member, true, memberNoInput) },
                            enabled = !isSubmitting,
                            modifier = Modifier.weight(1f).testTag("approve_kyc_${member.id}")
                        ) { Text("Approve KYC") }
                        OutlinedButton(
                            onClick = { onReviewMemberKyc(member, false, memberNoInput) },
                            enabled = !isSubmitting,
                            modifier = Modifier.weight(1f).testTag("reject_kyc_${member.id}")
                        ) { Text("Reject") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSharePaymentsTab(
    shareTransactions: List<ShareTransaction>,
    isSubmitting: Boolean,
    onReviewShareTx: (ShareTransaction, Boolean, String) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (shareTransactions.isEmpty()) {
            item { Text("No share transactions yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(shareTransactions, key = { it.id }) { tx ->
            var remarks by remember(tx.id) { mutableStateOf(tx.remarks) }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${tx.memberName} (${tx.sharesCount} shares)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${tx.paymentMode} • UTR: ${tx.utrReference}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatInr(tx.totalAmount), style = MaterialTheme.typography.titleMedium, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            StatusPill(tx.status)
                        }
                    }
                    if (tx.status == "PENDING") {
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("Verification Remarks") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onReviewShareTx(tx, true, remarks.ifBlank { "Payment verified" }) },
                                enabled = !isSubmitting,
                                modifier = Modifier.weight(1f).testTag("approve_share_${tx.id}")
                            ) { Text("Approve & Issue Cert") }
                            OutlinedButton(
                                onClick = { onReviewShareTx(tx, false, remarks.ifBlank { "UTR mismatch" }) },
                                enabled = !isSubmitting,
                                modifier = Modifier.weight(1f).testTag("reject_share_${tx.id}")
                            ) { Text("Reject") }
                        }
                    } else {
                        Text("Receipt: ${tx.receiptNumber.ifBlank { "-" }}  •  Cert: ${tx.certificateNumber.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminProjectsAccountsTab(
    projects: List<AgriProject>,
    projectTransactions: List<ProjectTransaction>,
    isSubmitting: Boolean,
    onVerifyProjectTx: (ProjectTransaction, Boolean, String) -> Unit,
    onAddProjectLedgerEntry: (AgriProject, String, Long, String, String) -> Unit,
    onCreateProject: (String, String, String, String, String, Long, Long, String, String) -> Unit
) {
    var titleEn by remember { mutableStateOf("") }
    var titleMr by remember { mutableStateOf("") }
    var targetStr by remember { mutableStateOf("500000") }
    var descEn by remember { mutableStateOf("") }

    var ledgerAmount by remember { mutableStateOf("") }
    var ledgerType by remember { mutableStateOf("EXPENSE") }
    var ledgerNotes by remember { mutableStateOf("") }
    val defaultProj = projects.firstOrNull()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Publish New FPO Project", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Title (English)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = titleMr, onValueChange = { titleMr = it }, label = { Text("शीर्षक (मराठी)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = targetStr,
                        onValueChange = { targetStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Target Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = descEn, onValueChange = { descEn = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val target = targetStr.toLongOrNull() ?: 500000L
                            onCreateProject(titleEn, titleMr, "TRADING", descEn.ifBlank { titleEn }, descEn.ifBlank { titleMr }, target, 500L, "12% Annual", "Direct agricultural operations")
                            titleEn = ""
                            titleMr = ""
                            descEn = ""
                        },
                        enabled = !isSubmitting && titleEn.trim().length >= 2 && titleMr.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth().testTag("admin_create_project_button")
                    ) { Text("Create & Publish Project") }
                }
            }
        }

        if (defaultProj != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Accounts Entry (जमा-खर्च) — ${defaultProj.titleEn}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = ledgerType == "EXPENSE", onClick = { ledgerType = "EXPENSE" }, label = { Text("Expense (खर्च)") })
                            FilterChip(selected = ledgerType == "REVENUE", onClick = { ledgerType = "REVENUE" }, label = { Text("Revenue (जमा)") })
                        }
                        OutlinedTextField(
                            value = ledgerAmount,
                            onValueChange = { ledgerAmount = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Amount (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(value = ledgerNotes, onValueChange = { ledgerNotes = it }, label = { Text("Voucher / Particulars") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val amt = ledgerAmount.toLongOrNull() ?: 0L
                                onAddProjectLedgerEntry(defaultProj, ledgerType, amt, "VCH-${System.currentTimeMillis() % 10000}", ledgerNotes)
                                ledgerAmount = ""
                                ledgerNotes = ""
                            },
                            enabled = !isSubmitting && (ledgerAmount.toLongOrNull() ?: 0L) >= 100L,
                            modifier = Modifier.fillMaxWidth().testTag("admin_add_account_entry_button")
                        ) { Text("Record Accounts Entry") }
                    }
                }
            }
        }

        item {
            Text("Project Investments & Ledger (${projectTransactions.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(projectTransactions, key = { it.id }) { ptx ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ptx.projectTitle} (${ptx.txType})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${ptx.memberName} • Ref: ${ptx.paymentRef}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatInr(ptx.amount), fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            StatusPill(ptx.status)
                        }
                    }
                    if (ptx.status == "PENDING") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onVerifyProjectTx(ptx, true, "Verified") },
                                enabled = !isSubmitting,
                                modifier = Modifier.weight(1f)
                            ) { Text("Verify") }
                            OutlinedButton(
                                onClick = { onVerifyProjectTx(ptx, false, "Rejected") },
                                enabled = !isSubmitting,
                                modifier = Modifier.weight(1f)
                            ) { Text("Reject") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminPolicyAndSupportTab(
    settings: CompanySettings,
    grievances: List<GrievanceTicket>,
    isSubmitting: Boolean,
    onUpdateSettings: (Long, Long, String, String, String, String) -> Unit,
    onResolveGrievance: (String, String) -> Unit
) {
    var selectedMinShares by remember(settings.minShares) { mutableLongStateOf(settings.minShares) }
    var sharePriceStr by remember(settings.sharePrice) { mutableStateOf(settings.sharePrice.toString()) }
    var regNo by remember(settings.registrationNo) { mutableStateOf(settings.registrationNo) }
    var helpline by remember(settings.helplinePhone) { mutableStateOf(settings.helplinePhone) }
    var supportEmail by remember(settings.supportEmail) { mutableStateOf(settings.supportEmail) }
    var officeAddress by remember(settings.officeAddress) { mutableStateOf(settings.officeAddress) }

    val minShareChoices = listOf(1L, 5L, 10L, 20L, 50L)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Minimum Share Purchase Policy (किमान शेअर्स)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val parsedPrice = sharePriceStr.toLongOrNull() ?: 100L
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        minShareChoices.forEach { count ->
                            FilterChip(
                                selected = selectedMinShares == count,
                                onClick = { selectedMinShares = count },
                                label = { Text("$count शेअर्स – ${formatInr(count * parsedPrice)}") },
                                modifier = Modifier.testTag("admin_min_shares_$count")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = sharePriceStr,
                        onValueChange = { sharePriceStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Face Value Per Share (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = regNo, onValueChange = { regNo = it }, label = { Text("CIN / Reg. No.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = helpline, onValueChange = { helpline = it }, label = { Text("Helpline Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = supportEmail, onValueChange = { supportEmail = it }, label = { Text("Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = officeAddress, onValueChange = { officeAddress = it }, label = { Text("Office Address") }, modifier = Modifier.fillMaxWidth())

                    Button(
                        onClick = {
                            onUpdateSettings(parsedPrice.coerceIn(10L, 10000L), selectedMinShares, regNo, helpline, supportEmail, officeAddress)
                        },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().testTag("confirm_min_shares_button")
                    ) {
                        Text("Confirm Minimum Shares & Save Policy", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            HorizontalDivider()
            Spacer(modifier = Modifier.height(6.dp))
            Text("Farmer Grievances (${grievances.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(grievances, key = { it.id }) { ticket ->
            var reply by remember(ticket.id) { mutableStateOf(ticket.adminReply) }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ticket.subject} (${ticket.memberName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusPill(ticket.status)
                    }
                    Text(ticket.message, style = MaterialTheme.typography.bodySmall)
                    if (ticket.status == "OPEN") {
                        OutlinedTextField(
                            value = reply,
                            onValueChange = { reply = it },
                            label = { Text("Admin Reply") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onResolveGrievance(ticket.id, reply) },
                            enabled = !isSubmitting && reply.trim().isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("resolve_grievance_${ticket.id}")
                        ) { Text("Send Reply & Mark Resolved") }
                    } else if (ticket.adminReply.isNotBlank()) {
                        Text("Reply: ${ticket.adminReply}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
