package com.example.upk.core.ui.tutorial

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
internal fun TutorialTooltipCard(
    title: String,
    description: String,
    nextLabel: String,
    onNextClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
    previousLabel: String? = null,
    onPreviousClick: (() -> Unit)? = null,
    progress: TutorialProgress? = null,
    closeContentDescription: String = "Close tutorial",
) {
    val containerColor = MaterialTheme.colorScheme.primary
    val contentColor = MaterialTheme.colorScheme.onPrimary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismissClick,
                    modifier = Modifier.semantics {
                        contentDescription = closeContentDescription
                    },
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val stroke = 2.dp.toPx()
                        drawLine(
                            color = contentColor,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = contentColor,
                            start = Offset(size.width, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(end = 8.dp),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (progress != null) {
                    Text(
                        text = "${progress.currentStep} / ${progress.totalSteps}",
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.85f),
                    )
                } else {
                    Spacer(modifier = Modifier)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (previousLabel != null && onPreviousClick != null) {
                        TextButton(
                            onClick = onPreviousClick,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = contentColor,
                            ),
                        ) {
                            Text(
                                text = previousLabel,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    Button(
                        onClick = onNextClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = contentColor.copy(alpha = 0.24f),
                            contentColor = contentColor,
                        ),
                    ) {
                        Text(
                            text = nextLabel,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TutorialTooltipCardPreview() {
    MaterialTheme {
        TutorialTooltipCard(
            title = "Select a track",
            description = "Tap the track you want to play with sound effects.",
            nextLabel = "Next",
            onNextClick = {},
            onDismissClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TutorialTooltipCardWithProgressAndBackPreview() {
    MaterialTheme {
        TutorialTooltipCard(
            title = "Select a track",
            description = "Tap the track you want to play with sound effects.",
            nextLabel = "Next",
            onNextClick = {},
            onDismissClick = {},
            modifier = Modifier.padding(16.dp),
            previousLabel = "Back",
            onPreviousClick = {},
            progress = TutorialProgress(currentStep = 2, totalSteps = 5),
        )
    }
}
