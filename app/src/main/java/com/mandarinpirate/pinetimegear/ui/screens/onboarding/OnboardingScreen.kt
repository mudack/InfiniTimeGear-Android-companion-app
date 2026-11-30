package com.mandarinpirate.pinetimegear.ui.screens.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.theme.PineTimeGearCompanionAppTheme

private data class OnboardingFeature(
    @DrawableRes val icon: Int,
    @StringRes val text: Int,
)

private val onboardingFeatures = listOf(
    OnboardingFeature(R.drawable.ic_notifications, R.string.onboarding_feature_notifications),
    OnboardingFeature(R.drawable.ic_heart, R.string.onboarding_feature_health),
    OnboardingFeature(R.drawable.ic_music_note, R.string.onboarding_feature_media),
    OnboardingFeature(R.drawable.ic_system_update, R.string.onboarding_feature_firmware),
)

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    PineTimeGearCompanionAppTheme {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            OnboardingContent(
                modifier = Modifier.padding(innerPadding),
                onStartClick = onFinished,
            )
        }
    }
}

@Composable
fun OnboardingContent(
    modifier: Modifier = Modifier,
    onStartClick: () -> Unit = {},
) {
    val horizontalPadding = dimensionResource(R.dimen.onboarding_horizontal_padding)
    val verticalPadding = dimensionResource(R.dimen.onboarding_vertical_padding)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                modifier = Modifier.height(dimensionResource(R.dimen.onboarding_logo_height)),
                painter = painterResource(R.drawable.pine64_logo),
                contentDescription = null,
            )
            Spacer(Modifier.height(dimensionResource(R.dimen.onboarding_logo_bottom_space)))
            Text(
                text = stringResource(R.string.onboarding_header),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(dimensionResource(R.dimen.onboarding_small_space)))
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(dimensionResource(R.dimen.onboarding_features_top_space)))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.onboarding_features_space_between)
                ),
            ) {
                onboardingFeatures.forEach { feature ->
                    OnboardingFeatureRow(feature)
                }
            }
        }

        Text(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.onboarding_requirements_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(dimensionResource(R.dimen.onboarding_small_space)))
        Button(
            modifier = Modifier
                .fillMaxWidth()
                .height(dimensionResource(R.dimen.onboarding_button_height)),
            onClick = onStartClick,
        ) {
            Text(text = stringResource(R.string.onboarding_start_button))
        }
    }
}

@Composable
private fun OnboardingFeatureRow(feature: OnboardingFeature) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            modifier = Modifier.size(dimensionResource(R.dimen.onboarding_feature_icon_size)),
            painter = painterResource(feature.icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.size(dimensionResource(R.dimen.onboarding_features_space_between)))
        Text(
            text = stringResource(feature.text),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun OnboardingContentPreview() {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        OnboardingContent(
            modifier = Modifier.padding(innerPadding),
            onStartClick = {},
        )
    }
}