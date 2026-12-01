# PICO 官方指南阅读与项目核对

初次核对日期：2026-10-13。初次对象：“小小数学岛”0.9.0／versionCode 12；以下为当时的只读审阅记录，后续 0.9.1 落实情况见文末。网页正文通过官方页面的 Next.js 序列化数据读取，包含正文、表格和示例代码，避免把页脚当作正文。下文区分官方说明、本机观察与建议。

## SDK 路线与版本

- **Android Spatial**：基于 Android/Kotlin/声明式 UI，面向 PICO OS 6，提供容器、ECS、渲染、交互、空间音视频与环境感知。当前项目的 Kotlin + Compose + SpatialView 路线适合多窗口数学小游戏，继续沿用即可。[SDK 与空间应用介绍](https://developer-cn.picoxr.com/document/spatial-sdk/learn-about-pico-spatial-sdk-and-spatial-apps/)
- **版本**：Spatial 更新记录为 **6.1.9，2026-09-02**，创建项目指南也推荐 6.1.9；当前 BOM 已符合。资源页把 SDK 系列写作 6.1.x，不能把系列号、Plugin 号和 BOM 号混用。[更新说明](https://developer-cn.picoxr.com/document/spatial-sdk/release-notes/)、[创建并运行项目](https://developer-cn.picoxr.com/document/spatial-sdk/create-your-first-spatial-app/)
- **Unity**：新的 PICO Unity SDK 资源版本为 **6.1.1，2026-09-04**，面向 Swan/PICO OS 6；包含 PICO XR、Unity OpenXR、PICO Spatial 三条模式。只有 Spatial 模式走统一空间渲染与共享空间；复杂沉浸式游戏可选择 XR，偏跨平台可选择 OpenXR。资源页概括 Unity 2022.3 至 Unity 6；具体环境页列 Spatial 的 2022.3.62f2、6000.0.59f2，不能假设所有版本均已验证。[SDK 资源](https://developer-cn.picoxr.com/resources/?platform=unity)、[Unity 介绍](https://developer-cn.picoxr.com/document/pico-unity-quickstart/about-the-pico-unity-sdk/)、[环境要求](https://developer-cn.picoxr.com/document/pico-unity-quickstart/software-and-hardware-requirements/)
- Unity《从 0 到 1》详述 Spatial Camera、输入 type/phase、拾取、悬停、碰撞、场景切换与边界约束。这些交互思想可参考，C# 的 Spatial Adapter API 不能直接替换当前 Kotlin API；迁移引擎没有解决当前问题的必要性。[Unity Spatial 教程](https://developer-cn.picoxr.com/document/pico-unity-pico-spatial-guide/build-a-pico-spatial-project-from-scratch/)

## CLI 工具链

官方共性指南要求 Node.js 20+、Git 和命令行 Agent。`npm install` 只安装 CLI 本体；`setup` 配置插件、知识库和工具依赖，不等于下载 Spatial/Unity SDK。GUI Agent（含 Codex App）需按照其插件导入流程处理。Global/Local 均可能写项目上下文，Global 还涉及全局配置；执行前应先 Review，再 Apply。新项目初始化用 setup，不能仅做 plugin update。[CLI 快速上手](https://developer-cn.picoxr.com/document/pico-cli/quickstart-common/)、[命令参考](https://developer-cn.picoxr.com/document/pico-cli/command-reference/)

CLI Spatial 路线可在终端或其他 IDE 工作，无需先安装 Android Studio 的整套插件工具；模板对应 planar、volumetric、stage。CLI Unity 工作流另要求 Unity 6+，与 SDK 自身兼容 Unity 2022.3 是两个不同范围。当前项目已有源码，不能为了遵循新建教程重新生成覆盖工程。[Spatial CLI](https://developer-cn.picoxr.com/document/pico-cli/quickstart-spatial/)、[Unity CLI](https://developer-cn.picoxr.com/document/pico-cli/quickstart-unity/)

**本机观察**：Node 24.14.1；缓存 CLI 0.5.0，npm 官方 `@picoxr/pico-cli` 当前查询为 0.6.0、engines >=20。官网资源页仍显示 0.5.0，且文档参数与旧 CLI `--help` 存在差异，应按实际版本核对。只读 doctor 可识别项目 BOM 6.1.9，但 primer/knowledge 和 global/local `.pico-env.json` 缺失，doctor 失败、project context doctor 退出 2。这说明 CLI AI 工具链未完整初始化，不能据此声称 Android SDK 未安装或 Gradle 无法构建。[官网资源](https://developer-cn.picoxr.com/resources/)、[官方 npm 包元数据](https://registry.npmjs.org/@picoxr/pico-cli/latest)

## Android 初始配置与教程对照

完整 Android Studio 工具链指南指定 **2025.1.x**、Platform 35/Sources 35、PICO Spatial Plugin，并要求 Plugin、Editor、Emulator 的 major.minor 相同。当前 IDE 是 **2026.2**，属于插件适配待核验；这不等于项目不能编译，也不要求卸载 IDE。若需要插件功能，可并行安装文档适配版本。资源页某下载字段仍写旧 preview，安装版本宜以当前 Marketplace/插件信息核实。[开发环境](https://developer-cn.picoxr.com/document/spatial-sdk/set-up-development-environment/)

当前 `MathApplication.launch`、`SpatialLaunchActivity`、Manifest 的默认窗口配置、Core/UI 模块、Volcengine Maven、BOM 均与官方结构一致。`compileSdk=36`、min/target=35；项目用代码生成几何体，未引入 editor-asset，不能仅因模板有此模块就补装 Editor。将来引入 .bundle/.glb/.ktx/.usdz，再评估 noCompress；现有 .wav 默认不压缩。[项目结构与依赖](https://developer-cn.picoxr.com/document/spatial-sdk/project-structure-and-dependency-configuration/)

已读三阶段教程：平面窗口和导航 → 立体窗口、模型及 AttachmentPanel → Stage、环境光照与动画。当前主 Volumetric 操作台与多个 Planar 辅助窗符合前两阶段的容器组织方法；第三阶段是另一种空间形态，并非强制升级。[平面教程](https://developer-cn.picoxr.com/document/spatial-tutorial/start-from-planar-and-2d/)、[立体教程](https://developer-cn.picoxr.com/document/spatial-tutorial/add-volumetric-and-3d-model/)、[Stage 教程](https://developer-cn.picoxr.com/document/spatial-tutorial/extend-to-stage-and-add-animation/)

## 对当前交互的直接结论

1. **距离与边界**：WindowContainer 一般默认出现在约 1.75 米处；越过其边界会被裁剪。官方立体教程明确 Caption Bar 可拖动调整位置。已读的窗口声明/Placement/ParamsUpdater API 提供相对锚点的上、下、左、右布局、尺寸与外观，尚未发现设置主窗口前后距离的接口；这是当前阅读范围内的结论，不能说全部公开 SDK 绝无此能力。[容器与状态](https://developer-cn.picoxr.com/document/spatial-sdk/learn-about-spatial-containers-and-space-states/)、[窗口声明](https://developer-cn.picoxr.com/document/spatial-sdk/register-window-containers/)、[Placement 6.1.9](https://developer-cn.picoxr.com/spatial-api/6.1.9/spatialui/foundation/com.pico.spatial.ui.foundation.dsl/-placement/-companion/index.html)、[窗口更新 API](https://developer-cn.picoxr.com/spatial-api/6.1.9/spatialui/platform/com.pico.spatial.ui.platform.containers/-window-container-params-updater/index.html)
2. **Stage 的代价**：它无边界，打开会进入 Full Space、隐藏其他应用，关闭恢复 Shared Space。原始手部追踪数据只能在 Full Space 读取；这与 Shared Space 能使用系统提供的捏合/拖拽事件并不矛盾。不应仅为拉近操作台切换 Stage。[容器与状态](https://developer-cn.picoxr.com/document/spatial-sdk/learn-about-spatial-containers-and-space-states/)、[手部追踪](https://developer-cn.picoxr.com/document/spatial-sdk/hand-tracking/)
3. **命中反馈**：3D 交互需要 CollisionComponent 和 InteractableComponent，当前圆环都有。官方另推荐 HoverEffectComponent 显示当前瞄准对象；圆环尚未挂载它，现有顶部/选中/拖拽发光及落点绿红提示不能完全代替瞄准反馈。可优先增加并在真机检查与材质发光叠加效果。[3D 基础交互](https://developer-cn.picoxr.com/document/spatial-sdk/basic-interactions-among-3d-entities/)、[3D 悬停](https://developer-cn.picoxr.com/document/spatial-sdk/spatial-hover-component/)
4. **拖拽数据**：当前点击与拖拽分开 pointerInput、TargetEntity 过滤、取消回退、`convertPosition` 后求增量，符合空间事件与坐标转换原则；不得再次盲目反转 Y 或假定固定 dp/米比例。实体实际边界与落点判定仍应一起在真机验证。[空间手势](https://developer-cn.picoxr.com/document/spatial-sdk/spatial-gestures/)、[坐标转换](https://developer-cn.picoxr.com/document/spatial-sdk/convert-coordinate-space/)、[长度单位](https://developer-cn.picoxr.com/document/spatial-sdk/convert-length-unit/)
5. **后台状态**：目前依赖 DisposableEffect 退出停止播放，未见 LifecycleEventObserver/ON_PAUSE/ON_STOP。窗口最小化或失焦不必然销毁 Composition，应按实际容器生命周期补充暂停教学、回放和拖拽的策略，并确认辅助窗切换不误停主窗。[窗口生命周期](https://developer-cn.picoxr.com/document/spatial-sdk/manage-the-lifecycle-and-state-of-window-containers/)

**截图边界**：本机缓存 CLI 0.5.0 的 `captureScreenshot` 采用 `adb exec-out screencap -p` 并校验 PNG，不是专门的空间合成截图通道。它不能保证绕过设备的 screencap 限制；此结论不外推未安装的 0.6.0。PixelCopy 的 Debug 控制面板预览也不能证明真实空间画面或手势命中。

下一步建议顺序：圆环瞄准反馈与 Caption Bar 可用性 → 主窗后台暂停/恢复 → CLI 项目配置完整性 → build/install/launch/crash/capture 闭环与头显操作验收。这里记录的是研究与核对结果；没有把建议写入应用，也没有以静态阅读替代真机手感验证。

## 0.9.1 后续落实

用户授权补齐后，顶部可点选圆环接入 HoverEffectComponent；隐藏／停止主窗口时暂停教学和回放并取消输入，辅助窗口失焦不触发暂停，返回保留原进度并由玩家继续。

CLI 0.6.0 安装于用户目录 `.local`，项目执行了 `setup --agent-tool codex --platform spatial --scope local --region cn`。插件及项目上下文 doctor 均为 SUCCESS；根 doctor 为 PARTIAL、errors 为空，剩余项为可选性能依赖和当前 shell 未 export PICO_HOME（CLI 已能通过配置解析它）。没有升级业务 SDK。

最终 doctor 的版本概览：

| 项目 | 返回值 |
| --- | --- |
| CLI | 0.6.0 (public) |
| Plugin | pico-spatial-agentic-tools@0.6.0 |
| SDK | 6.1.9 |
| PICO development knowledge | 6.1 |
| Emulator | unknown（现有手动启动的 PICO emulator-5564 可用，未由这次 CLI setup 注册） |
| Editor | unknown（此次未安装，当前功能未使用） |

新资源已写入 `.agents`、`.codex`、项目 AGENTS 与 `.pico-env.json`；Codex 当前会话没有暴露新 MCP 工具。安装与当前 Host 加载是不同状态，需重启／重载项目并由用户确认 Host 的信任或 MCP 提示。依据 [环境检查技能](../.agents/skills/pico-env-doctor/SKILL.md)，不自动授予信任。

模拟器已安装并启动 0.9.1，CLI 捕获到真实五窗口合成截图，见 [截图](screenshots/workspace-0.9.1-spatial.png)。SDK 组件与逻辑测试通过，实际头显中的瞄准反馈和后台行为仍待实测；详情及本次模拟器测试数据清理问题见 [验证记录](verification.md)。
