# InstaBox Android

一个使用 [InstaBox API](https://instabox.sh/docs) 的 Android 客户端：登录后管理云机器。非官方客户端，仅用于演示 API 接入。

## 功能

- API Key 登录，验证 `GET /v1/me`
- 机器列表、状态、规格、模板与存储信息
- 机器详情页：`GET /v1/machines/{id}` 实时刷新
- 创建机器：从 `GET /v1/templates` 加载可用模板，并按 `allowedSpecs` 选择规格
- 启动、暂停、恢复、停止、删除
- 运行命令：`POST /v1/machines/{id}/exec`，显示 stdout、stderr、退出码、超时与截断状态
- 公网端口：列出、发布公开/私密端口、显示一次性 `tokenUrl`、取消发布
- 桌面：状态、安装、启动、接管/交还，生成 1 小时有效的观看链接
- SSH：生成一次性登录命令与 host key 指纹
- 快照：列表、保存、删除、从快照创建机器、原地恢复快照
- 自动轮询 operation，直到 `succeeded` 或 `failed`
- 删除请求自动携带 `X-Confirm-Delete`
- 需要幂等的写操作携带 `Idempotency-Key`
- Agents Anywhere 直连：原生 Jetpack Compose 客户端，复用 AAP 会话协议与 Noise_IK 端到端加密，直接连接 Instabox 机器内运行的 Agents Anywhere Connector 发布端口；不走 Agents Anywhere Cloud，一次性配对后支持会话列表、原生对话时间线、工具执行记录、审批/表单交互、打断与消息发送

## 构建（只在 GitHub Actions）

本项目**不在本地构建**。把仓库推送到 GitHub 后：

1. 打开仓库的 **Actions** 页面。
2. 选择 **Android CI**，可手动运行 `workflow_dispatch`，或直接 push 触发。
3. 构建完成后，在该次运行的 **Artifacts** 中下载 `instabox-debug-apk` 或 `instabox-release-apk`。两个 APK 均使用仓库自带的演示密钥（`app/instabox-demo.jks`）签名，可直接安装且跨构建可覆盖升级；正式分发前请替换为自有 release keystore。

工作流位于 [`.github/workflows/android.yml`](.github/workflows/android.yml)，使用 JDK 17、Gradle 8.9、AGP 8.7.3，执行：

```bash
gradle testDebugUnitTest assembleDebug assembleRelease
```

CI 会先跑模型解析、operation 状态、API 配置、重试状态码分类与 Agents Anywhere 时间线归约单元测试，再产出 `app-debug.apk`；
`assembleRelease` 会验证 R8 压缩（`isMinifyEnabled` / `isShrinkResources`）并产出已签名的 `app-release.apk`。

## 使用

1. 在 [InstaBox Dashboard](https://dashboard.instabox.sh/dashboard/api-keys) 创建 API Key。
2. Key 需要 `machines:read`、`machines:write`、`machines:delete`；快照功能还需要
   `images:read`、`images:write`、`images:delete`。
3. 打开 App，粘贴 Key，点击“连接”。
4. 使用右下角“新建机器”创建，点击机器卡片进入详情页执行命令、端口、桌面、SSH 与快照操作。

免费计划可创建的模板为 `agent-browser`、`android`、`omarchy`、`ci`。新机器默认 4 vCPU / 8 GiB，创建后自动启动。

> 私密端口的 `tokenUrl` 和 SSH token 只在创建响应中返回一次，界面会提示立即复制。

### 直连机器上的 Agents

在 Instabox 机器内启动 Connector 并发布直连端口：

```bash
npm install -g anywhere-cli@beta
anywhere-cli serve
anywhere-cli lan enable --port 17420
instabox-port publish 17420 --name 'Agents Anywhere'
anywhere-cli lan qr --ttl 1800
```

在 App 的 Agents Anywhere 页面点击「一键直连 Instabox 机器」：App 使用已登录的 Instabox API Key 自动选择机器、启动机器（如已暂停/停止）、发布 `17420` 端口、在机器内启动 Connector 并生成一次性配对链接，随后自动完成配对和端到端连接。多台机器同时运行时会让用户选择一次。

也可以手动填入发布端口地址（`https://17420-…`）和 `lan qr` 输出的 `aa-lan://v1?...` 配对链接。配对链接一次性有效；已配对设备再次连接只需地址。

## 说明

- API Base URL：`https://api.instabox.sh`，仅允许 HTTPS。
- API Key 使用 Android Keystore 中的 AES-GCM 密钥加密后保存在应用私有的 `SharedPreferences` 中。
- Agents Anywhere 直连实现基于官方 `android-v3` 的 LAN 协议（`/lan/hello`、`/lan/pair/*`、`/lan/tunnel/open`、`/mesh`）与 AAP 会话协议，不加载远程网页，也不连接 Agents Anywhere Cloud；配对记录与 X25519 身份密钥由 Android Keystore 加密保存，配对强制 Noise_IK 端到端加密。
- 内置的 Agents Anywhere core 与 MeshCall JVM SDK 源码的许可证与声明见 `licenses/`（Apache-2.0 / MIT）。
- 项目没有 Gradle Wrapper，CI 通过 `gradle/actions/setup-gradle` 安装指定版本；这样可以保持“本地不构建”的约束。
- Gradle 启用并行构建、构建缓存与配置缓存（见 `gradle.properties`）。
