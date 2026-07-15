<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowLeft, ArrowRight, Loader2, Plus, Sparkles, X } from 'lucide-vue-next'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import type { ProjectItem, ResumeContent } from '@/types'

const router = useRouter()
const store = useAppStore()
const toast = useToast()
const step = ref(0)
const isExpanding = ref(false)
const isSaving = ref(false)
const expandedProject = ref<ProjectItem | null>(null)

const targetPositions = ['前端开发', '后端开发', '产品经理', '数据分析', '算法工程师', '运营/市场', '设计师', '其他岗位']
const industries = ['互联网/软件', '人工智能', '金融科技', '智能制造', '教育', '消费/零售', '医疗健康', '其他行业']
const identities = ['应届毕业生', '在校实习', '1-3 年经验', '3 年以上经验', '转行求职']
const availabilityOptions = ['立即到岗', '两周内到岗', '一个月内到岗', '可协商']
const degreeOptions = ['大专', '本科', '硕士', '博士', '其他']
const academicPerformanceOptions = ['GPA 3.8/4.0 及以上', 'GPA 3.5-3.79/4.0', '专业前 5%', '专业前 10%', '专业前 20%', '成绩良好', '暂不展示']
const languageOptions = ['英语 CET-4', '英语 CET-6', '雅思', '托福', '日语', '韩语', '其他语言']
const certificateOptions = ['计算机二级', '软考', 'PMP', '教师资格证', 'CPA/ACCA', '驾照', '暂无']
const skillOptions = ['Vue', 'React', 'TypeScript', 'JavaScript', 'Python', 'Java', 'SQL', 'Node.js', 'Figma', 'Excel', '数据分析', '用户研究', '项目管理', '沟通协作']
const softSkillOptions = ['学习能力', '沟通协作', '逻辑分析', '执行力', '责任心', '主动性']
const stepTitles = ['求职目标', '个人信息', '教育亮点', '技能资格', '经历项目', '确认创建']

const form = reactive({
  targetPosition: '', targetIndustry: '', identity: '', availability: '', location: '',
  name: '', phone: '', email: '', portfolioLink: '',
  degree: '', school: '', major: '', educationStart: '', graduation: '', gpa: '', courses: '', honors: [] as string[], customHonor: '',
  technicalSkills: [] as string[], softSkills: [] as string[], certifications: [] as string[], languages: [] as string[], customSkill: '', customCertification: '', customLanguage: '',
  experienceType: '', company: '', internshipPosition: '', internshipStart: '', internshipEnd: '', internshipFocus: '', internshipResult: '',
  projectTopic: '', projectRole: '', projectBackground: '', projectContribution: '', projectTechStack: '', projectLink: '', projectResult: '',
  selfIntroduction: '',
})

const customTechnicalSkills = computed(() => form.technicalSkills.filter(item => !skillOptions.includes(item)))
const customLanguages = computed(() => form.languages.filter(item => !languageOptions.includes(item)))
const customCertifications = computed(() => form.certifications.filter(item => !certificateOptions.includes(item)))
const canContinue = computed(() => {
  if (step.value === 0) return Boolean(form.targetPosition && form.targetIndustry && form.identity && form.availability)
  if (step.value === 1) return Boolean(form.name.trim() && (form.phone.trim() || form.email.trim()))
  if (step.value === 2) return Boolean(form.degree && form.school.trim() && form.major.trim())
  if (step.value === 4) return form.experienceType === 'internship'
    ? Boolean(form.company.trim() && form.internshipPosition.trim() && form.internshipFocus.trim())
    : Boolean(form.experienceType && form.projectTopic.trim())
  return true
})

function toggle(list: string[], value: string) {
  const index = list.indexOf(value)
  if (index >= 0) list.splice(index, 1)
  else list.push(value)
}
function addValue(list: string[], value: string) {
  const trimmed = value.trim()
  if (trimmed && !list.includes(trimmed)) list.push(trimmed)
}
function removeValue(list: string[], value: string) {
  const index = list.indexOf(value)
  if (index >= 0) list.splice(index, 1)
}
function addHonor() {
  const value = form.customHonor.trim()
  if (value && !form.honors.includes(value)) form.honors.push(value)
  form.customHonor = ''
}
function splitValues(value: string) {
  return value.split(/[、,，]/).map(item => item.trim()).filter(Boolean)
}
function buildProject(): ProjectItem | null {
  if (form.experienceType === 'internship') return null
  if (expandedProject.value) {
    const enteredTechStack = splitValues(form.projectTechStack)
    return {
      ...expandedProject.value,
      techStack: enteredTechStack.length ? enteredTechStack : expandedProject.value.techStack,
      link: form.projectLink.trim(),
      result: form.projectResult.trim() || expandedProject.value.result,
    }
  }
  return {
    name: form.projectTopic.trim(), role: form.projectRole.trim() || '项目成员',
    description: [form.projectBackground, form.projectContribution].filter(Boolean).join('；') || '请在工作台补充项目背景、个人职责和技术实现。',
    result: form.projectResult.trim() || '请补充可核实的项目结果或个人贡献。',
    techStack: splitValues(form.projectTechStack), link: form.projectLink.trim(),
  }
}
async function expandProjectWithAi() {
  if (!form.projectTopic.trim()) return toast.error('请先填写项目主题')
  isExpanding.value = true
  try {
    expandedProject.value = await store.expandQuickProject({
      topic: form.projectTopic,
      targetPosition: form.targetPosition,
      skills: form.technicalSkills,
      projectRole: form.projectRole,
      projectBackground: form.projectBackground,
      projectContribution: form.projectContribution,
      projectTechStack: form.projectTechStack,
      projectResult: form.projectResult,
    })
    toast.success('AI 项目草稿已生成，请在创建前核对真实性')
  } catch (error: any) {
    toast.error(error?.message || '项目扩展失败，请检查 AI 设置后重试')
  } finally { isExpanding.value = false }
}
function buildContent(): ResumeContent {
  const project = buildProject()
  const summary = form.selfIntroduction.trim() || `面向${form.targetPosition}岗位，具备${form.technicalSkills.slice(0, 4).join('、') || '相关'}能力，可${form.availability}。`
  return {
    basicInfo: { name: form.name.trim(), phone: form.phone.trim(), email: form.email.trim(), location: form.location.trim(), summary, links: form.portfolioLink.trim() ? [form.portfolioLink.trim()] : [] },
    education: [{ school: form.school.trim(), major: form.major.trim(), degree: form.degree, startDate: form.educationStart.trim(), endDate: form.graduation.trim(), gpa: form.gpa === '暂不展示' ? '' : form.gpa, courses: splitValues(form.courses), honors: form.honors.join('、') }],
    experience: form.experienceType === 'internship' ? [{ company: form.company.trim(), position: form.internshipPosition.trim(), startDate: form.internshipStart.trim(), endDate: form.internshipEnd.trim(), bullets: [form.internshipFocus, form.internshipResult].map(item => item.trim()).filter(Boolean) }] : [],
    projects: project ? [project] : [],
    skills: { technical: [...form.technicalSkills], soft: [...form.softSkills] },
    certifications: form.certifications.filter(item => item !== '暂无'), languages: [...form.languages],
  }
}
async function createResume() {
  isSaving.value = true
  try {
    const resume = await store.createQuickResume({ title: `${form.name.trim()}-${form.targetPosition}`, targetIndustry: form.targetIndustry, targetPosition: form.targetPosition, content: buildContent() })
    await router.push({ path: '/', query: { resumeId: resume.id } })
  } catch (error: any) {
    toast.error(error?.message || '创建失败，请稍后重试')
  } finally { isSaving.value = false }
}

/** Generate a fuller editable draft from the confirmed questionnaire facts. */
async function generateCompleteResume() {
  isSaving.value = true
  try {
    const resumeFacts = buildContent()
    const resume = await store.generateResume({
      name: form.name,
      targetPosition: form.targetPosition,
      existingSkills: form.technicalSkills,
      resumeFacts,
    })
    await router.push({ path: '/', query: { resumeId: resume.id } })
  } catch (error: any) {
    toast.error(error?.message || 'AI 生成失败，请检查模型配置后重试')
  } finally { isSaving.value = false }
}
</script>

<template>
  <section class="min-h-full bg-gray-50 px-4 py-6 sm:px-6">
    <div class="mx-auto max-w-4xl">
      <button class="mb-5 inline-flex items-center gap-1 text-xs text-gray-500 hover:text-personal-700" @click="router.push('/')"><ArrowLeft class="h-3.5 w-3.5" /> 返回工作台</button>
      <div class="rounded-xl border border-gray-200 bg-white p-5 shadow-sm sm:p-7">
        <div class="flex flex-col justify-between gap-4 border-b border-gray-100 pb-5 sm:flex-row sm:items-end"><div><p class="text-xs font-medium text-personal-700">QUICK RESUME</p><h1 class="mt-1 text-xl font-bold text-gray-900">快速创建简历</h1><p class="mt-1 text-sm text-gray-500">分步补齐关键信息；选择题优先，真实细节再用自己的话填写。</p></div><span class="rounded-full bg-personal-50 px-3 py-1 text-xs font-medium text-personal-700">第 {{ step + 1 }} / {{ stepTitles.length }} 步</span></div>
        <ol class="mt-6 grid grid-cols-3 gap-2 sm:grid-cols-6" aria-label="创建进度"><li v-for="(title, index) in stepTitles" :key="title"><div class="h-1 rounded" :class="index <= step ? 'bg-personal-600' : 'bg-gray-100'" /><p class="mt-2 truncate text-[11px]" :class="index === step ? 'font-medium text-personal-700' : 'text-gray-400'">{{ title }}</p></li></ol>
        <div class="py-7">
          <div v-if="step === 0" class="space-y-6"><div><h2 class="section-title">你想投递什么方向？</h2><p class="section-help">这些选择会决定生成简历的标题与叙述重点。</p></div><div><p class="question-label">目标岗位 <span class="required">*</span></p><div class="choice-list"><button v-for="item in targetPositions" :key="item" class="choice-chip" :class="form.targetPosition === item && 'choice-chip-active'" @click="form.targetPosition = item">{{ item }}</button></div></div><div><p class="question-label">目标行业 <span class="required">*</span></p><div class="choice-list"><button v-for="item in industries" :key="item" class="choice-chip" :class="form.targetIndustry === item && 'choice-chip-active'" @click="form.targetIndustry = item">{{ item }}</button></div></div><div><p class="question-label">求职身份 <span class="required">*</span></p><div class="choice-list"><button v-for="item in identities" :key="item" class="choice-chip" :class="form.identity === item && 'choice-chip-active'" @click="form.identity = item">{{ item }}</button></div></div><div><p class="question-label">到岗状态 <span class="required">*</span></p><div class="choice-list"><button v-for="item in availabilityOptions" :key="item" class="choice-chip" :class="form.availability === item && 'choice-chip-active'" @click="form.availability = item">{{ item }}</button></div></div></div>
          <div v-else-if="step === 1" class="space-y-6"><div><h2 class="section-title">怎么联系你？</h2><p class="section-help">至少留一种联系方式；作品集链接会直接展示在简历抬头。</p></div><div class="grid gap-4 sm:grid-cols-2"><label class="field-label">姓名 <span class="required">*</span><input v-model="form.name" class="field-input" placeholder="例如：张三" /></label><label class="field-label">期望工作城市<input v-model="form.location" class="field-input" placeholder="例如：上海" /></label><label class="field-label">手机号<input v-model="form.phone" class="field-input" placeholder="例如：13800000000" /></label><label class="field-label">邮箱<input v-model="form.email" type="email" class="field-input" placeholder="例如：name@example.com" /></label><label class="field-label sm:col-span-2">作品集 / GitHub / LinkedIn<input v-model="form.portfolioLink" class="field-input" placeholder="有则填写一个最能代表自己的链接" /></label></div></div>
          <div v-else-if="step === 2" class="space-y-6"><div><h2 class="section-title">教育经历有哪些亮点？</h2><p class="section-help">课程、成绩和荣誉均选填；只填写可核实的信息。</p></div><div><p class="question-label">最高学历 <span class="required">*</span></p><div class="choice-list"><button v-for="item in degreeOptions" :key="item" class="choice-chip" :class="form.degree === item && 'choice-chip-active'" @click="form.degree = item">{{ item }}</button></div></div><div class="grid gap-4 sm:grid-cols-2"><label class="field-label">学校 <span class="required">*</span><input v-model="form.school" class="field-input" placeholder="例如：XX大学" /></label><label class="field-label">专业 <span class="required">*</span><input v-model="form.major" class="field-input" placeholder="例如：计算机科学与技术" /></label><label class="field-label">入学时间<input v-model="form.educationStart" class="field-input" placeholder="例如：2022-09" /></label><label class="field-label">毕业时间<input v-model="form.graduation" class="field-input" placeholder="例如：2026-06" /></label></div><div><p class="question-label">GPA / 排名</p><div class="choice-list"><button v-for="item in academicPerformanceOptions" :key="item" class="choice-chip" :class="form.gpa === item && 'choice-chip-active'" @click="form.gpa = item">{{ item }}</button></div></div><label class="field-label">核心课程<input v-model="form.courses" class="field-input" placeholder="用逗号分隔，例如：数据结构、数据库" /></label><div><p class="question-label">奖项 / 荣誉</p><div class="mt-2 flex gap-2"><input v-model="form.customHonor" class="field-input mt-0" placeholder="输入一条真实奖项或荣誉" @keydown.enter.prevent="addHonor" /><button type="button" class="btn-personal-outline shrink-0 text-xs" @click="addHonor">添加</button></div><div v-if="form.honors.length" class="selected-list"><span v-for="item in form.honors" :key="item" class="selected-chip">{{ item }}<button type="button" :aria-label="`删除 ${item}`" @click="removeValue(form.honors, item)"><X class="h-3 w-3" /></button></span></div></div></div>
          <div v-else-if="step === 3" class="space-y-6"><div><h2 class="section-title">你有哪些能力与资格？</h2><p class="section-help">优先点选，只有列表没有的内容再补充。</p></div><div><p class="question-label">技术 / 专业技能</p><div class="choice-list"><button v-for="item in skillOptions" :key="item" class="choice-chip" :class="form.technicalSkills.includes(item) && 'choice-chip-active'" @click="toggle(form.technicalSkills, item)">{{ item }}</button></div><div class="mt-3 flex gap-2"><input v-model="form.customSkill" class="field-input mt-0" placeholder="补充其他真实技能" @keydown.enter.prevent="addValue(form.technicalSkills, form.customSkill); form.customSkill = ''" /><button type="button" class="btn-personal-outline shrink-0 text-xs" @click="addValue(form.technicalSkills, form.customSkill); form.customSkill = ''">添加</button></div><div v-if="customTechnicalSkills.length" class="selected-list"><span v-for="item in customTechnicalSkills" :key="item" class="selected-chip">{{ item }}<button type="button" :aria-label="`删除 ${item}`" @click="removeValue(form.technicalSkills, item)"><X class="h-3 w-3" /></button></span></div></div><div><p class="question-label">个人优势</p><div class="choice-list"><button v-for="item in softSkillOptions" :key="item" class="choice-chip" :class="form.softSkills.includes(item) && 'choice-chip-active'" @click="toggle(form.softSkills, item)">{{ item }}</button></div></div><div><p class="question-label">语言能力</p><div class="choice-list"><button v-for="item in languageOptions" :key="item" class="choice-chip" :class="form.languages.includes(item) && 'choice-chip-active'" @click="toggle(form.languages, item)">{{ item }}</button></div><div class="mt-3 flex gap-2"><input v-model="form.customLanguage" class="field-input mt-0" placeholder="补充语言与水平" @keydown.enter.prevent="addValue(form.languages, form.customLanguage); form.customLanguage = ''" /><button type="button" class="btn-personal-outline shrink-0 text-xs" @click="addValue(form.languages, form.customLanguage); form.customLanguage = ''">添加</button></div><div v-if="customLanguages.length" class="selected-list"><span v-for="item in customLanguages" :key="item" class="selected-chip">{{ item }}<button type="button" :aria-label="`删除 ${item}`" @click="removeValue(form.languages, item)"><X class="h-3 w-3" /></button></span></div></div><div><p class="question-label">证书</p><div class="choice-list"><button v-for="item in certificateOptions" :key="item" class="choice-chip" :class="form.certifications.includes(item) && 'choice-chip-active'" @click="toggle(form.certifications, item)">{{ item }}</button></div><div class="mt-3 flex gap-2"><input v-model="form.customCertification" class="field-input mt-0" placeholder="补充其他证书" @keydown.enter.prevent="addValue(form.certifications, form.customCertification); form.customCertification = ''" /><button type="button" class="btn-personal-outline shrink-0 text-xs" @click="addValue(form.certifications, form.customCertification); form.customCertification = ''">添加</button></div><div v-if="customCertifications.length" class="selected-list"><span v-for="item in customCertifications" :key="item" class="selected-chip">{{ item }}<button type="button" :aria-label="`删除 ${item}`" @click="removeValue(form.certifications, item)"><X class="h-3 w-3" /></button></span></div></div></div>
          <div v-else-if="step === 4" class="space-y-6"><div><h2 class="section-title">用经历或项目证明自己</h2><p class="section-help">没有实习时，可填写真实项目主题，再主动让 AI 生成可编辑草稿。</p></div><div class="choice-list"><button v-for="item in [{ value: 'internship', label: '有实习 / 工作经历' }, { value: 'project', label: '没有实习，但有项目' }, { value: 'none', label: '暂无实习和项目' }]" :key="item.value" class="choice-chip" :class="form.experienceType === item.value && 'choice-chip-active'" @click="form.experienceType = item.value; expandedProject = null">{{ item.label }}</button></div><template v-if="form.experienceType === 'internship'"><div class="grid gap-4 sm:grid-cols-2"><label class="field-label">公司 / 组织 <span class="required">*</span><input v-model="form.company" class="field-input" /></label><label class="field-label">岗位 <span class="required">*</span><input v-model="form.internshipPosition" class="field-input" /></label><label class="field-label">开始时间<input v-model="form.internshipStart" class="field-input" /></label><label class="field-label">结束时间<input v-model="form.internshipEnd" class="field-input" /></label></div><label class="field-label">你的真实职责 <span class="required">*</span><textarea v-model="form.internshipFocus" rows="3" class="field-input" /></label><label class="field-label">可核实成果<input v-model="form.internshipResult" class="field-input" /></label></template><template v-else-if="form.experienceType"><div class="grid gap-4 sm:grid-cols-2"><label class="field-label">项目主题 <span class="required">*</span><input v-model="form.projectTopic" class="field-input" /></label><label class="field-label">你的角色<input v-model="form.projectRole" class="field-input" /></label><label class="field-label sm:col-span-2">项目背景<textarea v-model="form.projectBackground" rows="2" class="field-input" /></label><label class="field-label sm:col-span-2">具体贡献<textarea v-model="form.projectContribution" rows="2" class="field-input" /></label><label class="field-label">技术栈<input v-model="form.projectTechStack" class="field-input" /></label><label class="field-label">项目链接<input v-model="form.projectLink" class="field-input" /></label><label class="field-label sm:col-span-2">可核实成果<input v-model="form.projectResult" class="field-input" /></label></div><div class="rounded-lg border border-dashed border-personal-300 bg-personal-50/50 p-4"><button type="button" class="btn-personal text-xs" :disabled="isExpanding || !form.projectTopic.trim()" @click="expandProjectWithAi"><Loader2 v-if="isExpanding" class="h-3.5 w-3.5 animate-spin" /><Sparkles v-else class="h-3.5 w-3.5" /> AI 扩展项目</button><div v-if="expandedProject" class="mt-4 rounded-md bg-white p-3 text-sm"><p class="font-semibold">{{ expandedProject.name }} · {{ expandedProject.role }}</p><p class="mt-2 whitespace-pre-line text-gray-600">{{ expandedProject.description }}</p><p v-if="expandedProject.techStack?.length" class="mt-3 text-xs text-gray-500">技术栈：{{ expandedProject.techStack.join('、') }}</p><p v-if="expandedProject.result" class="mt-2 whitespace-pre-line text-gray-600">成果：{{ expandedProject.result }}</p></div></div></template></div>
          <div v-else class="space-y-5"><div><h2 class="section-title">补充个人介绍并确认</h2><p class="section-help">可用 2-3 句概括方向、优势和目标。</p></div><label class="field-label">自我介绍<textarea v-model="form.selfIntroduction" rows="4" class="field-input" /></label><div class="grid gap-3 rounded-lg border border-gray-200 bg-gray-50 p-4 text-sm sm:grid-cols-2"><div><p class="summary-label">目标方向</p><p class="summary-value">{{ form.targetIndustry }} / {{ form.targetPosition }}</p></div><div><p class="summary-label">教育</p><p class="summary-value">{{ form.school }} · {{ form.major }} · {{ form.degree }}</p></div><div><p class="summary-label">技能与资格</p><p class="summary-value">{{ form.technicalSkills.join('、') || '待后续补充' }}</p></div><div><p class="summary-label">奖项 / 荣誉</p><p class="summary-value">{{ form.honors.join('、') || '待后续补充' }}</p></div></div></div>
        </div>
        <div class="flex items-center justify-between border-t border-gray-100 pt-5"><button v-if="step > 0" class="btn-personal-outline text-xs" @click="step--"><ArrowLeft class="h-3.5 w-3.5" /> 上一步</button><span v-else /><button v-if="step < stepTitles.length - 1" class="btn-personal text-xs" :disabled="!canContinue" @click="step++">下一步 <ArrowRight class="h-3.5 w-3.5" /></button><div v-else class="flex flex-wrap justify-end gap-2"><button class="btn-personal-outline text-xs" :disabled="isSaving" @click="generateCompleteResume"><Loader2 v-if="isSaving" class="h-3.5 w-3.5 animate-spin" /><Sparkles v-else class="h-3.5 w-3.5" /> AI 生成完整简历</button><button class="btn-personal text-xs" :disabled="isSaving" @click="createResume"><Loader2 v-if="isSaving" class="h-3.5 w-3.5 animate-spin" /><Plus v-else class="h-3.5 w-3.5" /> 创建并进入工作台</button></div></div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.choice-chip { @apply rounded-md border border-gray-200 bg-white px-3 py-2 text-xs text-gray-600 transition hover:border-personal-300 hover:text-personal-700; }
.choice-chip-active { @apply border-personal-600 bg-personal-50 font-medium text-personal-700 ring-1 ring-personal-600; }
.choice-list { @apply flex flex-wrap gap-2; }
.field-label { @apply block text-sm font-medium text-gray-700; }
.field-input { @apply mt-2 block w-full rounded-md border border-gray-200 bg-white px-3 py-2 text-sm font-normal text-gray-800 outline-none transition placeholder:text-gray-400 focus:border-personal-600 focus:ring-1 focus:ring-personal-600; }
.section-title { @apply text-base font-bold text-gray-800; }
.section-help { @apply mt-1 text-sm text-gray-500; }
.question-label { @apply mb-2 text-sm font-medium text-gray-700; }
.required { @apply text-red-500; }
.summary-label { @apply text-xs text-gray-400; }
.summary-value { @apply mt-1 font-medium text-gray-800; }
.selected-list { @apply mt-3 flex flex-wrap gap-2; }
.selected-chip { @apply inline-flex items-center gap-1 rounded-full border border-personal-200 bg-personal-50 px-2.5 py-1 text-xs text-personal-800; }
.selected-chip button { @apply rounded-full p-0.5 hover:bg-personal-100; }
</style>
