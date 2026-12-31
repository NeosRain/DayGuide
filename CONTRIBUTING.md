# 参与牵引日程

小修复可以直接提交 PR。涉及提醒语义、文件格式、权限或本机存储的变更，建议先开 Issue，写一个能说明需求的具体场景。

## 本地验证

Fork 后从 `main` 创建分支，一个 PR 解决一个问题。在仓库根目录运行下面的命令。Windows PowerShell 下将 `./gradlew` 换成 `.\gradlew.bat`。

```sh
python -m pip install -r requirements.txt
python -m unittest discover -s tests
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
python tools/check_apk.py
```

自动检查会对主分支和 PR 运行这些步骤。测试使用虚构日程。涉及通知或界面时，请说明验证过的 Android 版本、操作步骤和结果。只改文档时可以直接说明检查过的命令或链接。

## 改哪里

| 功能 | 入口 | 兼容性要点 |
| --- | --- | --- |
| 周模板和日期边界 | [Plan.java](app/src/main/java/top/newrain/dayguide/Plan.java) | 周一为第一天，兼容连续日期的旧格式，覆盖闰日和跨年 |
| 提醒和本机记录 | [Schedule.java](app/src/main/java/top/newrain/dayguide/Schedule.java)、[Reminders.java](app/src/main/java/top/newrain/dayguide/Reminders.java) | 保留日期和时段组成的存储键，已完成任务跳过，时区变化后重排 |
| 周历与设置 | [MainActivity.java](app/src/main/java/top/newrain/dayguide/MainActivity.java) | 区分当天编辑和每日重复时间，检查大字号和窄屏 |
| 日历导出 | [calendar_export.py](tools/calendar_export.py) | 同一时段只触发一次，导出回读后核对日期、标题和提示 |

## 数据与构建

默认构建只读 `app/src/weekly/assets/plan.json`。周模板用 `times` 和 `week`。每个日期的 `month` 是页面上方的短主题，`tasks` 是三个标题和提示组成的数组。

需要旧式固定日期计划时，将文件放进已忽略的 `private/assets/plan.json`，用 `./gradlew -PlocalPlan=true assembleDebug` 单独构建。将 `week` 换为 `days` 对象，键为连续的 ISO 日期，值与周模板中的单日相同。个人版使用独立包名。公开提交请使用周模板，排除个人日历、安装记录和签名文件。

## 合并与维护

- 维护者查看改动范围、复现步骤和自动检查。提醒变更重点复测延期、完成、撤销及改时间后的下一次触发。
- 调整存储格式时，说明旧数据如何读取或迁移。新旧版本都能读的修改更容易合并和回退。
- PR 通过审查后由维护者合并。发版时核对版本号、公开 APK 资源和签名来源，记录用户能感知的变化。
- 源码按 [MIT](LICENSE) 授权。请注明引入的第三方素材和代码来源。
