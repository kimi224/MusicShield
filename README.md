# MusicShield

面向 Android 的本地广告自动关闭工具：**Kotlin + AccessibilityService**。当前面向 OPPO/ColorOS 系统「音乐」（`com.heytap.music`）的免费畅听弹窗、开屏“跳过”和误触外跳场景，针对**个人自用**场景调优。

## 自用声明（重要，使用前必读）

**本项目是作者为自己手机编写的“自用”工具，不保证在其他用户的手机或环境中一定能正确运行、达到相同效果或不会产生误操作。**

- 规则与参数仅针对作者个人的 **OPPO Reno13 / ColorOS 16 / 系统「音乐」`40.17.7.1`** 实测调优；换一台手机、换一个系统版本、换一个「音乐」App 版本，都可能出现漏关、误关、无法拦截跳转或需要自行修改规则的情况。
- 本工具依赖 Android **无障碍服务（AccessibilityService）** 读取窗口控件并模拟点击，属于高敏感系统能力。请只在充分理解其权限含义、愿意自行承担风险的前提下安装与开启。
- 软件按“现状”（AS IS）提供，不提供任何明示或暗示的担保；因使用、误用或适配差异导致的任何问题（包括但不限于误点击、账号异常、数据丢失），作者概不负责（详见 `LICENSE`）。
- 仓库中的性能指标与拦截数据均来自作者单台设备的特定测试条件，不构成对其他设备的效果承诺。

## 直接下载预编译安装包（GitHub Releases）

不想自己编译的用户，可直接在 GitHub Releases 页面下载作者打包好的安装包：

- 下载入口：<https://github.com/kimi224/MusicShield/releases/latest>
- 附件说明：
  - [MusicShield-v0.2.1.apk](https://github.com/kimi224/MusicShield/releases/download/v0.2.1/MusicShield-v0.2.1.apk)（Release 构建，约 712 KiB）
  - `SHA256SUMS.txt`：安装包的 SHA-256 校验值

**安装与校验方法**：
1. 手机浏览器打开上面的链接下载 `MusicShield-v0.2.1.apk`，点击安装（首次需允许浏览器“安装未知来源应用”）。
2. （可选）核对下载文件完整性：
   - 在 Windows PowerShell 中运行 `(Get-FileHash .\MusicShield-v0.2.1.apk -Algorithm SHA256).Hash.ToLower()`，与 `SHA256SUMS.txt` 内容对比。
   - 在 macOS 或 Linux 中运行 `shasum -a 256 MusicShield-v0.2.1.apk`，与 `SHA256SUMS.txt` 内容对比。
3. **签名与覆盖安装注意（重要）**：本 Release 附带的预编译 APK 使用**作者本机 debug 证书签名**，仅为了方便作者个人手机同签名覆盖升级（不是应用商店正式签名证书）。如果其他用户之后自己拉源码用自己电脑打包（`gradlew assembleDebug` 或默认 `assembleRelease`），你电脑生成的 debug 证书与作者不同，**不能直接覆盖安装本 Release 包**——需要先卸载本 Release 包再安装你自己打的包（卸载会清除开关设置，无障碍服务也需要重新开启）。追求完全自主可控的用户建议直接看下一节从源码构建。

## 真机与构建基线

- 验证设备：OPPO Reno13（PKM110），ColorOS 16 / Android 16（SDK 36），无需 Root、无需 Shizuku
- 目标应用：系统「音乐」`com.heytap.music`（实测版本 `40.17.7.1`，`com.allsaints.*` 架构）
- 构建环境：JDK 17，Gradle 8.7（Wrapper，已配置官方 SHA-256 校验），AGP 8.6.1，Kotlin 1.9.25，compileSdk 35 / minSdk 26 / targetSdk 35，buildTools 36.0.0
- 运行时依赖：**不依赖任何第三方 Android UI/网络库**，不申请 `INTERNET` 权限

## 行为说明

1. **免费畅听弹窗（直接点 ×）**：先找可见且 bounds 合法的强锚点（`id/btnChangeAuto`）或可见文本锚点（如“关闭自动倒计时”“后看视频”“再看一条广告”等），用可见弹窗内容节点构成弹窗包络，只在包络范围内按优先级匹配候选关闭 ID（`id/close`、`id/ivClose`、`id/ivCloseCongratulation`、`id/btnCancel`、`id/btnClose`、`id/ibClose`），且要求目标节点面积 ≤ 屏幕 12%。仅对前台活跃/聚焦窗口生效。
2. **开屏“跳过”** 优先在屏幕四角识别“跳过”“跳过广告”“跳过 N”“3s跳过”等文字，同时检查开屏或广告 SDK 页面、跳过控件 ID 或“广告”角标。排除无广告标志的新手引导、激励视频和奖励任务。
   - 从 v0.2.1 起，文字匹配失败时，已适配的音乐开屏页还会查找左上角唯一可点击的圆形倒计时控件。若系统只报告普通 `android.view.View`，还必须确认按钮右侧紧邻、同一行的音乐会员入口。会员入口只用于判断布局。点击前重新检查活动窗口、控件身份、尺寸和位置。控件不明确时放弃点击。
   - 开屏页出现后约 3.6 秒内最多补扫 7 次，覆盖按钮晚于页面加载的情况。点击、离开页面或服务中断时停止补扫。只根据实时控件定位，完全没有可用节点的广告仍需手动跳过。
3. **动作执行二次活体验证（点击目标与校验目标分离）**：`targetNodeIndex` 是执行 `ACTION_CLICK` 的窄可点节点，`verifyNodeIndex` 是候选关闭/跳过子节点本身。执行前分别 `refresh()` 并核对可见/可用、身份、中心偏差（≤40px）与手势点包含关系；任一失效返回 `TARGET_CHANGED` 走新鲜重扫，**绝不向旧坐标盲点手势**。
4. **防跳转哨兵（Jump Guard）**：单 incident 状态机（`IDLE -> VERIFYING -> BACK_PENDING -> IDLE`），同一事件最多一次 BACK、一次拉回升级，定时器按单调 `incidentId` 失效；启动警戒窗（10s）与关闭后警戒窗（6s）使用独立截止时间。
   - 先验证**真实前台窗口包名与类名**，不在事件层盲目返回；
   - 权限控制器、安装器、设置、SystemUI、**电话/来电/电信/拨号、闹钟时钟**、桌面（持续停留 ≥700ms 确认）、本应用，以及类名命中权限、支付收银（`Payment`/`Cashier`/`Checkout`/`Wallet`/`PayActivity` 等）、锁屏/安装/来电/闹钟保护词的窗口**一律不碰**；
   - 用户在 SystemUI、桌面或其他外部 App 内发生真实点击、打开通知或进入 Recents 时**立即撤防并取消在途救援**，直到下一次目标前台窗口打开才重新武装。
5. **用户主动激励会话豁免**：明确的激励意图点击（激励按钮 ID、ID 含 `free`/`showad`/`watchad`/`reward` 或右上角入口区域点击）后 **6 秒内**拉起的激励窗口开启“用户主动激励会话”，直到返回主界面（`*MainActivity`）才结束。会话期间**所有自动关闭/跳过规则与 Jump Guard 全部暂停**，不抢用户主动看广告领权益的选择。
6. **意外激励兜底**：仅对非用户主动激励会话、位于该激励窗口首次出现起 **25 秒内**（不被倒计时事件续期）、且最近 6 秒无用户点击的激励窗口做有界尝试，绝不点击“立即前往/下载/领取”。
7. **用户手动弹窗开关豁免**：手动点“关闭自动倒计时” → 该弹窗静默 30s；手动点“看视频/开通会员/免费畅听” → 短暂让行。

## 从源码构建与安装到手机

1. 环境要求：JDK 17 与 Android SDK（SDK 路径写在本地未跟踪的 `local.properties` 的 `sdk.dir` 或环境变量 `ANDROID_HOME`；`local.properties` 不入库）。
2. 构建、测试与安装：

```bash
# Windows
gradlew.bat testDebugUnitTest assembleRelease lintDebug lintRelease
gradlew.bat installRelease

# macOS / Linux
./gradlew testDebugUnitTest assembleRelease lintDebug lintRelease
./gradlew installRelease
```

也可直接执行 `adb install -r app/build/outputs/apk/release/app-release.apk`。构建产物 `app-release.apk`（非 debuggable，默认用本机 debug 证书签名）输出在 `app/build/outputs/apk/release/`。

3. 开启无障碍：
   - 打开 MusicShield → 右上角「设置」→「去开启」（或「无障碍设置」）→ 点「MusicShield 广告自动关闭」→ 打开开关并允许。
   - 若提示“受限制的设置”或开关灰色点不动：在 MusicShield 的「设置」里点「应用详情」→ 应用详情页右上角「⋮」→「允许受限制的设置」，再回去开启。
   - ColorOS 16 实测说明：`adb shell appops set ... ACCESS_RESTRICTED_SETTINGS allow` 与 `pm grant ... WRITE_SECURE_SETTINGS` 均被系统拒绝（shell 无对应权限）；开发者调试时可用 ADB 合并写 `settings put secure enabled_accessibility_services`（先读取原值合并，切勿覆盖其他无障碍服务）和 `settings put secure accessibility_enabled 1` 启用。
4. **首次绑定可能有延迟**：侧载后首次绑定可能被 ColorOS 安全扫描延迟数分钟（本次实测首次约 4.7 分钟才回调 `onServiceConnected`）；首次信任建立后，后续开关切换或覆盖安装的重绑定通常在 **3 秒内**完成。

## 人工手动介入：什么时候需要、具体怎么做（重要）

本工具开启后日常全自动运行，但在以下**明确场景**下需要人工介入。请按需对照处理。

### 场景 1：误在多任务后台“划掉卡片”，或点了“强行停止”（最常见）

- **现象**：重新打开 MusicShield 时，第一行显示 **「无障碍状态：未开启（点下方按钮前往开启）」**；去系统无障碍设置里看，MusicShield 的开关也被关掉了。
- **原因**：在 ColorOS 上从多任务划掉卡片属于**强制停止（Force Stop）**（实测系统日志为 `Force stopping io.github.kimi224.musicshield ...: o-stop(40)`）。Android 安全机制会在应用被强杀后**自动撤销它的无障碍授权**（实测强杀后 39ms 内系统即删除授权并把 `accessibility_enabled` 置为 0）。
  - 被强杀后的应用处于系统 stopped 状态，收不到开机广播、跑不了任何后台代码；无 Root 下也拿不到 `WRITE_SECURE_SETTINGS` 权限，因此**它无法自己复活并重开无障碍**（这是系统故意防恶意软件的机制）。
- **人工介入步骤（约 30 秒）**：
  1. 点开 **MusicShield** → 右上角「**设置**」→「**去开启**」（服务已启用时为「无障碍设置」）；
  2. 点进「**MusicShield 广告自动关闭**」，重新打开开关，在系统确认框点「允许」；
  3. 若开关点不动（受限制的设置）：按上一节方法在应用详情里「允许受限制的设置」后再打开；
  4. 开启后**直接按 Home 键或返回键回桌面**，不要进多任务划它。
- **备用方法（电脑在身边，不想手动拨开关时）**：

```bash
# 1. 先读原值，避免覆盖你已有的其他无障碍服务
adb shell settings get secure enabled_accessibility_services
# 2. 将本服务合并进冒号分隔列表（若原值为 null/空则直接写下面一行；若非空用冒号拼接两项）
adb shell settings put secure enabled_accessibility_services "io.github.kimi224.musicshield/io.github.kimi224.musicshield.service.ShieldAccessibilityService"
adb shell settings put secure accessibility_enabled 1
```

### 场景 2：首次开启后显示「已在设置中启用，服务尚未绑定」

- **现象**：开关已经开了，但 MusicShield 第一行不是“服务运行中”，而是“已在设置中启用，服务尚未绑定”。
- **原因与处理**：
  1. **先看是否首次绑定的安全扫描延迟**：首次侧载绑定 ColorOS 可能要数分钟。让 MusicShield 保持在前台等一会儿，**退出 MusicShield 页面再重新点进来**看状态。
     - 注意：当前版本在「设置」弹层里实时显示无障碍状态（前台每 0.4 秒自动刷新一次），打开弹层稍等片刻即可看到最新状态。
  2. **超过 5 分钟仍未绑定**：到系统无障碍设置里把「MusicShield 广告自动关闭」开关**关掉再打开**一次；若仍不行，**重启一次手机**（重启后系统会为所有已授权的无障碍服务自动重新绑定，不需要插电脑）。

### 场景 3：预防被后台清理误杀（一次配置，长期省心）

- 退出 MusicShield 只按 **Home / 返回**回桌面，不划多任务卡片；
- 打开多任务界面，长按 MusicShield 卡片（或点卡片菜单）→「**锁定**」，避免一键清理把它强杀；
- 系统「设置 → 电池 / 耗电管理」中找到 MusicShield（或长按桌面图标进应用详情 → 耗电管理），设为「**不限制 / 允许后台运行**」。

### 场景 4：「音乐」App 大版本更新后漏关、误关或想临时自己看广告

MusicShield 设置页的所有开关都是**即时热生效**（写入 SharedPreferences 后服务立刻重载规则），人工介入不需要重启手机或重装：

下表开关均在 MusicShield 右上角「**设置**」弹层内（行内显示简短标签，点「防护规则」右侧 ⓘ 可查看完整原始说明）。

| 遇到的实际情况 | 手动操作（打开 MusicShield「设置」弹层切换对应开关） |
| --- | --- |
| 想自己看免费畅听广告领听歌时长，不想被直接点 × 关掉 | 临时关闭「**直接关闭免费畅听弹窗（点 ×）**」，看完后再开回；也可直接关闭总开关「**目标应用：音乐**」 |
| 开屏“跳过”在某个新页面上误点了正常按钮 | 关闭「**自动点击开屏“跳过”**」，保留其他防护 |
| 意外激励兜底误触了不想退的页面 | 关闭「**未主动点击却进入激励视频时尝试退出**」 |
| 防外跳拉回应了自己主动点链接/分享的正常跳转 | 关闭「**拦截误触外跳并自动返回**」；临时这样用完后记得按需开回 |

若新版本改了控件 ID 或文案锚点导致需要长期适配，规则集中在：

- `app/src/main/java/io/github/kimi224/musicshield/rules/RuleModels.kt`
- `app/src/main/java/io/github/kimi224/musicshield/rules/DefaultRules.kt`

修改锚点/候选关闭 ID/保护关键词后，运行 `testDebugUnitTest` 验证并重新打包覆盖安装（`adb install -r` 同签名覆盖不丢开关设置）。

### 场景 5：从冷门入口主动进激励广告，被误判成“自动弹出的激励”

- 用户主动激励豁免依赖“激励意图点击后 6 秒内拉起激励窗口”。如果你从某个不带激励 ID、也不在右上角区域的冷门按钮点进去领奖励，它可能被当成非主动激励而被自动退出。
- **介入方法**：想看完时，先临时关闭「未主动点击却进入激励视频时尝试退出」（必要时连同「自动点击开屏“跳过”」一起关），看完后重新打开；只要正常回到音乐主页（`*MainActivity`），主动激励会话标记也会自动清除。

### 场景 6：广告按钮是纯画面自绘、读不到节点，或外跳闪一下

- 如果某条广告的“× / 跳过”是直接画在视频或 Canvas 里、没有暴露给无障碍节点，本工具**宁可不点也不按固定屏幕坐标盲点**，这时需要**人工点一下**关闭。
- Jump Guard 属于“外跳发生后立即 BACK/拉回”（无 Root 无法在 Intent 启动前拦截），外部页可能短暂闪一下；若当前不想拉回，手动关闭 Jump Guard 开关即可。

## 安全与误触防护边界

- **包名白名单与多窗口过滤**：`WindowScanner` 在遍历任何节点前强制检查 `root.packageName in enabledPackages` 且窗口为活跃/聚焦，非白名单窗口只回收不读取文本；单次全窗口扫描共享 25ms 总预算、单窗口最多 500 节点、最大深度 22。
- **不跨线程传节点**：`onAccessibilityEvent` 在主线程仅提取字符串、windowId、整型坐标并立即回收 `event.source`；手势回调只把 Boolean 投递到 worker 线程。
- **窄祖先点击约束**：只有面积 ≤ 目标 3 倍、宽度 ≤ 3 倍的可点击祖先才用于 `ACTION_CLICK`；全屏广告容器绝不会被当作关闭按钮。
- **按 windowId 隔离的 Activity 类名缓存**：仅记录 Activity 形态类名（忽略 `Dialog`/`FrameLayout` 等容器），按 `windowId` 关联窗口，避免弹窗事件污染底层 Activity 判断。
- **中断与重扫安全** `onInterrupt` 取消开屏补扫与点击验证，直到下一次目标 `WINDOW_STATE`。点击验证合并重复请求，2.5 秒后清理过期记录。
- **诚实指标**：只统计自动化真正发出动作且在 TTL 内连续消失 ≥60ms 的目标，不把用户手动关闭记为服务成果；统计与记录仅存内存（`allowBackup=false`），不持久化屏幕文本或截图。

## 目录结构（按功能分包，单文件 ≤230 行）

```text
app/src/main/java/io/github/kimi224/musicshield/
├── action/        # ActionLimiter（冷却、次数与全局频率限制）
├── config/        # UserPreferences（SharedPreferences 开关与热更新）
├── detector/      # PromoModalDetector / SplashSkipDetector / SplashCountdown / RewardExitDetector / AdDetector
├── engine/        # EngineCoordinator / ScanScheduler / ActionDispatcher / GuardCoordinator / EnginePorts / SafetyFilters
├── guard/         # JumpGuard（纯单 incident 状态机）
├── model/         # NodeData / WindowSnapshot / RuleMatch（纯数据模型）
├── monitor/       # AttemptVerificationTracker（TTL 有界在场验证）
├── rules/         # RuleModels / DefaultRules（声明式规则参数）
├── service/       # ShieldAccessibilityService / WindowScanner / AndroidActionSink / ScreenBoundsProvider 等
├── stats/         # ActionHistory（仅内存环形记录）
└── ui/            # MainActivity（唱机入口主界面、浅暗主题切换、底部设置弹层）
```

## 已知自用低风险边界（明确接受）

- 规则基于 `com.heytap.music` `40.17.7.1` 与 ColorOS 16 实测；其他 ROM、其他音乐 App 或未来版本不保证一致表现。
- Release 构建默认使用本机 `debug` 签名配置（非 debuggable），便于个人自用同签名覆盖升级；签名密钥只存在本机，不进入仓库。正式分发建议自行配置独立签名。
- 会话内统计在服务进程重启后清零（纯内存设计）。
- 外部窗口类名提示缓存可能被同包随后的弹窗类名覆盖；桌面“持续停留确认撤防”在桌面候选瞬时切走后需下一次目标窗口事件刷新（用户在桌面真实点击本身已即时撤防）。

## 许可证与第三方声明

- 本项目采用 **MIT License** 开源，全文见 [`LICENSE`](./LICENSE)。
- 运行时打包进 APK 的外部库仅有 Kotlin 标准库（Apache-2.0）；不依赖任何第三方 Android UI、网络或广告库。
- 单元测试使用 JUnit 4（EPL-1.0），仅在本地开发测试时使用，**不打包进 APK**。
- 本项目与 OPPO、欢太（HeyTap）或「音乐」App 官方无任何隶属或授权关系；相关包名与控件 ID 仅用于本地无障碍识别适配。

## 仓库安全约定（`.gitignore` 排除）

- 签名文件（`*.keystore`、`*.jks`、`key.properties`）与 `local.properties`
- 构建产物、`dist/` 与厂商 APK / DEX / 反编译文件（供用户下载的安装包通过 GitHub Releases 附件发布，不提交进 Git 源码树）
- 根目录图片/录屏、`screenshots/`、`recordings/`、各类 UI dump XML 与 `*.log`
- 本地 AI 工具工作记录（`.workbuddy/`）
