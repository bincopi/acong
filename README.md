# 一把小葱

一个**完全离线**的 Android 本地记账 App：单机运行、不用注册、不联网，账本只存在手机本地的 SQLite 里，需要转移数据时导出/恢复一个 JSON 文件即可。界面是 iOS 风格的 **Liquid Glass**（半透明玻璃卡片 + 悬浮胶囊导航栏）。

> 自豪的由葱油饼用 AI 开发完成！

## 功能

- **记一笔**：支出 / 收入，选分类、填金额与备注、改日期，一个底部弹窗搞定
- **流水首页**：按天分组（今天 / 昨天 / 月日），每天显示支出与收入小计，支持按分类、备注、金额搜索
- **统计**：按月翻页，看支出 / 收入合计、结余构成、日均支出、以及各分类占比环形图
- **结余**：`当前结余 = 初始存款 + 总收入 − 总支出`，金额可一键隐藏
- **月度预算**：设置预算，本月超支时首页给出提醒
- **分类管理**：内置常用分类，也可以自己加（重名会被拦下）
- **备份恢复**：导出 / 恢复 JSON，导出内容包含流水、初始存款、预算和自定义分类
- **防误操作**：删除记录、删除分类、恢复备份都有二次确认；恢复前先校验文件，选错文件不会动到现有账本
- **细节**：深色模式、Android 12+ 动态取色、转屏不丢正在输入的内容

## 截图

仓库里暂未放截图（手机上的实拍会暴露真实账目）。如果要在 README 展示，建议先用测试数据截图，放到 `docs/screenshots/` 后再在这里引用。

## 技术栈

| 项 | 说明 |
| --- | --- |
| 语言 | Kotlin |
| UI | Jetpack Compose + Material 3 + Haze（Liquid Glass 背景模糊） |
| 架构 | 单 Activity + ViewModel + StateFlow，Repository 负责数据访问 |
| 存储 | `SQLiteOpenHelper` 手写 SQL（不依赖 Room 或任何第三方库） |
| 构建 | AGP 8.7.3 / Kotlin 2.0.21 / Gradle 9.3 / JDK 17 |
| 系统要求 | minSdk 26（Android 8.0），targetSdk 35 |

依赖只有 AndroidX、Compose 和 Haze（纯本地绘制，不联网），**没有任何网络库**；`AndroidManifest.xml` 里也没有申请任何权限（连 `INTERNET` 都没有），所以它连偷偷联网的能力都不具备。

## 目录结构

```
app/src/main/java/com/simplebook/
├── MainActivity.kt              # 入口，装配 ViewModel
├── data/
│   ├── LedgerDbHelper.kt        # 建表 / 升级（records、categories、settings）
│   ├── LedgerRepository.kt      # 增删改查、备份导出与校验导入
│   └── Models.kt                # 数据实体与导入结果
└── ui/
    ├── LedgerViewModel.kt       # UI 状态计算（结余、月度统计、分组）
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
- 备份是纯 JSON 文本，结构如下（金额一律以**分**为单位存储，避免浮点误差）：

```json
{
  "version": 1,
  "initialBalanceCents": 10000000,
  "monthlyBudgetCents": 200000,
  "records": [
    {
      "id": 1,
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
- 老版本导出的、没有 `categories` 字段的备份仍然可以恢复（会保留现有分类）
- 注意：`AndroidManifest.xml` 里的 `allowBackup="true"` 意味着账本数据库可能被系统云备份带走，介意的话可以关掉

## 版本记录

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
