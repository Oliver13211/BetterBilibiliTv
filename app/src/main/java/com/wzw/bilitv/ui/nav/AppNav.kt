package com.wzw.bilitv.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wzw.bilitv.data.settings.SettingsStore
import com.wzw.bilitv.ui.detail.DetailScreen
import com.wzw.bilitv.ui.home.HomeScreen
import com.wzw.bilitv.ui.login.LoginScreen
import com.wzw.bilitv.ui.mine.FavAllScreen
import com.wzw.bilitv.ui.mine.HistoryAllScreen
import com.wzw.bilitv.ui.mine.MineScreen
import com.wzw.bilitv.ui.onboard.OnboardingScreen
import com.wzw.bilitv.ui.onboard.PostLoginScreen
import com.wzw.bilitv.ui.pgc.PgcDetailScreen
import com.wzw.bilitv.ui.player.PlayerScreen
import com.wzw.bilitv.ui.search.SearchScreen
import com.wzw.bilitv.ui.settings.AboutScreen
import com.wzw.bilitv.ui.settings.SettingsScreen
import com.wzw.bilitv.ui.space.SpaceScreen

/** 路由: home / search / detail / player / pgc / space / mine / settings / onboard */
@Composable
fun AppNav() {
    val nav = rememberNavController()
    val start = if (SettingsStore.firstRunDone) "home" else "onboard"
    // 全局黑底: 任何页面根节点透明/半透明都不会让视频层穿出来顶掉黑底
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(com.wzw.bilitv.ui.components.BiliPalette.Bg),
    ) {
        NavHost(navController = nav, startDestination = start) {
        composable("home") {
            HomeScreen(
                onSearch = { nav.navigate("search") },
                onLogin = { nav.navigate("login/0") },
                onMine = { nav.navigate("mine") },
                onPlay = { aidV, cid ->
                    nav.navigate("player/$aidV/$cid/${SettingsStore.defaultQn}")
                },
                onOpenPgc = { seasonId -> nav.navigate("pgc/$seasonId") },
                onOpenSettings = { nav.navigate("settings") },
            )
        }
        composable("onboard") {
            OnboardingScreen(onContinue = { nav.navigate("login/1") })
        }
        composable(
            "login/{fromOnboard}",
            arguments = listOf(navArgument("fromOnboard") { type = NavType.IntType }),
        ) { entry ->
            val fromOnboard = entry.arguments?.getInt("fromOnboard") == 1
            LoginScreen(
                onBack = { nav.popBackStack() },
                onLoggedIn = {
                    if (fromOnboard) nav.navigate("postLogin")
                    else nav.popBackStack()
                },
                onSkip = {
                    SettingsStore.firstRunDone = true
                    nav.navigate("home") {
                        popUpTo(nav.graph.id) { inclusive = true }
                    }
                },
            )
        }
        composable("postLogin") {
            PostLoginScreen(
                onDone = {
                    nav.navigate("home") {
                        popUpTo(nav.graph.id) { inclusive = false }
                    }
                },
            )
        }
        composable("settings") {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onAbout = { nav.navigate("about") },
                onReset = {
                    SettingsStore.resetAll {
                        nav.navigate("onboard") {
                            popUpTo(nav.graph.id) { inclusive = true }
                        }
                    }
                },
            )
        }
        composable("about") {
            AboutScreen(onBack = { nav.popBackStack() })
        }
        composable("historyAll") {
            HistoryAllScreen(
                onBack = { nav.popBackStack() },
                onOpenDetail = { aid -> nav.navigate("detail/$aid") },
            )
        }
        composable("favAll") {
            FavAllScreen(
                onBack = { nav.popBackStack() },
                onOpenDetail = { aid -> nav.navigate("detail/$aid") },
            )
        }
        composable(
            "pgc/{seasonId}",
            arguments = listOf(navArgument("seasonId") { type = NavType.LongType }),
        ) { entry ->
            val seasonId = entry.arguments?.getLong("seasonId") ?: 0L
            PgcDetailScreen(
                seasonId = seasonId,
                onBack = { nav.popBackStack() },
                onPlay = { aidV, cid, qn -> nav.navigate("player/$aidV/$cid/$qn") },
            )
        }
        composable(
            "space/{mid}",
            arguments = listOf(navArgument("mid") { type = NavType.LongType }),
        ) { entry ->
            val mid = entry.arguments?.getLong("mid") ?: 0L
            SpaceScreen(
                mid = mid,
                onBack = { nav.popBackStack() },
                onOpenDetail = { aid -> nav.navigate("detail/$aid") },
            )
        }
        composable("mine") {
            MineScreen(
                onBack = { nav.popBackStack() },
                onOpenDetail = { aid -> nav.navigate("detail/$aid") },
                onOpenHistoryAll = { nav.navigate("historyAll") },
                onOpenFavAll = { nav.navigate("favAll") },
                onOpenSettings = { nav.navigate("settings") },
            )
        }
        composable("search") {
            SearchScreen(
                onBack = { nav.popBackStack() },
                onOpenDetail = { aid ->
                    nav.popBackStack()
                    nav.navigate("detail/$aid")
                },
            )
        }
        composable(
            "detail/{aid}",
            arguments = listOf(navArgument("aid") { type = NavType.LongType }),
        ) { entry ->
            val aid = entry.arguments?.getLong("aid") ?: 0L
            DetailScreen(
                aid = aid,
                onBack = { nav.popBackStack() },
                onPlay = { aidV, cid, qn -> nav.navigate("player/$aidV/$cid/$qn") },
                onOpenSpace = { mid -> nav.navigate("space/$mid") },
            )
        }
        composable(
            "player/{aid}/{cid}/{qn}",
            arguments = listOf(
                navArgument("aid") { type = NavType.LongType },
                navArgument("cid") { type = NavType.LongType },
                navArgument("qn") { type = NavType.IntType },
            ),
        ) { entry ->
            PlayerScreen(
                aid = entry.arguments?.getLong("aid") ?: 0L,
                cid = entry.arguments?.getLong("cid") ?: 0L,
                qn = entry.arguments?.getInt("qn") ?: 80,
                onBack = { nav.popBackStack() },
            )
        }
        }
    }
}
