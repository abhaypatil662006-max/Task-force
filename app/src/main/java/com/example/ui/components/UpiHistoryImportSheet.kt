package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.budget.ParsedTransaction
import com.example.budget.UpiStatementParseOutcome
import com.example.data.ExpenseCategory
import com.example.data.formatMoney
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ReviewableUpiItem(
    val transaction: ParsedTransaction,
    val selected: Boolean = true
)

/**
 * Interactive review bottom sheet shown after importing a UPI / Bank statement (CSV, TXT, PDF).
 * Lets the user uncheck self-transfers and tap category pills to customize before logging offline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpiHistoryReviewSheet(
    outcome: UpiStatementParseOutcome,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirmImport: (List<ParsedTransaction>) -> Unit
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val items = remember(outcome) {
        mutableStateListOf<ReviewableUpiItem>().apply {
            outcome.transactions.forEach { add(ReviewableUpiItem(transaction = it, selected = true)) }
        }
    }

    val selectedItems = items.filter { it.selected }
    val selectedTotal = selectedItems.sumOf { it.transaction.amount }
    val allSelected = items.isNotEmpty() && selectedItems.size == items.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MintPulse.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MintPulse,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.upi_review_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = outcome.sourceName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = {
                        val next = !allSelected
                        for (idx in items.indices) {
                            items[idx] = items[idx].copy(selected = next)
                        }
                    },
                    modifier = Modifier.testTag("upi_review_toggle_all_button")
                ) {
                    Text(if (allSelected) "Deselect All" else "Select All")
                }
            }

            // 100% Offline Privacy Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MintPulse.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = MintPulse,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Parsed 100% offline on your phone. Uncheck self-transfers or tap a category chip to adjust.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Summary Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedItems.size} of ${items.size} spends selected",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatMoney(selectedTotal, currencySymbol),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = SignalCrimsonBright
                )
            }

            // Preview List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .testTag("upi_review_transaction_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items) { index, reviewItem ->
                    val txn = reviewItem.transaction
                    val dateLabel = remember(txn.dayKey, txn.occurredAtMillis) {
                        txn.occurredAtMillis?.let { millis ->
                            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
                        } ?: txn.dayKey ?: "Today"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (reviewItem.selected) {
                            MaterialTheme.colorScheme.surfaceContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (reviewItem.selected) {
                                style.accentBright.copy(alpha = 0.25f)
                            } else {
                                Color.White.copy(alpha = 0.08f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upi_review_row_$index")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    items[index] = reviewItem.copy(selected = !reviewItem.selected)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = reviewItem.selected,
                                onCheckedChange = { checked ->
                                    items[index] = reviewItem.copy(selected = checked)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = style.accentPrimary,
                                    checkmarkColor = Color.White
                                )
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = txn.merchant,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Tap to cycle category before import
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = style.accentPrimary.copy(alpha = 0.15f),
                                        border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                if (style.hapticsEnabled) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                val allCats = ExpenseCategory.entries
                                                val nextCat = allCats[(txn.category.ordinal + 1) % allCats.size]
                                                items[index] = reviewItem.copy(
                                                    transaction = txn.copy(category = nextCat)
                                                )
                                            }
                                            .testTag("upi_review_category_$index")
                                    ) {
                                        Text(
                                            text = txn.category.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = style.accentBright,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = buildString {
                                            append(dateLabel)
                                            append(" • ")
                                            append(txn.sourceLabel)
                                            if (!txn.referenceId.isNullOrBlank()) {
                                                append(" #${txn.referenceId.takeLast(4)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = "-${formatMoney(txn.amount, currencySymbol)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (reviewItem.selected) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.4f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (style.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onConfirmImport(selectedItems.map { it.transaction })
                    },
                    enabled = selectedItems.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = style.accentPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(48.dp)
                        .testTag("upi_review_confirm_import_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Import ${selectedItems.size} Spends",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

/**
 * Privacy & Legal Security Shield Sheet explaining how LivePin safely imports UPI history
 * strictly within official Android permissions — zero Internet, zero SMS, zero UPI PINs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpiSafetyGuideSheet(
    onDismiss: () -> Unit,
    onPickStatementFile: () -> Unit
) {
    val style = LocalLivePinStyle.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MintPulse.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MintPulse,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.upi_shield_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Hack-proof, 100% legal & Google Play / Samsung compliant",
                        style = MaterialTheme.typography.bodySmall,
                        color = MintPulse
                    )
                }
            }

            // Security Guarantee Cards
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, MintPulse.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecurityGuaranteeRow(
                    icon = Icons.Rounded.WifiOff,
                    title = "Zero Internet Permission (100% Offline)",
                    subtitle = "LivePin cannot connect to any server or cloud. Your financial data never leaves your phone."
                )
                SecurityGuaranteeRow(
                    icon = Icons.Rounded.PhonelinkLock,
                    title = "No UPI PIN, Bank Login, SMS, or Screen Scraping",
                    subtitle = "Never requests READ_SMS, Accessibility, Notification Reader, or broad storage access — zero risk of hijacking."
                )
                SecurityGuaranteeRow(
                    icon = Icons.Rounded.Lock,
                    title = "Official Android Document Picker & Share Sheet Only",
                    subtitle = "Android grants temporary read-only access strictly to the exact statement file or receipt you choose."
                )
            }

            // How to export from major UPI apps
            Text(
                text = "HOW TO IMPORT FROM YOUR UPI APP",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = ElectricAmber
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UpiAppExportTip(
                    appName = "Navi Pay (Navi UPI)",
                    steps = "Open Navi → UPI → Transaction History → Download Statement PDF → Upload here to auto-log all spends offline."
                )
                UpiAppExportTip(
                    appName = "PhonePe",
                    steps = "Open PhonePe → History → Download Statement (PDF or CSV) → Upload here or Share directly to LivePin."
                )
                UpiAppExportTip(
                    appName = "Paytm",
                    steps = "Open Paytm → Balance & History → Download Statement (PDF / CSV) → Select the downloaded file in LivePin."
                )
                UpiAppExportTip(
                    appName = "Google Pay (GPay) & Banks",
                    steps = "Share any receipt to LivePin, OR import your Bank Statement PDF/CSV (HDFC, SBI, ICICI, Axis, Kotak)."
                )
                UpiAppExportTip(
                    appName = "Instant Bank SMS / UPI Alerts",
                    steps = "Copy any debit alert (auto-detected when opening LivePin) or select text → 'Log Spend to LivePin'."
                )
            }

            Button(
                onClick = {
                    onDismiss()
                    onPickStatementFile()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.accentPrimary,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("upi_shield_pick_file_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.upi_import_file_action),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SecurityGuaranteeRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MintPulse,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UpiAppExportTip(
    appName: String,
    steps: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalance,
                contentDescription = null,
                tint = ElectricAmber,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = steps,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Offline password prompt for password-protected Navi Pay / Bank UPI PDF statements.
 * Password is used strictly in-memory to decrypt locally via PDFBox and is never saved.
 */
@Composable
fun PdfPasswordUnlockDialog(
    fileName: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onUnlockAndImport: (String) -> Unit
) {
    val style = LocalLivePinStyle.current
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = style.accentBright
            )
        },
        title = {
            Text(
                text = "Unlock PDF Statement",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$fileName is password-protected. Enter the PDF password to read and auto-log spends 100% offline (password is never saved).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("PDF Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_password_input")
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCrimsonBright
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onUnlockAndImport(password.trim()) },
                enabled = password.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.accentPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("pdf_password_unlock_button")
            ) {
                Text("Unlock & Auto-Log")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

