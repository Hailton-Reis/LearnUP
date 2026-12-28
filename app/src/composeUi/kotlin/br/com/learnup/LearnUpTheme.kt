package br.com.learnup

import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val paper = Color(0xFFF4F6EF)
private val ink = Color(0xFF132E28)
private val snow = Color(0xFFFEFFFA)
private val softGreen = Color(0xFFE1EFE4)

@Composable
internal fun LearnUpTheme(content: @Composable () -> Unit) {
    val assets = LocalContext.current.assets
    val type = remember(assets) {
        val body = FontFamily(Typeface.createFromAsset(assets, "fonts/dm_sans.ttf"))
        val display = FontFamily(Typeface.createFromAsset(assets, "fonts/instrument_serif.ttf"))
        Typography(
            headlineLarge = TextStyle(fontFamily = display, fontSize = 38.sp, lineHeight = 42.sp),
            headlineSmall = TextStyle(fontFamily = display, fontSize = 28.sp, lineHeight = 32.sp),
            bodyLarge = TextStyle(fontFamily = body, fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontFamily = body, fontSize = 14.sp, lineHeight = 20.sp),
            labelLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        )
    }
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = ink, onPrimary = snow,
            secondaryContainer = softGreen, onSecondaryContainer = ink,
            surface = snow, onSurface = ink,
            background = paper, onBackground = ink,
            error = Color(0xFF9B4029), errorContainer = Color(0xFFFCECE3),
            onErrorContainer = Color(0xFF6A2E20),
        ),
        typography = type,
        content = content,
    )
}

@Composable
internal fun LearnUpHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 5.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.learnup_brand),
            contentDescription = null,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 23.sp, fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(start = 10.dp).weight(1f),
        )
        TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}
