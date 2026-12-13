package com.wzw.bilitv.ui.search

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.api.SearchVideo
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.coverModel
import com.wzw.bilitv.ui.components.rememberTvFocus

/**
 * 搜索页(两栏式): 左栏=搜索框+手机输入+历史; 右栏=结果海报网格(带封面)+分页加载。
 * 系统键盘中文输入保留; 手机输入桥保留。
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    var keyword by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchVideo>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var showPhoneInput by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(searchHistory()) }
    val scope = rememberCoroutineScope()

    suspend fun fetch(kw: String, pg: Int, append: Boolean) {
        if (kw.isBlank()) return
        loading = true
        val resp = runCatching { ApiClient.api.search(keyword = kw.trim(), page = pg) }.getOrNull()
        val list = resp?.data?.result.orEmpty()
        if (append) results = results + list else results = list
        page = pg
        loading = false
        if (!append) {
            pushSearchHistory(kw.trim())
            history = searchHistory()
        }
    }

    // 手机输入桥: 持续轮询(不依赖对话框打开)
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(500)
            val txt = com.wzw.bilitv.data.phone.PhoneInput.poll()
            if (!txt.isNullOrBlank()) keyword = txt
        }
    }

    // 边打边搜(防抖)
    LaunchedEffect(keyword) {
        kotlinx.coroutines.delay(300)
        if (keyword.isNotBlank()) fetch(keyword, 1, false)
        else results = emptyList()
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // 左栏: 输入+历史
        Column(
            modifier = Modifier
                .width(420.dp)
                .fillMaxHeight()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = keyword,
                onValueChange = { keyword = it },
                label = { Text("搜索视频") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    scope.launch { fetch(keyword, 1, false) }
                }),
            )
            OutlinedButton(onClick = { showPhoneInput = true }) {
                Text("手机输入")
            }
            Text(
                "搜索历史",
                style = MaterialTheme.typography.labelMedium,
                color = BiliPalette.TextSec,
            )
            history.forEach { h ->
                val focus = rememberTvFocus()
                Surface(
                    onClick = { keyword = h },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(focus.modifier),
                    border = focus.border,
                    color = Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        h,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = BiliPalette.TextPri,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("返回") }
        }

        // 右栏: 结果
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (loading && results.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Column
            }
            if (results.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (keyword.isBlank()) "输入关键字搜索" else "无结果",
                        color = BiliPalette.TextSec,
                    )
                }
                return@Column
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .androidxScroll(),
            ) {
                Text(
                    "共约 ${results.size}+ 条结果",
                    modifier = Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = BiliPalette.TextSec,
                )
                // 海报网格每行4个
                results.chunked(4).forEach { rowCards ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowCards.forEach { v ->
                            Box(modifier = Modifier.weight(1f)) {
                                SearchResultCard(v) {
                                    v.aid?.let(onOpenDetail)
                                }
                            }
                        }
                    }
                }
                val focus = rememberTvFocus()
                Surface(
                    onClick = { scope.launch { fetch(keyword, page + 1, true) } },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 24.dp)
                        .then(focus.modifier),
                    border = focus.border,
                    color = BiliPalette.SurfaceHi,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        if (loading) "加载中…" else "加载更多",
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 10.dp),
                        color = BiliPalette.TextPri,
                    )
                }
            }
        }
    }

    if (showPhoneInput) {
        PhoneInputDialog(onClose = { showPhoneInput = false }) { text ->
            keyword = text
            showPhoneInput = false
        }
    }
}

@Composable
private fun SearchResultCard(v: SearchVideo, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        val focus = rememberTvFocus()
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .then(focus.modifier),
            border = focus.border,
            color = Color.Transparent,
            shape = RoundedCornerShape(8.dp),
        ) {
            AsyncImage(
                model = coverModel(v.pic),
                contentDescription = v.titleHtml,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp)),
            )
        }
        Text(
            text = v.titleHtml.replace(Regex("<[^>]*>"), ""),
            modifier = Modifier.padding(top = 4.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = BiliPalette.TextPri,
        )
        Text(
            text = "${v.author} · ${v.play}次播放",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = BiliPalette.TextSec,
        )
    }
}

/** 手机输入桥对话框(保留原有NanoHTTPD方案) */
@Composable
private fun PhoneInputDialog(
    onClose: () -> Unit,
    onSend: (String) -> Unit,
) {
    var qrUrl by remember { mutableStateOf("") }
    var received by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        qrUrl = runCatching {
            com.wzw.bilitv.data.phone.PhoneInput.inputUrl()
        }.getOrNull().orEmpty()
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { Text("") },
        title = { Text("手机输入") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("手机浏览器打开:", style = MaterialTheme.typography.bodySmall)
                Text(qrUrl, style = MaterialTheme.typography.bodySmall, color = BiliPalette.Accent)
                if (received.isNotBlank()) Text("收到: $received")
            }
        },
    )
}

@Composable
private fun Modifier.androidxScroll(): Modifier =
    this.then(verticalScroll(rememberScrollState()))

// ---- 搜索历史(本地) ----
private fun searchHistory(): List<String> {
    val sp = com.wzw.bilitv.BiliTvApp.instance
        .getSharedPreferences("bili_search", android.content.Context.MODE_PRIVATE)
    return (sp.getString("history", "") ?: "").split("\n").filter { it.isNotBlank() }
}

private fun pushSearchHistory(kw: String) {
    val sp = com.wzw.bilitv.BiliTvApp.instance
        .getSharedPreferences("bili_search", android.content.Context.MODE_PRIVATE)
    val list = searchHistory().filter { it != kw }.let { listOf(kw) + it }.take(10)
    sp.edit().putString("history", list.joinToString("\n")).apply()
}
