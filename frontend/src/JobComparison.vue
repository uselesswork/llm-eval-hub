<script setup lang="ts">
import { ref } from 'vue'
import { api, type EvalRun, type JobResults } from './api'
const props = defineProps<{ runs: EvalRun[] }>()
type Result = { mode: string; baseline: JobResults & { ruleVersion: string | null }; candidate: JobResults & { ruleVersion: string | null }; passedDelta: number; passRateDelta: number; changes: Array<{id: string; task: string; baseline: boolean; candidate: boolean; checks: Array<{name: string; baseline: boolean; candidate: boolean}>}> }
const baseline = ref(''), candidate = ref(''), mode = ref('same-source')
const before = ref<(JobResults & {ruleVersion: string | null}) | null>(null), after = ref<(JobResults & {ruleVersion: string | null}) | null>(null)
const result = ref<Result | null>(null), error = ref(''), loading = ref(false)
async function details(which: 'before' | 'after') {
  result.value = null
  const id = which === 'before' ? baseline.value : candidate.value
  try { const value = id ? await api.jobResults(id) as JobResults & {ruleVersion: string | null} : null; if (which === 'before') before.value = value; else after.value = value }
  catch { error.value = '无法读取报告，请确认运行已导入。' }
}
async function compare() {
  error.value = ''; result.value = null; loading.value = true
  try {
    const params = new URLSearchParams({ baselineId: baseline.value, candidateId: candidate.value, mode: mode.value })
    const response = await fetch(`/api/job-comparisons?${params}`)
    const body = await response.json()
    if (!response.ok) throw new Error(body.reason || `请求失败（HTTP ${response.status}）`)
    result.value = body as Result
  } catch (e) { error.value = e instanceof Error ? e.message : '对比失败' }
  finally { loading.value = false }
}
</script>

<template>
  <section class="surface compare-controls">
    <h2>求职助手评测比较</h2>
    <label>比较模式<select v-model="mode" @change="result = null"><option value="same-source">同来源版本对比</option><option value="cross-source">不同来源逐例观察</option></select></label>
    <p v-if="mode === 'cross-source'" class="alert">这不是同来源模型版本对比；离线预置输出不是模型运行结果。差异仅反映所选案例和规则，不等于模型整体质量，也不与 RAG 指标混算。</p>
    <div class="compare-selects"><label>基准运行<select v-model="baseline" @change="details('before')"><option value="">请选择</option><option v-for="run in props.runs" :key="run.id" :value="run.id">{{ run.runLabel }} · {{ run.modelId ?? '未提供模型' }} · {{ run.resultSource }}</option></select></label><label>候选运行<select v-model="candidate" @change="details('after')"><option value="">请选择</option><option v-for="run in props.runs" :key="run.id" :value="run.id">{{ run.runLabel }} · {{ run.modelId ?? '未提供模型' }} · {{ run.resultSource }}</option></select></label><button class="primary" :disabled="loading || !baseline || !candidate" @click="compare">{{ loading ? '比较中…' : '开始比较' }}</button></div>
    <p v-for="(item, index) in [before, after]" :key="index">{{ index === 0 ? '基准' : '候选' }}：<template v-if="item">{{ item.run.runLabel }} · {{ item.run.modelId ?? '未提供模型' }} · {{ item.run.resultSource }} · 案例集 {{ item.run.datasetVersion }} · 规则 {{ item.ruleVersion ?? '未知（旧报告）' }}</template><template v-else>未选择</template></p>
    <p v-if="error" class="alert error">{{ error }}</p>
  </section>
  <section v-if="result" class="surface"><h2>{{ result.mode === 'cross-source' ? '不同来源逐例观察' : '同来源版本对比' }}</h2><p>{{ result.baseline.passedCount }}/{{ result.baseline.sampleCount }} → {{ result.candidate.passedCount }}/{{ result.candidate.sampleCount }}；通过数变化 {{ result.passedDelta }}；通过率变化 {{ (result.passRateDelta * 100).toFixed(2) }} 个百分点。</p><p v-if="!result.changes.length">案例及检查项没有变化。</p><div v-for="item in result.changes" :key="item.id"><h3>{{ item.id }} · {{ item.task }} · {{ item.baseline ? '通过' : '失败' }} → {{ item.candidate ? '通过' : '失败' }}</h3><p v-for="check in item.checks" :key="check.name">{{ check.name }}：{{ check.baseline ? '通过' : '失败' }} → {{ check.candidate ? '通过' : '失败' }}</p></div></section>
</template>
