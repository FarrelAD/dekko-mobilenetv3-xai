package com.farrelad.dekko.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.theme.DermaAmberSoft
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlueSoft

@Composable
fun ModelsScreen(
    state: DermaScanUiState,
    contentPadding: PaddingValues,
    onSelectModel: (DermaModel) -> Unit,
    onDownloadModel: (DermaModel) -> Unit,
    onCancelDownload: (DermaModel) -> Unit,
    onRemoveModel: (DermaModel) -> Unit,
    onImportModel: (Uri) -> Unit,
    onOpenAdvanced: () -> Unit,
) {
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
        item {
            Surface(color = DermaBlueSoft, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.models_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.models_intro), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (state.selectedModel.isCustom && state.selectedModel in state.installedModels) {
            item {
                Surface(color = DermaAmberSoft, shape = RoundedCornerShape(20.dp)) {
                    Text(stringResource(R.string.models_custom_selected), Modifier.padding(16.dp))
                }
            }
        }
        item {
            ModelSelector(state, onSelectModel, onDownloadModel, onCancelDownload, onRemoveModel, onImportModel)
        }
        item {
            Surface(color = DermaBlueSoft, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.models_research_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.models_research_body), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onOpenAdvanced) { Text(stringResource(R.string.models_open_research)) }
                }
            }
        }
    }
}
