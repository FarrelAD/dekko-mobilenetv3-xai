package com.farrelad.dekko.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBorder
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary

private const val REPO_BASE_URL = "https://github.com/FarrelAD/dekko-mobilenetv3-xai/blob/main"

enum class LegalDocumentType(
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val externalUrl: String,
    @StringRes val externalLabelRes: Int,
) {
    PRIVACY_POLICY(
        titleRes = R.string.legal_privacy_title,
        subtitleRes = R.string.legal_privacy_subtitle,
        externalUrl = "$REPO_BASE_URL/docs/PRIVACY_POLICY.md",
        externalLabelRes = R.string.legal_view_online,
    ),
    TERMS(
        titleRes = R.string.legal_terms_title,
        subtitleRes = R.string.legal_terms_subtitle,
        externalUrl = "$REPO_BASE_URL/docs/TERMS.md",
        externalLabelRes = R.string.legal_view_online,
    ),
    ACKNOWLEDGEMENTS(
        titleRes = R.string.legal_ack_title,
        subtitleRes = R.string.legal_ack_subtitle,
        externalUrl = "$REPO_BASE_URL/LICENSE",
        externalLabelRes = R.string.legal_mit_license,
    ),
}

data class LegalSection(
    @StringRes val headingRes: Int,
    @StringRes val bodyRes: Int,
)

@Composable
fun LegalDocumentDialog(
    documentType: LegalDocumentType,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sections = sectionsFor(documentType)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = DermaBackground,
            contentColor = DermaTextPrimary,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(documentType.titleRes),
                        style = MaterialTheme.typography.headlineSmall,
                        color = DermaTextPrimary,
                    )
                    Text(
                        text = stringResource(documentType.subtitleRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = DermaTextSecondary,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = DermaBorder)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    sections.forEach { section ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(section.headingRes),
                                style = MaterialTheme.typography.titleSmall,
                                color = DermaTextPrimary,
                            )
                            Text(
                                text = stringResource(section.bodyRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = DermaTextSecondary,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = DermaBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onOpenUrl(documentType.externalUrl) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(documentType.externalLabelRes))
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.legal_close))
                    }
                }
            }
        }
    }
}

private fun sectionsFor(documentType: LegalDocumentType): List<LegalSection> =
    when (documentType) {
        LegalDocumentType.PRIVACY_POLICY ->
            listOf(
                LegalSection(R.string.legal_privacy_s1_heading, R.string.legal_privacy_s1_body),
                LegalSection(R.string.legal_privacy_s2_heading, R.string.legal_privacy_s2_body),
                LegalSection(R.string.legal_privacy_s3_heading, R.string.legal_privacy_s3_body),
                LegalSection(R.string.legal_privacy_s4_heading, R.string.legal_privacy_s4_body),
            )

        LegalDocumentType.TERMS ->
            listOf(
                LegalSection(R.string.legal_terms_s1_heading, R.string.legal_terms_s1_body),
                LegalSection(R.string.legal_terms_s2_heading, R.string.legal_terms_s2_body),
                LegalSection(R.string.legal_terms_s3_heading, R.string.legal_terms_s3_body),
            )

        LegalDocumentType.ACKNOWLEDGEMENTS ->
            listOf(
                LegalSection(R.string.legal_ack_s1_heading, R.string.legal_ack_s1_body),
                LegalSection(R.string.legal_ack_s2_heading, R.string.legal_ack_s2_body),
            )
    }
