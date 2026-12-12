package com.wzw.bilitv.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wzw.bilitv.ui.detail.DetailScreen
import com.wzw.bilitv.ui.home.HomeScreen
import com.wzw.bilitv.ui.login.LoginScreen
import com.wzw.bilitv.ui.mine.MineScreen
import com.wzw.bilitv.ui.pgc.PgcDetailScreen
import com.wzw.bilitv.ui.player.PlayerScreen
import com.wzw.bilitv.ui.search.SearchScreen
import com.wzw.bilitv.ui.space.SpaceScreen

/** 路由: home / search / detail/{aid} / player/{aid}/{cid}/{qn} */
@Composable
fun AppNav() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onSearch = { nav.navigate("search") },
                onLogin = { nav.navigate("login") },
                onMine = { nav.navigate("mine") },
                onPlay = { aidV, cid -> nav.navigate("player/$aidV/$cid/80") },
                onOpenPgc = { seasonId -> nav.navigate("pgc/$seasonId") },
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
            )
        }
        composable("login") {
            LoginScreen(
                onBack = { nav.popBackStack() },
                onLoggedIn = { nav.popBackStack() },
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
