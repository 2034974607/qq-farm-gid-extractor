# GID 提取 1.2.0

面向 QQ Farm 的独立 Android 离线 GID 提取工具。从 Reqable HAR 或完整 Protobuf HEX 中，按消息头的 `friendpb` 命名空间识别目标消息，提取已验证结构的好友 GID、昵称和等级，并保留完整原始报文供检查。

应用使用 Java、`AppCompatActivity` 和 Google Material Components **1.12.0** 的真实 Material 3 控件；不使用 Compose、Gradle 或 WebView。包名仍为 `app.offline.friendhar`，版本号为 `1.2.0`，versionCode 为 `15`。

1.2.0 修复提取页整体滚动与 GID / 报文长列表独立滚动的边缘接续；使用屏幕坐标计算触摸位移，避免外层页面移动时子控件局部坐标反馈引起抖动。解析规则、历史格式和存储实现不变。

1.2.0 已在 GitHub 发布：[APK](https://github.com/2034974607/qq-farm-gid-extractor/releases/download/v1.2.0/FriendHAR-Offline-1.2.0.apk) · [源码包](https://github.com/2034974607/qq-farm-gid-extractor/releases/download/v1.2.0/FriendHAR-Offline-1.2.0-source.zip) · [构建时验收说明](https://github.com/2034974607/qq-farm-gid-extractor/releases/download/v1.2.0/FriendHAR-Offline-1.2.0-acceptance.md) · [SHA-256 校验清单](https://github.com/2034974607/qq-farm-gid-extractor/releases/download/v1.2.0/FriendHAR-Offline-1.2.0-SHA256SUMS.txt) · [版本页](https://github.com/2034974607/qq-farm-gid-extractor/releases/tag/v1.2.0)。1.1.9 已在 GitHub 发布：[下载 APK](https://github.com/2034974607/qq-farm-gid-extractor/releases/download/v1.1.9/FriendHAR-Offline-1.1.9.apk) · [源码包](https://github.com/2034974607/qq-farm-gid-extractor/releases/download/v1.1.9/FriendHAR-Offline-1.1.9-source.zip) · [构建时验收说明](https://github.com/2034974607/qq-farm-gid-extractor/releases/download/v1.1.9/FriendHAR-Offline-1.1.9-acceptance.md) · [SHA-256 校验清单](https://github.com/2034974607/qq-farm-gid-extractor/releases/download/v1.1.9/FriendHAR-Offline-1.1.9-SHA256SUMS.txt) · [完整版本页](https://github.com/2034974607/qq-farm-gid-extractor/releases/tag/v1.1.9)。用户在发布前已实际测试，并确认所反馈的「长按勾选」与「点击查看」两个问题确实修复；此确认不代表完整 Android UI、TalkBack、生命周期或所有设备验收。1.1.7 的批量删除随 1.1.8 发布，1.1.8 的卡片点击 / 长按接线问题由本版修复。

发布沿用用户测试过的原 APK，未重新构建。`v1.1.9` 源码标签与交付源码 ZIP 的 63 个公共文件逐项一致；main 分支 README 在该标签之后补充本次发布状态及实测反馈。源码 ZIP 和[验收说明](<验收说明.md>)中的「未发布」「尚未实测」等内容保持构建时快照，后续状态以本段与 Release 说明为准。Release 验收说明使用英文附件名，文件内容不变，校验清单已使用对应名称。

1.1.6 新增导入后的源文件清理：只有提取到 GID 或可用 code 时才主动提示；展示文件名、GID 数量、code 可用性及本次历史保存状态，用户确认后才删除。结果页保留稍后删除入口；空结果保留输入区，有用结果自动收起。会话内按完整文件内容识别重复导入，支持查看当前结果或已有历史 GID，以及仍然导入。

历史参考：1.1.5 完成三组改进：登录 code 默认使用固定掩码、主动显示及复制确认，增加默认关闭的截屏保护和 60 秒敏感剪贴板清除；支持系统分享 HAR / HEX，导入前确认，多附件选一个；按实际解析阶段给出空结果原因，并将 GID 结果与 code 可用性分开说明。首页输入、凭证和结果汇总可整体滚动，空结果说明也可滚动阅读。1.1.5 当时仅交付本地安装包和源码，未单独发布到 GitHub；其内容随 1.1.6 发布。

历史参考：1.1.4 新增最新 WSS 登录 code 卡片、连接时间排序及离线更新日志；仅含登录 URL、没有 WebSocket 帧或 GID 的 HAR 也能提取 code。最新连接不含可用 code 时仍不回退旧凭证。

1.1.3 将贡献条目的通用图标替换为各自 GitHub 账号的真实圆形头像，随安装包内置，打开时不联网。头像直径按姓名文字行高的 2.5 倍计算，限制在 48–80 dp，配合 16 dp 图文间距；姓名、贡献说明与 GitHub 账号分层排列，文字可自动换行、弹窗可滚动。`2034974607` 打开 <https://github.com/2034974607>；`OpenAI`（保留 `GPT-6.1-Sol · AI 辅助开发` 标注）打开 <https://github.com/openai>。GitHub 仓库已重命名为 <https://github.com/2034974607/qq-farm-gid-extractor>，应用入口同步新地址，仍使用 GitHub 官方 Invertocat 标志。三处固定链接均交给外部浏览器或能够处理该地址的应用打开；无法打开时显示可选择复制的地址。1.1.4 仅在 [Core.java](<src/app/offline/friendhar/Core.java>) 的 HAR 元数据读取中增加 code 与连接时间处理；原好友协议、Protobuf、GID 提取规则保持。[HistoryStore.java](<src/app/offline/friendhar/HistoryStore.java>) 与 1.1.3 逐字节一致。

## 使用

底部导航分为「提取」「历史」「设置」。

1. 在「提取」首页粘贴完整 HEX 或 HAR JSON，点击「开始提取」；也可通过「导入 HAR」打开系统文件选择器，选择已保存在手机本地的文件。大 HAR 建议从文件导入，避免把整份 JSON 放入输入框。
2. 导入 HAR 后，输入区下方以固定掩码隐藏最新 WSS 连接的登录 code，不泄露前后片段或长度。点按卡片后可主动「显示完整」或「重新隐藏」；右侧按钮与弹窗复制均先确认，再复制完整值（不附加 URL、引号、空白或换行）。切到后台、旋转、替换模型或开始其他任务时关闭凭证弹窗，不恢复已显示状态。连接时间完整有效时按 `startedDateTime` 选最新，时间相同取后出现的连接；任何 WSS 连接缺少有效时间时，统一按 HAR 条目顺序取最后一条。缺失或无效 code 会显示不可用，不使用更早的凭证。HEX 没有登录 URL，卡片明确提示不适用。
3. HEX 支持连续数字、空格/换行分隔和 `0x` 前缀。只有完整、已验证的好友响应封包会产生 GID；其他有效 Protobuf 可以查看字段和报文。普通 HTTP/HTTPS 链接会明确提示不联网读取，也不会把链接或任意数字猜成 GID。
4. 查看 GID 结果，逐条独立复制；也可选择逗号或换行分隔，复制全部或前 500 个 GID，或通过系统文件选择器导出 TXT。去重汇总与全部出现记录、按等级排序及来源信息均保留。
5. 原始报文入口保留连接、方向、类型和方法筛选，以及字段树、文本、完整 HEX 的查看、复制和 TXT 导出。批量导出逐条保留原顺序和重复报文；大内容可以分页查看，分页不缩短导出内容。连接数、扫描数、目标消息数等详细统计仍可查看。
6. 成功提取非空 GID 后，「历史」保存该次去重 GID，普通短按卡片文字或空白查看详情，右侧复制按钮短按复制全部 GID。长按卡片任意区域（含复制按钮）进入勾选模式，并自动选中该条；再点按卡片或复选框切换选择，也可全选，确认后一次删除。长按勾选框不产生额外切换，关闭按钮退出勾选。历史不会恢复原始报文或昵称。设置中的「清理历史记录」须确认后执行；释放当前解析结果与清理历史是两个独立操作。
7. 「设置」提供跟随系统、浅色和深色主题。动态取色开关只在 `DynamicColors` 判断设备支持时显示；不支持的设备继续使用应用主题。
8. 「设置 → 贡献人员」中，每个条目显示对应账号的本地圆形头像，头像与文字整行均可点击：`2034974607` 打开个人 GitHub 主页；`OpenAI` 打开官方 GitHub 主页，并保留 `GPT-6.1-Sol · AI 辅助开发` 标注。「设置 → GitHub 仓库」使用 GitHub 标志，在外部应用打开固定仓库地址。链接不包含 HAR、HEX、GID 或历史记录，外部浏览器的联网行为由浏览器处理。
9. 「设置 → 更新日志」可离线查看当前与历史版本的主要改动，弹窗可滚动并选择复制文字。应用版本记录不代表对应版本已在 GitHub 发布。
10. 在文件管理器等应用中分享 HAR / JSON / HEX 文本到「GID 提取」。确认页只显示类型与数量，不展示原文；点「开始提取」后替换当前结果，导入失败或取消时保留原模型。一次最多接收 16 个附件并去重，多个文件按分享顺序编号，选一个导入；本版不合并多份 HAR。附件优先于附带的说明文字，只接受系统可读取的 `content://` URI，不保留长期授权，不读取 HTTP / file 链接。注册 `application/json`、`application/har+json`、`application/x-har`、`application/octet-stream`、`text/json`、`text/plain` 的 SEND / SEND_MULTIPLE。
11. 「设置 → 数据与隐私」可启用默认关闭的「阻止截屏」和「自动清除敏感剪贴板」。截屏保护在本应用 Activity 和各弹窗首帧前设置 `FLAG_SECURE`，实际截屏及最近任务保护由 Android 执行。剪贴板清除在复制 code 后 60 秒尽力执行，随机标签与内容 SHA-256 指纹均匹配才清除，不清除普通替代内容；定时回调仅保留标签和指纹。应用关闭、进程终止、系统后台剪贴板限制均可能影响执行，不能保证清除。关闭该设置会取消尚未执行的清除。


12. 从文件提取到 GID 或可用 code 后，输入区自动收起，可点「输入新内容」展开；两者都为空时输入区保持展开，不主动建议删除。结果页常驻本次 GID 历史状态；保存失败、已清理或暂不可核对时明确说明，不能将当前 code / 报文误认为已写入历史。
13. 导入结果的源文件提示会显示安全文件名、去重 GID 数量、code 可用性、保存结果及保留范围。GID 历史保存完成或失败后才可确认删除；选择「保留」、返回或取消不会删除，仍可从本次结果页点「删除本次源文件…」重新确认。code、昵称、等级和报文不会因删除源文件而进入历史，必要内容请先复制或导出。没有文件来源的粘贴输入不提供删除入口。
14. 系统选择器只向用户选择的文档请求临时读写授权，不请求存储权限、不保留长期授权。仅已命名、支持 DocumentsContract 删除且拥有写入授权的文档可删；分享通常只有读权限，不能删时明确提示到文件管理器清理。删除前重新核对显示名、授权与内容指纹；发现变化即保留。文件提供方返回 false 或异常时显示「未确认删除结果」，需要到文件管理器核对，不自动重试。确认后的提供方操作不接受伪取消，退出应用也不撤销已发出的删除。
15. 同一次使用中重复选择内容完全一致的文件，会提示「这份文件刚处理过」；可以查看相同内容的当前结果，或之前保存的历史 GID，也可选择「仍然导入」。只缓存 SHA-256 指纹与已有历史 ID，不按文件名判断、不缓存多套报文或 code。不同名字但相同字节视为重复，同名新内容正常导入。指纹、文件名与 URI 不写入历史或系统恢复状态；旋转保留内存状态，结束会话后重新开始记录。

## 界面实现

界面使用 Material 3 的 Surface / Surface Container 颜色角色、16 dp 圆角卡片、Material 文本输入框、Filled 按钮、底部导航和 Snackbar。常规图标来自 Google 官方 **Material Symbols Rounded**；GitHub 仓库链接使用 [GitHub 官方 Invertocat 标志](https://brand.github.com/foundations/logo)，保持原始轮廓与比例，浅色模式显示黑色、深色模式显示白色。这些图标以本地 Android 矢量资源打包；GitHub 标志的来源与校验值见 [GitHub-Mark.txt](<licenses/GitHub-Mark.txt>)。贡献人员头像以原始 JPG / PNG 文件内置，使用 Material `ShapeableImageView` 圆形裁剪与细描边，不做主题染色；头像来源、获取日期与 SHA-256 见 [Contributor-Avatars.txt](<licenses/Contributor-Avatars.txt>)。页面切换采用轻量动画，处理系统栏和键盘 Insets，返回行为接入 `OnBackPressedDispatcher`。

外观和可选保护偏好单独保存在名为 `appearance` 的 SharedPreferences 文件中，不与 GID 历史混存。动态取色属于设备能力相关功能，是否显示开关与实际效果仍需在目标设备验证。首页输入、code 卡片和结果汇总放在最高 320 dp / 可用高度 55% 的滚动区，给结果列表留出空间；放大字体时可滚动访问内容，空结果说明也可滚动。屏幕阅读器默认只读隐藏状态，主动显示完整 code 后可读内容；零结果不再播报为“成功提取 0 个”。

## 离线与数据

- APK 不声明任何权限，包括 INTERNET、存储读取或存储写入权限。文件输入、TXT 输出由用户通过系统文档选择器明确授权；粘贴的 HAR JSON 和 HEX 在本机解析。
- 不带服务器、广告、统计 SDK、网页资源或云端解析。Material、AndroidX 及所需图标随安装包提供，安装后不下载解析器、界面库、字体或贡献头像；头像仅随新版安装包更新。
- 原始 HAR 不作为应用资源打包，也不包含在源码压缩包中。输入框中的普通链接不会触发下载或联网读取；仅用户点击设置页的固定 GitHub 仓库或贡献人员链接时调用外部应用打开，不附带解析数据。
- **原始报文及完整解析结果仍只保存在应用进程内存中**，横竖屏切换保留，进程结束后需重新导入；原有保留机制未改。释放当前结果不删除历史，清理历史不影响当前结果、系统剪贴板或已导出文件。
- WSS 登录 code 仅在当前解析模型中提供，清空结果、新模型替换或进程结束后不恢复；不写入 GID 历史、日志或系统恢复状态，不自动附加到报文 / GID 导出。HAR 输入草稿和待确认分享也可能含凭据，仅保留在内存 Store 中供旋转使用，不写入系统恢复状态；系统回收后需重新分享或导入。code 是登录凭证，请勿分享。复制前确认并设置敏感剪贴板标记；默认不自动清除，启用可选设置后仅在标签与内容指纹仍匹配时于 60 秒后尽力清除。
- **本地历史持久化保存去重 GID**，并附稳定记录 ID、提取时间和 `HAR` / `HEX` 来源标签；不保存昵称、等级、原始 HAR、原始报文、HEX 内容、URL 或凭据。
- 历史最多保留 **20 次**、已提交文件最多 **8 MiB**；每次最多 **200000 个**合法 GID。达到数量或字节限额时按最旧的完整记录淘汰，不悄悄截断最新结果。原子提交期间会短暂产生额外临时文件；进程被强制终止可能遗留未提交临时文件，它们不会被读取为历史。
- 历史使用有大小与数量界限的紧凑存储、校验和及原子替换。损坏、截断或超限文件会保留并报告；新增、删除、清空都不会把损坏历史静默覆盖为空。历史故障不妨碍当前结果继续复制或导出。
- 应用不会上传数据。剪贴板及用户主动保存的 TXT 会包含所选数据，请自行保管。超过系统剪贴板安全大小时明确提示保存完整 TXT，不会悄悄截断。
- 如需验证飞行模式，请先将 HAR 放入本地存储；系统选择器中第三方网盘的下载行为不由本应用控制。

## 识别规则与准确性

- 扫描 `log.entries` 中 `request.url` 使用 WSS 的连接；解析 `_webSocketMessages` 的 `payload.type=3` 和 Base64 `payload.buffer`。仅提取最新 WSS 的 `code` 与有限的连接时间；不保留完整 URL 或其他查询参数。code 按 UTF-8 严格百分号解码一次，保留字面量 `+`；空、重复、非法编码或超过 8192 字符的 code 不可用，不影响原 GID 解析。
- 外层字段 1 为包头，头字段 1/2/3/4 分别用于服务/方法/消息类型/序列。按服务名称的完整点分段 `friendpb` 识别，不使用固定字节偏移或字符串包含。
- 好友提取限已验证的响应方法 `SyncAll` / `GetGameFriends`，响应体字段 2 内重复字段 1 的记录；记录字段 1（GID）、3（UTF-8 昵称）、6（等级）必须完整符合类型。GID 范围遵循样例规则 **10000..4000000000**；超出范围保留报文并提示，不猜测新映射。GID 不等同于已确认的 QQ 号。
- 使用 BigInteger 保留 uint64 精度。未知字段只显示编号与 wire 类型；字段树中自动探测出的嵌套结构明确标为未确认推断。二进制或字符串预览可能缩略，完整 HEX 及完整 HEX 导出不缩略。
- 好友汇总按 GID 去重，以导入顺序中最后一次有效记录为准，再按等级降序；「全部记录」及原始报文不去重。历史保存该次去重 GID，不保存用于排序的等级或其他好友属性。
- 无权威 `.proto` 文件；将来协议变化可能需要更新已验证规则，不能保证自动恢复未知业务含义。

## 边界

Android 8.0（API 26）及以上，Java 编译桩与 targetSdk 为 API 35，不含特定 CPU 原生运行库。单帧最大 16 MiB，保留目标消息总字节最大 64 MiB，HAR 条目、扫描帧和好友记录均有安全数量限制；超过限制给出拆分文件提示。

无效帧尽量独立跳过。1.1.5 以独立、完整计数区分无 WSS、无 WebSocket 消息、二进制负载不可用、Protobuf 结构错误、无好友服务、无支持响应、好友消息或记录校验失败，以及支持响应中无记录；不使用最多 64 条提示反推总数。空响应不证明账号没有好友。持久显示的诊断属于当前模型，新导入失败或取消不会把旧结果的诊断换成新尝试的结论。JSON 语法、缺少 `log`、缺少 `entries` 与结构类型错误分别提示，原始异常或提供方文本不显示。

文件选择和分享均严格按 UTF-8 读取，接受文件起始的一个 BOM，空白后或重复 BOM 拒绝；损坏字节不替换成另一份 code。分享 HAR 采用流式读取，不整体加载 HTTP 响应正文；共享 HEX 文件及分享纯文本上限为 **2097152 个字符**（文件起始 BOM 不计），大 HAR 请分享文件。直接粘贴 HAR JSON 需要先在输入框持有文本，大文件请使用系统文件导入。


源文件清理的 Android 边界：内容核对和 `DocumentsContract.deleteDocument` 是两个独立操作，SAF 不提供按内容指纹条件原子删除的接口，不能保证阻止核对后才发生的外部改写。应用只对系统授予的本次 URI 执行一次已确认删除，不扫描下载目录，不寻找或猜测原始文件路径；是否删除由提供方契约决定。历史清理排队期间阻止源删除确认；确认时核对文件及历史状态快照，worker 在执行前还核对已确认的历史记录 ID，状态改变时要求重新确认。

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

成功构建后的目标输出为 `dist/FriendHAR-Offline-1.2.0.apk`。升级需保持包名与原本地签名，构建脚本会复用 `.build/local-signing.p12` 及 `.build/local-signing.pass`；密钥不存在时会新建本地签名。请保管已有密钥和密码，新目录生成的新签名不能直接覆盖安装旧签名应用。源码包不包含这些私钥或密码。

APK 和验收说明核实完成后，可用 [package_release.py](<tools/package_release.py>) 生成交付包：

```bash
python3 tools/package_release.py
```

目标源码归档为 `dist/FriendHAR-Offline-1.2.0-source.zip`，另附验收说明和版本专属 `FriendHAR-Offline-1.2.0-SHA256SUMS.txt`。归档包含公共源码、资源、构建脚本、公共依赖 lock / 校验信息、图标来源和上游 LICENSE / NOTICE；排除 `.tools/`、`.build/`、缓存二进制、签名密钥、密码和原始 HAR。源码归档不内嵌 APK。尚无最终安装包时，可用 `python3 tools/package_release.py --source-only` 生成仅供源码审计的 preview，该预览不作为正式交付物。

## 验证状态与验收边界

1.2.0 新增 [test_extraction_layout.py](<tests/test_extraction_layout.py>) 的嵌套滚动接线回归，检查外层页面、内层列表及屏幕坐标手势；34 项 Python 测试在两个工作区通过。实机检查确认 GID 列表实际移动，内层到边后继续滑动能带动外层；这不代表所有设备或页面均已验收。

1.2.0 最终 APK 为 5,084,711 字节，versionCode 15，SHA-256：`d30ab6f0cfd730dde9c7fa0fa8501fb37e868da5f721284f226a79bf69ad301f`。完整构建通过 817 条核心断言、34 条策略断言、33 条指纹断言、36 条导入状态断言及 941 条历史存储断言；签名 v2 / v3、zipalign、零权限与 ZIP 完整性检查通过。

1.1.9 本轮完整构建使用纯合成数据通过 **817 条核心断言、34 条分享 / 显示 / 剪贴板策略断言、33 条文件指纹断言、36 条导入 / 保存 / 清理状态断言、767 条历史存储断言、22 项资源映射测试**；历史并发断言数随调度变化。JVM 测试在禁止 `SocketPermission` 的 JDK 17 环境执行，未使用真实 HAR、GID 或凭据。最终 APK 已核对原签名、1.1.9 / code 11、零权限、对齐和 ZIP 完整性。交付后，用户已实测确认历史卡片长按勾选与普通点击查看修复；其余设备 UI 行为未作全面验收。

1.1.4 在构建交付之后，曾在 OPPO PHY120 / Android 17 完成主要合成交互验收，覆盖连接排序、code 编码与复制、HEX、文件选择、深色主题及更新日志。原 1.1.4 构建验收说明中的“未实测”是当时快照；其后续通过结果不能代替 1.1.9 的设备验收。

1.1.0 发布时，原始样例的核心 JVM 测试已通过 **345 条断言**：2 条 WSS 连接、268 条扫描消息、14 条目标消息（7 请求 / 7 响应）、41 次好友记录、10 个不同 GID；目标完整字节共 11138。原始字节到 HEX 再还原保持一致。该测试在 JDK 17 禁止所有 SocketPermission 的环境中执行，仅输出数量和结论，不输出真实 GID、昵称或凭据。

[HistoryStoreTest.java](<tests/HistoryStoreTest.java>) 的独立 main 测试及禁止 SocketPermission 的测试均已通过，覆盖往返、重载、删除、清空、损坏文件保留、输入与磁盘限额、完整最大结果、路径防护、提交失败和并发读取。并发相关断言数随执行调度变化，不作为固定验收数。

历史参考：**1.1.0 APK 已完整构建成功**，大小为 5,035,151 字节（约 4.8 MiB），签名 v2 / v3 与 zipalign 校验通过，从最终 APK 核对包名、versionCode 2 / versionName 1.1.0 和零权限；签名证书与 1.0.0 一致。SHA-256 为 `e7df6237754d715392dbb488d1ae6336de75073e4475b2d4ef4f3819b91ae1a2`。

资源重建的 22 项 Python 测试通过。完整依赖字节码的资源引用审计覆盖 58 个 JAR、5729 个类和 2384 个运行时 R 字段，校验 146 组最终 styleable 数组与索引；仅忽略 26 个无引用的过期传递资源字段。Material 和 AndroidX 的 R 类采用同一次 AAPT2 最终链接的资源值与 styleable 索引，避免旧 AAR 临时资源顺序错配。相关实现位于 [resource_symbols.py](<tools/resource_symbols.py>)，测试位于 [test_resource_symbols.py](<tests/test_resource_symbols.py>)。

编译仍有依赖注解 `RestrictTo.Scope` 解析警告、兼容 API 弃用提示和 JDK 17 测试 SecurityManager 弃用提示；它们未阻止本轮编译和回归。**用户已确认本次反馈的两项历史交互修复，其余设备验收仍未完成**。系统分享的冷 / 热启动、URI 授权、实际 60 秒剪贴板行为、截屏 / 最近任务保护、大字号、横屏与系统回收恢复仍待设备测试。凭证弹窗不恢复已显示状态；待确认分享通过内存保留旋转，进程回收后提示重新分享。只有不超过 32768 字符、仅含 HEX 字符、`x` / `X` 与 ASCII 空白的草稿会写入恢复状态；允许未输入完的 HEX，HAR、URL、其他文本和 code 不写入。完整边界与操作步骤见[验收说明](<验收说明.md>)。

## 后续计划

当前优先完善实际导入与清理体验，原多 HAR 合并、搜索筛选、备份恢复及自动发布草案暂不作为确定路线。多附件分享继续只选一个文件；后续功能与 GitHub 发布按实际需求另行安排。

## 构建所依据的官方资料

- [Android 系统文档选择器](https://developer.android.com/training/data-storage/shared/documents-files)
- [Android 边到边布局处理](https://developer.android.com/develop/ui/views/layout/edge-to-edge)
- [Google Material Components for Android](https://github.com/material-components/material-components-android)
- [Google Material Symbols 官方图标仓库](https://github.com/google/material-design-icons)
- [Android SDK 平台仓库](https://dl.google.com/android/repository/repository2-1.xml)
- [D8/R8 官方 Maven 仓库](https://dl.google.com/dl/android/maven2/com/android/tools/r8/maven-metadata.xml)
