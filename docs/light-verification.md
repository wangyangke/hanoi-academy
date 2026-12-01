# 光影机关验证 · 0.13.0

安装包： [math-island-0.13.0.apk](../releases/math-island-0.13.0.apk)。使用现有SDK6.1.9和现有Application/LaunchActivity身份。

- 保留继承的IN_VOLUME根；新增真正独立的Planar主台848×704（可缩至800×672，最大960×800）及左右320×540辅助窗，16dp间隔。主台原生72dp格子；透明Canvas仅绘制光路与领域几何。每个新窗口PicoTheme/系统Regular玻璃，native ColorScheme不改，Button/Text使用SpatialUI built-ins。八个新颜色为LightColors命名token。新UI样式检查0错误0警告。
- 设计revision16通过JSON Schema/引用/嵌入一致性/surface纪律，三种独立方案比较后选三窗近处布局。设计预览默认/最小尺寸已观察；源映射440/440通过。
- 完整构建：core:test、app:testDebugUnitTest、app:assembleDebug、app:assembleDebugAndroidTest、app:lintDebug通过。58个JVM用例通过（core30，app28）。8关作者解及4条备选解通过，分光混色、跨端口颜色门、闭环终止、暗目标、移动闸不锁存均验证。
- emulator-5564 上6个Android用例通过：最小尺寸25原生大按钮/首关一击和撤销；左窗换色与右窗目标聚焦；实际三个SDK窗口独立关闭/主台重开并保留局面；全部8段离线语音可prepare且实际播放位置前进；新存档备份恢复和校验拒绝损坏数据。新增辅助窗四色两行命中尺寸/边界测试通过。测试偏好隔离，旧游戏局面在真实SDK窗口用例前后相等。
- 新Light采用窗口ViewModel facade，共享状态由Application持有的LightSession保存；清理一个窗口ViewModel不清理共享局面，有独立回归用例。
- 新包含8段新离线语音；旧8段介绍音频与0.12.0逐字节相同。APK v2签名校验通过。SHA256见安装包旁.sha256。

整项目模板验证不是clean：扫描、440/440设计映射、Gradle发现、构建、安装/启动通过，随后停在三个既有架构差异：Application/LaunchActivity未放在platform包，EntryScreen/ShadowScreen继续使用应用共享ViewModel。新LightScreen已采用viewModel(factory) facade，此项通过。模板检查的旧SDK import whitelist和无Git基线提示、入口文件命名提示保存在`.scratch/light-validator-final.log`；架构停止后模板后续unit/style阶段未执行，本次单元/样式结果来自独立的完整命令，不能宣称整个模板clean。

实际普通启动的模拟器compositor画面会保存为 [首页](screenshots/home-0.13.0.png) 和 [光影机关](screenshots/light-mechanisms-0.13.0.png)。语义按钮、SDK回调、MediaPlayer位置均不证明Swan头显的物理瞄准/捏合精度或舒适度；这些仍待实体头显检查。

rev16只把颜色控件改成2×2布局，JSON/parity/surface通过；Web浏览器此时不可用，视觉证据沿用rev15，修正后的实际native默认画面及固定320×540的四按钮布局由模拟器截图和新原生边界测试补证。完整测试命令见`.scratch/light-final-fit.log`，最终汇总见`.scratch/light-final-verification.json`。
