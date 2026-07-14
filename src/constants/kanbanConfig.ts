import type { ApplicationStatus } from '@/types'

// 看板状态配置（投递追踪页面使用）
export const kanbanStatusConfig: Record<ApplicationStatus, { title: string; color: string; bgColor: string }> = {
  pending: { title: '待投递', color: 'text-gray-600', bgColor: 'bg-gray-100' },
  applied: { title: '已投递', color: 'text-blue-600', bgColor: 'bg-blue-50' },
  viewed: { title: '已查看', color: 'text-cyan-600', bgColor: 'bg-cyan-50' },
  interviewing: { title: '面试中', color: 'text-amber-600', bgColor: 'bg-amber-50' },
  offer: { title: 'Offer', color: 'text-green-600', bgColor: 'bg-green-50' },
  rejected: { title: '已拒绝', color: 'text-red-500', bgColor: 'bg-red-50' },
  expired: { title: '已过期', color: 'text-gray-400', bgColor: 'bg-gray-50' },
}
