package com.dermascan.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dermascan.app.R
import com.dermascan.app.ui.theme.DermaBlue
import com.dermascan.app.ui.theme.DermaTextPrimary

@Composable
fun DermaWordmark(
    modifier: Modifier = Modifier,
    onBlue: Boolean = false,
) {
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = "DermaScan XAI" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand_mark),
            contentDescription = null,
            modifier = Modifier.size(36.dp).background(DermaBlue, RoundedCornerShape(10.dp)),
        )
        Text(
            text = "Derma",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = if (onBlue) Color.White else DermaTextPrimary,
        )
        Text(
            text = "Scan",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = if (onBlue) Color(0xFFBCE9D1) else DermaBlue,
        )
        Text(
            text = "XAI",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (onBlue) Color.White else DermaBlue,
        )
    }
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
