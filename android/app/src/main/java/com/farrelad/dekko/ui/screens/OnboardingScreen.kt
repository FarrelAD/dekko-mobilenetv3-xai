package com.farrelad.dekko.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.components.DermaWordmark
import com.farrelad.dekko.ui.components.LanguageTogglePill
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaGreenDark
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary

private data class WelcomePage(
    val titleRes: Int,
    val bodyRes: Int,
    val pose: Int,
    val noteRes: Int,
)

private val pages =
    listOf(
        WelcomePage(
            R.string.onboarding_page_1_title,
            R.string.onboarding_page_1_body,
            R.drawable.dermascan_presenting,
            R.string.onboarding_page_1_note,
        ),
        WelcomePage(
            R.string.onboarding_page_2_title,
            R.string.onboarding_page_2_body,
            R.drawable.dermascan_curious,
            R.string.onboarding_page_2_note,
        ),
        WelcomePage(
            R.string.onboarding_page_3_title,
            R.string.onboarding_page_3_body,
            R.drawable.dermascan_gecko,
            R.string.onboarding_page_3_note,
        ),
    )

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val current = pages[page]
    Column(
        Modifier.fillMaxSize().background(DermaBackground).safeDrawingPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.widthIn(max = 680.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DermaWordmark()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LanguageTogglePill()
                TextButton(onClick = onFinished) { Text(stringResource(R.string.action_skip)) }
            }
        }
        Column(
            Modifier.weight(1f).widthIn(max = 680.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(24.dp))
            Surface(shape = RoundedCornerShape(32.dp), color = DermaBlueSoft, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().heightIn(min = 200.dp).padding(20.dp), contentAlignment = Alignment.Center) {
                    Image(painterResource(current.pose), contentDescription = null, modifier = Modifier.size(190.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.onboarding_page_counter, page + 1, pages.size),
                style = MaterialTheme.typography.labelLarge,
                color = DermaBlue,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            Text(stringResource(current.titleRes), style = MaterialTheme.typography.headlineMedium, color = DermaTextPrimary)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(current.bodyRes), style = MaterialTheme.typography.bodyLarge, color = DermaTextSecondary)
            Spacer(Modifier.height(20.dp))
            Surface(color = DermaGreenSoft, shape = RoundedCornerShape(16.dp)) {
                Text(
                    stringResource(current.noteRes),
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = DermaGreenDark,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
        Row(
            Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (page > 0) {
                OutlinedButton(onClick = { page-- }, modifier = Modifier.heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.action_back))
                }
            }
            Button(onClick = {
                if (page == pages.lastIndex) onFinished() else page++
            }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(
                    stringResource(
                        if (page == pages.lastIndex) R.string.action_get_started else R.string.action_continue,
                    ),
                )
            }
        }
    }
}
