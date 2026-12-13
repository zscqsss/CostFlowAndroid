# 简单记账 · CostFlow Android

早些年我没做过什么资金管理。某次年终总结时翻了翻流水，才突然发现一年的花销比想象中要多得多；更让人无奈的是，不少支出已经完全想不起来当时用作了什么。钱花出去了，连个去向都没留下。

当即痛下决心，要给自己养成记账的好习惯。可翻遍商店里各类记账应用，始终没找到一款合适的：要么收费、要么广告缠身，自己真正想要的一些功能也总覆盖不到。既然如此，索性自己设计、自己写一款，本来只是打算自己用。

最初写的是 iOS 版 CostFlow，但 iOS 想把自己写的应用装到手机上，得发布到 App Store，还要每年缴纳开发者费用。于是做了二次移植，落到 Android —— 侧载一个 APK 就能用，没有上架门槛，也没有年费。

现在把它开源出来。如果你也有同样的困扰，可以直接下载试用；遇到使用上的 bug，或者有想要的功能建议，欢迎通过 [GitHub Issues](https://github.com/zscqsss/CostFlowAndroid/issues) 提出，我看到后会进行修改更新。

## 关于本项目

一个**纯本地、无网络、无账号**的安卓记账 App，由 iOS 版 CostFlow 的规格 1:1 移植而来。**暂时不上架应用商店、暂时不做商业化**，通过 Releases 侧载安装 APK 使用。

数据只存在手机本机，不上传任何服务器，也不包含任何分析、统计或广告 SDK。

## 下载与安装

前往 [Releases](https://github.com/zscqsss/CostFlowAndroid/releases) 下载最新版 APK，在手机上直接安装即可（需允许「未知来源」）。部分 MIUI 机型会拦截 adb 安装，可把 APK 放到 `Download` 目录后用系统文件管理器本地安装。

- minSdk 26（Android 8.0）/ targetSdk 35
- 当前版本 1.2.0（versionCode 3）

## 功能

| 模块 | 内容 |
| --- | --- |
| 首页 | 账单流水、今日/昨日/指定日期汇总、收支结余、按日分组 |
| 图表 | 分类占比（按一级分类聚合）、收支趋势，Canvas 自绘 |
| 账户 | 账户余额、净资产、账户管理、预算管理入口 |
| 设置 | 分类管理（二级分类树）、账户管理、预算管理（年度/月度/分类、复制上月）、导出备份、从备份恢复 |

**交互约定**：分类/账户/人员列表统一为**长按整行拖拽排序**（震动反馈、跟手位移、松手持久化）+ **左滑出彩色按钮**（编辑 / 删除）；「记一笔」入口在首页右下角；日期选择用 iOS 式**日 → 月 → 年层级选择器**（点标题上卷、点网格下钻），默认禁止选择未来，时间选择仍用系统弹窗；视觉与交互向 MIUI 靠拢（浅色底、白色大圆角卡片、轻阴影、胶囊分段控件、缩放按压反馈）。

### 借款还款

与日常记账**完全隔离**的独立模块，入口在账户页顶部「借款还款」卡片。

- 独立 `persons` + `loan_records` 两张表，**绝不写入 `transactions`**，因此首页收支、图表、预算、净资产、账户余额均不受影响
- 四种流水：借出 / 收回 / 借入 / 偿还；按人聚合，不做逐笔配对与结清状态机
- 净额 =（借出 − 收回）−（借入 − 偿还），正数为对方欠我，负数为我欠对方
- 发生时间禁止未来；约定还款日可选未来、可清空

## 数据与备份

**数据存放位置**：`/data/data/com.example.costflow/databases/costflow.db`（Room / SQLite），金额一律以 `Long` 存「分」。首次启动只预置分类、账户、色板与图标，**不含任何账单或往来记录**；数据库升级使用显式 `Migration`，不会清库。

**导出备份**：设置页「导出备份」生成单个 `CostFlow备份.xlsx`，含两个 sheet：

- `账单`：`日期,类型,金额,分类,账户,收付款人,备注`
- `借还往来`：`日期,借款人,类型,金额,备注,约定还款日`

`util/XlsxCodec.kt` 零依赖手写 OOXML（`ZipOutputStream` + `XmlPullParser`），读端宽松兼容 `inlineStr` / `sharedStrings` / 数值单元格。

**从备份恢复**：按文件魔数自动识别 xlsx（同时导入两个 sheet）与 iOS 原版 CSV（仅导入账单），一律**追加导入、不覆盖**已有数据；借款人按姓名匹配，不存在则自动新建。换机、刷机或卸载前建议先导出一份。

> APK 与仓库源码中不含任何个人账单或借还数据，数据始终只存在于你自己手机的应用私有目录。

## 技术栈

- Kotlin + Jetpack Compose（Material 3）+ Coroutines / Flow
- Room（SQLite），四层结构：UI → ViewModel → Repository → 本地数据层
- 零第三方图表 / 网络 / DI / 统计库；Repository 保持可替换，便于日后接入云同步
- 系统 SAF（`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`）做导入导出，无需存储权限

## 本地构建

用 Android Studio 打开本仓库目录，或命令行执行：

```bash
./gradlew assembleDebug
```

产物位于 `app/build/outputs/apk/debug/`。需要 JDK 17 与 Android SDK 35。

> `gradle/wrapper/gradle-wrapper.properties` 的发行版地址指向腾讯镜像（国内下载快）；境外网络可按需换回 `services.gradle.org` 官方地址。

## 目录结构

```
app/src/main/java/com/example/costflow/
├── MainActivity.kt                 # 入口，种子数据就绪后渲染
├── data/
│   ├── CostFlowRepository.kt        # 聚合查询、导出/导入、借还统计
│   └── local/                      # Entities / Daos / CostFlowDatabase / SeedData
├── ui/
│   ├── CostFlowRoot.kt              # 4 Tab 脚手架
│   ├── home/ charts/ accounts/     # 首页、图表、账户
│   ├── transaction/                # 记一笔、分类选择
│   ├── loan/                       # 借款还款
│   ├── settings/                   # 设置与三个管理子页
│   ├── components/                 # Design tokens、拖拽排序、左滑、日期选择器
│   └── theme/
└── util/                           # Format / CsvCodec / XlsxCodec / IconMapping
```
