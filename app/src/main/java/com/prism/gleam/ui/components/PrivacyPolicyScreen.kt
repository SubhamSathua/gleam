package com.prism.gleam.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prism.gleam.ui.theme.GleamTheme

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val colors = GleamTheme.colors
    val scrollState = rememberScrollState()

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Header with Back Arrow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.canvas)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(
                            elevation = if (colors.isDark) 4.dp else 8.dp,
                            shape = CircleShape,
                            ambientColor = colors.contrastButton.copy(alpha = 0.08f),
                            spotColor = colors.contrastButton.copy(alpha = 0.12f)
                        )
                        .clip(CircleShape)
                        .background(colors.cardBackground)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                GleamHaptics.playSubtleClick(view)
                                onBack()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    MaterialSymbolIcon(
                        name = "arrow_back",
                        tint = colors.textTitle,
                        size = 20.dp
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(
                        text = "Privacy Policy",
                        color = colors.textTitle,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp
                    )
                    Text(
                        text = "100% On-Device • Zero Telemetry",
                        color = colors.textSub,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp, bottom = 16.dp)
            ) {

            // Selectable Text Container
            SelectionContainer {
                Column {
                    PrivacySectionCard(
                        title = "On-Device Brightness Control",
                        summary = "All brightness adjustments and ambient light sensor reads run strictly on your device. Internet access is only used if you explicitly open the optional Send Feedback form."
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    PrivacySectionCard(
                        title = "In-Memory Sensor Processing",
                        summary = "Ambient light sensor readings (measured in SI lux) are processed strictly in volatile device memory to compute display backlight values. Sensor history is never written to disk, databases, or local files."
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    PrivacySectionCard(
                        title = "System Settings Access",
                        summary = "The Modify System Settings permission (android.permission.WRITE_SETTINGS) is used exclusively to adjust screen brightness when sunlight override triggers. Gleam never accesses, reads, or modifies any other system setting."
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    PrivacySectionCard(
                        title = "No Analytics or Ad Trackers",
                        summary = "Gleam contains zero third-party advertising SDKs, analytics trackers, or user profiling code. The app is open-source software, allowing complete public verification of its source code."
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    PrivacySectionCard(
                        title = "Contact & Compliance",
                        summary = "If you have questions regarding this privacy policy or our open-source privacy architecture, reach out via GitHub or contact contact.hefty730@slmail.me."
                    )
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
            }
        }
    }
}

@Composable
private fun PrivacySectionCard(
    title: String,
    summary: String
) {
    val colors = GleamTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 4.dp else 8.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = colors.contrastButton.copy(alpha = 0.05f),
                spotColor = colors.contrastButton.copy(alpha = 0.08f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(colors.cardBackground)
            .padding(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                color = colors.textTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = summary,
                color = colors.textSub,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}
