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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.state.DermaTab
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBorder
import com.farrelad.dekko.ui.theme.DermaSurface
import com.farrelad.dekko.ui.theme.DermaTextSecondary

@Composable
fun DermaNavigation(
    active: DermaTab,
    onSelect: (DermaTab) -> Unit,
    onTakePhoto: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(DermaSurface)) {
        HorizontalDivider(color = DermaBorder)
        Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().selectableGroup().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                listOf(DermaTab.HOME, DermaTab.LEARN, DermaTab.LAB, DermaTab.SETTINGS).forEachIndexed { index, tab ->
                    if (index == 2) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            IconButton(
                                onClick = onTakePhoto,
                                modifier = Modifier.size(48.dp).clip(CircleShape).background(DermaBlue),
                            ) {
                                Icon(
                                    Icons.Outlined.CameraAlt,
                                    contentDescription = stringResource(R.string.home_btn_take_photo),
                                    tint = DermaSurface,
                                )
                            }
                            Text(
                                stringResource(R.string.nav_camera),
                                style = MaterialTheme.typography.labelSmall,
                                color = DermaBlue,
                            )
                        }
                    }
                    val selected = tab == active
                    val color = if (selected) DermaBlue else DermaTextSecondary
                    Column(
                        modifier =
                            Modifier.weight(1f).heightIn(min = 64.dp)
                                .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) })
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier.width(32.dp).height(3.dp)
                                .background(if (selected) DermaBlue else Color.Transparent, RoundedCornerShape(50)),
                        )
                        Spacer(Modifier.height(4.dp))
                        Icon(
                            when (tab) {
                                DermaTab.HOME -> Icons.Outlined.Home
                                DermaTab.LEARN -> Icons.AutoMirrored.Outlined.MenuBook
                                DermaTab.SETTINGS -> Icons.Outlined.Settings
                                else -> Icons.Outlined.Science
                            },
                            contentDescription = null,
                            tint = color,
                        )
                        Text(
                            stringResource(if (tab == DermaTab.LAB) R.string.nav_models else tab.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = color,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
