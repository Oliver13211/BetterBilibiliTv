package com.wzw.bilitv.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.api.SearchVideo
import com.wzw.bilitv.data.phone.PhoneInput
import com.wzw.bilitv.ui.components.QrImage
import kotlinx.coroutines.delay

/**
 * 搜索页: 边打边搜(300ms防抖实时预览) + 手机输入桥(二维码->手机打字/语音->电视)。
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    var keyword by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchVideo>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var showPhoneInput by remember { mutableStateOf(false) }
    val softwareKb = LocalSoftwareKeyboardController.current

    // 实时预览: 每个字符变化重启防抖, 停手300ms后搜索
    LaunchedEffect(keyword) {
        if (keyword.isBlank()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        delay(300)
        searching = true
        results = runCatching {
            ApiClient.api.search(keyword = keyword.trim()).data?.result ?: emptyList()
        }.getOrDefault(emptyList())
        searching = false
    }

    // 手机输入队列轮询
    LaunchedEffect(Unit) {
        while (true) {
            val text = PhoneInput.poll()
            if (text != null) {
                keyword = text
                showPhoneInput = false
            }
            delay(500)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            OutlinedTextField(
                value = keyword,
                onValueChange = { keyword = it },
                label = { Text("搜索视频") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focusState ->
                        // 聚焦即呼起系统键盘(TV原生输入法)
                        if (focusState.isFocused) softwareKb?.show()
                    },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
            OutlinedButton(onClick = { showPhoneInput = true }) {
                Text("手机输入")
            }
        }
        if (searching) {
            CircularProgressIndicator(modifier = Modifier.padding(8.dp), strokeWidth = 2.dp)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp),
        ) {
            items(results.take(10), key = { it.mid + (it.aid ?: 0L) }) { v ->
                SearchResultRow(v, onClick = { onOpenDetail(v.aid ?: v.mid) })
            }
        }
    }

    if (showPhoneInput) {
        AlertDialog(
            onDismissRequest = { showPhoneInput = false },
            title = { Text("手机输入") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    QrImage(content = PhoneInput.inputUrl(), modifier = Modifier.size(240.dp))
                    Text(
                        text = PhoneInput.inputUrl(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        text = "手机浏览器扫码打开, 输入文字(支持中文/语音), 点发送即上屏",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showPhoneInput = false }) { Text("关闭") }
            },
        )
    }
}

@Composable
private fun SearchResultRow(v: SearchVideo, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .onFocusChanged { focused = it.isFocused },
        color = if (focused) MaterialTheme.colorScheme.surfaceVariant
        else androidx.compose.ui.graphics.Color.Transparent,
        shape = MaterialTheme.shapes.small,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                v.titleHtml.replace(Regex("<[^>]*>"), ""),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "UP: ${v.author}  ·  ${v.play}次播放",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}