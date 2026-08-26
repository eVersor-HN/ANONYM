package io.github.eversorhn.anonym.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import io.github.eversorhn.anonym.ui.components.CorpoButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.eversorhn.anonym.R
import io.github.eversorhn.anonym.ui.theme.CorpoAccent
import io.github.eversorhn.anonym.ui.theme.CorpoSteel
import io.github.eversorhn.anonym.ui.theme.AnonymLayout

private data class OnboardingStep(val titleRes: Int, val bodyRes: Int)

private val ONBOARDING_STEPS = listOf(
    OnboardingStep(R.string.onboarding_step1_title, R.string.onboarding_step1_body),
    OnboardingStep(R.string.onboarding_step2_title, R.string.onboarding_step2_body),
    OnboardingStep(R.string.onboarding_step3_title, R.string.onboarding_step3_body),
    OnboardingStep(R.string.onboarding_step4_title, R.string.onboarding_step4_body),
    OnboardingStep(R.string.onboarding_step5_title, R.string.onboarding_step5_body),
)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val step = ONBOARDING_STEPS[stepIndex]
    val isLast = stepIndex == ONBOARDING_STEPS.lastIndex

    Scaffold { padding ->
        // Centred and capped like every other screen: at full landscape or tablet width the body
        // copy would otherwise run in lines far too long to read comfortably.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = AnonymLayout.ContentMaxWidth)
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // The body scrolls so the navigation buttons stay on screen at large font scales
            // and in landscape, no matter how long a step's copy is.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ONBOARDING_STEPS.indices.forEach { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .background(if (index <= stepIndex) CorpoAccent else CorpoSteel),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
                Text(stringResource(step.titleRes), style = MaterialTheme.typography.titleLarge, color = CorpoAccent)
                Spacer(modifier = Modifier.height(16.dp))
                Text(stringResource(step.bodyRes), style = MaterialTheme.typography.bodyLarge)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // On the last step "Skip" and "Get started" would both just call onDone, so it
                // drops away rather than sitting next to the primary button doing the same thing.
                if (!isLast) {
                    TextButton(onClick = onDone) {
                        Text(stringResource(R.string.onboarding_skip))
                    }
                } else {
                    Spacer(modifier = Modifier)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stepIndex > 0) {
                        TextButton(onClick = { stepIndex-- }) {
                            Text(stringResource(R.string.onboarding_back))
                        }
                    }
                    CorpoButton(
                        text = stringResource(if (isLast) R.string.onboarding_done else R.string.onboarding_next),
                        onClick = { if (isLast) onDone() else stepIndex++ },
                    )
                }
            }
        }
        }
    }
}
