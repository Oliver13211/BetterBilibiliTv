# 播放器统一悬浮面板 + 两项显示设置 — 设计文档

日期：2026-12-18
状态：已对齐（用户批准，三连拆三按钮 + 补两项设置）

## 目标

把播放器现有的「暂停底部黑条 + 菜单键底部玻璃面板」合并成**一块悬浮在视频画面上的统一面板**，照云视听小电视的体验，并补上关注 / 点赞 / 投币 / 收藏互动。另加两项显示设置：进度条常驻、显示「X人正在看」。

## 现状（改动前）

- `PlayerScreen.kt`：暂停/快进快退时显示底部黑条（进度+时间）；菜单键打开底部玻璃面板 `PlayerMenu`（清晰度/弹幕倍速/快进快退/切换视频/分批）。
- 关注/点赞/投币/收藏只在 `DetailScreen` 有，播放器里没有。
- `KeyBus` + `MainActivity.dispatchKeyEvent`：`menuOpen=true` 时 Activity 放行方向键/OK 给 Compose 焦点导航。

## 设计

### 1. 统一悬浮面板

**触发**（一套面板，两个入口）：
- **OK 键**：播放中 → 暂停 + 弹出面板；暂停中 → 恢复播放 + 收起面板。
- **菜单键**：开/关面板（不改变播放状态，视频继续播）。
- **BACK**：收起面板。
- 面板打开时沿用现有 `menuOpen` 机制：方向键归面板焦点导航（上下换行、左右行内选 chip、OK 激活）。
- 面板关着时维持现状：左右快进/快退 10 秒，上下切视频。

**面板内容**（悬浮在视频画面下方区域，玻璃走 `glassPanel`，关玻璃设置时自动退回半透明黑底；玻璃只做内容下面的装饰层，遵守 AGENTS.md 的抢 tap 教训）：

1. **信息 + 互动行**：视频标题 + UP 名 ｜ **关注** ｜ **点赞** ｜ **投币** ｜ **收藏**（四个独立按钮，三连拆三）。
2. **进度条行**：当前时间 —— 进度条（强调色填充、圆角、悬浮样式）—— 总时长。
3. **清晰度行**：清晰度 chips（横滑）。
4. **播放行**：弹幕开关 + 倍速 chips + 快退/快进 chips（横滑；暂停时靠这个 seek）。
5. **切换视频行**：播放列表 chips（横滑）。
6. **分批行**（多 P 时）：分批 chips。

互动按钮复用 `DetailScreen` 的调用：`like` / `follow` / `coin` / `favAddTv`（写第一个收藏夹，TV 令牌 -400 时给提示），关注状态走 `FollowingCache` 回填，点赞乐观 UI（接口限制）。

### 2. 数据改动

- `Models.kt`：`ViewInfo` 补 `bvid` 字段（`x/player/online/total` 要用）。
- `BiliApi.kt`：新增端点
  `@GET("x/player/online/total") suspend fun onlineTotal(@Query("bvid") bvid: String, @Query("cid") cid: Long): ApiResponse<OnlineTotalData>`
- `Models.kt`：新增 `OnlineTotalData(total: String, showSwitch: ShowSwitch)`，`ShowSwitch(total: Boolean)`。
  实测：`{"code":0,"data":{"total":"1","show_switch":{"total":true}}}`。`show_switch.total=false` 或请求失败时不显示。

### 3. 两项新设置

- `SettingsStore.progressAlways: Boolean`（默认 false）——进度条常驻：
  - 开：视频画面底部常驻一条细进度条（播放中也显示）。
  - 关：进度条只在面板打开时显示（现状）。
  - 面板打开时隐藏常驻细条（面板已有完整进度行，避免重复）。
- `SettingsStore.showWatching: Boolean`（默认 false）——显示「X人正在看」：
  - 开：播放器左上角常驻小字「N人正在看」，数据来自 `onlineTotal`（拿不到就隐藏）。
  - 关：不显示。
- 设置页 `SettingsScreen` 加两个开关（照现有 `glassEffect` 开关的样式）。
- 重置逻辑 `resetAll` 用 `sp().clear()`，新键自动被清，无需特判。
- 新手引导：这两项是播放器显示偏好，非首启必选项，不进引导。

### 4. 「X人正在看」放置

播放器左上角常驻小字（`TopStart`），与顶部居中的 `statusMsg` toast 不冲突。仅 `showWatching` 开且 `onlineTotal` 成功时显示。

## 改动范围

- `ui/player/PlayerScreen.kt`：重写控制层（合并 `PlayerMenu`，加互动行/进度行/常驻进度条/正在看）。
- `data/api/Models.kt`：`ViewInfo.bvid` + `OnlineTotalData`。
- `data/api/BiliApi.kt`：`onlineTotal` 端点。
- `data/settings/SettingsStore.kt`：`progressAlways` / `showWatching`。
- `ui/settings/SettingsScreen.kt`：两个开关。
- `AGENTS.md`：补一句面板说明。
- `KeyBus.kt` / `MainActivity.kt`：基本不动（`menuOpen` 机制已够用）。

## 验证

`gradle :app:assembleDebug` 过了 → 装模拟器 → 截图看面板/进度条/正在看 → 再说话。