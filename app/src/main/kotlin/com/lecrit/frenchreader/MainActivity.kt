package com.lecrit.frenchreader

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lecrit.frenchreader.data.ArticleRepository
import com.lecrit.frenchreader.data.DeepSeekConfigStore
import com.lecrit.frenchreader.data.DeepSeekSentenceService
import com.lecrit.frenchreader.data.FrenchDictionaryRepository
import com.lecrit.frenchreader.data.ReadingArchiveStore
import com.lecrit.frenchreader.data.ReadingPreferenceStore
import com.lecrit.frenchreader.data.RssFeedStore
import com.lecrit.frenchreader.ui.home.HomeScreen
import com.lecrit.frenchreader.ui.home.HomeViewModel
import com.lecrit.frenchreader.ui.reader.ReaderScreen
import com.lecrit.frenchreader.ui.reader.ReaderViewModel
import com.lecrit.frenchreader.ui.theme.EditorialPaperTheme
import com.lecrit.frenchreader.util.PageTurnDirection
import com.lecrit.frenchreader.util.PageTurnKeyDispatcher
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val preferenceStore by lazy {
        ReadingPreferenceStore(applicationContext)
    }

    private val archiveStore by lazy {
        ReadingArchiveStore(applicationContext)
    }

    private val deepSeekConfigStore by lazy {
        DeepSeekConfigStore(applicationContext)
    }

    private val deepSeekSentenceService by lazy {
        DeepSeekSentenceService(deepSeekConfigStore)
    }

    private val articleRepository by lazy {
        ArticleRepository(
            feedStore = RssFeedStore(applicationContext),
            preferenceStore = preferenceStore,
            archiveStore = archiveStore
        )
    }

    private val dictionaryRepository by lazy {
        FrenchDictionaryRepository(applicationContext)
    }

    private val pageTurnDispatcher = PageTurnKeyDispatcher().apply {
        enabled = BuildConfig.IS_EINK_EDITION
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            dictionaryRepository.preload()
        }

        setContent {
            EditorialPaperTheme(isEInk = BuildConfig.IS_EINK_EDITION) {
                val navController = rememberNavController()
                var hasAutoResumed by rememberSaveable { mutableStateOf(false) }
                val resumeArticleId = rememberSaveable {
                    archiveStore.getLastReadingSession()?.articleId?.takeIf { id ->
                        articleRepository.getArticleById(id) != null
                    }.orEmpty()
                }
                LaunchedEffect(resumeArticleId) {
                    if (!hasAutoResumed && resumeArticleId.isNotBlank()) {
                        hasAutoResumed = true
                        navController.navigate("reader/$resumeArticleId") {
                            launchSingleTop = true
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = "home"
                ) {
                    composable("home") {
                        val homeViewModel: HomeViewModel = viewModel(
                            factory = HomeViewModel.Factory(
                                articleRepository = articleRepository,
                                preferenceStore = preferenceStore,
                                archiveStore = archiveStore,
                                deepSeekConfigStore = deepSeekConfigStore,
                                deepSeekSentenceService = deepSeekSentenceService
                            )
                        )
                        HomeScreen(
                            viewModel = homeViewModel,
                            onArticleClick = { articleId ->
                                navController.navigate("reader/$articleId")
                            },
                            pageTurnDispatcher = pageTurnDispatcher
                        )
                    }

                    composable(
                        route = "reader/{articleId}",
                        arguments = listOf(
                            navArgument("articleId") { type = NavType.StringType }
                        )
                    ) { backStackEntry ->
                        val articleId = backStackEntry.arguments?.getString("articleId").orEmpty()
                        val readerViewModel: ReaderViewModel = viewModel(
                            key = "reader_$articleId",
                            factory = ReaderViewModel.Factory(
                                articleId = articleId,
                                articleRepository = articleRepository,
                                dictionaryRepository = dictionaryRepository,
                                preferenceStore = preferenceStore,
                                archiveStore = archiveStore,
                                deepSeekSentenceService = deepSeekSentenceService,
                                onPreferencesUpdated = { articleRepository.rerankArticles() }
                            )
                        )
                        ReaderScreen(
                            viewModel = readerViewModel,
                            onBackClick = { navController.popBackStack() },
                            pageTurnDispatcher = pageTurnDispatcher
                        )
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (BuildConfig.IS_EINK_EDITION && pageTurnDispatcher.enabled) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_PAGE_UP -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        pageTurnDispatcher.dispatch(PageTurnDirection.PREVIOUS)
                    }
                    return true
                }

                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_PAGE_DOWN -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        pageTurnDispatcher.dispatch(PageTurnDirection.NEXT)
                    }
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
