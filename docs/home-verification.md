# 首页与语音介绍验收 · 0.11.0

目标设备明确选择 PICO 官方模拟器 `emulator-5564`，Android API 36；未向连接的普通手机安装空间 App。正常玩家偏好已在更新前备份到工作区 `.scratch/player-prefs-before-home.tar`。控制和声音测试使用 `test-entry` 等独立存档，不清空正常玩家数据。最终将正常 `hanoi.xml` 与 `hanoi-shadow-v1.xml` 和更新前备份逐项比较，所有原有键值一致。

## 当前证据

- `:core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug` 通过；43 项 JVM 测试通过，Android Lint 无错误。
- 第一批 33 项 Android 测试通过，覆盖新原生首页/介绍控件、八个音频的真实准备/播放/释放、重复声音宿主、静音、跳过、隐藏后主动重听、音频缺失回退；以及原圆环状态、低打扰语音、光影规则/存档/场景、真实支持窗口开关。
- 第二批 15 项通过，含真实 SDK 介绍语音与游戏展开、完整旧六段教学、旧操作控件。两批共 43 项独立 Android 测试通过（5 项介绍测试重复执行）。
- 画面检查后把首页/介绍移到独立 Planar 系统玻璃窗口；第三批 6 项通过，针对最终窗口模型重新检查介绍控件及真实关闭/重开流程。SDK 测试实际关闭正在说话的阅读窗口，验证停止并保留当前段，重开后没有自动播放，再主动重听并进入真实积木台与四个联动窗口。
- 最终构建加 5 项旧 SDK 光影及圆环窗口回归通过。最终 JVM 仍为 43 项，Android 共 43 项独立检查（额外重复只针对新窗口模型影响的路径），无跳过或失败。
- 设计规格 revision 4、JSON schema 与表面规范通过。实际浏览器验证两入口、逐步介绍、固定跳过、静音、返回与重新介绍。新 UI scoped SpatialUI 规范扫描为 0 errors / 0 warnings；115/115 新设计引用有源码映射，一致性检查通过。原汉诺塔外观是继承的集成界面，本次没有重绘。
- 语音来自打包的普通话离线 WAV。APK 中核对八个 WAV 和脚本文本存在；播放测试证明 MediaPlayer 的时钟推进及释放，不等同于头显扬声器的音量/听感验收。
- [实际首页截图](screenshots/math-island-home-0.11.0.png) 来自模拟器独立启动后的 XR 合成画面，可同时看到两个游戏和进度。不是浏览器或普通 Android 控件预览。
- 发布文件 `releases/math-island-0.11.0.apk` 为开发测试签名，APK v2 签名验证通过；SHA-256：`415895cbd03f82cfa64af2e6a35380fffbb2a163da295e454f95256a7dde4c1d`。发布文件与最终构建 APK 哈希相同。

## 整工程模板检查

设计引用映射、入口扫描、Gradle 项目发现、编译和安装启动通过。泛用架构模板仍报三处差异：入口沿用工程现有 Application/LaunchActivity 位置，没有迁移到 `platform/`；EntryScreen 和 ShadowScreen 从应用会话读取同一 ViewModel，而模板要求页面内的 `viewModel(factory = …)`。本次补齐 EntryViewModelFactory 组装并保留应用持有的实例，避免为每个原生窗口建立独立状态。项目的多窗口会话约束优先于泛用模板，没有为消除提示改动现有入口或伪造每页实例。完整模板结果仍是 `clean=false`；Android/JVM 功能测试和新 UI scoped 规范检查是单独的证据，未声明整工程全绿。

模板的架构失败发生在第 7 阶段，其后单元/设计规范阶段没有执行；这两项按上述独立命令完成。扫描器把已有公开 ECS 导入标记为不在 UI 白名单内，实际编译及 SDK 测试确认可用。目录没有 Git 基线，根容器提交比较未执行；Main.kt/App.kt 命名大小检查也因继承的 MathApplication/MathApp 文件名未执行。未新增模块，Gradle 项目发现通过，IDE 的正常项目同步不作为已执行证据。

## 限制

模拟器的原生语义点击、空间组件与音频时钟不证明真实头显上的注视/捏合命中或儿童能理解介绍。仍需在 Swan 上检查标题/跳过的可读性、语速和音量、从工具格放置积木的首次成功率、用户是否理解两面影子，以及退出/回来的实际视野舒适度。
