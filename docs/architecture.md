# 系统架构

## 总览

ResumePro 当前是一个 Vue 3 单页应用。个人版核心逻辑运行在浏览器中，不依赖登录后端。

```text
Vue 页面
  -> Pinia Store
  -> 本地 API 服务 src/api/index.ts
  -> localStorage / Web Crypto / 浏览器文件 API

Vue 页面
  -> 用户主动触发 AI
  -> 配置的模型提供商

PDF / DOCX
  -> PDF.js / Mammoth / Tesseract.js
  -> 本地结构化解析
  -> 导入复核组件

浏览器插件
  -> 当前招聘页可见文本
  -> popup 草稿与配对校验
  -> 网站 postMessage 桥接
  -> 职位收藏
```

## 前端层

### 页面

页面位于 `src/views/personal/`：

- `WorkspacePage.vue`：简历编辑、预览、导出和 AI 建议
- `QuickCreateResumePage.vue`：问答式快速创建
- `ChatPage.vue`：AI 对话
- `ModelConfigPage.vue`：模型、接口和密钥配置
- `TrackingPage.vue`：投递管理
- `InterviewPage.vue`：面试管理
- `FavoritesPage.vue`：职位收藏
- `VersionsPage.vue`：版本管理
- `ATSPage.vue`：ATS 检测
- `AnalyticsPage.vue`：求职数据分析
- `CustomizationPage.vue`：职位定制简历
- `ABTestPage.vue`：简历 A/B 测试
- `InterviewReviewPage.vue`：面试复盘
- `DataPage.vue`：备份、恢复和插件配对

### 状态管理

`src/stores/app.ts` 是主要 Pinia Store，负责：

- 加载和更新本地实体
- 维持当前简历和分析结果
- 调用本地 API 服务
- 更新页面状态和 Toast
- 组织 AI、版本、定制化和数据管理工作流

## 本地 API 层

`src/api/index.ts` 保留类似远程 API 的接口形式，但个人版实现直接读写浏览器本地数据。

主要职责：

- 简历 CRUD 与文件导入
- 模型调用和模型列表获取
- AI 分析、字段重写和对话
- 职位、投递、提醒和面试数据
- 版本、ATS、定制化、A/B 测试与复盘
- 数据备份和恢复

这种设计让页面和 Store 不必直接操作 `localStorage`，也保留未来替换存储层的可能性。

## 本地数据层

`src/api/localDb.ts` 定义存储键、通用读写方法和初始化示例数据。

当前使用 `localStorage` 的优点是简单和无需安装数据库，缺点是容量小、缺少事务和复杂查询。未来若迁移到 IndexedDB，应保持本地 API 的方法签名稳定，以减少页面改动。

## AI 调用

模型配置包含提供商、Base URL、模型名称、生成参数和加密密钥。

调用流程：

1. 用户在页面主动触发 AI 操作。
2. Store 调用本地 AI API。
3. API 读取当前标签页中已解锁的 Key。
4. 根据提供商选择 Anthropic `/messages` 或 OpenAI 兼容 `/chat/completions`。
5. 对结构化结果执行 JSON 解析和字段规范化。
6. 页面显示草稿或建议，用户确认后再保存。

模型输出始终视为不可信数据，不会用于执行脚本、SQL 或系统命令。

## 简历导入

### PDF

`parsePdf()` 通过 PDF.js 读取文字对象，`resumePdfText.ts` 根据坐标重建视觉行，`resumeSections.ts` 识别中文简历栏目。

普通解析失败时，`extractTextWithOcr()` 渲染 PDF 页面并交给 Tesseract.js。

### DOCX

Mammoth 提取原始文本，再进入与 PDF 相同的结构化解析链路。

### 合并策略

本地规则先解析完整文本。配置模型时，AI 结果只用于补充空字段和补充未识别条目，不删除本地已识别项目。

### 用户复核

`ResumeImportReviewDialog.vue` 是最终保存前的编辑边界。任何解析方式都不能绕过复核直接创建不可修改的数据。

## 简历导出

工作台的预览 DOM 是打印和下载 PDF 的共同来源。模板配置控制颜色、字体、布局、头部样式和照片位置，从而尽量保证预览与导出一致。

## 浏览器插件

插件位于 `extension/`，采用 Manifest V3：

- `content/job-reader.js`：读取当前页面可见职位文本
- `popup/popup.js`：管理采集草稿、配对码和待发送队列
- `content/workbench-bridge.js`：查找网站并转发保存请求
- `useExtensionIntegration.ts`：网站侧监听和确认数据

插件与网站使用一次性配对码进行基本校验，最终数据保存到网站的职位收藏。

## 兼容后端

`backend/` 是 Spring Boot 兼容实现，包含认证、数据库和传统 REST API。当前个人版前端不依赖它，后端源码保留用于历史兼容和测试。

后端运行需要显式设置：

```text
RESUMEPRO_JWT_SECRET
RESUMEPRO_PASSWORD_PEPPER
RESUMEPRO_AES_KEY
```

本地 H2 数据库位于 `backend/data/`，该目录不会提交到 Git。

## 构建与代码分包

Vite 负责开发和生产构建。ECharts、渲染器和 Vue ECharts 被拆成独立 Chunk；PDF Worker 作为单独资源输出。PDF、OCR 和 DOCX 相关库仍有进一步按需加载空间。

## 测试

`tests/*.test.mjs` 运行 Node 级回归检查，覆盖：

- AI 工作流与 Markdown
- 浏览器插件通信和页面读取
- 职位字段展示
- PDF 导入与身份识别
- PDF 导出约束
- 设置和导航边界

后端使用 Maven 和 Spring Boot 测试。

## 关键架构约束

1. 个人版核心功能不能依赖登录后端。
2. AI 调用必须由用户操作触发。
3. AI 内容不能绕过复核直接覆盖简历。
4. 导入文件必须经过格式、大小和文本有效性检查。
5. 本地备份默认排除模型密钥。
6. 插件不能读取 Cookie、登录态或自动操作招聘平台。
