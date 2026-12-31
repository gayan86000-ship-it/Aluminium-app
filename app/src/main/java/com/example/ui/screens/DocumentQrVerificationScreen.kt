package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.sync.PublicDocumentVerification

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentQrVerificationScreen(
    result: PublicDocumentVerification?,
    isVerifying: Boolean,
    onVerify: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    var value by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verify Document QR") },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Scan a BizFlow Invoice, Quotation or Purchase Order QR code to check the document details registered in the cloud.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { showScanner = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Spacer(Modifier.height(0.dp))
                Text("  Scan QR with Camera")
            }
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text("Or paste verification link") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Button(onClick = { onVerify(value) }, enabled = !isVerifying && value.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text("Verify Document")
            }
            if (isVerifying) CircularProgressIndicator()
            result?.let { verification ->
                Card(colors = CardDefaults.cardColors(containerColor = if (verification.verified) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(if (verification.verified) "DOCUMENT VERIFIED" else "NOT VERIFIED", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        verification.error?.let { Text(it) }
                        verification.businessName?.let { Text("Business: $it") }
                        verification.documentType?.let { Text("Type: " + it.replace("_", " ")) }
                        verification.documentNumber?.let { Text("Document No: $it") }
                        verification.issueDate?.let { Text("Issue date: $it") }
                        if (verification.totalAmount != null) {
                            Text("Total: ${verification.currencyCode.orEmpty()} ${verification.totalAmount}")
                        }
                        verification.documentStatus?.let { Text("Status: $it") }
                        verification.verificationNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        Text("This check confirms the saved BizFlow cloud record at QR registration time. It does not independently certify payment, delivery or legal validity.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedButton(onClick = { value = ""; onClear() }, modifier = Modifier.fillMaxWidth()) { Text("Clear Result") }
            }
        }
    }
    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { scanned ->
                value = scanned
                showScanner = false
                onVerify(scanned)
            },
            onDismiss = { showScanner = false }
        )
    }
}
