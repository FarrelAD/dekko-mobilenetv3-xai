package com.farrelad.dekko.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaSurfaceSoft
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbcdeGuideSheet(onDismiss: () -> Unit) {
    val items =
        listOf(
            Triple("A", stringResource(R.string.abcde_a_title), stringResource(R.string.abcde_a_desc)),
            Triple("B", stringResource(R.string.abcde_b_title), stringResource(R.string.abcde_b_desc)),
            Triple("C", stringResource(R.string.abcde_c_title), stringResource(R.string.abcde_c_desc)),
            Triple("D", stringResource(R.string.abcde_d_title), stringResource(R.string.abcde_d_desc)),
            Triple("E", stringResource(R.string.abcde_e_title), stringResource(R.string.abcde_e_desc)),
        )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DermaBackground,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        scrimColor = DermaTextPrimary.copy(alpha = 0.55f),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.abcde_title),
                style = MaterialTheme.typography.titleLarge,
                color = DermaTextPrimary,
            )
            Text(
                text = stringResource(R.string.abcde_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = DermaTextSecondary,
            )

            items.forEach { (letter, title, desc) ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        color = DermaSurfaceSoft,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.titleMedium,
                                color = DermaBlue,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = DermaTextPrimary,
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = DermaTextSecondary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DermaBlue),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp),
            ) {
                Text(stringResource(R.string.action_close_guide))
            }
        }
    }
}
