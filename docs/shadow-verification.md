# 光影造梦验收 · 0.10.1

新玩法实际编入现有 Android App，主台和任务地图均有入口，复用主 Volumetric 与关卡、工具、正面、侧面四个真实 Planar 窗口。保留汉诺塔、轻声引导、应用 ID 和既有存档。

- 最终核心 24 项、App JVM 12 项共 36 项通过；开发包、Android 测试包、Android Lint、APK v2 签名验证通过。覆盖八关逐步可解、遮挡投影、替代答案、用完积木门槛、旋转、支撑、碰撞、撤销恢复完成、保存失败和重复进入。
- 官方 PICO 模拟器 emulator-5564 独立通过 38 项相关 Android 检查：光影运行 4、原会话 20、跨面板 3、主窗口绑定 3、Hover 1、资源 2、轻声会话 5。新增接触边界检查后，光影 4 项再次通过；重复进入修正与截图握手后，真实 SDK 场景切换单项通过。不将重复运行累加为独立测试数量。
- 首轮仪器测试被另一同设备测试进程中断；一次旧 SDK LoadType 导入错误导致编译失败；一次截图握手超时。均未记为通过，修正后获得上述结果。
- 场景层级为 SpatialView → placementOwner → fittedSceneRoot。重复网格、材质与碰撞资源复用。最终源检查 0 violations / 0 advisories。运行时以 SDK 实际 visual bounds 检查包含与托盘接触；空关初始缩放 1，Cube 半宽 0.0425m，接触 epsilon 0.002m，numeric=PASS。错误候选不作为已提交结构作支撑验收。
- 初次仪器截图只有系统启动器，未记为玩法视觉通过。独立启动后的 [实际空间截图](screenshots/shadow-workspace-0.10.1.png) 已人工查看，显示积木台、四个辅助窗及两投影网格。上、下投影部分超出固定相机视野，默认位置舒适度和实际眼动/捏合命中仍需戴头显确认。
- 最终独立启动场景初始化、接触和包含检查通过，崩溃缓冲区为空。头显在工作期间断开，后续连接的是手机，未向手机安装 XR 包；只在已有官方 PICO 模拟器补充运行验证。已备份实体设备和模拟器存档；控件、规则、保存测试均用隔离槽位，真实窗口切换不移动玩家积木/圆环，也不改变历史与完成记录。
- 新 UI 的 spatial-ui-design-style 扫描为 0 errors / 0 warnings。使用原生 Button/Text，按钮内容继承组件颜色；PicoTheme 原生16个配色角色保持不变，10个积木/投影色独立声明。结构透明，无应用装饰边框；主容器沿用 manifest 关闭玻璃的透明 MR 区域，四个辅助容器使用系统默认 Regular 玻璃。SDK Hover 与候选反馈阶段独立。
- 受控 spatial-3d-generation 最终修订及 Gradle 构建通过。整工程 spatial-design-to-app 模板检查未全绿：175个引用都有源码映射，但保留的汉诺塔上下文布局、字号、旧配色/环形模型及原生不透明积木共8项与设计时 Web 表示不同。已如实记录并提交 FAILED 的模板回执，没有伪造 clean=true；专项功能验证与该模板结果分开。

当前包：[math-island-0.10.1.apk](../releases/math-island-0.10.1.apk)，附 SHA-256。versionName 0.10.1、versionCode 16，使用现有本地开发签名，可安装更新。玩法使用原生 Kotlin/SDK，不加载网页游戏。玩法说明见 [shadow-game.md](shadow-game.md)。
