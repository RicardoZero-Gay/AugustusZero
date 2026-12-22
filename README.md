# AugustusZero

> **加入 QQ 群**：`1059322731` ｜ 反馈、更新与使用交流

> **声明：只确保一些基础模块能正常使用，比如 KillAura、Backtrack、TimerRangeV2、LagRange、Autoblock、Scaffold、Cheststealer。**

基于 [yxzeroo/openaugustus](https://github.com/yxzeroo/openaugustus) 的修改版。

## 安全清理

### 后门移除

原客户端内置了一套完整的远程控制通道，本版本已全部移除：

- **C2 客户端**：`AugustusServerClient`、`AugustusServerHandler`、`VendorPacketDispatcher`、`VendorSessionTicker`，原本连接 `connect.electriclauncher.de:1338`（mTLS）
- **远程文件系统访问**：`RemoteFileInspector`、`RemoteFileMetadata`，以及 `RemoteFileRequestPacket` / `RemoteFileUploadPacket` / `RemoteDirectoryListingPacket` / `ServerFileWritePacket`，原本可以让服务端枚举磁盘根目录、递归遍历目录、读取并回传任意文件、向客户端任意路径写文件
- **遥测外传**：`VendorTelemetryReporter`（8 个硬编码 Discord webhook，绕过主服务器直连上报）、`ClientTelemetryReportPacket`、`TelemetryLogPacket`、`VendorIntegrityState`
- **硬件指纹**：`AugustusServerHandler` 中的 HWID 采集（处理器信息、主机名、用户名、磁盘卷序列号 + Discord 用户标签）
- **明文 IRC 后门**：`AquaMessengerClient`，直连 `162.212.154.28:12777`，把服务端下发的任意文本注入游戏聊天
- **在线用户注册表 / IRC 好友**：`OnlineUserRegistry`、`OnlineUserEntry`、`ElectricFriend`、`ElectricFriendManager`
- **云端配置**：`OnlineConfigManager`、`OnlineConfigMetadata`
- **自研加密栈**：`vendor/crypto` 下 50 个类（流量混淆用途），本地配置加密已改用 JDK 标准 AES 并迁移到 `config/crypto`
- **Discord RPC**：`DiscordRpcManager`，原本把 Discord 标签上传到控制服务器
- **内置客户端证书**：`certificates/client.p12`、`truststore.jks`（含硬编码口令的私钥），源码中已无引用，目录已删除
- **第三方数据外发**：`api.incolumitas.com` / `ip-api.com` 的服务器 IP 归属查询、`minotar.net` 头像、皮肤上传（会把 access token 发给外部服务）、OptiFine 版本回连、IRC 电台流

### KillAura 转头后门移除

原客户端在 `AntiSamplerGuard` 里预留了一套**可被外部触发的降级机制**：

- 触发方式是客户端发出的聊天消息里包含 `/sampler start`（`AugustusServer.onPacket2`），任何服务端插件或玩家都能触发，并且没有反向开关，会一直持续到退出游戏
- 触发后做两件事：
  1. 把全局随机源 `DefaultRandomGenerator.instance` 替换为 `DeterministicRandomProvider` —— 它的每个方法都返回固定上界，导致整个客户端的随机抖动、随机延迟、随机瞄准偏移全部退化成常数
  2. 让 KillAura 的 Noise3 转头引擎切到一个**写死参数**的 `DynamicAimController`：反应时间固定 2–3、注意力窗口固定 3、超级修正关闭、抖动关闭，转头因此变得机械
- 同一段代码里还有硬编码用户名 `Tom`、`karuz`、`Spec`，这几个 ID 会被无条件降级

本版本的处理：

- `AntiSamplerGuard` 改为兼容桩，`isGuardActive()` 恒返回 `false`、`activateGuard()` 空实现，所有依赖它的降级分支一次性失效
- 删除 `/sampler start` 触发器
- 删除 `AugustusServer` 中基于聊天关键字的“云端检测”上报逻辑（含上述硬编码用户名）
- 删除 `UNoise3RotationEngine` 中写死参数的简化模型路径与硬编码用户名判断

## 更新内容

### 移除了

- 上述全部后门组件、KillAura 转头降级机制、内置证书与第三方数据外发
- IRC 电台模块（`Radio`、`RadioStreamThread`）

### 修复了

- **安卓崩溃**：托盘初始化抛出 `UnsupportedOperationException` 中断客户端初始化；大量 `((Type)null).member` 形式的空引用（XRay、Tracers、CustomZoom、FullBright、MovementRecorder、Scaffold 等）；桌面 GLSL 在 GLES 翻译层上编译失败导致崩溃
- **安卓分辨率**：启动时帧缓冲固定为 854×480，画面缩在左下角；并修复了一个由每帧轮询尺寸引起的窗口无限放大循环
- **贴图错乱**：`GlStateManager.bindTexture` 的缓存与原始 GL 绑定不同步，导致字体绘制后披风、箱子等纹理错位
- **模块失效**：Emojify 订阅了未实现的 Tick 事件导致事件总线每次分发抛 `ClassCastException`，同一事件上的其他模块全部收不到；TargetESP 的延迟渲染队列在 GLES 设备上永不 flush 并卡住一次性标志位
- **配置不保存**：`Augustus.stop()` 从未被调用、`saveAll()` 只写入启动时的快照
- **ClickGUI 输入框**：字符被每帧重复插入，输入 `10` 变成 `1000000…`
- **AutoTool**：目标读取依赖其他模块、静默槽位请求被管线丢弃
- **Emojify**：图片上下颠倒、绘制时机错误导致错位、占用共享 Tessellator 清空其他模块的绘制缓冲
- **TargetESP**：不渲染、CritVisualizer 不显示、污染全局 GL 状态
- **CustomCape**：未订阅 tick，披风不飘动
- **KillAura**：MoveFix 的 Silent 模式未订阅移动输入事件

## 261221 更新

### WeaponModel（武器模型）修复

- **不渲染**：之前构建的 jar 里 `ItemRenderer` 只 hook 了旧的 KnifeRenderModule，`weaponModel.renderFirstPerson` 的调用从未编译进去；现已带上第一人称渲染钩子
- **崩溃**：`NoSuchMethodError ModelBox.getQuadList` —— 为 MCP 的 `ModelBox` 补了 getter
- **贴图/颜色错乱、手部闪动**：引擎之前在 MC 上一轮渲染留下的脏 GL 状态里直接开画；现在武器绘制与手臂绘制前都会重置光照、颜色材质、雾、纹理矩阵、深度函数/写入、alpha test、texenv，并在 pushAttrib 保护内画完自动还原
- 引擎源码化：整个 `xyz/daikirai` 武器模型引擎（16 个类）与 WeaponModel 模块反编译进源码树，不再依赖二进制补丁

### ClientAntiCheat 修复

- 反编译残骸只订阅了 Move/MoveInput/Render 三个事件，且没有任何代码驱动检查引擎；现已补齐 Update/Attack/Packet/LoadWorld 订阅，并按 ChecksForMyself 开关逐项分发 `onTick`/`onClientPacket`/`onServerPacket`/`onMoveInput`/`onClearTarget`/`resetState`
- 顺手修掉 `NoJumpDelayA` 里 `null instanceof S08PacketPlayerPosLook` 的反编译死条件

### 其他

- 版本号与主菜单更新日志统一为 `261221`
- 构建脚本入库：`build_oa.sh`（javac 管线）、`pack_fat.py`（保序打包）、`checklinks.py`（静态链接检查）。构建还需要 `libs/augustus-runtime-deps.jar`、`libs/weaponmodel-geist.jar`（提供 org.joml 二进制）与 dango 的 Kotlin 运行库，游戏资源由 runtime deps 提供

---

**署名**：本修改由 **DeepSeek**（模型）与 **AndroidHarness**（开发代理）协助完成。

---

> **如有 bug 请前往 Issues 反馈，不受理渲染类的。**
