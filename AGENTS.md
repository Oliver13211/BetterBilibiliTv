# AGENTS.md — 智能体协作规范

你好，下一个接手这个项目的智能体。这份文档是前任（和你一样是个智能体）留下的交代，
语气可能有点啰嗦，但每一条都是踩过坑之后写的。请先看完再动手，能省你几个小时。

## 这是个什么东西

哔哩TV（BetterBilibiliTv）：第三方 B站 电视客户端。Kotlin + Jetpack Compose + media3，
只用 B站 公开接口，模仿一台正常手机 B站 设备在电视上播放，不破解不反篡改。
用户拿自己的大会员账号扫码登录，权益（4K/1080P高码率）由 B站 服务器下发。
仓库在 GitHub：Oliver13211/BetterBilibiliTv，GPL-3.0。

## 环境（别猜，照用）

- Gradle：`~/tools/gradle-9.4.1/bin/gradle`（AGP 9.2 要 Gradle 9.4.1；旧的别用了）
- 构建：`gradle :app:assembleDebug`，产物在 `app/build/outputs/apk/debug/app-debug.apk`
- SDK：`/Users/wzw/android-sdk`（local.properties 里写着；compileSdk 37 = 平台包
  `platforms;android-37.0`，sdkmanager 里不叫 android-37，装的时候注意）
- adb：`/opt/homebrew/share/android-commandlinetools/platform-tools`
- 模拟器：`emulator-5554`（bili_a34，API 34，arm64，1920x1080，headless）
- 电视显示器：`192.168.31.98:5555`（REDMI 显示器，HyperOS 3.0 / Android 14）
  - 它经常掉线（No route to host），先 `adb connect`，连不上就让用户检查电源/网络，别硬试
  - 它上面 `screencap` 是坏的，用 `uiautomator dump` 看界面
- 模拟器截图：`adb -s emulator-5554 exec-out screencap -p > /tmp/x.png`（1920 坐标空间，点击坐标同空间）
- 模拟器播放视频时 uiautomator dump 会失败，用截图

## 遥控器逻辑（这个项目的第一公民）

这不是手机 app，是电视 app。用户手里只有一个遥控器：方向键、OK、返回、菜单键。
所有交互必须遵守：

1. **焦点可见**：每个可交互元素用 `rememberTvFocus()`，焦点环走 Surface 的 `border` 参数
   （环和填充必须同一个节点，外圈描边会错位——踩过坑）。
2. **OK = 确认/激活，BACK = 返回上一级，菜单键 = 播放器设置面板**。不要做"长按""双击"
   这类遥控器难以表达的交互；触摸只是锦上添花，不能是唯一路径。
3. **PlayerView 不抢焦点**（`isFocusable = false`）。抢了焦点 Compose 的
   `onPreviewKeyEvent` 就收不到按键，列表唤不回来。远程按键在 Activity 层用
   `KeyBus` 拦截转发（`data/player/KeyBus.kt`），播放器相关按键走它，别在 Compose 里
   和 PlayerView 抢。
4. **悬停防抖**：推荐页选中视频后悬停满 1 秒才起播（`LaunchedEffect` + `delay(1000)`，
   快速连切时旧协程自动取消）。电视上连按方向键很频繁，没防抖播放器会被切爆。
5. **闲置退列表**：推荐页列表闲置 5 秒退去露出全屏视频，任意按键/触摸唤回。
6. 切到分区频道时推荐页预览要**暂停**（别在后台继续出声），回推荐再恢复。

## 代码约定

- 中文注释、中文文案，写得像人话，别写八股。面向用户的文字（免责声明、提示）尤其要像人。
- 配色/字体走 `BiliPalette`（ui/components/TvFocus.kt）。**注意 Accent/Bg 是
  getter**，跟 `ThemeState`（莫奈取色，用户可在设置页换强调色/背景色）走，
  别把它们当常量缓存。
- logo 走 `BiliLogo()`（Canvas 自绘小电视），开屏 `SplashScreen` 也用它；
  别再造第二个 logo。开屏和关于页有 "made with ❤️ and Qwen4 35b a3b" 署名，别删。
- 播放器是**统一悬浮面板**（`PlayerPanel`，屏幕下方，玻璃/半透明底）：信息+关注/点赞/
  投币/收藏、进度条、清晰度、弹幕/倍速/快进快退、切换视频、分批。OK 暂停唤出/恢复收起，
  菜单键开关，BACK 收起。不是右侧面板——云视听小电视布局，别改回去。
  两项显示设置在 `SettingsStore`：`progressAlways`（进度条常驻）、`showWatching`（N人正在看）。
- 封面一律走 `CoverImage()`：普通档加载真图，极速档自动换渐变占位+标题首字，别直接塞
  AsyncImage。收藏夹封面用 `StackedCovers()`（5 张最新封面卡片堆叠）。
- 玻璃效果走 `glassPanel(backdrop, shape)`，底层是开源库 **vitro**（Apache-2.0，
  `io.github.itshedimisawi:vitro`，Apple Liquid Glass 的 Compose 实现）。屏幕根节点要
  `.glassBackdrop(backdrop)` 标记背景，面板才能采到内容。开关在 `SettingsStore.glassEffect`，
  新手引导和设置页都有开关，别弄丢。
- **vitro 玻璃节点会抢 tap**（默认吃指针事件做按压反馈，`isInteractive=false` 也救不了）。
  所以玻璃永远做**内容下面的装饰层**：`Box { Box(玻璃); 内容 }`，别把 glassPanel 挂在
  可点容器（Surface/Row）自己身上——挂了整块点不动，历次"输入全死"都是这个坑。
- **玻璃装饰层用 `matchParentSize` 包内容，别用 `fillMaxSize`**：fillMaxSize 会把内层 Box
  撑到全屏高（玻璃铺满整屏、把内容也糊住），matchParentSize 让玻璃只包内容大小
  （Box 尺寸由内容定），才是真·底部悬浮面板。播放器面板踩过这个坑。
- 档位：`SettingsStore.speedMode`（普通档/极速档）。极速档 = 不加载封面、推荐页右侧显详情
  文字、feed/分区分页更小、关自动刷新、无预览播放器。加新功能时先想极速档怎么办。
- 设置项全在 `SettingsScreen`，加开关时**同步**考虑：设置页 + 新手引导（如适用）+ 重置逻辑。

## B站 API 坑（血泪）

- 综艺分区 = category **7**（6 的响应被服务端截断）。
- 部分接口 HTTP/2 会 stream reset：ApiClient 里强制 HTTP/1.1 + buffered-body 重试拦截器。
- 封面图走专用 imageClient（IPv4 强制 DNS + UA/Referer），IPv6 黑洞踩过。
- WBI 签名只对 api.bilibili.com。
- pgc/view/web/season 的响应包在 `result` 里；fav resource/list 用 media_id=fid；
  history/cursor 不带 type。
- 分区大响应会截断：ps 失败折半重试（极速档起点更小）。

## 发版流程（照做，别跳步）

**别随意创建版本**：改东西不等于发版。只有用户明确说要发版时才动
versionCode/versionName、打 tag、跑 `gh release create`。日常改动提交推送就行，
版本号留着。

1. 改 `app/build.gradle.kts` 的 versionCode/versionName。
2. `gradle :app:assembleDebug` 过了再提交。
3. 先装模拟器验证，再装显示器（`adb -s 192.168.31.98:5555 install -r -g ...`）。
4. `git commit` → `git push origin main` → 打 tag → `git push origin vX.Y.Z` →
   `gh release create vX.Y.Z <apk> --title ... --notes ...`。
5. GitHub 偶尔抽风（empty reply / 403），sleep 一下重试就行，别慌。

## 打包要求

- **32 位包**：`defaultConfig { ndk { abiFilters } }` 里保留 armeabi-v7a
  （同时带 arm64-v8a/x86_64）。注意 AGP 8/9 的 `ndk` 块在 defaultConfig 里，
  不在 android 顶层（顶层写了不报错才怪）。
- **准入门槛安卓 7**：minSdk 24，别用高于 24 的 API 不加 `Build.VERSION` 判断
  （vitro 自己会降级，不用你管）。
- **工具链别乱降**：Kotlin 2.4.21 + Compose BOM 2026.09.00 + AGP 9.2.0 +
  compileSdk 37。vitro 0.1.0 要 compose 1.12.1（BOM 2026.09.00 正好），
  BOM 2026.12.00 的 compose 1.13 要 compileSdk 37.1（AGP 9.2 最高 37.0，不够）。
  降 BOM 或降 AGP 都先想清楚 AAR metadata 检查。
- **gradle.properties 里 `android.newDsl=false` + `android.builtInKotlin=false`
  别删**：AGP 9 的新 DSL/内置 Kotlin 跟现有 KGP 插件组合会炸，opt-out 保稳。
  AGP 10 会移除 opt-out，到时候再真迁移。

## 最后

用户（兔子乖乖喝咖啡）对"像模板/不像人/卡爆"零容忍。文案要像人话，交互要像电视，
性能要像换了台新电视。改完自己装模拟器截图看一遍再说话——截图不会骗人。

祝顺利。