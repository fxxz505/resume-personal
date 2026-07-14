# 浏览器插件现状、缺口与扩展实施方案（历史规划）

> 当前安装和使用方式请参阅 [浏览器插件说明](../extension/README.md)。本文档只保留历史差距分析与扩展设想。

## 1. 文档目的与边界

本文针对 ResumePro 个人本地版的浏览器插件能力进行盘点，并给出后续扩展建议与可执行方案。

本项目是个人使用、本地优先的求职工作台。浏览器插件的合理目标是：用户在职位详情页主动点击插件，把当前页面已经可见的职位信息保存到工作台，减少重复录入。

明确不在本方案范围内的能力：

- 职位抓取、后台轮询、批量采集、跨页面翻页。
- 自动投递、表单自动填写、自动点击“投递”或“发送简历”。
- 自动同步招聘平台投递状态。
- 读取招聘网站 Cookie、登录态、私信、非公开接口或隐藏页面数据。
- 在未经确认时上传职位描述、简历、联系方式或其他个人数据。

## 2. 当前实现结论

## 2.1 当前已完成范围

仓库已新增可在 Chrome/Edge 开发者模式加载的 `extension/` Manifest V3 开发包，包含 popup、service worker、用户触发的页面读取脚本、配对码、可编辑预览、确认保存、URL 去重和离线待发送队列。安装步骤见 [extension/README.md](../extension/README.md)。

当前本地版采用“工作台标签页 + 一次性配对码”的通道：插件不直接读取工作台的 `localStorage`，只把用户已经确认的职位草稿交给处于打开状态的工作台标签页，再由工作台保存到本地数据。

## 2.2 已淘汰的旧实现

旧实现曾经只有隐藏网页桥接页：

1. 路由为 `/extension-bridge`，不是独立浏览器扩展。
2. 它用 `window.postMessage` 接收 `chrome-extension://` 来源的消息。
3. 它可把接收到的职位直接写入当前网站的 `localStorage`。
4. 它允许外部消息请求所有简历的技术技能，并计算职位匹配分数。
5. 它没有扩展身份、安装包、用户确认预览、来源白名单、权限声明、版本升级与错误恢复机制。

该旧桥接页和路由已删除。当前插件可以宣传为“开发者模式可安装的主动保存职位助手”，但尚未具备本地伴随服务、跨浏览器数据同步或生产商店发布能力。

## 3. 已有代码与缺口对照

| 能力 | 现有证据 | 当前状态 | 风险或缺口 |
|---|---|---|---|
| 插件安装包 | 无 `manifest.json` | 未实现 | 用户不能安装或更新插件 |
| popup 交互 | 无 popup 页面 | 未实现 | 无法让用户审阅、修改、确认数据 |
| 当前职位读取 | 仅桥接页约定消息 | 未实现 | 没有 content script，无法受控读取页面可见信息 |
| 保存职位 | 桥接页直接写 `localStorage` | 原型 | 仅同浏览器同站点可用；无字段校验、去重和审计 |
| 已保存检查 | 以 URL 字符串直接比较 | 原型 | 没有 URL 规范化，易重复或误判 |
| 技能读取与匹配 | `GET_SKILLS`、`GET_MATCH_SCORE` | 原型且不应保留 | 对外暴露完整技能集合，缺少用户确认和最小化原则 |
| 后端保存接口 | `JobController` 无 extension endpoint | 未实现 | 无独立身份、幂等去重、权限边界 |
| 令牌与授权 | 无 | 未实现 | 无法撤销插件访问，也无法区分网站与插件 |
| 平台适配 | 无 | 未实现 | 无页面适配、字段可信度、异常页处理 |
| 离线队列 | 无 | 未实现 | 网络失败时会丢失用户已确认的保存动作 |
| 测试与发布 | 无扩展测试或打包 | 未实现 | 无法验证跨站点、升级和隐私边界 |

## 4. 建议的产品范围

### 4.1 第一阶段必须实现：主动保存当前职位

用户在职位详情页点击浏览器工具栏图标后，popup 展示当前页面可见内容的预览，用户确认后才保存。

建议字段：

| 字段 | 来源 | 是否可编辑 | 说明 |
|---|---|---|---|
| 公司名称 | 页面可见文本 | 是 | 为空时要求用户补充 |
| 职位名称 | 页面标题或正文 | 是 | 保存必填 |
| 工作地点 | 页面可见文本 | 是 | 允许为空 |
| 薪资范围 | 页面可见文本 | 是 | 原样保存，不擅自解析为精确数字 |
| 工作经验 | 页面可见文本 | 是 | 例如“1-3 年” |
| 学历要求 | 页面可见文本 | 是 | 例如“本科” |
| JD 摘要 | 页面可见正文 | 是 | 设最大长度，支持用户删减 |
| 当前页面 URL | `tab.url` | 否 | 保存前进行规范化 |
| 来源平台 | hostname 映射或用户选择 | 是 | 无法识别时显示“手动来源” |
| 备注 | 用户输入 | 是 | 只保存在用户确认后 |

保存后的默认状态建议为“已收藏”或“待投递”，不要自动标记为“已投递”。只有用户再次明确点击“记录已手动投递”时，才创建状态历史为 `applied`。

### 4.2 第二阶段建议：已保存检查与手动投递记录

- popup 根据规范化 URL 查询当前职位是否已保存。
- 若已保存，展示保存时间、当前状态和“在工作台打开”链接。
- 提供“记录已手动投递”按钮；点击前二次确认。
- 保存状态变化时记录来源为 `extension`，但备注必须标明“用户在插件中确认”。

### 4.3 第三阶段可选：本地匹配提示

只在用户点击“分析匹配”后请求工作台或后端，返回：

- 匹配到的关键词。
- 建议补充的关键词。
- 规则说明和数据来源。

禁止向插件直接返回完整简历、完整技能库、联系方式或 API Key。可只返回匹配结果和脱敏后的关键词统计。

## 5. 目标架构

```text
用户点击插件图标
        |
        v
popup: 发送“读取当前页”指令
        |
        v
content script: 仅读取当前可见职位文本
        |
        v
popup: 预览、编辑、删除字段、用户确认
        |
        +-- 离线 --> chrome.storage.local 待发送队列
        |
        v
service worker: 带扩展专用短期令牌调用工作台 API
        |
        v
POST /api/personal/extension/jobs
        |
        v
工作台保存职位 / 返回幂等结果
```

### 5.1 推荐目录

```text
extension/
  manifest.json
  package.json
  src/
    background/service-worker.ts
    content/job-reader.ts
    popup/index.html
    popup/main.ts
    popup/App.vue
    shared/contracts.ts
    shared/url.ts
    shared/platforms.ts
    api/client.ts
  public/icons/
  tests/
```

建议独立于主站 Vite 工程构建。共享 TypeScript 类型可放入一个小型共享包，或由扩展复制最小 DTO，避免插件直接依赖整个前端 Store。

### 5.2 Manifest V3 最小权限

```json
{
  "manifest_version": 3,
  "name": "ResumePro 职位保存助手",
  "version": "0.1.0",
  "action": { "default_popup": "popup.html" },
  "background": { "service_worker": "service-worker.js", "type": "module" },
  "permissions": ["activeTab", "storage"],
  "host_permissions": ["http://127.0.0.1:*/*", "http://localhost:*/*"],
  "content_scripts": []
}
```

关键原则：

- 使用 `activeTab`，不要申请全站常驻读取权限。
- content script 在用户打开 popup 后，用 `chrome.scripting.executeScript` 临时注入。
- 不申请 `cookies`、`webRequest`、`tabs` 全局读取、`notifications`、`downloads` 等非必要权限。
- 产品从本地版迁移到服务端时，把 `host_permissions` 收敛为用户配置的单一工作台域名。

## 6. 后端与本地版适配方案

当前个人版数据落在浏览器 `localStorage`，而独立扩展无法安全、可靠地直接访问网站页面的业务存储。因此需要二选一，不能混用。

### 方案 A：本地伴随服务（推荐给当前“无登录、本机使用”定位）

1. 在本机启动轻量伴随服务，例如 `http://127.0.0.1:8787`。
2. 工作台将职位、投递、简历摘要同步到该服务的本地数据库。
3. 插件用一次性配对码与本机服务建立绑定。
4. 插件把经用户确认的职位提交到本机服务；工作台刷新时读取最新数据。
5. 配对码只显示一次，保存哈希，支持随时撤销设备。

优点：无需账户、不上传云端、扩展与工作台可共享稳定数据源。

代价：需要增加本地服务安装、健康检查、端口占用处理和数据备份能力。

### 方案 B：账号和后端 API（仅在未来允许登录后采用）

1. 插件通过设备授权或 PKCE 获取短期扩展令牌。
2. 新增 `POST /api/personal/extension/jobs`、`GET /api/personal/extension/jobs/by-url`、`POST /api/personal/extension/applications/{id}/manual-apply`。
3. 服务端以 `user_id + normalized_job_url` 建唯一索引，支持幂等保存。
4. 扩展令牌独立于网页登录 Cookie，最小 scope 为 `jobs:read jobs:write applications:write`。

优点：跨设备可用、审计与撤销更完整。

代价：与当前“无登录、仅本地保存”的产品边界不一致，应作为未来产品决策，而不是当前实现。

## 7. 接口与数据契约

无论采用方案 A 还是 B，建议使用以下稳定 DTO。

```ts
export interface ExtensionJobDraft {
  source: 'extension'
  sourcePlatform: string
  sourceUrl: string
  normalizedJobUrl: string
  company: string
  position: string
  location?: string
  salaryText?: string
  experienceText?: string
  educationText?: string
  jobDescription?: string
  capturedAt: string
}

export interface SaveExtensionJobRequest {
  draft: ExtensionJobDraft
  userConfirmedAt: string
  action: 'save_job' | 'record_manual_application'
  idempotencyKey: string
}

export interface SaveExtensionJobResponse {
  id: string
  created: boolean
  duplicateOfId?: string
  currentStatus: 'saved' | 'applied'
}
```

`normalizedJobUrl` 规则：移除 hash、常见追踪参数（如 `utm_*`）、尾部斜杠差异；保留可能决定不同职位的路径和岗位 ID。无法稳定规范化时以原 URL 参与去重，并提示用户检查重复记录。

## 8. 页面读取与平台适配策略

不要针对招聘平台页面私有接口编写爬虫。使用分层、可降级的可见文本读取：

1. 读取 `document.title`、`h1`、页面主内容的可见文本。
2. 针对已验证平台配置选择器，仅用于改善标题、公司、地点识别率。
3. 任何选择器失效时退回到“复制当前页可见文本并让用户编辑”，不能静默保存错误字段。
4. popup 展示每个字段的置信来源，并允许一键清空。

平台适配器只包含：`matches(url)`、`extractVisibleFields(document)`、`confidence`。不得包含点击、提交、翻页、网络请求、Cookie 读取或 MutationObserver 后台监控逻辑。

## 9. 隐私、安全与合规清单

- 保存前必须有用户可见的完整预览和明确确认按钮。
- 不读取 Cookie、localStorage、sessionStorage、私信或隐藏 DOM。
- 不调用招聘平台 API，不监听网络请求，不在后台持续扫描页面。
- 不存储 API Key、网页密码、网站登录 Token 或完整简历内容。
- 对 JD 和备注设置长度上限；日志只记录字段长度、平台、时间与错误码。
- 插件传输采用 HTTPS；本机服务仅绑定 loopback 地址并要求配对令牌。
- 配对、令牌、队列、保存记录都提供“清除/撤销”入口。
- 离线队列加密或最少化存储；用户可在 popup 中查看并删除每一项。
- 任何 AI 匹配分析均需独立点击确认，且先展示将发送的数据摘要。

## 10. 分阶段实施计划

### P0：下线遗留桥接能力

1. 从前端路由删除 `/extension-bridge`。
2. 删除 `ExtensionBridge.vue`，停止 `window.postMessage` 读写业务 `localStorage`。
3. 在工作台“数据管理”页增加“浏览器插件暂未安装”的说明与本文件链接。
4. 添加回归测试，确保没有桥接路由、`GET_SKILLS` 或 `GET_MATCH_SCORE` 暴露口。

验收：仓库中不存在可被外部页面调用并读取全部技能或写入投递记录的网页桥接代码。

### P1：扩展骨架与本地配对

1. 新建 `extension/` Manifest V3 工程。
2. 实现 popup 空态、服务健康检查、配对码输入与撤销。
3. 实现 `activeTab` 临时注入和最小职位草稿读取。
4. 用本地模拟服务验证未配对、过期令牌、服务未启动三类错误。

验收：用户可安装开发版，明确看到权限用途；未配对时不能读取或保存职位。

### P2：确认保存闭环

1. popup 展示可编辑草稿和来源 URL。
2. 实现 URL 规范化、幂等键、离线队列和重复提示。
3. 实现“保存职位”和“记录已手动投递”两个独立动作。
4. 工作台展示来源为“插件确认保存”的记录与时间。

验收：断网后队列可见可删；重复点击不会创建重复职位；没有用户确认不会写入数据。

### P3：受控匹配与平台适配

1. 为首批验证站点增加可见文本适配器和回退策略。
2. 增加用户主动触发的关键词匹配预览。
3. 增加错误上报导出，不上传页面正文。

验收：适配失败时用户仍能编辑保存；插件不读取完整简历与招聘平台私有数据。

## 11. 测试计划

| 层级 | 必测场景 |
|---|---|
| 单元测试 | URL 规范化、字段清洗、幂等键、权限状态、离线队列过期与删除 |
| content script | 标题缺失、公司缺失、多地点、长 JD、动态页面、适配器回退 |
| popup | 未配对、服务未启动、草稿编辑、确认保存、重复记录、手动投递二次确认 |
| 服务端/伴随服务 | 令牌校验、字段长度、URL 唯一性、跨设备/跨用户拒绝、重试幂等 |
| 端到端 | 点击图标 -> 预览 -> 编辑 -> 确认 -> 工作台显示；断网入队 -> 恢复后同步 |
| 安全回归 | 无 `cookies` 权限、无自动点击、无后台轮询、无未确认的保存、无 API Key 日志 |

所有测试使用本地 HTML 固件页面，不连接真实招聘网站，不调用收费 AI 服务。

## 12. 优先级建议

| 优先级 | 工作项 | 原因 |
|---|---|---|
| P0 | 删除遗留桥接页 | 当前实现会暴露完整技能并绕过确认流程 |
| P1 | Manifest V3 + popup + 本地配对 | 形成最小、可安装、可撤销的安全边界 |
| P1 | 主动保存和幂等去重 | 解决重复录入的核心价值 |
| P2 | 离线队列与平台适配 | 提升可靠性与可用性 |
| P2 | 用户主动触发的匹配提示 | 提供辅助判断，但不扩大数据暴露 |
| 不做 | 自动投递、抓取、状态同步 | 超出个人本地版边界且具有平台合规风险 |

## 13. 完成定义

浏览器插件仅在满足以下全部条件后才可标记为已实现：

1. 有独立 Manifest V3 包，可在 Chrome/Edge 开发者模式安装。
2. 用户在 popup 中确认前，职位不会被保存或同步。
3. 仅读取用户当前已打开职位页的可见文本，且不读取 Cookie、登录态或隐藏数据。
4. 可以识别重复保存，网络失败不会静默丢失已确认操作。
5. 工作台能显示插件来源、保存时间和用户确认的状态。
6. 没有自动投递、职位抓取、批量采集或状态自动同步功能。
7. 具备单元、集成和端到端测试，并有权限与隐私回归测试。
