package com.farrelad.dekko.ui.components

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaSurfaceSoft
import com.farrelad.dekko.ui.theme.DermaTextSecondary

private enum class AppLanguage(
    val tag: String,
    val labelRes: Int,
) {
    EN("en", R.string.language_en),
    ID("in", R.string.language_id),
}

@Composable
fun LanguageTogglePill(
    modifier: Modifier = Modifier,
    minimumTouchTarget: Boolean = false,
) {
    val appLocales = AppCompatDelegate.getApplicationLocales()
    val activeLangCode =
        if (!appLocales.isEmpty) {
            appLocales[0]?.language
        } else {
            LocalConfiguration.current.locales[0]?.language
        }
    val isIndonesian = activeLangCode == "in" || activeLangCode == "id"
    val activeLanguage = if (isIndonesian) AppLanguage.ID else AppLanguage.EN
    val switchDescription = stringResource(R.string.language_switch_cd)

    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(DermaSurfaceSoft)
                .padding(3.dp)
                .semantics { contentDescription = switchDescription },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppLanguage.entries.forEach { lang ->
            val isSelected = lang == activeLanguage
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .then(if (minimumTouchTarget) Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp) else Modifier)
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) DermaBlueSoft else Color.Transparent)
                        .clickable(role = Role.Tab) {
                            if (!isSelected) {
                                AppCompatDelegate.setApplicationLocales(
                                    LocaleListCompat.forLanguageTags(lang.tag),
                                )
                            }
                        }
                        .semantics { selected = isSelected }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(lang.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) DermaBlue else DermaTextSecondary,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}
