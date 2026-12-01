# PICO Vibe Lab：数学空间小游戏可行性核查

核查日期：2026-10-12（Asia/Shanghai）。这是初步创意与开发路线评估，不是已确认的活动评审承诺。

## 活动依据与未知事项

用户已说明参加的是 **PICO Vibe Lab**，应按此活动创作，不套用传统 Unity VR 开发者大赛规则。

以下内容来自用户提供的招募文案，**本次未能独立读取原始活动页面核验**：活动面向有 Android 背景、采用 AI coding 的开发者；多窗口并包含至少两项空间特性（如 3D、空间音频、MR、手势）可达到三星；四星提供指导及推荐，五星具有优先上架机会；可申请邮寄设备。实际评级口径、兼容设备、截止日期、提交包与材料要求，仍需以活动最新指南为准。功能数量本身不意味着自动获得星级。

- [用户提供的创作指南](https://my.feishu.cn/wiki/TwO4wnUJIiMmafkxPKdcL1a2n6g?from=from_copylink)：网页读取工具无法访问。
- [用户提供的报名表](https://my.feishu.cn/share/base/form/shrcnMIfsiYXsi8zOgm7454sMzc)：网页读取工具无法访问。
- 本次公开搜索未检索到可独立核实 Vibe Lab 星级规则的 PICO 官方索引页面；不能据此断言活动不存在。

## 已核实的官方技术依据

[PICO 官方开发资源页面](https://developer.picoxr.com/zh)的公开搜索索引说明：PICO OS 6 支持空间应用、OpenXR、Web/WebXR、Android 等开发方式；PICO Spatial SDK 使用 Kotlin 与声明式 UI，支持 Shared Space 空间多任务及 Full Space，现有 Android 应用可升级为空间应用。因此，Vibe Lab 的 Android 空间应用路线存在官方 SDK 支持。页面正文因体积限制未被网页读取工具完整获取，具体 API 和机型要求仍应查阅 SDK 文档。

主线程进一步核实了直接适用于 Android 空间应用路线的官方资料：

- [Spatial tutorial](https://developer.picoxr.com/document/spatial-tutorial/)：提供从平面窗口、体积窗口到沉浸场景的教程，包含打开/关闭窗口、3D 模型的创建、旋转和拖动。
- [Spatial UI 官方示例](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-SpatialUI/)：使用 Jetpack Compose 展示多窗口、独立子窗口、工具栏和空间导航。
- [Spatial 手势 API](https://developer-cn.picoxr.com/spatial-api/6.1.9/spatialui/foundation/com.pico.spatial.ui.foundation.gesture/index.html)：提供空间拖拽、旋转、缩放等交互。3D 实体默认不可交互，需要配置交互和碰撞组件；这些 API 并不证明尚未测试的汉诺塔交互已经可用。

以下官方文档作为传统 Unity 路线的备选参考，不能自动代表 Vibe Lab 推荐路线：

- [PICO Building Blocks](https://developer.picoxr.com/document/unity/pico-building-blocks/)：XRI 抓取、手或控制器交互、透视等功能可用于桌面摆件式汉诺塔。
- [手追踪](https://developer.picoxr.com/document/unity/hand-tracking/)：需要确认目标设备与系统要求。
- [空间锚点](https://developer.picoxr.com/document/unity-openxr/spatial-anchor/)：可用于固定空间内容，但第一版不必依赖持久化锚点。

## 对创意的判断与建议（推断）

汉诺塔适合作为首个原型：状态和规则明确、关卡规模易控制、3D 圆盘与柱子的操作可以直观看懂。主要风险是空间交互的可靠性和体验趣味性，而非数学逻辑实现。把普通屏幕汉诺塔搬进头显，区别可能不足；需要让空间能力直接服务玩法。

建议先做一个完整的“空间数学实验台”：中央可操作的 3D 汉诺塔，旁边独立的规则/提示及步骤窗口。优先验证 3D 加 SDK 标准空间拖拽手势两项能力，空间音频作为后续反馈增强，MR 桌面放置等功能在目标设备验证后增加。通过吸附、非法落点回弹、撤销和渐进提示减少操作挫折，以三至五盘和一次短体验完成核心闭环。此组合与用户招募文案的方向相符，是否符合实际空间特性认定仍需以指南与预审为准。

汉诺塔完成后再增加第二个空间性更强的谜题（例如 3D 七巧板、立体拼块或截面观察）。不要同时扩展多个尚未完成的数学小游戏。是否具备参赛竞争力取决于互动完成度、视觉与声音反馈、清晰的体验目标和活动评审要求，现有资料不能推断最终星级或上架结果。
