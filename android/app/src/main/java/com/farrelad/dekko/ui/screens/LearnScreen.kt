package com.farrelad.dekko.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.theme.DermaAmberSoft
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaSurface
import com.farrelad.dekko.ui.theme.DermaTextSecondary

@Composable
fun LearnScreen(contentPadding: PaddingValues) {
    val uriHandler = LocalUriHandler.current
    val gutter = maxOf(20, (LocalConfiguration.current.screenWidthDp - 720) / 2).dp
    val signs =
        listOf(
            Triple("A", R.string.abcde_a_title, R.string.abcde_a_desc),
            Triple("B", R.string.abcde_b_title, R.string.abcde_b_desc),
            Triple("C", R.string.abcde_c_title, R.string.abcde_c_desc),
            Triple("D", R.string.abcde_d_title, R.string.abcde_d_desc),
            Triple("E", R.string.abcde_e_title, R.string.abcde_e_desc),
        )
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
        item {
            Surface(color = DermaGreenSoft, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Eco, contentDescription = null, tint = DermaBlue, modifier = Modifier.size(28.dp))
                    Text(stringResource(R.string.learn_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.learn_intro), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { LearningCard(R.string.learn_melanoma_title, R.string.learn_melanoma_body) }
        item {
            Surface(color = DermaSurface, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(stringResource(R.string.abcde_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.learn_abcde_intro), style = MaterialTheme.typography.bodyMedium)
                    signs.forEachIndexed { index, (letter, title, description) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                            Surface(color = DermaBlueSoft, shape = RoundedCornerShape(12.dp)) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(letter, color = DermaBlue)
                                    Icon(
                                        imageVector =
                                            when (index) {
                                                0 -> Icons.Outlined.Contrast
                                                1 -> Icons.Outlined.CropFree
                                                2 -> Icons.Outlined.Palette
                                                3 -> Icons.Outlined.Straighten
                                                else -> Icons.Outlined.History
                                            },
                                        contentDescription = null,
                                        tint = DermaBlue,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(description), style = MaterialTheme.typography.bodyMedium, color = DermaTextSecondary)
                            }
                        }
                    }
                    Text(stringResource(R.string.learn_abcde_limit), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { LearningCard(R.string.learn_advice_title, R.string.learn_advice_body, warning = true) }
        item { LearningCard(R.string.learn_dekko_title, R.string.learn_dekko_body) }
        item {
            Column {
                Text(stringResource(R.string.learn_sources_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.learn_sources_note), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { uriHandler.openUri("https://www.cancer.gov/types/skin/melanoma-photos") }) {
                    Text(stringResource(R.string.learn_source_nci), modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                TextButton(onClick = { uriHandler.openUri("https://www.aad.org/public/diseases/skin-cancer/darker-skin-tones") }) {
                    Text(stringResource(R.string.learn_source_aad), modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun LearningCard(
    @StringRes title: Int,
    @StringRes body: Int,
    warning: Boolean = false,
) {
    Surface(color = if (warning) DermaAmberSoft else DermaSurface, shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = DermaTextSecondary)
        }
    }
}
