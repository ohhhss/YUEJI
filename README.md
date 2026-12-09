<div align="center">

<img src="./docs/images/banner.jpg" alt="阅迹 YueJi 横幅" width="100%" />

<br />

<img src="./app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="阅迹图标" width="84" />

# 阅迹 · YueJi

**一款克制、温润、本地优先的私人阅读足迹与金句档案馆（支持微信读书一键同步）**

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-4E6658?style=flat-square)](https://developer.android.com)
[![Tech](https://img.shields.io/badge/Built%20With-Kotlin%20%26%20Jetpack%20Compose-8C3F32?style=flat-square)](https://developer.android.com/compose)
[![Privacy](https://img.shields.io/badge/Privacy-Local--First%20%26%20No%20Cloud-3D4E60?style=flat-square)](#-隐私与防丢承诺)
[![Download](https://img.shields.io/badge/Download-GitHub%20Releases-1F1D1A?style=flat-square)](../../releases/latest)

</div>

---

## 为什么做「阅迹」？

阅读足迹常常分散在微信读书、晋江、起点、番茄、长佩、海棠、七猫等多个平台，看完容易遗忘，想二刷时却翻不到当初的感受与摘录。

「阅迹」不做书城、不抓正文、没有社交噪音，只专注于帮你安静、顺手地记录**读过的每一本网文、每一次心态变化、每一句打动你的话**。

---

## 视觉气质与插画预览

采用**宣纸暖白配深墨色**的纸书书房美学（支持切换夜间墨色与跟随系统），不上传封面图也能用 12 款低饱和莫兰迪 / 中国传统色卡自动生成横排或竖排书脊封面。

<table align="center">
  <tr>
    <td align="center" width="50%">
      <img src="./docs/images/banner.jpg" alt="莫兰迪纯色排版封面" width="100%" /><br />
      <sub><b>莫兰迪低饱和纯色封面</b> · 支持横排典雅与竖排书脊排版</sub>
    </td>
    <td align="center" width="50%">
      <img src="./app/src/main/res/drawable/img_empty_library_1796096415774.jpg" alt="宣纸书房意境插画" width="100%" /><br />
      <sub><b>宣纸暖白书房基调</b> · 留白克制，专注阅读与回顾体验</sub>
    </td>
  </tr>
</table>

---

## 核心功能

### 1. 随状态动态变化的阅读评价与笔记
不同阅读阶段，自动切换最贴合网文语境的评价档位与记录区：

| 阅读状态 | 配套动态评价档位 | 专属记录区 |
| :--- | :--- | :--- |
| **想看** | 一般般 · 有点期待 · 非常期待 | 为什么期待 |
| **在读** | 慢热观望 · 读得很顺 · 上头狂追 | 追更进度与当下感受 |
| **已读完** | 一般般 · 有点好看 · 非常好看 | 读后感（支持 0.5–10.0 精细打分） |
| **弃文** | 小雷 · 中雷 · 大雷 · 不好看 | 具体难看 / 踩雷在哪里 |

### 2. 动态阅读时间线
- 每次新增书目或切换阅读状态，自动记入一条带日期的时间线节点（例如：`2025/02/04 发现想看 · 非常期待` → `2026/03/04 阅读完毕 · 非常好看`）。
- 支持随时点击节点修改过往日期，或手动「补记节点」，完整还原一本书的相遇与完结轨迹。

### 3. 极速录入、金句摘录与多维回顾
- **一步录入**：在「记一笔」弹窗中可直接选择状态、评价、填写读后感、自选相册封面并一键粘贴剪贴板金句，支持网格书墙与列表索引双视图切换。
- **多维交叉筛选**：按关键词、平台、阅读状态、动态评价、标签、评分、时间区间组合检索，找二刷好文更轻松。
- **「回顾」书房**：自动汇总值得二刷书单、高频标签统计、弃文避雷复盘与随机金句重逢卡片。

### 4. 微信读书官方 Skill 一键同步（可选）
- 在「书房」页粘贴你从 [微信读书 Skill 页面](https://weread.qq.com/r/weread-skills) 获取的个人 API Key（`wrk-` 开头），即可一键同步**书架书目、阅读状态、分类与书架分组标签、划线金句、个人想法与本地封面图**。
- **无损合并机制**：重复同步绝不覆盖你在「阅迹」里手写的精细评分、动态评价档位、读后感、自定义标签与自定义封面。
- **密钥本机加密**：API Key 通过 Android Keystore AES-256-GCM 加密保存在本机，且绝不写入导出备份文件。

### 5. 三层本地防丢失与双轨导出
- **第一层 · 数据库落盘保护**：SQLite 开启 `WAL` 日志、`PRAGMA synchronous = FULL` 与 `PRAGMA quick_check` 健康校验，备份采用原子级 `VACUUM INTO` 一致性快照。
- **第二层 · 自动滚动快照**：按频率自动在持久化沙盒目录保留最近 5 份 JSON 与 3 份 ZIP，并支持通过系统 SAF 绑定手机外部同步文件夹。
- **第三层 · 双轨导出与无损恢复**：一键导出全量 ZIP 档案，同时包含机器可读的 `yueji_backup.json`（支持合并 / 覆盖无损导入）与每本书独立的 `books/*.md`（可直接导入 Obsidian / Notion / Bear 永久留存）。

---

## 下载与安装（Android）

1. 前往本仓库右侧的 **[Releases（发行版）](../../releases/latest)** 页面。
2. 下载最新的 Android `.apk` 安装包到手机。
3. 在手机上点击安装（若系统提示“允许安装未知来源应用”，授权后即可完成安装）。

---

## 隐私与防丢承诺

- **本地优先、按需直连**：不设自有服务器、无账号注册、无任何统计追踪；仅当你手动点击「立即同步微信读书」时，才直连腾讯微信读书官方接口拉取你本人的书架与笔记。
- **零云端上传**：已关闭系统默认云端自动备份，全部书目、读后感、金句与封面仅保存于你的设备本地。
- **零宽泛存储权限**：选用本地相册封面采用系统零权限 Photo Picker，备份导出采用系统安全文件选择器（SAF）。

---

## 本地构建

- **开发环境**：JDK 21 / Android SDK 36 / Gradle 9.3.1
- **编译安装包**：

```bash
gradle :app:assembleDebug
```

- **运行本地单元测试**：

```bash
gradle :app:testDebugUnitTest
```

---

## 开源与反馈

- **制作与维护**：[ohhhss](https://github.com/ohhhss)
- **项目主页**：[https://github.com/ohhhss/YUEJI](https://github.com/ohhhss/YUEJI)（欢迎点亮 Star 支持）
- **问题反馈**：通过 [GitHub Issues](https://github.com/ohhhss/YUEJI/issues) 提交 Bug 反馈或功能建议
- 应用内「书房 → 关于阅迹」页面亦完整收录版本状态、更新检查、用户协议、隐私政策与开源致谢。
