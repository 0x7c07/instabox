# InstaBox Android

一个使用 [InstaBox API](https://instabox.sh/docs) 的 Android 客户端：登录后管理云机器。非官方客户端，仅用于演示 API 接入。

## 功能

- API Key 登录，验证 `GET /v1/me`
- 机器列表与状态显示
- 创建机器（`agent-browser` / `android` / `omarchy` / `ci` 模板）
- 启动、暂停、恢复、停止、删除
- 自动轮询 operation，直到 `succeeded` 或 `failed`
- 删除请求自动携带 `X-Confirm-Delete`
- 所有写操作携带 `Idempotency-Key`

## 构建（只在 GitHub Actions）

本项目**不在本地构建**。把仓库推送到 GitHub 后：

1. 打开仓库的 **Actions** 页面。
2. 选择 **Android CI**，可手动运行 `workflow_dispatch`，或直接 push 触发。
3. 构建完成后，在该次运行的 **Artifacts** 中下载 `instabox-debug-apk`。

工作流位于 [`.github/workflows/android.yml`](.github/workflows/android.yml)，使用 JDK 17、Gradle 8.9、AGP 8.7.3，执行：

```bash
gradle testDebugUnitTest assembleDebug
```

CI 会先跑模型解析与 operation 状态单元测试，再产出 `app-debug.apk`。

## 使用

1. 在 [InstaBox Dashboard](https://dashboard.instabox.sh/dashboard/api-keys) 创建 API Key。
2. Key 至少需要 `machines:read`、`machines:write`、`machines:delete` 权限。
3. 打开 App，粘贴 Key，点击“连接”。
4. 使用右下角“新建机器”创建，或在机器卡片上执行生命周期操作。

免费计划可创建的模板为 `agent-browser`、`android`、`omarchy`、`ci`。新机器默认 4 vCPU / 8 GiB，创建后自动启动。

## 说明

- API Base URL：`https://api.instabox.sh`，仅允许 HTTPS。
- API Key 保存在应用私有的 `SharedPreferences` 中；生产环境建议改为 Android Keystore / EncryptedSharedPreferences。
- 项目没有 Gradle Wrapper，CI 通过 `gradle/actions/setup-gradle` 安装指定版本；这样可以保持“本地不构建”的约束。
