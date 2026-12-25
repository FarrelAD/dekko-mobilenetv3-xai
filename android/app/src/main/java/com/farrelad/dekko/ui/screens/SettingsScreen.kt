package com.farrelad.dekko.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.telemetry.BenchmarkUpload
import com.farrelad.dekko.ui.components.DermaCard
import com.farrelad.dekko.ui.components.LanguageTogglePill
import com.farrelad.dekko.ui.components.LegalDocumentDialog
import com.farrelad.dekko.ui.components.LegalDocumentType
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaGreenDark
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    onOpenDisclaimer: () -> Unit,
) {
    val context = LocalContext.current
    val telemetryPrefs = remember(context) { context.getSharedPreferences("telemetry", Context.MODE_PRIVATE) }
    var benchmarkUploadEnabled by remember(context) { mutableStateOf(BenchmarkUpload.enabled(context)) }
    var healthEnabled by remember(telemetryPrefs) { mutableStateOf(telemetryPrefs.getBoolean("health_enabled", false)) }
    var pendingBenchmarks by remember(context) { mutableStateOf(BenchmarkUpload.pendingCount(context)) }
    var activeLegalDoc by remember { mutableStateOf<LegalDocumentType?>(null) }
    LaunchedEffect(context, benchmarkUploadEnabled) {
        while (true) {
            pendingBenchmarks = BenchmarkUpload.pendingCount(context)
            delay(5000)
        }
    }
    val gutter = maxOf(20, (LocalConfiguration.current.screenWidthDp - 720) / 2).dp
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(DermaBackground),
        contentPadding =
            PaddingValues(
                start = gutter,
                end = gutter,
                top = contentPadding.calculateTopPadding() + 20.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium) }
        item {
            DermaCard(modifier = Modifier.fillMaxWidth()) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth < 230.dp || LocalConfiguration.current.fontScale >= 1.3f) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                            LanguageTogglePill(minimumTouchTarget = true)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Text(
                                stringResource(R.string.settings_language),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            LanguageTogglePill(minimumTouchTarget = true)
                        }
                    }
                }
            }
        }
        item {
            ReportingSettingsCard(
                benchmarkUploadEnabled = benchmarkUploadEnabled,
                healthEnabled = healthEnabled,
                pendingBenchmarks = pendingBenchmarks,
                onBenchmarkChange = { enabled ->
                    benchmarkUploadEnabled = enabled
                    BenchmarkUpload.setEnabled(context, enabled)
                },
                onHealthChange = { enabled ->
                    healthEnabled = enabled
                    telemetryPrefs.edit().putBoolean("health_enabled", enabled).apply()
                    FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(enabled)
                    FirebasePerformance.getInstance().isPerformanceCollectionEnabled = enabled
                },
            )
        }
        item {
            DermaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.settings_about_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.settings_about_body), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onOpenDisclaimer) { Text(stringResource(R.string.settings_about_action)) }
                    TextButton(onClick = { activeLegalDoc = LegalDocumentType.PRIVACY_POLICY }) {
                        Text(stringResource(R.string.legal_privacy_title))
                    }
                    TextButton(onClick = { activeLegalDoc = LegalDocumentType.TERMS }) {
                        Text(stringResource(R.string.legal_terms_title))
                    }
                    TextButton(onClick = { activeLegalDoc = LegalDocumentType.ACKNOWLEDGEMENTS }) {
                        Text(stringResource(R.string.legal_ack_title))
                    }
                }
            }
        }
    }

    activeLegalDoc?.let { docType ->
        LegalDocumentDialog(
            documentType = docType,
            onOpenUrl = { url ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
            onDismiss = { activeLegalDoc = null },
        )
    }
}

@Composable
internal fun ReportingSettingsCard(
    benchmarkUploadEnabled: Boolean,
    healthEnabled: Boolean,
    pendingBenchmarks: Int,
    onBenchmarkChange: (Boolean) -> Unit,
    onHealthChange: (Boolean) -> Unit,
) {
    val benchmarkLabel = stringResource(R.string.lab_upload_benchmarks_toggle)
    val healthLabel = stringResource(R.string.lab_allow_health_toggle)
    DermaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.lab_health_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.lab_health_desc_1), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.lab_health_desc_2), style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(benchmarkLabel, modifier = Modifier.weight(1f))
                Switch(
                    checked = benchmarkUploadEnabled,
                    onCheckedChange = onBenchmarkChange,
                    modifier = Modifier.semantics { contentDescription = benchmarkLabel },
                    colors = SwitchDefaults.colors(checkedThumbColor = DermaGreenDark, checkedTrackColor = DermaGreenSoft),
                )
            }
            Text(stringResource(R.string.lab_pending_uploads_format, pendingBenchmarks), style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(healthLabel, modifier = Modifier.weight(1f))
                Switch(
                    checked = healthEnabled,
                    onCheckedChange = onHealthChange,
                    modifier = Modifier.semantics { contentDescription = healthLabel },
                    colors = SwitchDefaults.colors(checkedThumbColor = DermaGreenDark, checkedTrackColor = DermaGreenSoft),
                )
            }
        }
    }
}
