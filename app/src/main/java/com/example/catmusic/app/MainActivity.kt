package com.example.catmusic.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.core.content.ContextCompat
import com.example.catmusic.ui.home.HomeRoute
import com.example.catmusic.ui.player.PlayerRoute
import com.example.catmusic.ui.songlist.SongListRoute
import com.example.catmusic.ui.welcome.WelcomeRoute
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        setContent {
            MaterialTheme {
                Surface(color = Color.White) {
                    AppNav()
                }
            }
        }
    }
}

@Composable
private fun AppNav() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = NavDestinations.HOME) {
        composable(NavDestinations.WELCOME) {
            WelcomeRoute(
                onEnter = {
                    navController.navigate(NavDestinations.HOME) {
                        popUpTo(NavDestinations.WELCOME) { inclusive = true }
                    }
                }
            )
        }
        composable(NavDestinations.HOME) {
            HomeRoute(
                onAlbumClick = { id, title, picUrl ->
                    navController.navigate(NavDestinations.SongList.createRoute(id, title, picUrl))
                }
            )
        }
        composable(NavDestinations.SongList.route) { backStackEntry ->
            val albumId = backStackEntry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val title = backStackEntry.arguments?.getString("title").orEmpty()
            val pic = backStackEntry.arguments?.getString("pic").orEmpty()
            SongListRoute(
                albumId = albumId,
                albumTitle = title,
                albumPicUrl = pic,
                onBack = { navController.popBackStack() },
                onOpenPlayer = { navController.navigate(NavDestinations.PLAYER) },
            )
        }
        composable(NavDestinations.PLAYER) {
            PlayerRoute(onBack = { navController.popBackStack() })
        }
    }
}
