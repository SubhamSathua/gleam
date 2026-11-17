package com.prism.gleam.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prism.gleam.AppConstants
import com.prism.gleam.R
import com.prism.gleam.ui.theme.GleamTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onNavigateFeedback: () -> Unit = {},
    onNavigatePrivacyPolicy: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = GleamTheme.colors
    val scrollState = rememberScrollState()
    var showLicensesSheet by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Top App Bar (matches about-ui.html)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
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
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val strokeW = 2.2.dp.toPx()
                        drawLine(
                            color = colors.textTitle,
                            start = Offset(size.width * 0.8f, size.height * 0.5f),
                            end = Offset(size.width * 0.2f, size.height * 0.5f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = colors.textTitle,
                            start = Offset(size.width * 0.45f, size.height * 0.2f),
                            end = Offset(size.width * 0.18f, size.height * 0.5f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = colors.textTitle,
                            start = Offset(size.width * 0.18f, size.height * 0.5f),
                            end = Offset(size.width * 0.45f, size.height * 0.8f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = "About",
                    color = colors.textTitle,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp
                )
            }

            // Scrollable Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Hero Section (matches about-ui.html)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 34.dp, start = 12.dp, end = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .shadow(
                                elevation = if (colors.isDark) 8.dp else 10.dp,
                                shape = RoundedCornerShape(20.dp),
                                ambientColor = colors.contrastButton.copy(alpha = 0.18f),
                                spotColor = colors.contrastButton.copy(alpha = 0.22f)
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        colors.primaryAccent.copy(alpha = 0.16f),
                                        colors.primaryAccent.copy(alpha = 0.06f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = colors.primaryAccent.copy(alpha = 0.24f),
                                shape = RoundedCornerShape(20.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_app_icon),
                            contentDescription = "Gleam App Icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = AppConstants.APP_NAME,
                        color = colors.textTitle,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.cardBackground)
                            .border(1.dp, colors.trackGroove, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Version ${AppConstants.APP_VERSION}",
                            color = colors.textMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Instant sunlight auto-brightness via widgets, shortcuts, and Quick Settings.",
                        color = colors.textSub,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                // Actions Card (Play Store hidden since Gleam is not on Play)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.cardBackground)
                        .border(1.dp, colors.trackGroove, RoundedCornerShape(20.dp))
                ) {
                    AboutActionRow(
                        label = "Send Feedback",
                        isExternal = false,
                        iconType = AboutIconType.FEEDBACK,
                        onClick = {
                            GleamHaptics.playSubtleClick(view)
                            onNavigateFeedback()
                        }
                    )

                    AboutDivider()

                    AboutActionRow(
                        label = "Privacy Policy",
                        isExternal = false,
                        iconType = AboutIconType.PRIVACY,
                        onClick = {
                            GleamHaptics.playSubtleClick(view)
                            onNavigatePrivacyPolicy()
                        }
                    )

                    AboutDivider()

                    AboutActionRow(
                        label = "Open-Source Licenses",
                        isExternal = false,
                        iconType = AboutIconType.LICENSE,
                        onClick = {
                            GleamHaptics.playSubtleClick(view)
                            showLicensesSheet = true
                        }
                    )
                }

                Spacer(modifier = Modifier.weight(1f, fill = true))

                // Minimalist Footer
                Text(
                    text = "© 2026 Gleam",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 32.dp, bottom = 20.dp)
                )
            }
        }
    }

    if (showLicensesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLicensesSheet = false },
            sheetState = sheetState,
            containerColor = colors.cardBackground,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Open-Source Licenses",
                        color = colors.textTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.canvas)
                            .clickable { showLicensesSheet = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            color = colors.textSub,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppConstants.OSS_LICENSE_NAME,
                        color = colors.textTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF10B981).copy(alpha = 0.15f))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Free & Open Source",
                            color = Color(0xFF10B981),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Gleam is 100% free software. You can inspect, modify, and share the source code freely under the Apache License 2.0, provided as-is without warranty.",
                    color = colors.textSub,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.canvas)
                        .border(1.dp, colors.trackGroove, RoundedCornerShape(12.dp))
                        .clickable {
                            GleamHaptics.playSubtleClick(view)
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AppConstants.GITHUB_REPO_URL))
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "View Source on GitHub ↗",
                        color = colors.primaryAccent,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Built With",
                    color = colors.textTitle,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "• Jetpack Compose & Material 3 (Apache 2.0)\n• AndroidX Core & Activity KTX (Apache 2.0)\n• Kotlin Standard Library (Apache 2.0)",
                    color = colors.textSub,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

private enum class AboutIconType {
    FEEDBACK,
    PRIVACY,
    LICENSE
}

@Composable
private fun AboutActionRow(
    label: String,
    isExternal: Boolean,
    iconType: AboutIconType,
    onClick: () -> Unit
) {
    val colors = GleamTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(modifier = Modifier.size(20.dp)) {
                val strokeW = 1.8.dp.toPx()
                val iconColor = colors.textSub
                when (iconType) {
                    AboutIconType.FEEDBACK -> {
                        // Speech bubble
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(size.width * 0.1f, size.height * 0.14f),
                            size = size.copy(width = size.width * 0.8f, height = size.height * 0.62f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW)
                        )
                        drawLine(
                            color = iconColor,
                            start = Offset(size.width * 0.25f, size.height * 0.76f),
                            end = Offset(size.width * 0.15f, size.height * 0.9f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                    AboutIconType.PRIVACY -> {
                        // Shield outline
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(size.width * 0.5f, size.height * 0.1f)
                            lineTo(size.width * 0.85f, size.height * 0.26f)
                            lineTo(size.width * 0.85f, size.height * 0.52f)
                            cubicTo(
                                size.width * 0.85f, size.height * 0.74f,
                                size.width * 0.5f, size.height * 0.9f,
                                size.width * 0.5f, size.height * 0.9f
                            )
                            cubicTo(
                                size.width * 0.5f, size.height * 0.9f,
                                size.width * 0.15f, size.height * 0.74f,
                                size.width * 0.15f, size.height * 0.52f
                            )
                            lineTo(size.width * 0.15f, size.height * 0.26f)
                            close()
                        }
                        drawPath(
                            path = path,
                            color = iconColor,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW)
                        )
                    }
                    AboutIconType.LICENSE -> {
                        // Document outline
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(size.width * 0.18f, size.height * 0.1f),
                            size = size.copy(width = size.width * 0.64f, height = size.height * 0.8f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW)
                        )
                        drawLine(
                            color = iconColor,
                            start = Offset(size.width * 0.34f, size.height * 0.42f),
                            end = Offset(size.width * 0.66f, size.height * 0.42f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = iconColor,
                            start = Offset(size.width * 0.34f, size.height * 0.62f),
                            end = Offset(size.width * 0.66f, size.height * 0.62f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Text(
                text = label,
                color = colors.textTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.2).sp
            )
        }

        if (isExternal) {
            Text(
                text = "↗",
                color = colors.textMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            ChevronRight()
        }
    }
}

@Composable
private fun AboutDivider() {
    val colors = GleamTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.trackGroove.copy(alpha = 0.7f))
    )
}
