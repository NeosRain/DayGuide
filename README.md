# 牵引日程 · DayGuide

[![自动检查](https://github.com/NeosRain/DayGuide/actions/workflows/ci.yml/badge.svg)](https://github.com/NeosRain/DayGuide/actions/workflows/ci.yml) · [MIT](LICENSE) · [参与贡献](CONTRIBUTING.md)

一款离线 Android 日程应用。每天安排早间、傍晚和睡前三个时段。打开周历就能改今天的安排，提醒到点后可以直接点「已完成」或「10 分钟后」。

**Android 13 及以上**　·　中文界面　·　无需账号　·　设备本地保存

## 第一次使用

1. 打开应用，允许系统通知。进入「设置」发送测试提醒，约七秒后检查通知栏。
2. 点顶部日期选择月份，或点星期切换到某一天。点任务文字改这一项，点「恢复默认」回到模板。
3. 在「设置」调整三个每日时段。单独关闭某个提醒后，任务仍会显示。完成的项目可以撤销。

每周有七组不同的提示。比如周一选出本周的一件事，周三回看进度，周日挑出值得继续的部分。日期变化后自动轮换。

### 构建应用

安装 JDK 25、Android SDK Platform 37 和对应的 Build Tools。在 Android Studio 打开仓库根目录，或设置 `ANDROID_HOME` 后执行以下命令。

```sh
git clone https://github.com/NeosRain/DayGuide.git
cd DayGuide
./gradlew assembleDebug
```

Windows PowerShell 下用 `.\gradlew.bat assembleDebug`。调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。首次构建会下载 Gradle 和项目依赖。公开版的 release 构建输出未签名 APK。

### 自定义和导出

- 点一项任务的文字，仅改选中日期。打勾、编辑和提醒时间保存在手机上。
- 想修改整周默认值，可以复制[周模板](app/src/weekly/assets/plan.json)自行调整。七天按周一到周日排序，每天三个任务，每项依次填写标题和提示。
- 想在其他日历使用这组提醒，可用 Python 3.13 或更新版本导出 ICS。导出读取模板文件，手机上的临时修改保留在手机里。

```sh
python -m pip install -r requirements.txt
python tools/calendar_export.py --year 2028
```

文件在 `exports/DayGuide-2028.ics`。使用 `--template 文件路径` 可选择自己的周模板。脚本用 [python-dateutil](https://github.com/dateutil/dateutil) 展开日期，用 [icalendar](https://github.com/PyCalendar/icalendar) 生成并回读提醒。手机与日历同时开启通知时可能收到两条提醒。

### 提醒和数据

应用通过 Android 系统闹钟调度每个时段的下一次提醒，重启、校时和切换时区后会重排。精确定时不可用时使用系统允许的近似时间。遇到延迟，先检查应用的通知渠道，再用「发送测试提醒」确认。

应用无需网络权限。卸载会清除本机的任务编辑和记录。提交问题时请使用示例任务，截图请遮住私人内容。

## 参与项目

有复现步骤可以[报告问题](https://github.com/NeosRain/DayGuide/issues/new/choose)。欢迎提交 PR 改进提醒可靠性、界面可访问性、周模板和日历兼容性。构建验证、代码位置和维护约定见[贡献指南](CONTRIBUTING.md)。
