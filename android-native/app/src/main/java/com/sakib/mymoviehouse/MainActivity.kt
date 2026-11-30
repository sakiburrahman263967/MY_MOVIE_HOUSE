package com.sakib.mymoviehouse

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.ui.DUMMY_VIDEO_URL
import com.sakib.mymoviehouse.ui.DetailScreen
import com.sakib.mymoviehouse.ui.HomeScreen
import com.sakib.mymoviehouse.ui.VideoPlayerScreen
import com.sakib.mymoviehouse.ui.theme.LiquidGlassBackground
import com.sakib.mymoviehouse.ui.theme.LiquidGlassTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LiquidGlassTheme {
                val navController = rememberNavController()
                // In-memory preview handoff so DetailScreen renders poster/title immediately while /api/meta loads
                val previewCache = remember { mutableMapOf<String, Meta>() }

                LiquidGlassBackground(modifier = Modifier.fillMaxSize()) {
                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                onMovieClick = { movie ->
                                    val type = movie.type.ifBlank { "movie" }
                                    val id = movie.id.ifBlank { return@HomeScreen }
                                    previewCache["$type:$id"] = movie
                                    navController.navigate(
                                        "detail?type=${Uri.encode(type)}&id=${Uri.encode(id)}"
                                    )
                                },
                            )
                        }

                        composable(
                            route = "detail?type={type}&id={id}",
                            arguments = listOf(
                                navArgument("type") {
                                    type = NavType.StringType
                                    defaultValue = "movie"
                                },
                                navArgument("id") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                            ),
                        ) { backStackEntry ->
                            val type = Uri.decode(backStackEntry.arguments?.getString("type") ?: "movie")
                            val id = Uri.decode(backStackEntry.arguments?.getString("id") ?: "")
                            val preview = previewCache["$type:$id"]

                            DetailScreen(
                                type = type,
                                id = id,
                                initialPreview = preview,
                                onBack = { navController.popBackStack() },
                                onPlayStream = { resolved, title ->
                                    val route = buildString {
                                        append("player?url=").append(Uri.encode(resolved.playableUrl))
                                        append("&rawUrl=").append(Uri.encode(resolved.rawUrl))
                                        append("&title=").append(Uri.encode(title))
                                        append("&transcoded=").append(resolved.isTranscoded)
                                    }
                                    navController.navigate(route)
                                },
                            )
                        }

                        composable(
                            route = "player?url={url}&rawUrl={rawUrl}&title={title}&transcoded={transcoded}",
                            arguments = listOf(
                                navArgument("url") {
                                    type = NavType.StringType
                                    defaultValue = DUMMY_VIDEO_URL
                                },
                                navArgument("rawUrl") {
                                    type = NavType.StringType
                                    defaultValue = DUMMY_VIDEO_URL
                                },
                                navArgument("title") {
                                    type = NavType.StringType
                                    defaultValue = "My Movie House"
                                },
                                navArgument("transcoded") {
                                    type = NavType.BoolType
                                    defaultValue = false
                                },
                            ),
                        ) { backStackEntry ->
                            val url = Uri.decode(backStackEntry.arguments?.getString("url") ?: DUMMY_VIDEO_URL)
                            val rawUrl = Uri.decode(backStackEntry.arguments?.getString("rawUrl") ?: url)
                            val title = Uri.decode(backStackEntry.arguments?.getString("title") ?: "My Movie House")
                            val transcoded = backStackEntry.arguments?.getBoolean("transcoded") ?: false

                            VideoPlayerScreen(
                                streamUrl = url,
                                rawUrl = rawUrl,
                                title = title,
                                isTranscodedInitially = transcoded,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
