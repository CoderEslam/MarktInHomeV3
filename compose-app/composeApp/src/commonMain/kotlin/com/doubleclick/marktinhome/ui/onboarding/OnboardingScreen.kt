package com.doubleclick.marktinhome.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinNavigatorScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.new_user
import com.doubleclick.marktinhome.generated.resources.onboarding_1
import com.doubleclick.marktinhome.generated.resources.onboarding_2
import com.doubleclick.marktinhome.generated.resources.onboarding_3
import com.doubleclick.marktinhome.generated.resources.onboarding_4
import com.doubleclick.marktinhome.generated.resources.onboarding_next
import com.doubleclick.marktinhome.generated.resources.onboarding_skip
import com.doubleclick.marktinhome.generated.resources.onboarding_title_1
import com.doubleclick.marktinhome.generated.resources.onboarding_title_2
import com.doubleclick.marktinhome.generated.resources.onboarding_title_3
import com.doubleclick.marktinhome.generated.resources.onboarding_title_4
import com.doubleclick.marktinhome.generated.resources.sign_in
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.auth.login.LoginScreen
import com.doubleclick.marktinhome.ui.auth.register.RegisterScreen
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import dev.glint.compose.background.aurora
import dev.glint.compose.text.TypewriterText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val pages: List<Pair<StringResource, DrawableResource>> = listOf(
    Res.string.onboarding_title_1 to Res.drawable.onboarding_1,
    Res.string.onboarding_title_2 to Res.drawable.onboarding_2,
    Res.string.onboarding_title_3 to Res.drawable.onboarding_3,
    Res.string.onboarding_title_4 to Res.drawable.onboarding_4,
)

class OnboardingScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = navigator.koinNavigatorScreenModel<OnboardingViewModel>()
        val state by viewModel.state.collectAsState()
        val pagerState = rememberPagerState { state.pageCount }
        val scope = rememberCoroutineScope()

        LaunchedEffect(pagerState.currentPage) {
            viewModel.onEvent(OnboardingEvent.PageChanged(pagerState.currentPage))
        }

        Box(Modifier.fillMaxSize().aurora()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(Dimens.spaceSm), horizontalArrangement = Arrangement.End) {
                    if (!state.isLast) {
                        TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(state.pageCount - 1) } }) {
                            Text(stringResource(Res.string.onboarding_skip), color = Color.White)
                        }
                    }
                }
                HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                    val (title, art) = pages[index]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Dimens.spaceXl, Alignment.CenterVertically),
                        modifier = Modifier.fillMaxSize().padding(horizontal = Dimens.spaceXl)
                    ) {
                        Image(
                            painter = painterResource(art),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.weight(1f, fill = false).fillMaxWidth()
                        )
                        // Typed out each time its page becomes the current one.
                        if (pagerState.currentPage == index) {
                            key(index) {
                                TypewriterText(
                                    text = stringResource(title),
                                    style = TextStyle(
                                        color = Color.White,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(title),
                                style = TextStyle(color = Color.Transparent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm), modifier = Modifier.padding(Dimens.spaceLg)) {
                    repeat(state.pageCount) { i ->
                        Box(
                            Modifier.size(if (i == pagerState.currentPage) 12.dp else 8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (i == pagerState.currentPage) 1f else 0.5f))
                        )
                    }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
                    modifier = Modifier.padding(horizontal = Dimens.screenPadding).padding(bottom = Dimens.spaceXl)
                ) {
                    if (state.isLast) {
                        PrimaryButton(
                            text = stringResource(Res.string.sign_in),
                            onClick = {
                                viewModel.onEvent(OnboardingEvent.Finish)
                                navigator.replaceAll(LoginScreen())
                            }
                        )
                        OutlinedButton(
                            onClick = {
                                viewModel.onEvent(OnboardingEvent.Finish)
                                // Login underneath, so Register's back goes to Login.
                                navigator.replaceAll(listOf(LoginScreen(), RegisterScreen()))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(Res.string.new_user), color = Color.White) }
                    } else {
                        PrimaryButton(
                            text = stringResource(Res.string.onboarding_next),
                            onClick = { scope.launch { pagerState.animateScrollToPage(state.page + 1) } }
                        )
                    }
                }
            }
        }
    }
}
