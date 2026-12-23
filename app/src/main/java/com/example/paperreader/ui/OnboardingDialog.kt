package com.example.paperreader.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.paperreader.LocalAppStrings
import kotlinx.coroutines.launch

@Composable
fun OnboardingDialog(
    isFullGuide: Boolean = false,
    bgCard: Color,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onFinish: () -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    data class OnboardingSlide(
        val icon: ImageVector,
        val title: String,
        val description: String
    )

    val allSlides = listOf(
        OnboardingSlide(Icons.AutoMirrored.Outlined.MenuBook, strings.onbPage1Title, strings.onbPage1Desc),
        OnboardingSlide(Icons.Outlined.Translate, strings.onbPage2Title, strings.onbPage2Desc),
        OnboardingSlide(Icons.Outlined.AutoAwesome, strings.onbPage3Title, strings.onbPage3Desc),
        OnboardingSlide(Icons.Outlined.Headphones, strings.onbPage4Title, strings.onbPage4Desc),
        OnboardingSlide(Icons.Outlined.Fullscreen, strings.onbPage5Title, strings.onbPage5Desc),
        OnboardingSlide(Icons.Outlined.BookmarkAdd, strings.onbPage6Title, strings.onbPage6Desc),
        OnboardingSlide(Icons.Outlined.Wallpaper, strings.onbPage7Title, strings.onbPage7Desc)
    )
    val slides = if (isFullGuide) allSlides else allSlides.take(4)

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val isLastPage = pagerState.currentPage == slides.lastIndex

    val isLandscape = LocalConfiguration.current.orientation ==
            Configuration.ORIENTATION_LANDSCAPE

    Dialog(onDismissRequest = onFinish) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(bgCard)
                .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${slides.size}",
                    fontSize = 12.sp,
                    color = textMuted,
                    modifier = Modifier.padding(start = 6.dp)
                )
                TextButton(
                    onClick = onFinish,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = if (isFullGuide) strings.close else strings.onboardingSkip,
                        fontSize = 12.sp,
                        color = textMuted
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isLandscape) Modifier.height(165.dp)
                        else Modifier.heightIn(min = 260.dp, max = 320.dp)
                    )
            ) { pageIdx ->
                val slide = slides[pageIdx]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 44.dp else 64.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.55f))
                            .border(1.dp, borderColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = slide.icon,
                            contentDescription = null,
                            tint = textMain,
                            modifier = Modifier.size(if (isLandscape) 22.dp else 32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 16.dp))
                    Text(
                        text = slide.title,
                        fontSize = if (isLandscape) 16.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMain,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 10.dp))
                    Text(
                        text = slide.description,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Индикаторы страниц (точки)
            Row(
                modifier = Modifier.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .width(if (active) 20.dp else 7.dp)
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(if (active) textMain else borderColor)
                    )
                }
            }

            Button(
                onClick = {
                    if (isLastPage) {
                        onFinish()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(42.dp)
            ) {
                Text(
                    text = if (isLastPage) strings.onboardingStart else strings.onboardingNext,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}