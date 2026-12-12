package com.wzw.bilitv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.wzw.bilitv.ui.nav.AppNav
import com.wzw.bilitv.ui.theme.BiliTvTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BiliTvTheme {
                AppNav()
            }
        }
    }
}
