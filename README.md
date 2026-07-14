# ResumePro 个人版

ResumePro 是一套面向个人求职者的本地简历工作台，提供简历创建与导入、字段级 AI 优化、版本管理、职位收藏、投递追踪、面试复盘和数据分析。它不要求注册账号，主要数据保存在当前浏览器中，模型服务由使用者自行配置。

> 当前仓库只维护个人本地版，不包含商用版、订阅、支付、多平台自动投递或招聘状态自动同步。

## 核心能力

- 通过问答快速创建结构化简历，并支持 AI 扩展真实项目主题。
- 导入文本型 PDF、扫描版 PDF 和 DOCX，在保存前逐项复核识别结果。
- 编辑和预览同源，支持多种打印友好模板以及 PDF 导出。
- 对个人简介、单条工作经历、项目描述和项目成果进行字段级 AI 优化。
- 在应用 AI 内容前展示差异、允许再次修改并自动创建版本快照。
- 管理职位收藏、投递状态、提醒、面试安排和面试复盘。
- 根据投递与面试数据，在用户点击后生成 AI 数据分析。
- 通过 Manifest V3 浏览器插件保存当前招聘页面的可见职位信息。
- 在本地导入、导出和清理数据，默认不导出模型密钥。

完整状态见 [功能状态](docs/feature-status.md)，产品定位见 [About](ABOUT.md)。

## 快速启动

### 环境要求

- Node.js 20 或更高版本
- npm 10 或更高版本
- Chrome、Edge 或其他现代 Chromium 浏览器

### 开发模式

```powershell
npm install
npm run dev
```

默认访问地址：<http://127.0.0.1:5174/>

如果端口已被占用，Vite 会在终端显示实际地址。不要依赖旧的浏览器标签页，请以本次启动输出为准。

### 生产构建

```powershell
npm run check
npm run build
npm run preview
```

构建产物位于 `dist/`，该目录不会提交到 Git。

## 常用命令

| 命令 | 用途 |
| --- | --- |
| `npm run dev` | 启动本地开发服务器 |
| `npm run check` | 执行 Vue 与 TypeScript 类型检查 |
| `npm run build` | 类型检查并生成生产构建 |
| `npm run preview` | 预览生产构建 |
| `npm run lint` | 运行 ESLint；当前仓库尚需补充 ESLint 配置 |

运行现有前端回归测试：

```powershell
Get-ChildItem tests\*.test.mjs | Sort-Object Name | ForEach-Object {
  node $_.FullName
  if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
```

兼容后端不是个人版前端的启动依赖。如需验证后端：

```powershell
Set-Location backend
mvn test
```

## 首次使用

1. 打开“AI 设置”，填写提供商、Base URL 和 API Key。
2. 点击“获取模型”，选择实际可用模型并测试连接。
3. 在工作台上传现有简历，或进入“快速创建”使用问答向导。
4. 保存简历后，使用工作台的字段级 AI 优化并核对应用前后差异。
5. 在“数据管理”导出本地备份；除非确有需要，不要勾选导出已加密模型密钥。

详细步骤见 [用户指南](docs/user-guide.md) 和 [AI 模型设置](docs/ai-model-setup.md)。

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
- 模型提供商必须允许浏览器跨域请求，否则需使用自己控制的兼容代理。
- ECharts 5 当前存在依赖审计中的中危公告，升级到 ECharts 6 需要单独兼容性验证。

## 安全提示

- 不要将真实 API Key 写入源码、Markdown、Issue、提交信息或截图。
- 不要提交 `backend/data/`、`.env`、备份 JSON、运行日志或本地规划目录。
- 如果密钥曾经进入 Git 历史或公开渠道，应立即在模型提供商处撤销并重新生成。
- AI 输出是建议，不应直接当作真实经历；任何新增数字、奖项和成果都必须人工确认。

## 仓库

当前 GitHub 仓库为私有仓库：<https://github.com/fxxz505/resume-personal>
