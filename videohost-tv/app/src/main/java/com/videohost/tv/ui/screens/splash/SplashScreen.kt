package com.videohost.tv.ui.screens.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.videohost.tv.R
import com.videohost.tv.ui.theme.UTubeColors

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(UTubeColors.Background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            AsyncImage(
                model = R.mipmap.ic_launcher,
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(112.dp),
            )
            Text(
                text = stringResource(R.string.app_name),
                color = UTubeColors.TextPrimary,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
            )
            CircularProgressIndicator(color = UTubeColors.BrandRed)
            Text(
                text = stringResource(R.string.splash_loading),
                color = UTubeColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
