# 鲨鱼账本 · SharkLedger

一款本地优先的 Android 记账应用。Kotlin + Jetpack Compose 实现，数据只存在手机里，不联网、不上传。

支持 3 秒记一笔、明细流水、图表洞察与收支日历，代码、视觉与图标均为独立实现。

![明细](docs/shots/01-records.png)

## 功能

**记账**

- 两步式记账：选分类 → 弹键盘，路径短、单手可完成
- 自绘金额键盘，支持 `+` / `−` 连续算式，不必心算
- 支出 / 收入双类型，分类宫格 4 列排布
- 备注、账户、日期可改，默认今天与最近使用账户

**流水与账本**

- 按月查看，按日分组，每天显示当日收支小计
- 点击记录展开操作，可编辑或删除
- 多账本，点一下即切换；明细、图表、预算、搜索都只显示当前账本的数据
- 多账户，账户支持现金 / 储蓄卡 / 信用卡 / 支付宝 / 微信
- 转账：账户之间的资金搬移单独成类型，不计入收支，也不影响净资产
- 账户对账：填实际余额，差额自动记一笔「余额调整」，把账面补齐到实际值
- 分类自定义：名称、图标、类型；可删除（其下记录转为「未分类」）
- 标签：记一笔时可直接勾选或现场新建，流水里以 `#标签` 展示，搜索可按键过滤
- 搜索：关键词、收支类型、分类、标签四种条件可任意叠加，结果带条数与支出合计
- 回收站：删除先软删，可恢复或彻底删除，误删不再丢数据
- 记账模板：把常记的一笔存成模板，记一笔时点一下即带出分类、金额、账户、备注、标签；按最近使用排序，支持一键清理 90 天未使用的

**洞察**

- 折线趋势、环形占比、排行榜，可按「分类 / 标签」两个维度查看
- 周 / 月 / 年 三种粒度，支出与收入可切换
- 收支日历：月历上直接显示每天支出金额，点选查看当日明细
- 年度账单：12 个月收支柱状对比 + 全年分类排行
- 月度账单：本月支出/收入/结余、与上月环比、每日支出柱状、分类排行，点分类可下钻当月明细
- 月度账单卡片：一张 1080 宽的图，含收支、结余、分类排行与日均/最大单笔，存相册并唤起系统分享
- 单笔分享：展开任意一条流水可生成分享卡片，含金额、时间、账户、备注与标签

**预算与自动化**

- 月度总预算 + 分类预算，进度条与超支变色
- 超支后明细页顶部出现提醒条（哪项超了多少、另有几项），可一键跳预算页或当天关闭
- 自动记账：按天 / 周 / 月 / 年生成，支持间隔倍数（每 2 周、每 3 月）与结束日期；启动时连续补齐错过的期数，到期后规则自动停用

**隐私**

- 手势九宫格锁定，应用退到后台即上锁，回到前台需重新解锁
- 可选指纹解锁，失败可改用手势
- 手势只保存 SHA-256 哈希，应用无法还原原始轨迹

**数据进出**

- 自动备份：数据一旦变化，离开应用即静默写一份 JSON 到「下载」，只保留最近 7 份并自动清理旧文件
- 导出本月账单为 `.xlsx`（手写最小 OOXML，Excel / WPS / Numbers 均可打开）
- 全量 JSON 备份与恢复，含账本、分类、账户、流水、预算、标签、自动规则、记账模板（含回收站里的记录）
- 恢复不必走系统文件选择器：设置里直接列出最近 7 份自动备份，点一份即可回滚
- 导出与备份直接写入系统「下载」目录，不依赖厂商定制的文件选择器

| 记一笔 | 图表 | 日历 |
| --- | --- | --- |
| ![记一笔](docs/shots/02-add-record.png) | ![图表](docs/shots/03-chart.png) | ![日历](docs/shots/06-calendar.png) |

| 发现 | 我的 | 年度账单 |
| --- | --- | --- |
| ![发现](docs/shots/04-discover.png) | ![我的](docs/shots/05-me.png) | ![年度账单](docs/shots/07-year-bill.png) |

## 技术栈

| 项 | 选择 |
| --- | --- |
| 语言 / UI | Kotlin 1.9.22 + Jetpack Compose（Material 3） |
| 构建 | Gradle 8.3 + AGP 8.2.2 + Compose Compiler 1.5.8 |
| SDK | minSdk 26 / targetSdk 34 / compileSdk 34 |
| 存储 | SQLite（`SQLiteOpenHelper`）+ 手写 DAO |
| 图表 | Compose Canvas 自绘 |
| 图标 | material-icons-extended（Outlined 系列） |
| 序列化 | `org.json`（备份）、手写 OOXML（Excel） |

依赖刻意压到最少：没有 Room、没有 Hilt、没有 Retrofit、没有第三方图表库。

## 快速开始

需要 **JDK 17** 与 **Android SDK Platform 34**。

```bash
git clone https://github.com/check-403/shark.git
cd shark

# 指向本机 SDK（或用 Android Studio 打开，会自动生成 local.properties）
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` 属于机器相关配置，未纳入版本控制。

## 项目结构

```
app/src/main/java/com/sharkledger/app/
├── SharkApp.kt              Application，持有 Repo 单例
├── MainActivity.kt          NavHost + 底部导航（5 槽，中间为记账 FAB）
├── data/
│   ├── Db.kt                SQLiteOpenHelper、建表与全部查询/写入
│   ├── Models.kt            领域模型（金额统一 Long 分）
│   ├── Defaults.kt          预设分类、账户
│   ├── Xlsx.kt              最小 OOXML 写入器
│   ├── Backup.kt            整库 JSON 导入导出
│   └── Downloads.kt         MediaStore 落盘
└── ui/
    ├── Theme.kt             配色、排版、形状
    ├── Format.kt            金额与日期格式化（java.time）
    ├── Components.kt        共用组件、rememberData 查询助手
    ├── Charts.kt            折线图、环形图、条形排行
    ├── CategoryIcons.kt     icon key → 矢量图标映射
    └── screens/             明细、记一笔、图表、发现、我的、日历、预算、搜索、设置等
```

## 几个实现取舍

**金额一律用 `Long` 存「分」。** 浮点数参与金额运算必然产生精度误差，`0.1 + 0.2 != 0.3` 在记账场景是硬伤。展示层才转成元，格式化集中在 `Format.kt`。

**不用 Room。** 表结构简单、查询可控，用 `SQLiteOpenHelper` 加一层手写 DAO 就够了。省掉 KSP 注解处理之后，构建从分钟级降到 10 秒内，也避免了编译器版本与 Kotlin 版本互相牵制。

**刷新靠版本号而非 LiveData。** `Repo.version: MutableStateFlow<Int>` 在每次写入后自增，UI 侧用 `rememberData(vararg keys)` 在 IO 线程重查。逻辑直白，不存在缓存不一致的中间态。

**图表用 Canvas 自绘。** 折线、环形、条形三种图形需求明确，引入 MPAndroidChart 反而要处理 View 互操作与主题适配。

**导出走 MediaStore。** 系统文件选择器在部分国产 ROM 上首次启动会弹隐私条款、路径也深，写在下载目录里对用户更直接，同时让导出结果可被自动化验证。

## 已知限制

- 尚未实现：桌面小组件、主题皮肤与音效、截图记账、成就徽章
- 标签一笔可打多个，金额会在各标签下分别计入，因此标签合计可能大于总支出
- 家庭共享账本需要服务端，未纳入当前版本
- 超支只做视觉提示，未接通知推送
- 仅简体中文、浅色主题
- 当前为 debug 构建，未配置发布签名

## 数据说明

所有数据存放于应用私有目录的 `sharkledger.db`，不发起任何网络请求。卸载应用会一并删除数据，迁移请先在「设置 → 备份全部数据」导出 JSON。
