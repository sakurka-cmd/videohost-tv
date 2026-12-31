package com.videohost.tv.ui

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.videohost.tv.data.api.LoginRequest
import com.videohost.tv.data.api.VideoHostRepository
import com.videohost.tv.ui.screens.home.HomeScreen
import com.videohost.tv.ui.screens.login.LoginScreen
import com.videohost.tv.ui.screens.player.PlaybackTarget
import com.videohost.tv.ui.screens.player.PlayerScreen
import com.videohost.tv.ui.screens.settings.SettingsScreen
import com.videohost.tv.ui.screens.splash.SplashScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.URLEncoder

object Routes {
    const val Splash = "splash"
    const val Login = "login"
    const val Settings = "settings"
    const val Home = "home"
    const val Player = "player"
}

suspend fun processIntentExtras(
    repo: VideoHostRepository,
    serverUrl: String?,
    username: String?,
    password: String?,
): PendingAction {
    if (!serverUrl.isNullOrEmpty()) {
        val cleaned = serverUrl.trim().trimEnd('/')
        if (cleaned.startsWith("http://") || cleaned.startsWith("https://")) {
            repo.setServerUrl(cleaned)
            Log.i("NavGraph", "CLI: server_url set to $cleaned")
        }
    }
    if (!username.isNullOrEmpty() && !password.isNullOrEmpty()) {
        return withContext(Dispatchers.IO) {
            try {
                val api = repo.getApi()
                val session = api.login(LoginRequest(username, password))
                Log.i("NavGraph", "CLI: logged in as ${session.username} (id=${session.id})")
                PendingAction.GoHome
            } catch (e: Exception) {
                Log.e("NavGraph", "CLI: auto-login failed", e)
                PendingAction.GoLogin
            }
        }
    }
    return if (!serverUrl.isNullOrEmpty()) PendingAction.GoLogin else PendingAction.ProceedNormally
}

sealed class PendingAction {
    object ProceedNormally : PendingAction()
    object GoLogin : PendingAction()
    object GoHome : PendingAction()
}

@Composable
fun NavGraph(repo: VideoHostRepository, serverUrl: String? = null, username: String? = null, password: String? = null) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()

    NavHost(navController = nav, startDestination = Routes.Splash) {

        composable(Routes.Splash) {
            SplashScreen()
            LaunchedEffect(Unit) {
                val action = processIntentExtras(repo, serverUrl, username, password)
                val url = repo.serverUrlFlow.first()
                val session = repo.sessionCookieFlow.first()
                when {
                    action is PendingAction.GoHome -> nav.navigate(Routes.Home) { popUpTo(0) }
                    action is PendingAction.GoLogin -> nav.navigate(Routes.Login) { popUpTo(0) }
                    url.isEmpty() -> nav.navigate(Routes.Settings) { popUpTo(0) }
                    session.isEmpty() -> nav.navigate(Routes.Login) { popUpTo(0) }
                    else -> nav.navigate(Routes.Home) { popUpTo(0) }
                }
            }
        }

        composable(Routes.Settings) {
            SettingsScreen(
                repo = repo,
                onDone = {
                    scope.launch {
                        val url = repo.serverUrlFlow.first()
                        val session = repo.sessionCookieFlow.first()
                        val previousRoute = nav.previousBackStackEntry?.destination?.route
                        when {
                            url.isEmpty() -> Unit
                            session.isEmpty() -> nav.navigate(Routes.Login) { popUpTo(0) }
                            previousRoute == Routes.Home -> nav.popBackStack()
                            else -> nav.navigate(Routes.Home) { popUpTo(0) }
                        }
                    }
                },
                onBack = {
                    val previousRoute = nav.previousBackStackEntry?.destination?.route
                    if (previousRoute == Routes.Home || previousRoute == Routes.Login) {
                        nav.popBackStack()
                    } else {
                        scope.launch {
                            val url = repo.serverUrlFlow.first()
                            val session = repo.sessionCookieFlow.first()
                            when {
                                url.isEmpty() -> Unit
                                session.isEmpty() -> nav.navigate(Routes.Login) { popUpTo(0) }
                                else -> nav.navigate(Routes.Home) { popUpTo(0) }
                            }
                        }
                    }
                },
                onLogout = {
                    scope.launch {
                        repo.clearSession()
                        nav.navigate(Routes.Login) { popUpTo(0) }
                    }
                },
            )
        }

        composable(Routes.Login) {
            LoginScreen(
                repo = repo,
                onLoggedIn = {
                    nav.navigate(Routes.Home) { popUpTo(0) }
                },
                onOpenSettings = {
                    nav.navigate(Routes.Settings)
                },
            )
        }

        composable(Routes.Home) {
            HomeScreen(
                repo = repo,
                onPlayVideo = { playlistId, videoId, allIds, allTitles, allHasSubtitles, allSubtitleLanguages ->
                    val target = PlaybackTarget(
                        playlistId = playlistId,
                        videoId = videoId,
                        allVideoIds = allIds,
                        allVideoTitles = allTitles,
                        allVideoHasSubtitles = allHasSubtitles,
                        allVideoSubtitleLanguages = allSubtitleLanguages,
                    )
                    val json = Json.encodeToString(PlaybackTarget.serializer(), target)
                    val encoded = URLEncoder.encode(json, "UTF-8")
                    nav.navigate("${Routes.Player}/$encoded")
                },
                onOpenSettings = {
                    nav.navigate(Routes.Settings)
                },
                onLogout = {
                    scope.launch {
                        repo.clearSession()
                        nav.navigate(Routes.Login) { popUpTo(0) }
                    }
                },
            )
        }

        composable(
            route = "${Routes.Player}/{target}",
            arguments = listOf(navArgument("target") { type = NavType.StringType }),
        ) { backStackEntry ->
            // Navigation's NavType.StringType already URL-decodes the argument
            // value once. Do NOT call URLDecoder.decode() again: a video title
            // containing '%' would crash the decoder.
            val json = backStackEntry.arguments?.getString("target") ?: ""
            val target = try {
                Json.decodeFromString(PlaybackTarget.serializer(), json)
            } catch (e: Exception) {
                Log.e("NavGraph", "Failed to decode PlaybackTarget from nav arg", e)
                nav.popBackStack()
                return@composable
            }
            PlayerScreen(
                repo = repo,
                target = target,
                onClose = { nav.popBackStack() },
            )
        }
    }
}
