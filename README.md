# 一把小葱

一个**离线优先**的 Android 本地记账 App：不用注册，日常记账不需要联网，账本默认只存在手机本地的 SQLite 里。需要转移数据时可以导出/恢复 JSON，也可以按需配置 WebDAV 网盘备份。

界面采用 iOS 风格的 **Liquid Glass**（半透明玻璃卡片 + 悬浮胶囊导航栏），配色取自真实小葱的深绿、翠绿和葱白，并用柔和光晕与渐变做出层次感。

> 自豪的由葱油饼用 AI 开发完成！

## 功能

- **记一笔**：支出 / 收入，选分类、填金额与备注、改日期，一个底部弹窗搞定
- **流水首页**：按天分组（今天 / 昨天 / 月日），每天显示支出与收入小计，支持按分类、备注、金额搜索
- **统计**：按月翻页，看支出 / 收入合计、结余构成、日均支出、以及各分类占比环形图
- **结余**：`当前结余 = 初始存款 + 总收入 − 总支出`，金额可一键隐藏
- **按月预算**：每个月独立保存预算，本月超支时首页给出提醒
- **分类管理**：内置常用分类，也可以自己添加；支持重命名、合并到其他分类和删除
- **本地自动备份**：每天最多自动备份一次，保留最近 7 份；也可以随时手动备份
- **备份恢复**：导出 / 恢复 JSON，内容包含流水、初始存款、逐月预算和自定义分类
- **CSV 导出**：带 UTF-8 BOM，Excel、Numbers 可以直接打开
- **删除撤销**：删除记录后可在提示条上点「撤销」找回
- **WebDAV 网盘备份**：支持坚果云、Nextcloud 等，可测试连接、上传和从云端恢复
- **防误操作**：删除记录、删除分类、恢复备份、云端覆盖都有确认；恢复前先校验文件，选错文件不会动到现有账本
- **细节**：深色模式、葱绿玻璃主题、转屏不丢正在输入的内容、统一错误提示

## 截图

以下截图使用模拟器里的测试账本，不含真实账目。

| 首页 | 设置 |
| --- | --- |
| ![首页](docs/screenshots/home-light.png) | ![设置](docs/screenshots/settings.png) |

| 深色模式 | 统计 |
| --- | --- |
| ![深色模式](docs/screenshots/home-dark.png) | ![统计](docs/screenshots/stats.png) |

## 技术栈

| 项 | 说明 |
| --- | --- |
| 语言 | Kotlin |
| UI | Jetpack Compose + Material 3 + Haze（Liquid Glass 背景模糊） |
| 架构 | 单 Activity + ViewModel + StateFlow，Repository 负责数据访问 |
| 存储 | `SQLiteOpenHelper` 手写 SQL，数据库版本 4（不依赖 Room 或任何第三方库） |
| 构建 | AGP 8.7.3 / Kotlin 2.0.21 / Gradle 9.3 / JDK 17 |
| 系统要求 | minSdk 26（Android 8.0），targetSdk 35 |

核心功能只依赖 AndroidX、Compose 和 Haze。WebDAV 使用系统自带的 `HttpURLConnection`，没有引入第三方网络库；`INTERNET` 权限只用于用户主动配置的 WebDAV 备份，其余功能离线运行。

## 目录结构

```
app/src/main/java/com/simplebook/
├── MainActivity.kt              # 入口，装配 ViewModel
├── data/
│   ├── LedgerDbHelper.kt        # 建表 / 升级（records、categories、budgets、settings）
│   ├── LedgerRepository.kt      # 增删改查、分类合并、备份与 CSV
│   ├── BackupManager.kt         # 应用私有目录自动备份与轮换
│   ├── WebDavClient.kt          # 极简 WebDAV 客户端
│   └── Models.kt                # 数据实体与导入结果
└── ui/
    ├── LedgerViewModel.kt       # UI 状态、错误事件、撤销与云端同步
    ├── MainScreen.kt            # 底部导航 + 各弹窗编排
    ├── model/                   # UI 模型、分类图标与配色
    ├── screens/                 # 首页 / 统计 / 设置 / 记账弹窗
    └── theme/                   # 主题
```

## 构建

用 Android Studio 打开项目直接 Run 即可。命令行构建：

```bash
./gradlew assembleDebug
```

要求本机已有 Android SDK（`local.properties` 中的 `sdk.dir`）与 JDK 17。产物在 `app/build/outputs/apk/debug/app-debug.apk`，用 debug 签名，可直接安装。

## 数据与备份

- 数据库位置：`/data/data/com.xiaocong.app/databases/simple_ledger.db`
- 自动备份位置：`/data/data/com.xiaocong.app/files/backups/`，文件名形如 `ledger-20261018-121319.json`，只保留最近 7 份
- 备份是纯 JSON 文本，结构如下（金额一律以**分**为单位存储，避免浮点误差）：

```json
{
  "version": 2,
  "initialBalanceCents": 10000000,
  "monthlyBudgetCents": 200000,
  "budgets": {
    "2026-10": 200000,
    "2026-11": 250000
  },
  "records": [
    {
      "type": "EXPENSE",
      "amountCents": 1700,
      "category": "餐饮",
      "note": "晚饭",
      "occurredAt": 1789225912705,
      "createdAt": 1789225917724,
      "updatedAt": 1789225917724
    }
  ],
  "categories": [
    { "type": "EXPENSE", "name": "餐饮", "sortOrder": 0, "isSystem": true }
  ]
}
```

- 恢复时会先完整校验（`records` 必须存在、每条记录的类型/金额/日期都要合法、文件不能是空数据），校验通过才写库，所以**选错文件不会清空账本**
- 老版本导出的、没有 `categories` 字段的备份仍然可以恢复（会保留现有分类）；没有 `budgets` 字段的旧备份会把其中的全局预算迁移到当前自然月
- WebDAV 恢复前会自动再保存一份本机自动备份，降低云端文件异常带来的风险
- WebDAV 账号密码保存在应用私有 `SharedPreferences` 中，未额外做硬件级加密，建议只使用网盘的「应用密码」，并优先填写 `https://` 地址
- 注意：`AndroidManifest.xml` 里的 `allowBackup="true"` 意味着账本数据库可能被系统云备份带走，介意的话可以关掉

## 版本记录

### v0.5.1

- 配色再打磨：背景光斑改用径向渐变，修掉浅色 / 深色下都能看到的直角硬边，画面更通透
- 分类与统计换成统一的低饱和色板（玉绿、陶土、芥金、雾蓝），环形图不再和主题打架
- 新应用图标：葱绿渐变底 + 一束小葱，桌面小尺寸下也能认出来
- 设置页新增「自动备份目录」，直接显示 `/data/user/0/com.xiaocong.app/files/backups`
- WebDAV：连接测试改用 `OPTIONS`，绕开 `HttpURLConnection` 不支持 `MKCOL` 的限制；请求结束主动断开连接

### v0.5.0

- 配色重做：以真实小葱为灵感，改为深葱绿、翠绿、葱白与暖米黄体系，加入柔和渐变和绿色光晕，深浅色模式同步适配
- 新增：按月独立预算、删除记录后的「撤销」、分类重命名与合并、CSV 导出
- 新增：每天自动备份到应用私有目录（保留最近 7 份），以及可选的 WebDAV 网盘上传/恢复
- 优化：统一失败提示；恢复备份、删除分类、云端覆盖都有二次确认；分类 id 与记录建立稳定关联
- 修复：WebDAV 网络请求移到后台线程，避免阻塞界面
- 修复：逐月预算现在会随 JSON 备份一起导出和恢复

### v0.4.0

- 界面重做：改成 iOS **Liquid Glass** 风格 —— 柔和渐变背景 + 彩色光晕、半透明玻璃卡片（描边高光 + 柔和投影）、悬浮胶囊导航栏，深浅色都适配
- 包名（applicationId）从 `com.simplebook` 改为 `com.xiaocong.app`；应用名「一把小葱」
- 注意：换包名后系统会当成一个新应用，旧应用的账本不会自动迁移，需要用「导出备份 → 恢复备份」搬一次

### v0.3.1

- 修复：恢复备份会因选错文件而清空全部数据（改为**先校验、后写库**，并返回具体错误）
- 修复：备份文件不包含自定义分类，恢复后分类丢失
- 新增：恢复备份前的二次确认，删除记录 / 删除分类的确认提示
- 修复：日期选择器把 UTC 零点当成本地时间存储，负时区会差一天
- 修复：点日期输入框打不开日期选择器（只读输入框吃掉了点击）
- 修复：转屏丢失正在编辑的记录内容
- 修复：环形图百分比取整造成扇区缺口
- 优化：分类重名拦截、跨年日期显示年份、刷新竞态、`occurred_at` 索引、清理死代码

### v0.3.0

- 首个可用版本：记账、流水、统计、预算、分类管理、备份恢复

## 说明

- 这是个人自用项目，按现状提供，使用前请自行备份数据
- 建议补一个开源协议（例如 MIT）；当前仓库还没有 LICENSE
