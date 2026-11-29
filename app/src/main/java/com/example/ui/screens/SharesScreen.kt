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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.CompanySettings
import com.example.model.MemberProfile
import com.example.model.PaymentMode
import com.example.model.ShareTransaction
import com.example.pdf.ShareCertificatePdfGenerator
import com.example.ui.components.DigitalReceiptDialog
import com.example.ui.components.ShareCalculationBanner
import com.example.ui.components.ShareCertificateDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.components.formatShortDate
import com.example.ui.strings.AppLang
import com.example.ui.strings.FpoStrings
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharesScreen(
    member: MemberProfile?,
    settings: CompanySettings,
    shareTransactions: List<ShareTransaction>,
    isSubmitting: Boolean,
    lang: AppLang,
    strings: FpoStrings,
    onSubmitSharePurchase: (Long, String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var sharesCount by remember(settings.minShares) { mutableLongStateOf(settings.minShares.coerceAtLeast(1L)) }
    var paymentMode by remember { mutableStateOf(PaymentMode.UPI.name) }
    var utrRef by remember { mutableStateOf("") }

    var receiptTx by remember { mutableStateOf<ShareTransaction?>(null) }
    var certificateTx by remember { mutableStateOf<ShareTransaction?>(null) }

    LaunchedEffect(settings.minShares) {
        if (sharesCount < settings.minShares) {
            sharesCount = settings.minShares
        }
    }

    val presetCounts = remember(settings.minShares) {
        listOf(1L, 5L, 10L, 20L, 50L, 100L).filter { it >= settings.minShares }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Share Purchase Calculator Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.buySharesTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${strings.faceValuePerShare}: ₹${settings.sharePrice}  |  ${strings.minSharesNote}: ${settings.minShares} (${formatInr(settings.minShares * settings.sharePrice)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Quick Share Quantity Presets
                    Text(
                        text = strings.selectSharesCount,
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presetCounts.forEach { count ->
                            FilterChip(
                                selected = sharesCount == count,
                                onClick = { sharesCount = count },
                                label = {
                                    Text("$count (₹${count * settings.sharePrice})")
                                },
                                modifier = Modifier.testTag("preset_shares_$count")
                            )
                        }
                    }

                    // Stepper Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (sharesCount > settings.minShares) sharesCount--
                            },
                            enabled = sharesCount > settings.minShares,
                            modifier = Modifier.testTag("decrement_shares_button")
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease shares")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$sharesCount",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (lang == AppLang.MR) "शेअर्स" else "Shares",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { sharesCount++ },
                            modifier = Modifier.testTag("increment_shares_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase shares")
                        }
                    }

                    ShareCalculationBanner(
                        sharesCount = sharesCount,
                        sharePrice = settings.sharePrice,
                        lang = lang
                    )

                    // Payment Mode
                    Text(text = strings.paymentModeLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentMode.entries.forEach { mode ->
                            FilterChip(
                                selected = paymentMode == mode.name,
                                onClick = { paymentMode = mode.name },
                                label = {
                                    Text(
                                        when (mode) {
                                            PaymentMode.UPI -> "UPI"
                                            PaymentMode.BANK_TRANSFER -> "Bank NEFT/IMPS"
                                            PaymentMode.CASH_RECEIPT -> "FPO Cash Counter"
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("payment_mode_${mode.name}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = utrRef,
                        onValueChange = { utrRef = it },
                        label = { Text(strings.utrReferenceLabel) },
                        placeholder = { Text("e.g. UPI4289102241") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("utr_reference_input")
                    )

                    Button(
                        onClick = {
                            onSubmitSharePurchase(sharesCount, paymentMode, utrRef)
                            if (utrRef.trim().length >= 2) {
                                utrRef = ""
                            }
                        },
                        enabled = !isSubmitting && utrRef.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("submit_share_purchase_button")
                    ) {
                        Text(
                            text = strings.submitShareRequest,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Share Transaction Ledger Header
        item {
            Text(
                text = strings.shareTransactionsTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (shareTransactions.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (lang == AppLang.MR) {
                                "अद्याप कोणताही शेअर व्यवहार नोंदवलेला नाही."
                            } else {
                                "No share transactions recorded yet."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(shareTransactions, key = { it.id }) { tx ->
                ShareTransactionCard(
                    tx = tx,
                    strings = strings,
                    onViewReceipt = { receiptTx = tx },
                    onViewCertificate = { certificateTx = tx }
                )
            }
        }
    }

    receiptTx?.let { tx ->
        DigitalReceiptDialog(
            tx = tx,
            settings = settings,
            strings = strings,
            onDismiss = { receiptTx = null }
        )
    }

    certificateTx?.let { tx ->
        ShareCertificateDialog(
            tx = tx,
            member = member,
            settings = settings,
            strings = strings,
            onDownloadPdf = {
                ShareCertificatePdfGenerator.generateAndShareCertificate(context, tx, member, settings)
                    .onFailure { err ->
                        onShowMessage(err.localizedMessage ?: "Unable to export PDF")
                    }
            },
            onDismiss = { certificateTx = null }
        )
    }
}

@Composable
private fun ShareTransactionCard(
    tx: ShareTransaction,
    strings: FpoStrings,
    onViewReceipt: () -> Unit,
    onViewCertificate: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("share_tx_card_${tx.id}")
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
                Column {
                    Text(
                        text = "${tx.sharesCount} Shares × ₹${tx.sharePrice}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${tx.paymentMode} • UTR: ${tx.utrReference}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInr(tx.totalAmount),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(status = tx.status)
                }
            }

            Text(
                text = "Date: ${formatShortDate(tx.createdAt)}" +
                    if (tx.receiptNumber.isNotBlank()) "  •  Receipt: ${tx.receiptNumber}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onViewReceipt,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("view_receipt_${tx.id}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.viewReceipt, maxLines = 1)
                }
                if (tx.status == "APPROVED") {
                    Button(
                        onClick = onViewCertificate,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("view_certificate_${tx.id}")
                    ) {
                        Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Certificate PDF", maxLines = 1)
                    }
                }
            }
        }
    }
}
