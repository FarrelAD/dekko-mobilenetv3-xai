package com.farrelad.dekko.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.ui.state.DermaTab
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaMintSoft
import com.farrelad.dekko.ui.theme.DermaSurface
import com.farrelad.dekko.ui.theme.DermaTextPrimary

@Composable
fun DermaNavigation(
    active: DermaTab,
    onSelect: (DermaTab) -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().background(DermaBackground).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = DermaTextPrimary, modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            Row(Modifier.selectableGroup().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(DermaTab.HOME, DermaTab.LAB).forEach { tab ->
                    val selected = tab == active
                    val icon =
                        when (tab) {
                            DermaTab.HOME -> Icons.Outlined.Home
                            DermaTab.ANALYSIS -> Icons.Outlined.Analytics
                            DermaTab.LAB -> Icons.Outlined.Science
                        }
                    Column(
                        modifier =
                            Modifier.weight(
                                1f,
                            ).heightIn(
                                min = 52.dp,
                            ).background(
                                if (selected) DermaMintSoft else DermaTextPrimary,
                                RoundedCornerShape(22.dp),
                            ).selectable(selected = selected, role = Role.Tab, onClick = {
                                onSelect(tab)
                            }).padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (selected) DermaTextPrimary else DermaSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) DermaTextPrimary else DermaSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
