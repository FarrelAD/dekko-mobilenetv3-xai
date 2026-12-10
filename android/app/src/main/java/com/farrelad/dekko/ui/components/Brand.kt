package com.farrelad.dekko.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.theme.DermaBlue

@Composable
fun DermaWordmark(
    modifier: Modifier = Modifier,
    onBlue: Boolean = false,
) {
    Text(
        text = stringResource(R.string.app_name),
        modifier = modifier,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Black,
        color = if (onBlue) Color.White else DermaBlue,
    )
}

@Composable
fun DermaMascot(
    modifier: Modifier = Modifier,
    pose: Int = R.drawable.dermascan_gecko,
) {
    Image(
        painter = painterResource(pose),
        contentDescription = null,
        modifier = modifier.size(80.dp),
    )
}
