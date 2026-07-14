# 三项核心工作流未实现功能与详细实施方案（历史规划）

> 本文档用于早期页面完善，不是当前功能状态清单。请同时参阅 [功能状态](feature-status.md)。

> 范围：简历定制化引擎、简历 A/B 测试、面试复盘。
> 版本：个人本地版。
> 原则：所有创建、投递、同步和 AI 分析均由用户主动触发；不实现职位抓取、自动投递、外部平台状态同步、面试题库、Offer 对比、订阅支付或商用协作能力。

## 1. 代码核对结论

### 1.1 当前已经实现的能力

| 模块 | 已实现能力 | 代码依据 |
|---|---|---|
| 定制化 | 输入源简历、目标公司、岗位和 JD，生成摘要、关键词、匹配度和求职信草稿 | `src/api/index.ts` - `customizationApi.generate` |
| 定制化 | 从定制记录创建投递时，首次物化一份独立简历，并保存 `appliedResumeId` | `src/api/index.ts` - `customizationApi.createApplication` |
| A/B 测试 | 可以创建两份不同简历的对照测试 | `src/api/index.ts` - `abTestApi.create` |
| A/B 测试 | 可以手动记录事件，或按关联简历的投递状态同步投递、查看、面试、Offer 数据 | `src/api/index.ts` - `abTestApi.recordResult`、`syncFromApplications` |
| A/B 测试 | 每组至少 10 条样本，面试率差异不足 5 个百分点时不判胜负 | `src/utils/abTestMetrics.ts` |
| 面试复盘 | 支持关联投递、记录问题、回答、自评、反思、改进笔记和结果 | `src/views/personal/InterviewReviewPage.vue` |
| 面试复盘 | 通过/未通过可同步更新关联投递的本地状态 | `src/stores/app.ts` - `createInterviewReview`、`updateInterviewReview` |
| AI 调用时机 | 定制化和复盘分析只在用户点击按钮后调用 AI | 对应页面操作与 `src/api/index.ts` |

### 1.2 未实现功能总览

| 优先级 | 编号 | 未实现功能 | 主要风险 |
|---|---|---|---|
| P0 | A-01 | 投递记录缺少明确的 A/B 实验归属 | 同一简历参加多个实验时会重复统计 |
| P0 | A-02 | A/B 实验缺少时间、岗位、渠道范围 | 历史或无关投递污染实验结果 |
| P0 | A-03 | 手动计数与投递同步没有统一事件来源 | 同步会覆盖手动数值，无法审计来源 |
| P0 | A-04 | 复盘修改/删除后的投递状态回退策略缺失 | 可能覆盖用户后续手动修改的状态 |
| P1 | C-01 | 定制简历没有字段级差异预览 | 用户无法确认 AI 实际改动了什么 |
| P1 | C-02 | 定制记录没有审核生命周期 | 草稿、可用版本和废弃版本无法区分 |
| P1 | C-03 | 缺失关键词不能转为行动项 | 关键词仅展示，无法形成改进闭环 |
| P1 | R-01 | 复盘页面不能编辑完整记录 | 已有更新 API，但不能编辑题目、答案和行动 |
| P1 | R-02 | 复盘行动项没有截止日期、完成状态和提醒 | 改进笔记不能持续执行 |
| P1 | R-03 | 多轮面试与跨复盘薄弱点没有聚合视图 | 无法看到同一岗位的进展或重复短板 |
| P2 | Q-01 | A/B 结论没有统计置信度说明 | 小样本趋势可能被误读为可靠结论 |
| P2 | Q-02 | 三个模块的本地数据没有 schema 版本和导入预览 | 旧数据升级、手工导入时容易损坏关联 |
| P2 | Q-03 | AI 结果缺少生成元数据与采用记录 | 无法追溯模型、时间、输入范围和用户决策 |
| P2 | Q-04 | 这三个模块的部分 AI 调用仍在浏览器侧执行 | 依赖 CORS 与浏览器本地 Key，错误控制不统一 |
| P2 | Q-05 | 缺少端到端流程测试 | 构建通过不能证明核心用户流程可用 |

---

## 2. 阶段一：可靠的 A/B 实验归属与统计

### 2.1 目标

让每条投递记录可明确、唯一地归属于一个 A/B 实验及一个版本，避免以全局 `resumeId` 汇总造成的交叉污染。

### 2.2 数据模型变更

在 `src/types/index.ts` 中补充以下结构：

```ts
export interface ABTestScope {
  startDate: string
  endDate?: string
  targetPosition?: string
  channels?: string[]
}

export interface ABTestAssignment {
  testId: string
  variant: 'A' | 'B'
  assignedAt: string
}

export interface ABTestEvent {
  id: string
  testId: string
  applicationId?: string
  variant: 'A' | 'B'
  event: 'sent' | 'viewed' | 'interviewed' | 'offered'
  source: 'application_sync' | 'manual'
  occurredAt: string
}
```

字段调整：

```ts
// Application 新增
abTestAssignment?: ABTestAssignment

// ABTestVariant 新增
scope: ABTestScope
events: ABTestEvent[]
endedReason?: string
```

约束：

1. 一条投递最多拥有一个 `abTestAssignment`。
2. `application.resumeId` 必须与所选 A/B 版本的 `resumeId` 一致。
3. 实验状态为 `paused` 或 `completed` 时，不允许新增归属；已有数据继续保留。
4. 选择实验时，候选项只展示状态为 `running`、范围匹配且简历匹配的实验。

### 2.3 页面与交互改动

#### 投递管理页

在投递详情中增加“实验归属”区块：

- 未归属：显示“未纳入实验”。
- 已归属：显示测试名称、版本 A/B、纳入时间。
- 操作：`纳入实验`、`移出实验`。
- 选择前弹出确认：说明该投递只会被计入一个实验。

#### A/B 测试页

新建实验表单增加：

- 开始日期，必填，默认当天。
- 结束日期，可选。
- 目标岗位，可选，用于提醒用户保持样本可比性。
- 渠道筛选，可多选。
- 实验假设，必填，例如“将项目成果从职责描述改为量化结果可提高面试率”。
- 变量说明，必填，只允许填写一个主要变更变量。

测试卡片增加：

- 样本纳入规则摘要。
- `运行中 / 已暂停 / 已完成` 状态标签。
- 暂停、恢复、完成操作；完成时填写结束原因。
- 事件来源摘要：自动同步事件数、手动事件数。

### 2.4 统计计算方案

禁止将“手动加一”直接写入 `stats`。改为以 `events` 为唯一来源计算：

```ts
function computeStats(events: ABTestEvent[], variant: 'A' | 'B') {
  const variantEvents = events.filter((event) => event.variant === variant)
  return {
    sent: variantEvents.filter((event) => event.event === 'sent').length,
    viewed: variantEvents.filter((event) => event.event === 'viewed').length,
    interviewed: variantEvents.filter((event) => event.event === 'interviewed').length,
    offered: variantEvents.filter((event) => event.event === 'offered').length,
  }
}
```

同步规则：

1. 找到属于当前实验的投递。
2. 从投递的当前状态和状态历史生成确定性事件。
3. 用 `testId + applicationId + event` 去重。
4. 仅更新 `source === 'application_sync'` 的事件，不删除手动事件。
5. 重新计算统计值和结论。

### 2.5 结论与置信度

第一版保留现有经验阈值，但增加明确文案：

- 每组少于 10 条：`样本不足，仅供观察`。
- 两组均达标且差异小于 5 个百分点：`未观察到足够差异，建议继续采样`。
- 差异达到阈值：`当前方向性领先，不代表绝对因果`。

第二版再引入 Wilson 区间或 Beta-Binomial 概率。个人版无需承诺统计显著性，只需避免夸大结论。

### 2.6 验收标准

- 同一份简历参与多项实验时，一条投递只出现在用户明确指定的实验中。
- 暂停后新增投递无法纳入该实验。
- 同步不会覆盖手动事件。
- 刷新页面或重新导入数据后，统计结果稳定且可解释。

---

## 3. 阶段二：定制化简历的审阅与转化闭环

### 3.1 目标

将“生成一次结果”升级为“审阅、确认、使用、观察转化”的闭环；源简历始终不可被 AI 静默覆盖。

### 3.2 数据模型变更

```ts
export interface ResumeDiffItem {
  path: string
  type: 'added' | 'removed' | 'changed'
  before?: string
  after?: string
}

export interface KeywordAction {
  keyword: string
  decision: 'add_evidence' | 'not_applicable' | 'defer'
  evidence?: string
  updatedAt: string
}

// ResumeCustomization 新增
status: 'draft' | 'approved' | 'archived'
approvedAt?: string
reviewNote?: string
diff?: ResumeDiffItem[]
keywordActions?: KeywordAction[]
```

### 3.3 `resumeDiff` 工具

新增 `src/utils/resumeDiff.ts`：

1. 比较 `basicInfo.summary`。
2. 比较 `skills.technical` 与 `skills.soft`，输出新增和移除项。
3. 对 `experience[].bullets`、`projects[].description/result` 按索引和文本进行比较。
4. 只输出可读文字，不保存原始复杂对象引用。
5. 最大 diff 项数设为 100，避免极长简历造成渲染卡顿。

返回示例：

```ts
[
  {
    path: 'basicInfo.summary',
    type: 'changed',
    before: '负责前端开发',
    after: '负责核心业务前端开发，页面性能提升 35%'
  },
  { path: 'skills.technical', type: 'added', after: 'TypeScript' }
]
```

### 3.4 页面改动

#### 定制详情

新增三个标签页：

| 标签 | 内容 |
|---|---|
| 概览 | 摘要、匹配度、关键词、求职信草稿 |
| 改动对比 | 源内容与定制内容的字段级 diff，按新增/修改/移除着色 |
| 使用效果 | 关联简历、关联投递清单、各状态数量和转化漏斗 |

#### 生命周期操作

- 草稿：`确认可用`、`继续修改`、`归档`。
- 已确认：`保存为独立简历`、`创建手动投递`、`纳入 A/B 实验`、`归档`。
- 已归档：只读，可恢复为草稿；默认不出现在新建投递选择器中。

#### 缺失关键词行动项

每个关键词提供三个选择：

- `补充证据`：填写真实项目、经历或证书证据。
- `不适用`：填写原因，避免把不具备的技能写入简历。
- `暂缓`：保留待办状态。

禁止逻辑：不能因为关键词存在于 JD 中就自动写入用户简历。

### 3.5 验收标准

- 用户能清楚看到定制版与源简历的具体差异。
- 未确认的草稿不能被纳入 A/B 实验。
- 每个缺失关键词都有显式处理结果。
- “使用效果”只展示本地手动投递数据，不读取外部招聘平台。

---

## 4. 阶段三：可编辑、可行动的面试复盘

### 4.1 目标

支持完善历史复盘、追踪下一次行动、聚合同一投递的多轮面试，并避免复盘编辑错误覆盖用户手动设置的投递状态。

### 4.2 数据模型变更

```ts
export interface InterviewActionItem {
  id: string
  text: string
  dueDate?: string
  completedAt?: string
  createdAt: string
}

export interface InterviewStatusSync {
  applicationId: string
  previousStatus: ApplicationStatus
  writtenStatus: ApplicationStatus
  reviewId: string
  changedAt: string
}

// InterviewReview 新增
actions: InterviewActionItem[]
statusSync?: InterviewStatusSync
updatedAt: string
```

### 4.3 编辑复盘

在复盘详情中增加 `编辑复盘`：

1. 复用新建表单，预填所有字段。
2. 支持编辑公司、岗位、关联投递、日期、轮次、类型、问题、回答、标签、自评、反思和行动项。
3. 保存时调用已有 `updateInterviewReview`，但在 API 层补齐输入校验。
4. 问题列表采用临时编辑态，用户点击保存才写入 localStorage。
5. 删除问题时要求确认，避免误删回答内容。

### 4.4 投递状态回退策略

创建或更新复盘结果时：

1. 获取关联投递当前状态，写入 `statusSync.previousStatus`。
2. 将通过映射到 `interviewing`，未通过映射到 `rejected`。
3. 写入 `statusSync.writtenStatus` 与更新时间。

当复盘改为待定、删除或改绑投递时：

1. 仅在投递当前状态仍等于 `writtenStatus` 时恢复 `previousStatus`。
2. 若投递状态在之后被用户手动改动，显示“状态已被手动修改，未自动回退”。
3. 不自动把“通过”改为 `offer`，Offer 状态必须由用户在投递管理中明确选择。

### 4.5 行动项与洞察

#### 行动项

- 从现有改进笔记迁移出一条默认行动项，原始笔记仍保留。
- 支持新增、完成、取消、设置截止日。
- 可选地接入现有本地提醒能力，但必须由用户点击创建提醒。

#### 多轮与薄弱点视图

新增只读“复盘洞察”区域：

- 按 `applicationId` 聚合显示第几轮、每轮结果和平均自评。
- 按问题 `tags` 统计出现次数、平均自评和最近出现时间。
- 展示前三个高频薄弱标签与未完成行动数。
- “分析最近 N 条复盘”按钮必须显示将发送给 AI 的记录数量和时间范围；点击后才调用 AI。

### 4.6 验收标准

- 可完整编辑一条历史复盘并在刷新后保留。
- 改为待定或删除复盘不会覆盖后续人工修改的投递状态。
- 行动项可完成，并能选择性创建本地提醒。
- 同一投递的多轮复盘可以按时间顺序阅读。

---

## 5. 阶段四：个人版数据质量、AI 追溯与测试

### 5.1 本地数据版本化

导出格式改为：

```json
{
  "schemaVersion": 2,
  "exportedAt": "2026-07-13T00:00:00.000Z",
  "domains": {
    "customizations": [],
    "abTests": [],
    "interviewReviews": []
  }
}
```

导入步骤：

1. 校验文件大小、JSON 格式和 `schemaVersion`。
2. 对每个领域执行运行时字段校验。
3. 检查关联的 `resumeId`、`applicationId` 是否存在。
4. 先展示新增、更新、跳过、错误四类预览。
5. 用户选择领域并确认后才写入 localStorage。
6. 保留一次导入前快照，允许本次操作撤销。

### 5.2 AI 可追溯性与边界

每次 AI 生成保存最小元数据：

```ts
interface AiGenerationMeta {
  generatedAt: string
  feature: 'customization' | 'interview_review'
  modelName?: string
  inputSummary: string
  adoptedAt?: string
}
```

注意：不保存 API Key，不在日志、页面或导出文件中输出密钥。

后续迁移路线：

1. 在后端新增定制化与复盘 AI 路由。
2. 后端读取已配置的模型服务，统一处理超时、限流、非 JSON 响应和错误文案。
3. 前端只调用本站 API，不再直接使用浏览器侧 `callLLM()`。
4. 未配置模型时显示明确提示，不生成伪造结果。

### 5.3 测试方案

| 层级 | 必测场景 |
|---|---|
| 单元测试 | diff 结果、关键词决策、A/B 归属过滤、事件去重、统计计算、状态回退 |
| 组件测试 | 空态引导、同一简历不能同时选为 A/B、草稿不可纳入实验、表单校验 |
| 端到端测试 | 定制草稿 → 确认版本 → 创建投递 → 纳入实验 → 更新状态 → 同步统计 → 新建/编辑复盘 |
| 数据迁移测试 | 旧数据兼容、缺字段默认值、无效引用提示、错误文件拒绝、撤销导入 |

## 6. 推荐实施顺序

| 迭代 | 工作内容 | 完成定义 |
|---|---|---|
| Iteration 1 | A/B 实验归属、范围、状态与事件模型 | 不发生跨实验统计污染 |
| Iteration 2 | 定制 diff、生命周期、关键词行动项、效果视图 | 定制结果可审阅、可确认、可追踪 |
| Iteration 3 | 复盘完整编辑、行动项和状态回退 | 复盘形成可执行的改善闭环 |
| Iteration 4 | 数据版本化、AI 元数据、端到端测试 | 本地数据可恢复，主流程可自动验证 |

## 7. 明确不实施项

- 不抓取招聘网站职位、页面内容或用户浏览行为。
- 不自动填写、点击或提交任何招聘平台表单。
- 不从招聘平台、邮箱或第三方服务自动同步投递状态。
- 不恢复面试题库和 Offer 对比。
- 不增加商用版、订阅、支付、团队协作、MFA、Redis 黑名单或自动备份。
