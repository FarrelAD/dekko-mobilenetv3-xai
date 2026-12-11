package com.farrelad.dekko.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ui.components.ModelDeckCard
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.theme.DermaAmberSoft
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaBorder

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
    val models = DermaModel.entries
    val initialPage = models.indexOf(state.selectedModel).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { models.size })
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) onImportModel(uri)
        }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(DermaBackground),
        contentPadding =
            PaddingValues(
                top = contentPadding.calculateTopPadding() + 20.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Surface(
                color = DermaBlueSoft,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.padding(horizontal = gutter),
            ) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.models_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.models_intro), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (state.selectedModel.isCustom && state.selectedModel in state.installedModels) {
            item {
                Surface(
                    color = DermaAmberSoft,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.padding(horizontal = gutter),
                ) {
                    Text(stringResource(R.string.models_custom_selected), Modifier.padding(16.dp))
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = models.size - 1,
                    contentPadding = PaddingValues(horizontal = gutter),
                    pageSpacing = 14.dp,
                    modifier = Modifier.testTag("models_pager"),
                ) { page ->
                    val model = models[page]
                    val isInstalled = model in state.installedModels
                    val isSelected = isInstalled && model == state.selectedModel
                    val canRemove = model.isCustom || state.installedModels.count { !it.isCustom } > 1
                    ModelDeckCard(
                        model = model,
                        isInstalled = isInstalled,
                        isSelected = isSelected,
                        downloadProgress = state.downloadProgress[model],
                        canRemove = canRemove,
                        isImporting = state.isImportingModel,
                        onSelect = { onSelectModel(model) },
                        onDownload = { onDownloadModel(model) },
                        onCancelDownload = { onCancelDownload(model) },
                        onRemove = { onRemoveModel(model) },
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(models.size) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier =
                                Modifier
                                    .width(if (active) 20.dp else 7.dp)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) DermaBlue else DermaBorder),
                        )
                    }
                }
            }
        }
        item {
            Surface(
                color = DermaBlueSoft,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.padding(horizontal = gutter),
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.models_research_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.models_research_body), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onOpenAdvanced) { Text(stringResource(R.string.models_open_research)) }
                }
            }
        }
    }
}
