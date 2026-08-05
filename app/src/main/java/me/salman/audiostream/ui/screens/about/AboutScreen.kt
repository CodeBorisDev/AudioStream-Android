package me.salman.audiostream.ui.screens.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import me.salman.audiostream.ui.components.InfoCard
import me.salman.audiostream.ui.components.MetricRow
import me.salman.audiostream.ui.components.SectionTitle
import me.salman.audiostream.ui.theme.AudioStreamTheme
import me.salman.audiostream.ui.theme.BlueAccent
import me.salman.audiostream.ui.theme.DarkBackground
import me.salman.audiostream.ui.theme.DarkOutline
import me.salman.audiostream.ui.theme.DarkSurfaceVariant
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.TextPrimary
import me.salman.audiostream.ui.theme.TextSecondary
import me.salman.audiostream.viewmodel.AboutViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    modifier: Modifier = Modifier,
    viewModel: AboutViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "About",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground
                )
            )
        },
        containerColor = DarkBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = Dimens.SpacingNormal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingNormal)
        ) {
            // Header Block
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimens.SpacingLarge)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(MaterialTheme.shapes.large)
                            .background(DarkSurfaceVariant)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = BlueAccent,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(Dimens.SpacingNormal))

                    Text(
                        text = uiState.appName,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    Text(
                        text = "Version ${uiState.version}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // Overview Card
            item {
                SectionTitle(title = "Overview", icon = Icons.Default.Info)
                InfoCard {
                    Text(
                        text = uiState.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight
                    )
                }
            }

            // System Information Card
            item {
                SectionTitle(title = "App Specifications")
                InfoCard {
                    MetricRow(label = "Application Name", value = uiState.appName)
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    MetricRow(label = "Version", value = uiState.version)
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    MetricRow(label = "Developer", value = uiState.developer)
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    MetricRow(label = "Protocol Version", value = uiState.protocolVersion)
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    MetricRow(label = "License", value = uiState.license)
                }
            }

            item {
                Spacer(modifier = Modifier.height(Dimens.SpacingLarge))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AboutScreenPreview() {
    AudioStreamTheme {
        AboutScreen()
    }
}
