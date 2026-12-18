import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: () => import('@/views/personal/PersonalLayout.vue'),
      children: [
        { path: '', name: 'workspace', component: () => import('@/views/personal/WorkspacePage.vue') },
        { path: 'demo', name: 'demo', component: () => import('@/views/personal/WorkspacePage.vue') },
        { path: 'tracking/:applicationId/resume', name: 'submission', component: () => import('@/views/personal/WorkspacePage.vue') },
        { path: 'resumes', name: 'resumes', component: () => import('@/views/personal/ResumeManagementPage.vue') },
        { path: 'quick-create', name: 'quick-create', component: () => import('@/views/personal/QuickCreateResumePage.vue') },
        { path: 'chat', name: 'Chat', component: () => import('@/views/personal/ChatPage.vue'), meta: { title: 'AI 对话' } },
        { path: 'model', name: 'model', component: () => import('@/views/personal/ModelConfigPage.vue') },
        { path: 'tracking', name: 'tracking', component: () => import('@/views/personal/TrackingPage.vue') },
        { path: 'interview', name: 'interview', component: () => import('@/views/personal/InterviewPage.vue') },
        { path: 'favorites', name: 'favorites', component: () => import('@/views/personal/FavoritesPage.vue') },
        { path: 'cover-letter', name: 'cover-letter', component: () => import('@/views/personal/CoverLetterPage.vue') },
        { path: 'versions', name: 'versions', component: () => import('@/views/personal/VersionsPage.vue') },
        { path: 'ats', name: 'ats', component: () => import('@/views/personal/ATSPage.vue') },
        { path: 'data', name: 'data', component: () => import('@/views/personal/DataPage.vue') },
        { path: 'analytics', name: 'analytics', component: () => import('@/views/personal/AnalyticsPage.vue') },
        { path: 'customization', name: 'customization', component: () => import('@/views/personal/CustomizationPage.vue') },
        { path: 'ab-test', name: 'ab-test', component: () => import('@/views/personal/ABTestPage.vue') },
        { path: 'interview-review', name: 'interview-review', component: () => import('@/views/personal/InterviewReviewPage.vue') },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/',
    },
  ],
})

export default router
