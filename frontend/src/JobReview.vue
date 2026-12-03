<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { api, type CaseReview, type JobResults, type ReviewVerdict } from './api'

const props = defineProps<{ report: JobResults }>()
const selected = ref(''), reviewer = ref(''), verdict = ref<ReviewVerdict>('NEEDS_FOLLOWUP'), note = ref('')
const reviews = ref<CaseReview[]>([]), error = ref(''), message = ref('')
const loading = ref(false), saving = ref(false)
const names: Record<ReviewVerdict, string> = { PASS: '通过', FAIL: '不通过', NEEDS_FOLLOWUP: '待跟进' }
const latest = computed(() => {
  const result = new Map<string, CaseReview>()
  for (const item of reviews.value) if (!result.has(item.caseId)) result.set(item.caseId, item)
  return result
})
const history = computed(() => reviews.value.filter(item => item.caseId === selected.value))
const current = computed(() => props.report.cases.find(item => item.id === selected.value))

async function refresh(runId: string) {
  loading.value = true; error.value = ''
  try { const items = await api.reviews(runId); if (props.report.run.id === runId) reviews.value = items; return true }
  catch { if (props.report.run.id === runId) error.value = '读取复核记录失败，请重试。'; return false }
  finally { if (props.report.run.id === runId) loading.value = false }
}
watch(() => props.report.run.id, (id) => {
  selected.value = ''; reviews.value = []; message.value = ''; void refresh(id)
}, { immediate: true })
async function save() {
  const runId = props.report.run.id, caseId = selected.value
  error.value = ''; message.value = ''
  if (!caseId || !reviewer.value.trim()) { error.value = '请选择案例并填写审核人姓名或代号。'; return }
  saving.value = true
  try {
    await api.createReview(runId, caseId, { reviewer: reviewer.value.trim(), verdict: verdict.value, note: note.value.trim() })
    const refreshed = await refresh(runId)
    if (props.report.run.id === runId && selected.value === caseId) { note.value = ''; message.value = refreshed ? '复核记录已追加保存。' : '复核已保存，但历史刷新失败，请重新打开运行。' }
  } catch { if (props.report.run.id === runId) error.value = '保存失败，请确认运行和案例仍存在。' }
  finally { saving.value = false }
}
</script>

<template>
  <section class="surface">
    <div class="section-title"><div><h2>求职案例人工复核</h2><p>自动规则结果与人工结论分别保存；人工结论不改变原报告、通过率或版本对比。</p></div></div>
    <p>Hub 只保存规则检查，不展示完整简历、岗位描述或模型回答，人工判断依据有限。审核人由填写者声明，未经身份认证；说明中请勿填写敏感原文。</p>
    <p v-if="loading">正在读取复核记录…</p><p v-if="error" class="alert error">{{ error }}</p><p v-if="message" class="alert success">{{ message }}</p>
    <div class="table-wrap"><table><thead><tr><th>案例</th><th>任务</th><th>自动规则结果</th><th>最新人工结论</th><th></th></tr></thead><tbody><tr v-for="item in report.cases" :key="item.id"><td>{{ item.id }}</td><td>{{ item.task }}</td><td>{{ item.passed ? '通过' : '未通过' }}</td><td>{{ latest.get(item.id) ? names[latest.get(item.id)!.verdict] : '未复核' }}</td><td><button class="text-button" @click="selected = item.id; message = ''; error = ''">复核</button></td></tr></tbody></table></div>
    <div v-if="current" class="review-layout"><form class="review-form" @submit.prevent="save"><h3>复核 {{ current.id }}</h3><div v-for="check in current.checks" :key="check.name">自动检查 {{ check.name }}：{{ check.passed ? '通过' : '未通过' }}</div><label>审核人姓名或代号<input v-model="reviewer" maxlength="128" required /></label><label>人工结论<select v-model="verdict"><option value="PASS">通过</option><option value="FAIL">不通过</option><option value="NEEDS_FOLLOWUP">待跟进</option></select></label><label>说明（可选）<textarea v-model="note" maxlength="1000" rows="4" placeholder="请勿填写敏感原文"></textarea></label><button class="primary" :disabled="saving">{{ saving ? '保存中…' : '保存复核' }}</button></form><div class="review-history"><h3>复核历史</h3><p v-if="!history.length">尚无人工复核记录。</p><article v-for="item in history" :key="item.id" class="history-item"><strong>{{ names[item.verdict] }}</strong><span> · {{ new Date(item.recordedAt).toLocaleString() }}</span><p>{{ item.note || '未填写说明' }}</p><small>审核人：{{ item.reviewer }}</small></article></div></div>
  </section>
</template>
