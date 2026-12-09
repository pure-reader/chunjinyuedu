<div align="center">

# 纯净阅读

**一款基于 Legado 深度定制、档案纸风格的 Android 开源阅读器。**

安装即用，内置优质书源，无需四处寻找；轻盈的「流动」翻页、3D 立体书架与悬浮毛玻璃导航，还原轻小说阅读器的精致手感。

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-green.svg)](#download)
[![Build](https://img.shields.io/badge/Build-Debug%20%2F%20Compact-orange.svg)](#build)

[📥 下载安装包](#download) · [✨ 功能亮点](#features) · [📸 界面预览](#preview) · [🛠 本地构建](#build) · [🏷 版本与发布](#release)

</div>

---

<a id="preview"></a>

## 📸 界面预览

以下截图均来自 v1.0.0 真机实测（当前版本），非概念图。

| 3D 书架 · 首页 | 图书详情 · 档案风 | 阅读页 · 档案纸排版 |
| :---: | :---: | :---: |
| <img src="docs/images/01-shelf.png" width="220"/> | <img src="docs/images/02-detail.png" width="220"/> | <img src="docs/images/03-reader.png" width="220"/> |
| 书脊透视排列、封面绕书脊旋出，当前精选在下方列表高亮 | 简介 / 目录分区，目录预览围绕当前章节 | 无框正文、页眉「书名·章节」、页脚区分本页 / 全书 |

---

## 简介

「纯净阅读」源自开源阅读器 [Legado](https://github.com/gedoor/legado)，在保留其强大书源生态与自定义能力的同时，围绕**阅读体验**做了一系列深度定制：从视觉风格、翻页动效到内置书源，目标是**装上就能舒服地看书**。

本项目沿用上游的 **GPL-3.0** 开源协议。

---

<a id="features"></a>

## ✨ 功能亮点

### 📚 3D 立体书架
- 首页书脊按透视角度排列，越靠近两侧倾角越大；选中书籍的封面绕书脊铰链旋出，带书页厚度与投影，滑动时封面随距离平滑收合。
- **书脊 ↔ 列表联动**：横向滑动顶部书脊换本时，下方列表即时跟到同一本，并在列表里把当前精选高亮（左侧色条 + 淡色底），一眼可见；松手吸附后再平滑对齐一次。为书脊 → 列表的单向跟随，列表滚动不反向改精选，避免来回跳动。
- 书脊区下滑可收起（210dp → 120dp），把空间让给书籍列表。

### 🌊 「流动」翻页
- 参考轻小说的段落级翻页：整页按段落切成条带，各条横向错峰平移（620ms / 起跑错峰 18% / easeInOutSine），像文字在指尖流动。
- 已设为默认翻页方式，旧版本收藏的单本设置也会自动迁移过来。
- **进入阅读页的入场动画**与正文翻页使用同一套条带时钟：封面旧页逐条向左滑走、正文新页逐条从右侧补入，不再有斜切 / 仿真 / 抽走纸张的观感。

### 📄 档案纸排版
- 专门调校的「档案纸」阅读样式——墨灰绿正文（`#30352F`）、22sp 字号、顶格段落、15px 行距，字里行间更接近纸质读物的呼吸感。
- 页眉显示「书名 · 第 N 章」，书名过长时自动缩字号并优先保留章节序号；页脚区分「本页 9/11」与「全书 0.3%」，加载中隐藏暂存数据。
- 正文两侧无边框，减少割裂感。

### 🧊 悬浮胶囊毛玻璃导航
- 底部四项导航（书架 / 发现 / 订阅 / 我的）收进居中悬浮胶囊，毛玻璃实时透出列表内容，选中项以实心深色图标区分，克制而轻盈。
- 适配手势导航与三键导航：胶囊不再被系统导航条高度顶到半空，两种模式下间距一致；列表底部留白跟着胶囊真实位置走，最后一项不会被遮挡。

### 📦 内置优质书源，安装即可看书
精选 6 个内容健康、规则完整、实测可搜索的书源随包内置，**首次启动自动导入**，不联网找源也能直接搜书阅读：

> 笔趣阁⛅ · 精华书阁手机版V2 · 笔趣阁(byqg.cc) · 📚书海阁 · 爱丽丝书屋 · 思兔小说

导入仅在书源库为空时进行，**绝不覆盖**你已有的书源。

### 🎨 定制视觉与细节
- 全新应用名「纯净阅读」与青绿渐变图标
- 首页横向切页缓动，滑动更跟手
- 浅色主题下状态栏图标自动切换深色，清晰可读
- 目录预览围绕当前章节（前 1 + 当前 + 后 2）并高亮当前章
- 阅读页返回书架等场景的稳定性修复

---

<a id="download"></a>

## 📥 下载安装

提供两个版本，**包名与签名完全一致，可互相覆盖安装、不丢失书架 / 书源 / 阅读进度**。要求 Android 8.0（API 26）及以上。

### 两个版本怎么选

| 版本 | Release 资产名 | 仓库文件 | 体积 | 构建方式 | 适合谁 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **完整版**（推荐） | `chunjinyuedu-full.apk` | `纯净阅读_完整版.apk` | 约 44 MB | Debug：不启用 R8 与资源裁剪，保留完整调试信息 | 日常使用；追求功能与兼容性最好 |
| **精简版** | `chunjinyuedu-compact.apk` | `纯净阅读_精简版.apk` | 约 20 MB | compact：R8 代码压缩 + 资源压缩 + so 压缩存储 | 流量 / 存储紧张；想要更小的包 |

**完整版**：功能与兼容性最好，所有书源（含依赖反射 / 动态 JS 的复杂规则）都能按上游行为工作。日常使用推荐这个。

**精简版**：体积比完整版小约 **58%**，保留全部 CPU 架构（含模拟器的 x86 / x86_64），so 库改为压缩存储（安装时解压，首次安装略慢）。代价是 R8 压缩可能影响少数依赖反射 / 动态 JS 调用的第三方书源规则；如果某些书源搜索或解析异常，直接覆盖安装回完整版即可恢复，数据不会丢失。

> 💡 关于资产文件名：GitHub Releases 的资产名虽然允许 UTF-8，但中文名在上传时会被清洗 / URL 编码，多个中文名还容易冲突。因此资产统一使用 ASCII 名（`chunjinyuedu-full.apk` / `chunjinyuedu-compact.apk`），中文介绍都写在 Release 描述里。仓库内文件仍保留中文名，方便本地识别。

### 下载方式

- **最新版 Release（推荐）**：<https://github.com/pure-reader/chunjinyuedu/releases/latest>
  - 完整版：`chunjinyuedu-full.apk`
  - 精简版：`chunjinyuedu-compact.apk`
- **历史版本**：<https://github.com/pure-reader/chunjinyuedu/releases>
- **源码仓库根目录**：`纯净阅读_完整版.apk`、`纯净阅读_精简版.apk`

安装后首次进入需同意隐私协议，即可看到内置书源，点击右上角搜索开始阅读。

> 💡 **覆盖安装不会丢失书架数据**：只要包名与签名不变，覆盖安装会保留你的书架、书源和阅读进度。只有「清除数据」或「卸载」才会清空。

---

<a id="build"></a>

## 🛠 本地构建

环境：JDK 21 + Android SDK，工程根目录执行：

```bash
# 完整版（Debug，约 44MB）
./build.sh -Pksp.incremental=false assembleDebug

# 精简版（R8 + 资源压缩，约 20MB）
./build.sh -Pksp.incremental=false assembleCompact

# Windows 把 ./build.sh 换成 build.cmd 即可
```

完整版产物：`app/build/outputs/apk/app/debug/app-app-debug.apk`  
精简版产物：`app/build/outputs/apk/app/compact/app-app-compact.apk`

> ⚠️ 若 Gradle 缓存与工程位于不同盘符，KSP 增量编译会报 `different roots` 错误，务必带上 `-Pksp.incremental=false` 参数。

---

<a id="release"></a>

## 🏷 版本与发布

版本号不再手写，由 Git 标签推导（`app/build.gradle` 里 `git describe --tags --long`）：

| 提交状态 | 安装包内版本号 | 含义 |
| :--- | :--- | :--- |
| HEAD 正好在 `v1.1.0` 上 | `1.1.0` | 正式发布版 |
| `v1.1.0` 之后又提交了 3 次 | `1.1.0.3` | 同一版本线上的第 4 个开发包 |
| 无标签 / 无 `.git`（源码压缩包） | `3.yyMMddHH` | 回退时间戳，保证任何环境都能构建 |

`versionCode` 始终单调递增（基线 37540 + 提交数），因此覆盖安装、升级都不会冲突。

**每次发版都新建 Release，不覆盖旧资产。** 覆盖会让旧的下载链接指向新包，历史版本无法回溯、用户报的 bug 也对不上源码。一键发版：

```bash
# 1. 先构建两个包，2. 再发版（自动打 tag、push、建 Release、上传并校验大小）
python tools/release.py 1.1.0 \
  --full   ../纯净阅读_完整版.apk \
  --compact ../纯净阅读_精简版.apk
```

Release 正文默认取「上一个 tag 到 HEAD」的提交记录；需要手写时加 `--notes notes.md`。脚本会拒绝：工作区有未提交改动、tag 已存在（本地或远端）。

---

## 致谢

本项目基于 [Legado](https://github.com/gedoor/legado) 定制，感谢上游团队与所有开源依赖（jsoup、JsoupXpath、OkHttp、Glide、Rhino 等）的贡献。

## 开源协议

```
GNU GENERAL PUBLIC LICENSE Version 3, 29 June 2007
```

详见 [LICENSE](LICENSE)。
