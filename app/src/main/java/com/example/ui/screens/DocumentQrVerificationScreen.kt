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
import com.example.ui.localization.LocalAppLanguage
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
    val language = LocalAppLanguage.current
    val si = language == "si"
    val ta = language == "ta"
    fun tr(en: String, sinhala: String, tamil: String) = when { si -> sinhala; ta -> tamil; else -> en }
    var value by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Verify Document QR", "ලේඛනයේ QR සත්‍යාපනය", "ஆவண QR சரிபார்ப்பு")) },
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
            Text(tr("Scan a BizFlow Invoice, Quotation or Purchase Order QR code to check the document details registered in the cloud.", "Cloud තුළ ලියාපදිංචි ලේඛන විස්තර පරීක්ෂා කිරීමට BizFlow Invoice, Quotation හෝ Purchase Order QR කේතය scan කරන්න.", "Cloud-இல் பதிவு செய்யப்பட்ட ஆவண விவரங்களைச் சரிபார்க்க BizFlow Invoice, Quotation அல்லது Purchase Order QR குறியீட்டை scan செய்யவும்."), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { showScanner = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Spacer(Modifier.height(0.dp))
                Text("  " + tr("Scan QR with Camera", "කැමරාවෙන් QR Scan කරන්න", "கேமரா மூலம் QR Scan செய்யவும்"))
            }
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(tr("Or paste verification link", "නැතිනම් සත්‍යාපන සබැඳිය ඇතුළත් කරන්න", "அல்லது சரிபார்ப்பு இணைப்பை ஒட்டவும்")) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Button(onClick = { onVerify(value) }, enabled = !isVerifying && value.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(tr("Verify Document", "ලේඛනය සත්‍යාපනය කරන්න", "ஆவணத்தைச் சரிபார்க்கவும்"))
            }
            if (isVerifying) CircularProgressIndicator()
            result?.let { verification ->
                Card(colors = CardDefaults.cardColors(containerColor = if (verification.verified) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            if (verification.verified) tr("DOCUMENT VERIFIED", "ලේඛනය සත්‍යාපිතයි", "ஆவணம் சரிபார்க்கப்பட்டது")
                            else tr("NOT VERIFIED", "සත්‍යාපනය කළ නොහැක", "சரிபார்க்கப்படவில்லை"),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        verification.error?.let { Text(it) }
                        verification.businessName?.let { Text(tr("Business: $it", "ව්‍යාපාරය: $it", "வணிகம்: $it")) }
                        verification.documentType?.let { Text(tr("Type: " + it.replace("_", " "), "වර්ගය: " + it.replace("_", " "), "வகை: " + it.replace("_", " "))) }
                        verification.documentNumber?.let { Text(tr("Document No: $it", "ලේඛන අංකය: $it", "ஆவண எண்: $it")) }
                        verification.issueDate?.let { Text(tr("Issue date: $it", "නිකුත් කළ දිනය: $it", "வழங்கிய தேதி: $it")) }
                        if (verification.totalAmount != null) {
                            Text(tr("Total: ${verification.currencyCode.orEmpty()} ${verification.totalAmount}", "මුළු මුදල: ${verification.currencyCode.orEmpty()} ${verification.totalAmount}", "மொத்தம்: ${verification.currencyCode.orEmpty()} ${verification.totalAmount}"))
                        }
                        verification.documentStatus?.let { Text(tr("Status: $it", "තත්ත්වය: $it", "நிலை: $it")) }
                        verification.verificationNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        Text(tr("This check confirms the saved BizFlow cloud record at QR registration time. It does not independently certify payment, delivery or legal validity.", "මෙම පරීක්ෂාව QR ලියාපදිංචි කළ අවස්ථාවේ BizFlow cloud වාර්තාවේ විස්තර තහවුරු කරයි. එය ගෙවීම, භාණ්ඩ භාරදීම හෝ නීතිමය වලංගුභාවය ස්වාධීනව සහතික නොකරයි.", "இந்தச் சரிபார்ப்பு QR பதிவு செய்யப்பட்ட நேரத்தில் BizFlow cloud பதிவில் உள்ள விவரங்களை உறுதிப்படுத்துகிறது. இது கட்டணம், விநியோகம் அல்லது சட்டப்பூர்வ செல்லுபடியாக்கத்தை தனியாகச் சான்றளிக்காது."), style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedButton(onClick = { value = ""; onClear() }, modifier = Modifier.fillMaxWidth()) { Text(tr("Clear Result", "ප්‍රතිඵලය මකන්න", "முடிவை அழிக்கவும்")) }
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
