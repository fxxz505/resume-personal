# ResumePro

**从写第一份简历，到追踪每一次投递。** 在浏览器里编辑、导出和管理求职记录，无需注册，无需先配置模型。

[English](README.en.md) · [快速启动](#快速启动) · [首次使用](#首次使用) · [数据与隐私](#数据与隐私) · [用户指南](docs/user-guide.md)

![ResumePro 工作台：在虚构简历上预览模板](docs/workspace.png)

> 打开「模板示例」试用 12 种模板，已有简历也能随时查看。预览不会写入简历库，点击「复制并编辑」才会创建本地副本。

## 核心能力

- 通过问答快速创建结构化简历，并支持 AI 扩展真实项目主题。
- 导入文本型 PDF、扫描版 PDF 和 DOCX，在保存前逐项复核识别结果。
- 编辑和预览同源，支持多种打印友好模板以及 PDF 导出。
- 分享点评前，可在预览中切换“隐私点评版”，隐藏联系信息并替换机构名称，单独导出 PDF。
- 对个人简介、单条工作经历、项目描述和项目成果进行字段级 AI 优化。
- 在应用 AI 内容前展示差异、允许再次修改并自动创建版本快照。
- 管理职位收藏、投递状态、提醒、面试安排和面试复盘。
- 根据投递与面试数据，在用户点击后生成 AI 数据分析。
- 通过 Manifest V3 浏览器插件保存当前招聘页面的可见职位信息。
- 在本地导入、导出和清理数据，默认不导出模型密钥。

完整状态见 [功能状态](docs/feature-status.md)，产品定位见 [About](ABOUT.md)。

## 快速启动

### 环境要求

- 建议使用 Node.js 24（测试直接执行 TypeScript）
- npm 10 或更高版本
- Chrome、Edge 或其他现代 Chromium 浏览器

### 开发模式

```powershell
git clone https://github.com/fxxz505/resume-personal.git
cd resume-personal
npm ci
npm run dev -- --host 127.0.0.1
```

启动后打开 [工作台](http://127.0.0.1:5174/) 或 [直接试用模板](http://127.0.0.1:5174/demo)。用左右箭头切换样式，刷新后保留选择。示例地址中的 `template` 只指定模板，不包含个人简历。

如果端口已被占用，Vite 会在终端显示实际地址。不要依赖旧的浏览器标签页，请以本次启动输出为准。

### 生产构建

```powershell
npm run verify
npm run preview
```

构建产物位于 `dist/`，该目录不会提交到 Git。

## 常用命令

| 命令 | 用途 |
| --- | --- |
| `npm run dev` | 启动本地开发服务器 |
| `npm run test` | 运行全部前端 Node 回归测试 |
| `npm run check` | 执行 Vue 与 TypeScript 类型检查 |
| `npm run build` | 类型检查并生成生产构建 |
| `npm run preview` | 预览生产构建 |
| `npm run lint` | 运行 ESLint |
| `npm run verify` | 依次执行测试、类型检查、Lint 和生产构建 |

运行现有前端回归测试：

```powershell
npm run test
```

生产构建完成后，使用独立的 Chromium 会话验证模板、草稿、保存和打印。测试自行启动和关闭预览服务器，不需要模型密钥：

```sh
npx playwright install chromium --only-shell
npm run test:browser
```

兼容后端不是个人版前端的启动依赖。如需验证后端：

```powershell
Set-Location backend
mvn test
```

## 首次使用

按 `Ctrl+K` / `⌘+K` 搜索功能，也可以输入“备份”“跟进”“模型密钥”等关键词。用 ↑ ↓ 选择，回车打开，Esc 返回原来的输入框。

1. 在空工作台查看示例，或选择「快速创建简历」「导入已有简历」。
2. 用分区导航编辑经历，按 `Ctrl+S` / `⌘+S` 保存。示例内容是虚构的，投递前请替换为自己的真实经历。
3. 选择模板，点击「打印 / 导出 PDF」，如有提醒，点选检查项可返回对应字段。核对后选择「仍然导出 PDF」，在系统对话框选择「另存为 PDF」。
4. 到「数据管理」导出备份。更换浏览器、端口或设备前请先备份。
5. 可选：在「AI 设置」连接自己的模型，再对单个字段生成建议并核对差异。

详细步骤见 [用户指南](docs/user-guide.md) 和 [AI 模型设置](docs/ai-model-setup.md)。

投递前检查在本机运行，提示联系方式、起止月份、网址和未替换的示例内容等常见问题。检查清单不会打印进简历，也不能代替对个人经历的核实。

## 离线使用

首次打开生产版时保持联网，等侧栏显示「可离线编辑」后再断网。可以继续编辑、保存及重新打开简历。AI 请求和首次下载 OCR 资源仍需要网络。开发模式不启用离线缓存。

## 数据与隐私

- 简历、职位、投递、复盘、版本和 AI 对话主要保存在浏览器 `localStorage`。
- API Key 可以使用本地口令加密保护；解锁后的明文只在当前标签页生命周期内使用。
- AI 功能会把当前任务所需的简历字段或对话上下文发送给你配置的模型提供商。
- Git 已排除本地数据库、日志、备份、AI 对话导出和密钥导出文件。
- 清除浏览器站点数据会删除本地内容，请先从“数据管理”导出备份。

请在使用前阅读 [隐私与本地数据](docs/privacy-and-data.md)。

## 文档

- [About](ABOUT.md)
- [文档索引](docs/README.md)
- [功能状态](docs/feature-status.md)
- [用户指南](docs/user-guide.md)
- [AI 模型设置](docs/ai-model-setup.md)
- [PDF 与 DOCX 导入](docs/pdf-import.md)
- [隐私与本地数据](docs/privacy-and-data.md)
- [系统架构](docs/architecture.md)
- [故障排查](docs/troubleshooting.md)
- [浏览器插件](extension/README.md)

## 已知限制

- 不自动抓取职位列表，不自动填写招聘平台表单，也不自动投递。
- 不自动同步招聘平台状态；状态由用户在投递管理中维护。
- PDF 版面结构复杂时仍可能出现漏项，导入结果必须人工复核。
- 浏览器存储容量有限，大量版本或长对话可能需要定期清理。
- 工作台会把未保存修改暂存在 `localStorage`，并提供撤销、重做和刷新恢复。
- 模型提供商必须允许浏览器跨域请求，否则需使用自己控制的兼容代理。
- 图表已升级到 ECharts 6 / Vue-ECharts 8，并通过类型检查和生产构建验证。

## 安全提示

- AI 输出是建议，不应直接当作真实经历；工作台会标记新增数字、技术和奖项，必须人工确认后才能应用。
