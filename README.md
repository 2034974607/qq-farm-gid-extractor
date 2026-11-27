# GID 提取 1.1.0

独立 Android 离线工具。从 Reqable HAR 或完整 Protobuf HEX 中，按消息头的 `friendpb` 命名空间识别目标消息，提取已验证结构的好友 GID、昵称和等级，并保留完整原始报文供检查。

1.1.0 使用 Java、`AppCompatActivity` 和 Google Material Components **1.12.0** 的真实 Material 3 控件；不使用 Compose、Gradle 或 WebView。包名仍为 `app.offline.friendhar`，版本号为 `1.1.0`，versionCode 为 `2`。界面与历史功能升级保持业务解析核心 [Core.java](<src/app/offline/friendhar/Core.java>) 的文件字节不变。

## 使用

底部导航分为「提取」「历史」「设置」。

1. 在「提取」首页粘贴完整 HEX 或 HAR JSON，点击「开始提取」；也可通过「导入 HAR」打开系统文件选择器，选择已保存在手机本地的文件。大 HAR 建议从文件导入，避免把整份 JSON 放入输入框。
2. HEX 支持连续数字、空格/换行分隔和 `0x` 前缀。只有完整、已验证的好友响应封包会产生 GID；其他有效 Protobuf 可以查看字段和报文。普通 HTTP/HTTPS 链接会明确提示不联网读取，也不会把链接或任意数字猜成 GID。
3. 查看 GID 结果，逐条独立复制；也可选择逗号或换行分隔，复制全部或前 500 个 GID，或通过系统文件选择器导出 TXT。去重汇总与全部出现记录、按等级排序及来源信息均保留。
4. 原始报文入口保留连接、方向、类型和方法筛选，以及字段树、文本、完整 HEX 的查看、复制和 TXT 导出。批量导出逐条保留原顺序和重复报文；大内容可以分页查看，分页不缩短导出内容。连接数、扫描数、目标消息数等详细统计仍可查看。
5. 成功提取非空 GID 后，「历史」保存该次去重 GID，可查看、复制、导出 TXT 或删除记录；历史不会恢复原始报文或昵称。设置中的「清理历史记录」须确认后执行；释放当前解析结果与清理历史是两个独立操作。
6. 「设置」提供跟随系统、浅色和深色主题。动态取色开关只在 `DynamicColors` 判断设备支持时显示；不支持的设备继续使用应用主题。

## 界面实现

界面使用 Material 3 的 Surface / Surface Container 颜色角色、16 dp 圆角卡片、Material 文本输入框、Filled 按钮、底部导航和 Snackbar。图标来自 Google 官方 **Material Symbols Rounded**，以本地 Android 矢量资源打包。页面切换采用轻量动画，处理系统栏和键盘 Insets，返回行为接入 `OnBackPressedDispatcher`。

外观偏好单独保存在名为 `appearance` 的 SharedPreferences 文件中，不与 GID 历史混存。动态取色属于设备能力相关功能，是否显示开关与实际效果仍需在目标设备验证。

## 离线与数据

- APK 不声明任何权限，包括 INTERNET、存储读取或存储写入权限。文件输入、TXT 输出由用户通过系统文档选择器明确授权；粘贴的 HAR JSON 和 HEX 在本机解析。
- 不带服务器、广告、统计 SDK、网页资源或云端解析。Material、AndroidX 及所需图标随安装包提供，安装后不下载解析器、界面库或字体。
- 原始 HAR 不作为应用资源打包，也不包含在源码压缩包中。普通链接不会触发下载或联网读取。
- **原始报文及完整解析结果仍只保存在应用进程内存中**，横竖屏切换保留，进程结束后需重新导入；原有保留机制未改。释放当前结果不删除历史，清理历史不影响当前结果、系统剪贴板或已导出文件。
- **本地历史持久化保存去重 GID**，并附稳定记录 ID、提取时间和 `HAR` / `HEX` 来源标签；不保存昵称、等级、原始 HAR、原始报文、HEX 内容、URL 或凭据。
- 历史最多保留 **20 次**、已提交文件最多 **8 MiB**；每次最多 **200000 个**合法 GID。达到数量或字节限额时按最旧的完整记录淘汰，不悄悄截断最新结果。原子提交期间会短暂产生额外临时文件；进程被强制终止可能遗留未提交临时文件，它们不会被读取为历史。
- 历史使用有大小与数量界限的紧凑存储、校验和及原子替换。损坏、截断或超限文件会保留并报告；新增、删除、清空都不会把损坏历史静默覆盖为空。历史故障不妨碍当前结果继续复制或导出。
- 应用不会上传数据。剪贴板及用户主动保存的 TXT 会包含所选数据，请自行保管。超过系统剪贴板安全大小时明确提示保存完整 TXT，不会悄悄截断。
- 如需验证飞行模式，请先将 HAR 放入本地存储；系统选择器中第三方网盘的下载行为不由本应用控制。

## 识别规则与准确性

- 扫描 `log.entries` 中 `request.url` 使用 WSS 的连接；解析 `_webSocketMessages` 的 `payload.type=3` 和 Base64 `payload.buffer`。不保存、显示请求 URL 的查询参数。
- 外层字段 1 为包头，头字段 1/2/3/4 分别用于服务/方法/消息类型/序列。按服务名称的完整点分段 `friendpb` 识别，不使用固定字节偏移或字符串包含。
- 好友提取限已验证的响应方法 `SyncAll` / `GetGameFriends`，响应体字段 2 内重复字段 1 的记录；记录字段 1（GID）、3（UTF-8 昵称）、6（等级）必须完整符合类型。GID 范围遵循样例规则 **10000..4000000000**；超出范围保留报文并提示，不猜测新映射。GID 不等同于已确认的 QQ 号。
- 使用 BigInteger 保留 uint64 精度。未知字段只显示编号与 wire 类型；字段树中自动探测出的嵌套结构明确标为未确认推断。二进制或字符串预览可能缩略，完整 HEX 及完整 HEX 导出不缩略。
- 好友汇总按 GID 去重，以导入顺序中最后一次有效记录为准，再按等级降序；「全部记录」及原始报文不去重。历史保存该次去重 GID，不保存用于排序的等级或其他好友属性。
- 无权威 `.proto` 文件；将来协议变化可能需要更新已验证规则，不能保证自动恢复未知业务含义。

## 边界

Android 8.0（API 26）及以上，Java 编译桩与 targetSdk 为 API 35，不含特定 CPU 原生运行库。单帧最大 16 MiB，保留目标消息总字节最大 64 MiB，HAR 条目、扫描帧和好友记录均有安全数量限制；超过限制给出拆分文件提示。

无效帧尽量独立跳过，JSON 破损、过深嵌套和过大输入等会给出错误提示。从文件导入 HAR 采用流式读取，不整体加载 HTTP 响应正文；直接粘贴 HAR JSON 需要先在输入框持有文本，大文件请使用系统文件导入。

## 编译

构建仍由自定义 [build.py](<build.py>) 调用 Java / javac、现代原生 AAPT2、D8、zipalign 和 apksigner 完成，不需要 Gradle、Android Studio 或 Maven 可执行程序。Google Material Components 1.12.0 及其固定版本的 AndroidX 等传递依赖会实际编译、打包进应用。

手机 ARM64 Ubuntu 24.04 可使用对应主机架构的工具。首次准备 SDK、Material 依赖和官方图标需要联网；这些下载属于构建阶段，与 APK 安装后的离线运行无关。

```bash
# 精简 Ubuntu 若缺少 man1，先创建目录，避免 JDK 配置中断。
mkdir -p /usr/share/man/man1
apt-get update
apt-get install --no-install-recommends \
  python3 openjdk-17-jdk-headless apksigner zipalign ca-certificates

python3 tools/prepare_sdk.py
# 预先提供当前主机架构可执行、支持 Material XML macro 的现代 aapt2。
# 可设 AAPT2=/absolute/path/to/aapt2，或放入 .tools/aapt2、加入 PATH。
python3 tools/prepare_material.py --check-aapt2
python3 tools/prepare_icons.py
python3 build.py
```

[prepare_sdk.py](<tools/prepare_sdk.py>) 准备官方 Android 编译桩和 D8/R8，并记录校验信息。[prepare_material.py](<tools/prepare_material.py>) 从 Google Maven / Maven Central 获取固定依赖，核对仓库校验值，生成 SHA-256 锁文件，并检查 AAPT2。资源链接平台由该脚本自动选择：既要能被当前 AAPT2 解析，也必须包含 Material 所需的系统颜色资源；不能把资源平台固定退回缺少这些颜色的旧版本。Java 编译与 targetSdk 仍为 35。脚本不会自行下载并执行任意主机二进制；不兼容的 AAPT2 或平台组合会明确失败。

[prepare_icons.py](<tools/prepare_icons.py>) 从 Google 官方仓库获取实际使用的 Rounded SVG，生成本地 VectorDrawable、来源校验清单和许可证。SDK、依赖与图标原始下载缓存位于 `.tools/`；该缓存目录本身不作为应用资源或源码归档打包，所需运行时代码、资源和许可证会正常进入 APK。

已准备完整 `.tools/` 缓存、资源与主机工具后，正常构建和 JVM 测试均可断网执行：

```bash
python3 build.py
# 可显式指定本机 aapt2：
python3 build.py --aapt2 /absolute/path/to/aapt2
# 对本地私有 HAR 运行完整样例验收，文件不会打包：
python3 build.py --test-har /path/to/capture.har
# 仅运行核心及历史存储测试，不构建 APK：
python3 build.py --test-only --test-har /path/to/capture.har
```

测试使用 JDK 17；历史存储故障注入依赖该版本仍支持的 SecurityManager。无私有样例时可直接使用 `python3 build.py --test-only` 运行合成数据测试。

成功构建后的目标输出为 `dist/FriendHAR-Offline-1.1.0.apk`。升级需保持包名与原本地签名，构建脚本会复用 `.build/local-signing.p12` 及 `.build/local-signing.pass`；密钥不存在时会新建本地签名。请保管已有密钥和密码，新目录生成的新签名不能直接覆盖安装旧签名应用。源码包不包含这些私钥或密码。

APK 和验收说明核实完成后，可用 [package_release.py](<tools/package_release.py>) 生成交付包：

```bash
python3 tools/package_release.py
```

目标源码归档为 `dist/FriendHAR-Offline-1.1.0-source.zip`，另附验收说明和版本专属 `FriendHAR-Offline-1.1.0-SHA256SUMS.txt`。归档包含公共源码、资源、构建脚本、公共依赖 lock / 校验信息、图标来源和上游 LICENSE / NOTICE；排除 `.tools/`、`.build/`、缓存二进制、签名密钥、密码和原始 HAR。源码归档不内嵌 APK。尚无最终安装包时，可用 `python3 tools/package_release.py --source-only` 生成仅供源码审计的 preview，该预览不作为正式交付物。

## 验证状态与验收边界

本轮原始样例的核心 JVM 测试已通过 **345 条断言**：2 条 WSS 连接、268 条扫描消息、14 条目标消息（7 请求 / 7 响应）、41 次好友记录、10 个不同 GID；目标完整字节共 11138。原始字节到 HEX 再还原保持一致。该测试在 JDK 17 禁止所有 SocketPermission 的环境中执行，仅输出数量和结论，不输出真实 GID、昵称或凭据。

[HistoryStoreTest.java](<tests/HistoryStoreTest.java>) 的独立 main 测试及禁止 SocketPermission 的测试均已通过，覆盖往返、重载、删除、清空、损坏文件保留、输入与磁盘限额、完整最大结果、路径防护、提交失败和并发读取。并发相关断言数随执行调度变化，不作为固定验收数。

**1.1.0 APK 已完整构建成功**，大小为 5,035,151 字节（约 4.8 MiB），签名 v2 / v3 与 zipalign 校验通过，从最终 APK 核对包名、versionCode 2 / versionName 1.1.0 和零权限；签名证书与 1.0.0 一致。SHA-256 为 `e7df6237754d715392dbb488d1ae6336de75073e4475b2d4ef4f3819b91ae1a2`。

资源重建的 22 项 Python 测试通过。完整依赖字节码的资源引用审计覆盖 58 个 JAR、5729 个类和 2384 个运行时 R 字段，校验 146 组最终 styleable 数组与索引；仅忽略 26 个无引用的过期传递资源字段。Material 和 AndroidX 的 R 类采用同一次 AAPT2 最终链接的资源值与 styleable 索引，避免旧 AAR 临时资源顺序错配。相关实现位于 [resource_symbols.py](<tools/resource_symbols.py>)，测试位于 [test_resource_symbols.py](<tests/test_resource_symbols.py>)。

编译仍有依赖注解 `RestrictTo.Scope` 解析警告、兼容 API 弃用提示和 JDK 17 测试 SecurityManager 弃用提示；它们未阻止本轮编译和回归。**尚未安装或完成实机验收**。飞行模式下的界面、系统选择器、剪贴板、系统返回手势、键盘、小屏布局、旋转恢复、主题与动态取色效果仍需在目标设备测试。辅助弹窗不保证旋转后自动重开；进程回收后不恢复解析模型，输入草稿仅在不超过 32768 字符时保存。完整边界与操作步骤见[验收说明](<验收说明.md>)。

## 构建所依据的官方资料

- [Android 系统文档选择器](https://developer.android.com/training/data-storage/shared/documents-files)
- [Android 边到边布局处理](https://developer.android.com/develop/ui/views/layout/edge-to-edge)
- [Google Material Components for Android](https://github.com/material-components/material-components-android)
- [Google Material Symbols 官方图标仓库](https://github.com/google/material-design-icons)
- [Android SDK 平台仓库](https://dl.google.com/android/repository/repository2-1.xml)
- [D8/R8 官方 Maven 仓库](https://dl.google.com/dl/android/maven2/com/android/tools/r8/maven-metadata.xml)
