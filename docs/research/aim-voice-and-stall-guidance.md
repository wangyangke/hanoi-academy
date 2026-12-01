# 瞄准按钮播报与停滞语音调研

调研日期：2026-10-14。对象：6–10 岁儿童汉诺塔应用；当前应用 0.9.1、Spatial SDK BOM **6.1.9**（`app/build.gradle.kts`），`.pico-env.json` 选择知识线 **6.1**，两者主次版本一致。此文是调研与设计建议，没有修改应用、运行设备或验证真实眼动。当前会话未提供 `pico-dev-knowledge/query_graph`，因此使用官方版本化 API、已安装官方 Agent Vault 及项目源码。

## 结论

**先做停滞语音和玩家确认后的按钮说明；眼睛瞄准自动播报先做独立真机原型。** 当前共享空间多窗口不能通过 `spatialHoverEffect` 直接监听系统瞄准来播放声音。原始眼动虽然有公开 API，但要求 Full Space、权限和设备支持；不能把它说成在当前多窗口结构上增加一个 hover 回调就能完成。

| 需求 | 当前可行性 | 推荐路线 |
| --- | --- | --- |
| 长时间没操作，伙伴轻声提醒 | 高，应用内事件即可判断 | 第一阶段实现，保留玩家选择 |
| 点选/捏合确认后读按钮用途 | 高，已有按钮回调可用 | 第一阶段实现，短句且不重复 |
| 系统已高亮的按钮自动播报 | 当前公开 hover 接口不能直接提供这一事件 | 向 PICO 核实是否存在针对系统 target 的公开音频/辅助能力 |
| 原始眼动停留某按钮后播报 | 条件可行，涉及空间模式与命中实现 | 独立 Full Space 原型与真机验收，通过后再评估接入 |

## 官方事实：视觉 hover 不是应用回调

6.1.9 官方 `spatialHoverEffect` 文档明确：指针悬停或眼睛看向控件时，效果在应用进程外执行，应用进程看不到该状态。因此可以配置按钮高亮/缩放，但不能据此证明应用能知道“用户正在看开始按钮”。[PICO 6.1.9 spatialHoverEffect](https://developer.picoxr.com/spatial-api/6.1.9/spatialui/foundation/com.pico.spatial.ui.foundation.hover/spatial-hover-effect.html)

官方插件的本地 `ability-hover.md` 还明确：DSL 会分别按 active/inactive 求值两次，它定义的是提交给系统的效果描述。**不得在 `it.isActive` 分支调用播放、启动计时或写业务状态**；`MutableInteractionSource` 里的 pressed 也不能被当作眼睛悬停事件。系统 hover group 同样是视觉协同配置，不能作为回调替代。[本地官方 hover 指南](../../.agents/skills/spatial-ui-ability/references/ability-hover.md)

边界：此调查确认的是公开 `spatialHoverEffect` 的限制；没有声称所有输入来源都绝不产生 Android hover。鼠标、手柄、手射线、原始眼动及系统合成瞄准必须分别验证，不能把普通 Compose `hoverable` 可观察鼠标事件推断为它能观察系统眼动。

## 官方事实：原始眼动有入口，但属于另一条路线

6.1.9 公开 `EyeTrackingProvider` 提供 `EyeTrackingData.eyePose`（眼睛注视的 6DoF pose）；要在 Manifest 声明并运行时请求 `com.picovr.permission.EYE_TRACKING`。[PICO 6.1.9 EyeTrackingProvider](https://developer.picoxr.com/spatial-api/6.1.9/trackingpack/tracking/com.pico.spatial.tracking.eye/-eye-tracking-provider/index.html)

它继承的 `DataProvider` 标注 `@RequiredFullSpace`；该注解解释为必须在 Full Space 使用，其他模式可能报错或给无效数据。官方 Agent Vault 的 `spatial-sdk_tracking_eye-tracking.md` 也明确眼动数据仅能在 Full Space 取得。[DataProvider](https://developer.picoxr.com/spatial-api/6.1.9/trackingpack/tracking/com.pico.spatial.tracking/-data-provider/index.html)、[RequiredFullSpace](https://developer.picoxr.com/spatial-api/6.1.9/spatialfoundation/foundation/com.pico.spatial.core.annotation/-required-full-space/index.html)

公开能力检查是 `supportState`，包含 `SUPPORTED`、`DEVICE_NOT_SUPPORTED`、`NOT_IN_FULL_SPACE`、`WITHOUT_PERMISSION`。设备有系统瞄准高亮，不等于应用获准读取原始眼动；当前设备机型/系统和校准情况还需要真机检查。不要借 Unity/Unreal 的硬件列表直接断言此 Android 项目可用。[SupportState](https://developer.picoxr.com/spatial-api/6.1.9/trackingpack/tracking/com.pico.spatial.tracking/-data-provider/-support-state/index.html)

生命周期流程可使用公开的 `start()`、`stop()`、`dataFlow`/`latestData`/`addListener`，并在不需要时停止、移除监听。当前 app 没有声明 Tracking 依赖和眼动权限；这是新增能力，尚未编译接入。[DataProvider 使用约定](https://developer.picoxr.com/spatial-api/6.1.9/trackingpack/tracking/com.pico.spatial.tracking/-data-provider/index.html)

**原型方案（推导，不是系统按钮命中回调）**：取得眼动 pose，转换到自己控制的 UI 平面坐标，射线与平面求交，再与按钮矩形求交，生成应用自己的 `targetId`。应处理窗口移动、缩放、遮挡、无效/过期数据、离开 Full Space 及退出清理。应用自行求交的目标可能与系统扩大命中区域、平滑过滤或遮挡后的目标不一致；必须对照系统实际高亮验收，不能假设二者相同。原型不自动触发按钮业务，只读名称/用途。

建议的原型参数：同一目标连续停留 **800 ms** 才说话；离开 **400 ms** 后才重新允许触发；同一目标 **15 秒** 内不重播；全局读按钮至少间隔 **3 秒**。目标改变即取消旧请求，最多保留一个最新请求，不积压队列。这些是产品初始参数，**不是 PICO 标准**，需与儿童实际操作一起调整。

## 停滞语音：在现有规则上做温和辅助

项目已有 `GameStore`、主窗口生命周期、离线教学音频、音量开关、三/四环模型和 BFS `Solver.path(board)`，不需要原始眼动即可实现。项目源码：`GameStore.kt`、`BoardWindowLifecycle.kt`、`OfflineAudioClip.kt`、`Tutorial.kt`、`core/.../Hanoi.kt`。

建议先定义可测试的 `GuidancePolicy`（纯判断）和应用级 `VoiceCoordinator`（播放仲裁），以主操作台可交互的单调时间作为计时基础。辅助窗口不得各自启动计时器或各自播音。

| 信号 | 示例初始阈值 | 播报示例 | 约束 |
| --- | --- | --- | --- |
| 操作台可交互，但没有玩家操作 | 45 秒 | “慢慢想也没关系，可以先看看最上面的圆环。” | 每个静止阶段一次 |
| 更长时间未移动/未有效尝试 | 75 秒 | “想听一点线索吗？可以点伙伴的线索按钮。” | 与前一播报共用 60 秒冷却，75 秒是候选条件，不保证立即说 |
| 连续非法放置/落点失败 | 20 秒内 3 次 | 规则错误：“一次只搬最上面的圆环，大圆环要放在更大的圆环上。”；落点失败：“对准柱子上方，再松手试试。” | 区分规则失败与交互失败，不混用一句话 |
| 多次在相同棋局往返 | 可选：最近 8 次合法移动出现同一状态 3 次 | “想换个办法试试吗？需要时可以找伙伴。” | 只邀请求助，不判错误；第一阶段可以暂不启用 |

上述阈值全部是推荐值。玩家持续选中、拖动、查看教学/线索的行为说明他仍在尝试，不能因为最短路径距离没有下降就说“你没有进展”。汉诺塔常需要先移开已放好的小环，**非最优合法探索不是错误**。BFS 用于玩家主动索取的具体下一步，或内部辅助判断，不用于惩罚/打断探索。

每次切换游戏/关卡、重开、完成、恢复前台应重置或重新基准计时。教学、回放、问答、拖动过程中、操作台不可见/停止、声音关闭、当前已在播报时抑制主动提示。后台时间不累计；返回后不补播过去排队的提醒。已完成的游戏不再提醒。

主动鼓励和求助邀请 **不移动圆环、不点击按钮、不改变成绩、不自动标记 `usedHint`**。当前 `showHintImpl()` 第一次点击就设 `usedHint = true`，第二层再生成具体 BFS 下一步；不能为了播一句邀请直接调用它。玩家实际点击线索时继续遵守原有计分规则；若将来自动给出具体路径提示，必须按现有规则记录提示使用，不得绕开独立完成奖励。

## 音频实现与并发

建议固定的儿童提示使用打包的离线配音，与现有教学配音保持一致，不依赖每台头显安装中文 TTS。操作确认短音可以使用公开 `LocalAudioEffectPlayer.current.playSystem(SpatialSoundEffect...)`；它是系统预设短音接口，不是任意按钮语音或眼动回调接口。[PICO 6.1.9 SpatialAudioEffectPlayer](https://developer.picoxr.com/spatial-api/6.1.9/spatialui/platform/com.pico.spatial.ui.platform/-spatial-audio-effect-player/index.html)

如果需要动态下一步文本，可选 Android `TextToSpeech`，但需检查引擎初始化及中文语言支持；`LANG_MISSING_DATA`/`LANG_NOT_SUPPORTED` 必须回退文字或固定配音。`QUEUE_ADD` 会追加、`QUEUE_FLUSH` 会替换本应用 TTS 队列；它们不会自动协调另一个 `MediaPlayer`。用完成/错误回调释放讲话状态，退出时 `stop()`/`shutdown()`。[Android TextToSpeech](https://developer.android.com/reference/android/speech/tts/TextToSpeech)

由一个协调器负责所有窗口的语音，推荐优先级：**玩家主动教学/线索 > 重要操作结果 > 按钮说明 > 自动停滞邀请**。教学/回放活动期间直接禁止低优先级自动语音；不要让旧教学停留请求在结束后突然播放。关闭声音立即停止自动播报并清队列。每条请求携带 roundId/状态版本，真正播放前再核对有效性。

Android 的系统音频焦点与应用内部语音仲裁是两件事，需分别处理。项目 targetSdk 35；Android 官方说明该级别应用请求音频焦点有前台条件，应处理请求失败和焦点丢失。不要为了后台提醒引入前台服务；本产品的提醒仅在活跃游玩时发生。[Android 音频焦点](https://developer.android.com/media/optimize/audio-focus)

## 建议开发与验收顺序

1. **第一阶段**：离线短语、单一语音协调器、停滞/连续失败策略、已有按钮确认后的短说明；保留现有 UI 与规则。验证时间推进、冷却、重复抑制、多个窗口只播一次、`usedHint` 不被自动鼓励改变。
2. **第二阶段**：做三个大按钮的独立 Full Space 眼动原型，检查权限拒绝、能力不支持、失去校准/追踪、视线扫过与真实停留；确认系统高亮和应用求交是否一致。需要明确目标头显机型、OS 版本；当前未验真机。
3. **第三阶段**：只有原型通过才决定作为可选模式接入，或采用 PICO 后续确认的公开系统辅助入口。共享空间仍保留完整可玩及主动求助方案。

重点验收：教学与主动提醒不能重叠；暂停/后台绝不播；切游戏没有旧请求；失败语句符合具体原因；持续合法探索不被当错误；眼动原型只播报不执行动作；低精度/权限拒绝时可以继续玩。
