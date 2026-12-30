# Macro Wealth Radar · 100万防守保本全球宏观监测与双端看板

面向中国大陆 **100 万人民币防守保本型理财**（目标年化 **3.5%~5.5%**、最大回撤 **≤ 3%**、高流动性、国内合规全渠道）的一体化系统：

1. **全球宏观与地缘政治监测模型（`engine/`）**：纯 Python 标准库零重依赖，自动抓取美/中/欧/日利率、美债/中债 10Y、中美利差、黄金、VIX 及全球央行与地缘政治 RSS，评估五维宏观风险分、地缘风险分与周期象限，并动态优化 100 万 6 大资产配置与风控预警。
2. **Supabase 云端数据库（`supabase/migrations/`）**：独立 `wealth_*` 四张表，严格启用 RLS（客户端仅通过 publishable key 只读 `SELECT`，服务端通过 `SUPABASE_SERVICE_ROLE_KEY` 写入）。
3. **Android 原生无 Gradle 客户端（`android-app/`）**：适配红米 K70（Android 14/15 HyperOS），原生 Canvas 环形资产图 + 4 大金融终端 Tab + 本地离线缓存。
4. **iOS 原生 SwiftUI 客户端（`ios-app/`）**：适配 iPhone 16 Pro，原生 Swift Charts 环形资产图 + 4 大 Tab + 本地离线缓存，通过 GitHub Actions macOS runner 自动编译未签名 `.ipa`。

## 目录结构

```text
macro-wealth-radar/
├── engine/                       # 全球宏观监测、地缘评分与100万优化引擎
├── supabase/migrations/          # Postgres 建表与 RLS 权限迁移脚本
├── android-app/                  # 无 Gradle 原生 Android 看板（build_apk.sh）
├── ios-app/                      # 原生 SwiftUI 看板（XcodeGen + project.yml）
└── .github/workflows/
    ├── macro-monitor-cron.yml    # 工作日 08:30 / 20:30 (北京时间) 自动监测入库
    ├── build-android.yml         # 云端秒级编译并签名 Android APK
    └── build-ios.yml             # 云端 macOS runner 编译未签名 iOS IPA
```

## 启用定时自动更新到 Supabase

在 GitHub 仓库 `Settings -> Secrets and variables -> Actions` 中添加：

- `SUPABASE_SERVICE_ROLE_KEY`（必填，用于定时任务写入 `wealth_*` 表）
- `GEMINI_API_KEY` 或 `DEEPSEEK_API_KEY`（可选，配置后启用 AI 深度宏观点评；不配置则自动使用量化规则研报引擎）

## 本地运行引擎测试

```bash
python3 engine/run_monitor.py --output latest_report.json
```
