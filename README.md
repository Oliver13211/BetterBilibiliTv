# BiliTV — 面向电视的第三方 B站客户端

> 定位：自己的客户端 + B站公开 API + 用户自己账号扫码登录。
> 模式同 PiliPala 等开源第三方客户端；不修改官方 App、不拆反篡改、不做客户端伪装工具。
> 风险提示：第三方客户端属 ToS 灰区，B站随时可能收紧 API/风控，账号风险自负。

## 特性

### 首页（云视听小电视风格）
- 左侧视频列表（综合热门流，WBI 签名），D-pad 上下选择
- 右侧半幅**实时预览**选中视频（低清快速起播）
- 按**确定键直接进全屏播放**

### 播放
- Media3 ExoPlayer：durl 渐进式 / DASH 音视频合并
- **编码偏好** H.264 > HEVC > AV1（按设备硬解能力选流，避免选中解不动的流）
- **菜单键**（或右上角"菜单"按钮）呼出设置菜单：
  - 清晰度切换（360P ~ 4K，含 1080P高码率/60帧；切换保留播放进度）
  - 快进/快退（10秒/1分钟）
- 播放错误可视化（不再静默黑屏）

### 搜索
- **实时预览**：边打边搜（300ms 防抖），结果即时上屏
- **系统键盘**：输入框聚焦即呼起 TV 原生输入法
- **手机输入桥**（备用）：搜索页点"手机输入"出二维码 → 手机浏览器打开 →
  用手机的中文/语音输入法打字 → 点发送 → 文字直接上电视搜索框。
  内置 NanoHTTPD 迷你服务，端口 39999

### 弹幕
- comment.bilibili.com XML 端点（裸 DEFLATE 手动解压，OkHttp 透明解压不认）
- 正则解析（弹幕文本含裸 & 等非法 XML 字符，严格解析器会炸）
- 8 泳道防重叠分配
- 位置由 player.currentPosition 推导 —— seek/快进快退天然同步，暂停零开销
- 播放页菜单可开关

### 个人中心
- 观看历史（含进度）
- 我的收藏（文件夹 → 内容两级）

### 视频详情
- 信息 + 清晰度选择 + **多P选集**（点P直接播）
- 互动：**点赞 / 收藏 / 关注 / 投币**
- **点赞/关注状态回填**（otherStates 接口，注意参数名实测是 avid/fid/sid）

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
| UI | Compose + Material 3 |
| 播放器 | Media3 ExoPlayer |
| 网络 | Retrofit + OkHttp（cookie jar / WBI 签名 / buvid 前置） |
| 登录 | passport QR 扫码（ZXing 渲染） |
| 手机输入桥 | NanoHTTPD 内嵌服务 |
| 图片 | Coil |
| 构建 | Gradle 8.9 + AGP 8.7.3 + Kotlin 2.0.21，compileSdk 34 |

## 构建

```bash
gradle :app:assembleDebug
# 产物: app/build/outputs/apk/debug/app-debug.apk
```

## 权益边界（重要）

- 清晰度/内容能不能看，**由服务器按账号+客户端档位判定**，本客户端不绕过任何权益校验
- 客户端只负责：按 API 规则请求、展示服务器下发的内容
- 不做：官方 App 重签名/反篡改拆除、权益校验绕过、握手上下文伪造

## 已知限制

- 收藏状态不回填（点赞/关注已回填）
- 弹幕不支持底部/顶部模式（全部滚动渲染）
- cookie 加密依赖设备 Keystore（异常设备自动降级明文并告警）

## License

GPL-3.0 — 详见 [LICENSE](LICENSE)