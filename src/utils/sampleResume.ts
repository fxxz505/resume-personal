import type { ResumeContent } from '@/types'

// Fictional data. Never seed the user's resume library on page load.
export const sampleResume: ResumeContent = {
  basicInfo: {
    name: '林知夏', email: 'zhixia@example.com', phone: '', location: '杭州',
    summary: '前端工程师，专注于企业协作工具。熟悉从需求梳理、组件设计到上线监控的完整流程，关注复杂表单的可用性与数据可靠性。',
  },
  experience: [{
    company: '云杉协作科技', position: '前端工程师', startDate: '2022-07', endDate: '至今',
    bullets: [
      '负责订单与库存工作台，和仓库运营团队梳理异常订单处理路径，将常用操作从五步缩短到两步。',
      '为批量导入增加逐行校验和失败重试，支持用户只修正错误行，保留已确认的修改。',
    ],
  }],
  projects: [{
    name: '供应链异常看板', role: '前端负责人',
    description: '把分散在三个系统的履约异常整理为统一队列，支持按仓库、负责人和超时状态筛选。',
    result: '通过分段渲染与按需加载，将首屏可交互时间从 3.2 秒降至 1.5 秒。',
    techStack: ['Vue 3', 'TypeScript', 'ECharts'],
  }],
  education: [{ school: '南溪大学', major: '软件工程', degree: '本科', startDate: '2018-09', endDate: '2022-06' }],
  skills: { technical: ['Vue 3', 'TypeScript', 'Node.js', 'Playwright'], soft: ['跨团队协作', '用户访谈'] },
  sectionOrder: ['experience', 'projects', 'education', 'skills'],
}
