# 动账（Dongzhang）

<p align="center">
  <img src="docs/hero.png" alt="动账">
</p>

> 运动记账本：以「量」为第一记录对象，随手记一笔，按天、按看板看长期变化。安卓原生、纯本地、无后端。

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="215"><br><sub><b>首页</b>　今天运动与饮水，一屏看进度</sub></td>
    <td align="center"><img src="docs/screenshots/board.png" width="215"><br><sub><b>看板</b>　按月翻运动日历</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/calendar.png" width="215"><br><sub><b>统计</b>　哪天动过、这月做了什么</sub></td>
    <td align="center"><img src="docs/screenshots/water.png" width="215"><br><sub><b>喝水设置</b>　目标、单次量与提醒</sub></td>
  </tr>
</table>

## 功能

- **按量记录**：运动项目 + 数量（个 / 次 / 组 / 分钟），一笔记一笔，点开可改
- **运动与饮水分开**：运动统计只算运动；喝水单独有目标、进度和记录页
- **看板**：本月打卡、运动天数、项目数、连击；月历标出动过的日子
- **长期回顾**：近 6 个月柱状图、这月做了什么、全部记录按天分组
- **喝水提醒**：每日目标、单次记录量、提醒时段与单日上限
- **桌面小部件**：快捷记一笔、今日记录与喝水进度、喝水 +100 / +200
- **外观**：10 套主题色，深浅色跟随系统
- **数据**：本地数据库；可选坚果云 WebDAV 备份，备份可加密

## 构建

- 系统要求：Android 8.0+（minSdk 26）
- JDK 17、Android SDK 35

```bash
./gradlew :app:assembleDebug
```

Debug 包输出在 `app/build/outputs/apk/debug/`。

## 数据与隐私

数据默认只存在本机；只有开启坚果云同步时才联网。设计说明与更新记录见 [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)。

## 许可

MIT License，见 [LICENSE](LICENSE)。
