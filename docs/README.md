# ResumePro 文档索引

这里集中保存 ResumePro 个人版的当前使用说明、架构说明和历史规划资料。

## 当前文档

| 文档 | 内容 |
| --- | --- |
| [About](../ABOUT.md) | 产品背景、设计理念和能力边界 |
| [产品说明](../PRODUCT.md) | 目标用户、产品原则、已实现和不实现范围 |
| [功能状态](feature-status.md) | 当前各页面与功能的实际状态 |
| [用户指南](user-guide.md) | 从首次启动到完整求职流程的操作说明 |
| [AI 模型设置](ai-model-setup.md) | 提供商、Base URL、获取模型、密钥保护和常见错误 |
| [PDF 与 DOCX 导入](pdf-import.md) | 文件要求、识别流程、复核方法和限制 |
| [隐私与本地数据](privacy-and-data.md) | 数据存储、模型调用、备份和 Git 排除策略 |
| [系统架构](architecture.md) | 前端、本地 API、AI、文档解析和插件的数据流 |
| [故障排查](troubleshooting.md) | 启动、模型、PDF、导出、插件和存储问题 |
| [浏览器插件](../extension/README.md) | 插件安装、配对、采集和合规边界 |

## 历史规划文档

下列文件记录过往实现方案和阶段性差距分析，可能包含已经完成、取消或改变方向的内容。判断当前状态时，应以 [功能状态](feature-status.md)、源代码和测试为准。

- [个人版实现方案](personal-edition-implementation-plan.md)
- [个人版完成路线](personal-edition-completion-roadmap.md)
- [个人版剩余问题整改](personal-edition-remaining-gaps-remediation.md)
- [项目范围功能整改](project-wide-remaining-features-implementation-plan.md)
- [简历工作流功能计划](resume-workflow-remaining-features-plan.md)
- [三个工作流详细方案](three-workflows-detailed-implementation-plan.md)
- [浏览器插件差距与扩展计划](browser-extension-gap-and-expansion-plan.md)
- [早期技术设计](technical-design.md)

## 文档维护规则

1. 当前行为变化时，优先更新 README、功能状态和相关用户指南。
2. 不在文档中写入真实 API Key、口令、访问令牌、个人简历或 AI 对话。
3. 规划内容必须明确标注“计划”或“未实现”，不能写成当前已具备能力。
4. 删除功能时同步清理导航、用户指南、功能状态和故障排查中的入口。
5. 本地私有规划可以放在 `local-notes/`，该目录不会进入 Git。
