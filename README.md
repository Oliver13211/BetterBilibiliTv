# BiliTV — 面向电视的第三方 B站客户端

> 定位：自己的客户端 + B站公开 API + 用户自己账号扫码登录。
> 模式同 PiliPala 等开源第三方客户端；不修改官方 App、不拆反篡改、不做客户端伪装工具。
> 风险提示：第三方客户端属 ToS 灰区，B站随时可能收紧 API/风控，账号风险自负。

## 特性

### 首页（云视听小电视风格）
- **视频全屏播放**选中项，左半栏**半透明列表**浮层（云视听小电视式）
- 闲置5秒列表自动退去→视频全屏；任意按键/触摸列表回来
- 推荐流 **60秒自动刷新**（保持选中aid）
- **频道tab**：推荐 + 用户可配置频道（排序/删除/添加回，设置→频道管理）
- 分区页：上方**近期热门**横滑 + **筛选条件**（地区/类型/排序，照TV原版labels映射）+ 下方**全部栏目**分页加载

### 播放（复刻云视听小电视）
- Media3 ExoPlayer：durl 渐进式 / DASH 音视频合并
- **编码偏好** H.264 > HEVC > AV1（按设备硬解能力选流，避免选中解不动的流）
- **遥控器按键逻辑**（Activity 级拦截，复刻原版）：
  - **OK**：暂停/恢复；暂停时显示底部半透明控制条（进度+时间），恢复自动隐藏
  - **左/右**：快退/快进 10 秒（带提示）
  - **上/下**：快速切换视频（首页播放列表）
  - **菜单键**：右侧半透明设置面板（清晰度/倍速/弹幕/快进快退/切换视频），视频保持可见
  - **续播**：起播自动查历史进度，从上次位置继续（不再从头播）
- 画面默认干净：无常驻按钮、无 Media3 默认控制条
- 播放错误可视化（不再静默黑屏）

### 遥控器体验
- **统一焦点环**：所有可聚焦项焦点时粉色描边（`tvFocus`），解决"不知道焦点在哪"
- 取色统一规范（`BiliPalette`）：单一强调色 + 中性灰阶，浮层/选中/错误色一致
- 首页预览降档 480P（弱机解码开销小）

### 番剧 / PGC 单季
- 分区海报 → 单季详情（封面/简介/更新 info/评分）→ **选集网格**（`pgc/view/web/season`）
- 番剧单集走 UGC playurl（avid+cid 实测可用），弹幕正常

### UP主页
- 视频详情页点"UP: …"进 UP 主页：头像/昵称/签名/粉丝 + 投稿列表
- 投稿列表用老端点 `space/arc/search`（wbi 版 -352 风控，老端点认 cookie；限流时退避重试）

### 搜索（两栏式）
- 左栏：搜索框 + 手机输入桥 + 搜索历史（本地）
- 右栏：结果**海报网格带封面** + 分页加载更多
- **实时预览**：边打边搜（300ms 防抖）
- **系统键盘**：输入框聚焦即呼起 TV 原生输入法
- **手机输入桥**（备用）：手机浏览器打开桥地址用中文/语音输入法打字发送。
  内置 NanoHTTPD 迷你服务，端口 39999

### 弹幕
- comment.bilibili.com XML 端点（裸 DEFLATE 手动解压，OkHttp 透明解压不认）
- 正则解析（弹幕文本含裸 & 等非法 XML 字符，严格解析器会炸）
- 8 泳道防重叠分配
- 位置由 player.currentPosition 推导 —— seek/快进快退天然同步，暂停零开销
- 播放页菜单可开关

### 个人中心（平铺式）
- 头像/昵称/会员标 + 历史/收藏**预览各5条 + 查看全部**进二级页（带搜索）
- 观看历史（含进度，**账号级跨设备**——手机上看过的也在）
- 我的收藏（文件夹 → 内容下钻）
- 设置：默认清晰度 / 弹幕自动开 / 频道管理 / 关于 / 从头开始使用

### 首次使用引导
- 三段免责声明（接口性质/账号数据/播放权益），第一段需等10秒同意
- 然后扫码登录 → 登录成功弹首选项（默认清晰度+弹幕）→ 进入主页

### 图片加载
- Coil 走专用 OkHttp 客户端：**IPv4 强制 DNS + UA/Referer**
  （部分家庭网络 IPv6 黑洞会导致封面/海报全挂）

### 视频详情
- 信息 + 清晰度选择 + **多P选集**（点P直接播）
- 互动：**点赞 / 收藏 / 关注 / 投币**
- **关注状态回填**（followings 列表查 membership，带缓存）

### 登录
- passport 扫码登录（二维码离线渲染），SESSDATA/bili_jct **加密存储**（EncryptedSharedPreferences + Keystore，旧明文自动迁移）
- buvid 设备指纹自动领取（搜索等接口风控前置）
- WBI 签名自动注入（仅 api.bilibili.com，弹幕等子域签名会返回异常内容）

### TV 适配
- 横屏、Material 3 暗色主题（B站粉品牌色）
- D-pad 焦点导航、leanback launcher 入口
- IPv4 强制 DNS（规避部分设备 IPv6 黑洞）
- 段请求自带 Referer/UA（B站 CDN 对无 Referer 请求静默挂起）

## 技术栈

| 层 | 选型 |
|---|---|
| UI | Compose + Material 3（BOM 2026.09.00） |
| 玻璃效果 | vitro 0.1.0（Apache-2.0，Apple Liquid Glass 的 Compose 实现） |
| 播放器 | Media3 ExoPlayer |
| 网络 | Retrofit + OkHttp（cookie jar / WBI 签名 / buvid 前置） |
| 登录 | passport QR 扫码（ZXing 渲染） |
| 手机输入桥 | NanoHTTPD 内嵌服务 |
| 图片 | Coil |
| 构建 | Gradle 9.4.1 + AGP 9.2.0 + Kotlin 2.4.21，compileSdk 37 / minSdk 24 |

## 构建

```bash
gradle :app:assembleDebug
# 产物: app/build/outputs/apk/debug/app-debug.apk
```

## 权益边界（重要）

- 清晰度/内容能不能看，**由服务器按账号+客户端档位判定**，本客户端不绕过任何权益校验
- 客户端只负责：按 API 规则请求、展示服务器下发的内容
- 不做：官方 App 重签名/反篡改拆除、权益校验绕过、握手上下文伪造

## 已知限制（均为B站接口实测结论）

- **收藏写入**：`tv/favorites/act` 需 TV 档 access_key（web 扫码登录拿不到，SESSDATA 塞进去报 -101）。收藏可浏览（文件夹+内容），写入暂需手机端。点赞/关注/投币均正常。
- **点赞状态回填**：无认 cookie 的端点（otherStates 恒 false），仅会话内乐观 UI。关注状态已用 followings 回填。
- 弹幕不支持底部/顶部模式（全部滚动渲染）
- cookie 加密依赖设备 Keystore（异常设备自动降级明文并告警）

## 接口实测备忘（踩过的坑）

| 接口 | 结论 |
|---|---|
| `history/cursor` | 带 `type` 参数反而 -400，只传 `ps` |
| `fav/folder/created/list` (v3) | 已废（-400），改用 `tv/favorites/folders`（认 cookie） |
| `fav/resource/list` | `media_id` 要传文件夹的 **fid**（不是 id，两接口间 id/fid 互换） |
| `tv/favorites/act` | 写操作硬要 access_key，cookie/csrf 都不行 |
| `tv/feed/otherStates` | 不认 cookie（恒 false），关注状态改用 `relation/followings` |
| `comment.bilibili.com/{cid}.xml` | 返回**裸 DEFLATE**（无 zlib 头）且无视 identity，OkHttp 透明解压只认 gzip，须手动解 |
| `search/type` 等 | 需 buvid + WBI 签名；WBI 只签 `api.bilibili.com`（签 comment 子域会返回异常内容） |
| CDN 段请求 | 无 `Referer` 头会被静默挂起（不是 403） |
| `tv/index/v2/pgc` | 分区内容（认 cookie）；category 实测 1=番剧 2=电影 3=纪录片 4=国创 5=电视剧 6=综艺 |
| `pgc/view/web/season` | 响应包在 **`result`**（不是 `data`）；episodes[] 带 aid/cid |
| 番剧单集 playurl | UGC `player/playurl?avid&cid` 直接可用（无需 pgc 端点） |
| `space/wbi/arc/search` | -352 风控抖动；老端点 `space/arc/search` 认 cookie（也限流，退避重试） |
| Compose 按键 | PlayerView(AndroidView) 持焦点时 `onPreviewKeyEvent` 收不到键 → Activity `dispatchKeyEvent` 截获 |
| Compose 颜色 | 裸 Text 默认色在暗色背景发黑 → theme 里 `LocalContentColor provides onBackground` 兜底 |

## License

GPL-3.0 — 详见 [LICENSE](LICENSE)