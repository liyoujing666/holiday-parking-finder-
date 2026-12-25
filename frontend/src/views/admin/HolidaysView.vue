<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, Clock, Delete, EditPen, Plus, Refresh, Search, Tickets, Warning } from '@element-plus/icons-vue'
import { deleteHoliday, getAdminHolidays, upsertHoliday } from '@/api'
import { DAY_TYPE_OPTIONS, longDate, shortDateTime, todayStr, weekdayOf } from '@/utils/format'

const DAY_TYPES = {
  HOLIDAY: { label: '法定节假日', tone: 'holiday', glyph: '假' },
  ADJUSTED_WORKDAY: { label: '调休上班日', tone: 'adjusted', glyph: '班' },
  WORKDAY: { label: '工作日', tone: 'workday', glyph: '工' },
  WEEKEND: { label: '周末休息日', tone: 'weekend', glyph: '休' },
}
const nowYear = new Date().getFullYear()
const range = ref([`${nowYear}-01-01`, `${nowYear + 1}-12-31`])
const typeFilter = ref('')
const keyword = ref('')
const loading = ref(false)
const loaded = ref(false)
const error = ref('')
const records = ref([])
const page = ref(1)
const size = 10

const stats = computed(() => {
  const result = { total: records.value.length, holiday: 0, adjusted: 0, weekend: 0 }
  for (const row of records.value) {
    if (row.dayType === 'HOLIDAY') result.holiday++
    else if (row.dayType === 'ADJUSTED_WORKDAY') result.adjusted++
    else if (row.dayType === 'WEEKEND') result.weekend++
  }
  return result
})
const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return records.value.filter((row) => {
    if (typeFilter.value && row.dayType !== typeFilter.value) return false
    if (!kw) return true
    return [row.holidayName, row.description, row.calendarDate, DAY_TYPES[row.dayType]?.label].some((v) => String(v || '').toLowerCase().includes(kw))
  })
})
const pageCount = computed(() => Math.max(1, Math.ceil(filtered.value.length / size)))
const paged = computed(() => filtered.value.slice((page.value - 1) * size, page.value * size))
watch([typeFilter, keyword], () => { page.value = 1 })
watch(pageCount, (count) => { if (page.value > count) page.value = count })

async function load() {
  if (!range.value?.[0] || !range.value?.[1]) { ElMessage.warning('请选择查询起止日期'); return }
  loading.value = true
  error.value = ''
  try {
    const data = await getAdminHolidays({ from: range.value[0], to: range.value[1] })
    records.value = Array.isArray(data) ? data : []
    loaded.value = true
  } catch (err) { error.value = err.message || '节假日日历加载失败' } finally { loading.value = false }
}
function resetFilters() { typeFilter.value = ''; keyword.value = ''; page.value = 1 }

const dialogVisible = ref(false)
const editingDate = ref(null)
const submitting = ref(false)
const formRef = ref(null)
const form = reactive({ date: todayStr(), dayType: 'HOLIDAY', holidayName: '', description: '' })
const rules = {
  date: [{ required: true, message: '请选择日期', trigger: 'change' }],
  dayType: [{ required: true, message: '请选择日期类型', trigger: 'change' }],
  holidayName: [{ validator: (rule, value, callback) => { if (form.dayType === 'HOLIDAY' && !String(value || '').trim()) callback(new Error('法定节假日必须填写节日名称')); else callback() }, trigger: ['blur', 'change'] }, { max: 40, message: '节日名称不能超过 40 个字符', trigger: 'blur' }],
  description: [{ max: 100, message: '说明不能超过 100 个字符', trigger: 'blur' }],
}
function openCreate() {
  editingDate.value = null
  Object.assign(form, { date: todayStr(), dayType: 'HOLIDAY', holidayName: '', description: '' })
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}
function openEdit(row) {
  editingDate.value = row.calendarDate
  Object.assign(form, { date: row.calendarDate, dayType: row.dayType || 'HOLIDAY', holidayName: row.holidayName || '', description: row.description || '' })
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}
async function submitForm() {
  if (submitting.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await upsertHoliday({ date: form.date, dayType: form.dayType, holidayName: form.holidayName.trim(), description: form.description.trim() })
    ElMessage.success(`${form.date} 的日历配置已保存，余位预测与推荐将立即采用新规则`)
    dialogVisible.value = false
    await load()
  } catch (err) { ElMessage.error(err.message || '日历配置保存失败，请稍后重试') } finally { submitting.value = false }
}
async function removeRow(row) {
  const label = longDate(row.calendarDate)
  const fallback = row.dayType === 'HOLIDAY' || row.dayType === 'ADJUSTED_WORKDAY' ? '删除后该日期将按普通工作日 / 周末规则推导，不再享受节假日预测模型。' : '删除后该日期将由系统按普通星期规则重新推导。'
  try {
    await ElMessageBox.confirm(`确定删除 ${label}（${DAY_TYPES[row.dayType]?.label || row.dayType}）的显式日历记录吗？${fallback}`, '删除日历记录', { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  try { await deleteHoliday(row.calendarDate); ElMessage.success(`已删除 ${label} 的显式日历记录`); await load() } catch (err) { ElMessage.error(err.message || '删除失败，请稍后重试') }
}
function changeType() { if (form.dayType === 'HOLIDAY' && !form.holidayName) form.holidayName = ''; nextTick(() => formRef.value?.validateField('holidayName').catch(() => {})) }
onMounted(load)
</script>

<template>
  <div class="holidays-admin">
    <div class="admin-page-head">
      <div><span class="kicker">CALENDAR RULES · 预测的时间标尺</span><h1>节假日配置</h1><p>维护苏州法定节假日、调休上班日与周末的显式日历记录。日期类型决定余位预测模型和出行推荐所采用的客流规律。</p></div>
      <div class="admin-head-actions"><button type="button" class="btn btn-ghost btn-sm" :disabled="loading" @click="load"><el-icon><Refresh /></el-icon>刷新</button><button type="button" class="btn btn-primary btn-sm" @click="openCreate"><el-icon><Plus /></el-icon>新增日历记录</button></div>
    </div>

    <div class="calendar-strip">
      <div v-for="(meta, key) in DAY_TYPES" :key="key" class="strip-item admin-card" :class="[meta.tone, { muted: !['HOLIDAY','ADJUSTED_WORKDAY','WEEKEND'].includes(key) }]">
        <span class="strip-glyph">{{ meta.glyph }}</span><div><small>{{ meta.label }}</small><strong>{{ key === 'HOLIDAY' ? stats.holiday : key === 'ADJUSTED_WORKDAY' ? stats.adjusted : key === 'WEEKEND' ? stats.weekend : '按需' }}<em v-if="key !== 'WORKDAY'">天</em></strong></div>
      </div>
    </div>

    <div class="admin-card admin-toolbar holiday-toolbar">
      <div class="toolbar-group">
        <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD" format="YYYY年MM月DD日" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" :clearable="false" class="range-picker" @change="load" />
        <el-select v-model="typeFilter" placeholder="全部日期类型" clearable style="width: 148px"><el-option v-for="opt in DAY_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" /></el-select>
        <el-input v-model="keyword" placeholder="搜索节日名称或说明" clearable :prefix-icon="Search" style="width: 188px" />
      </div>
      <span class="result-count">当前显示 <strong>{{ filtered.length }}</strong> / {{ records.length }} 条</span>
    </div>

    <div class="admin-card admin-table-card">
      <div class="table-note"><el-icon><Calendar /></el-icon><p>以下为数据库中<strong>显式登记</strong>的日期记录。未登记的普通日期无需逐条录入，系统会按星期自动推导为工作日或周末。</p></div>
      <div v-if="error" class="admin-error"><strong>节假日配置没能加载出来</strong><span>{{ error }}</span><button type="button" class="btn btn-ghost btn-sm" @click="load">重新加载</button></div>
      <template v-else>
        <div v-if="loading && !loaded" class="admin-loading"><el-skeleton :rows="7" animated /></div>
        <template v-else>
          <div class="admin-table-wrap">
            <el-table :data="paged" v-loading="loading" element-loading-text="正在读取日历配置…" style="width: 100%">
              <el-table-column label="日期" min-width="160"><template #default="{ row }"><div class="date-cell"><span class="day-glyph" :class="DAY_TYPES[row.dayType]?.tone">{{ DAY_TYPES[row.dayType]?.glyph || '日' }}</span><div><strong>{{ longDate(row.calendarDate) }}</strong><small>{{ weekdayOf(row.calendarDate) }} · {{ row.calendarDate }}</small></div></div></template></el-table-column>
              <el-table-column label="日期类型" width="124"><template #default="{ row }"><span class="day-tag" :class="DAY_TYPES[row.dayType]?.tone">{{ DAY_TYPES[row.dayType]?.label || row.dayType }}</span></template></el-table-column>
              <el-table-column label="节日 / 调休名称" min-width="130"><template #default="{ row }"><span v-if="row.holidayName" class="holiday-name">{{ row.holidayName }}</span><span v-else class="dash">—</span></template></el-table-column>
              <el-table-column label="说明" min-width="185"><template #default="{ row }"><span v-if="row.description" class="desc-cell">{{ row.description }}</span><span v-else class="dash">暂无说明</span></template></el-table-column>
              <el-table-column label="最近更新" width="122"><template #default="{ row }"><span class="updated-cell">{{ shortDateTime(row.updatedAt || row.createdAt) }}</span></template></el-table-column>
              <el-table-column label="操作" width="132" fixed="right"><template #default="{ row }"><div class="cal-actions"><button type="button" class="cal-btn edit" @click="openEdit(row)"><el-icon><EditPen /></el-icon>编辑</button><button type="button" class="cal-btn del" @click="removeRow(row)"><el-icon><Delete /></el-icon>删除</button></div></template></el-table-column>
              <template #empty><div class="admin-empty"><span>历</span><strong>这个时间范围内没有匹配的记录</strong>调整日期范围或筛选条件，或者新增一条日历记录。</div></template>
            </el-table>
          </div>
          <div v-if="filtered.length > 0" class="admin-pager"><small>第 {{ (page - 1) * size + 1 }}–{{ Math.min(filtered.length, page * size) }} 条，共 {{ filtered.length }} 条 · 每页 {{ size }} 条</small><el-pagination v-model:current-page="page" :page-size="size" :total="filtered.length" layout="prev, pager, next" background /></div>
        </template>
      </template>
    </div>

    <div class="rule-notes">
      <div class="rule-card admin-card"><span class="rule-icon holiday"><el-icon><Tickets /></el-icon></span><div><strong>法定节假日</strong><p>采用 HOLIDAY 专属客流曲线，需填写节日名称（如元旦、春节、国庆节）。同一日期重复保存会更新原记录。</p></div></div>
      <div class="rule-card admin-card"><span class="rule-icon adjusted"><el-icon><Clock /></el-icon></span><div><strong>调休上班日</strong><p>标记为 ADJUSTED_WORKDAY。即使当天是周六或周日，也会按工作日规律进行预测，避免把调休误判为休息日。</p></div></div>
      <div class="rule-card admin-card"><span class="rule-icon"><el-icon><Warning /></el-icon></span><div><strong>维护提醒</strong><p>新增、修改或删除后会立即影响前台预测。请以国务院办公厅公布的年度放假安排为准，并保持日期范围连续。</p></div></div>
    </div>

    <el-dialog v-model="dialogVisible" :title="editingDate ? '编辑日历记录' : '新增日历记录'" width="510px" align-center append-to-body class="admin-dialog holiday-dialog" :close-on-click-modal="!submitting" :close-on-press-escape="!submitting" :show-close="!submitting" destroy-on-close>
      <div class="dialog-intro"><el-icon><Calendar /></el-icon><p>{{ editingDate ? '正在编辑已有日期。日期是日历记录的唯一标识，编辑时不可修改。' : '同一日期只保留一条显式记录；若日期已存在，保存后会覆盖原配置。' }}</p></div>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" status-icon @submit.prevent="submitForm">
        <el-form-item label="日期" prop="date"><el-date-picker v-model="form.date" type="date" value-format="YYYY-MM-DD" format="YYYY年MM月DD日" placeholder="请选择日期" :disabled="Boolean(editingDate) || submitting" :clearable="false" style="width: 100%" /></el-form-item>
        <el-form-item label="日期类型" prop="dayType"><div class="type-picker"><button v-for="opt in DAY_TYPE_OPTIONS" :key="opt.value" type="button" :disabled="submitting" :class="[opt.value.toLowerCase(), { active: form.dayType === opt.value }]" @click="form.dayType = opt.value; changeType()"><span>{{ DAY_TYPES[opt.value]?.glyph }}</span><small>{{ opt.label }}</small></button></div></el-form-item>
        <el-form-item :label="form.dayType === 'HOLIDAY' ? '节日名称（法定节假日必填）' : '节日名称（选填）'" prop="holidayName"><el-input v-model="form.holidayName" :disabled="submitting" :placeholder="form.dayType === 'HOLIDAY' ? '如：元旦、春节、国庆节' : '如为调休可留空，亦可填写所属节日'" maxlength="40" show-word-limit /></el-form-item>
        <el-form-item label="补充说明（选填）" prop="description"><el-input v-model="form.description" type="textarea" :rows="3" :disabled="submitting" resize="none" maxlength="100" show-word-limit placeholder="例如：元旦假期，高速公路不免费；或某周六调休上班。" /></el-form-item>
      </el-form>
      <template #footer><div class="dialog-foot"><button type="button" class="btn btn-ghost btn-sm" :disabled="submitting" @click="dialogVisible = false">取消</button><button type="button" class="btn btn-primary btn-sm" :disabled="submitting" @click="submitForm"><span v-if="submitting" class="mini-spinner"></span>{{ submitting ? '正在保存…' : '保存日历配置' }}</button></div></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.calendar-strip { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; margin-bottom: 14px; }
.strip-item { display: flex; align-items: center; gap: 10px; padding: 12px 15px; border-radius: 14px; }
.strip-glyph { width: 34px; height: 34px; display: inline-flex; align-items: center; justify-content: center; border-radius: 10px 10px 10px 3px; font-family: var(--font-serif); font-size: 16px; font-weight: 700; color: #fdf3f5; background: var(--jade); flex-shrink: 0; }
.strip-item.adjusted .strip-glyph { background: #b07c74; }
.strip-item.weekend .strip-glyph { background: #c68096; }
.strip-item.workday .strip-glyph { background: #e2c8d0; }
.strip-item small { display: block; color: #94898c; font-size: 12px; line-height: 1.5; }
.strip-item strong { display: block; font-family: Georgia, serif; color: #97405b; font-size: 23px; font-weight: 700; line-height: 1.25; }
.strip-item.adjusted strong { color: #8f5b53; }
.strip-item strong em { font-family: var(--font-sans); font-weight: 400; font-size: 12px; color: #e6cfd6; font-style: normal; margin-left: 2px; }
.holiday-toolbar { padding: 13px 17px; }
.holiday-toolbar .range-picker { width: 253px !important; }
.result-count { color: #958a8d; font-size: 12px; white-space: nowrap; }
.result-count strong { color: #b74468; font-family: Georgia, serif; font-size: 14px; padding: 0 2px; }
.table-note { display: flex; align-items: flex-start; gap: 7px; padding: 11px 18px; background: #fcf4f5; border-bottom: 1px solid #f3dee2; }
.table-note .el-icon { color: #a8817b; font-size: 14px; flex-shrink: 0; margin-top: 3px; }
.table-note p { margin: 0; color: #8b777c; font-size: 12px; line-height: 1.8; }
.table-note strong { color: #845b55; }
.date-cell { display: flex; align-items: center; gap: 8px; }
.day-glyph { width: 29px; height: 29px; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; border-radius: 8px 8px 8px 3px; font-family: var(--font-serif); font-weight: 700; font-size: 12px; }
.day-glyph.holiday { background: #fae5e9; color: #b45969; }
.day-glyph.adjusted { background: #f8dce1; color: #9d655c; }
.day-glyph.weekend { background: #f9f1f3; color: #be5b7a; }
.day-glyph.workday { background: #f8f3f5; color: #ca97a7; }
.date-cell strong { display: block; font-family: var(--font-serif); font-size: 12px; font-weight: 700; color: #853d54; line-height: 1.5; white-space: nowrap; }
.date-cell small { display: block; color: #ead8de; font-size: 12px; line-height: 1.6; }
.day-tag { display: inline-flex; align-items: center; padding: 2px 7px; border-radius: 6px; font-size: 12px; font-weight: 600; white-space: nowrap; line-height: 1.65; }
.day-tag.holiday { color: #b15364; background: #f8eaed; }
.day-tag.adjusted { color: #955b52; background: #f9e0e4; }
.day-tag.weekend { color: #bc5576; background: #f9f0f3; }
.day-tag.workday { color: #ca97a7; background: #f9f3f5; }
.holiday-name { font-family: var(--font-serif); font-size: 12.5px; font-weight: 700; color: #994862; }
.dash { color: #b1aaac; font-size: 12px; }
.desc-cell { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; color: #d2a9b6; font-size: 12px; line-height: 1.75; }
.updated-cell { color: #e8d3da; font-size: 12px; white-space: nowrap; }
.cal-actions { display: flex; gap: 4px; }
.cal-btn { display: inline-flex; align-items: center; gap: 2px; padding: 4px 6px; border-radius: 6px; border: 1px solid #e8cbd0; background: #fcf6f7; color: #d0a5b3; font-size: 12px; cursor: pointer; transition: all .18s; }
.cal-btn.edit:hover { background: #faf2f5; color: #a8395c; border-color: #e8cad4; }
.cal-btn.del { color: #ad5a69; background: #fdf5f7; border-color: #f0dce0; }
.cal-btn.del:hover { background: #b65b6c; color: white; }
.rule-notes { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; margin-top: 14px; }
.rule-card { display: flex; align-items: flex-start; gap: 9px; padding: 14px 14px 12px; border-radius: 14px; background: rgba(253, 245, 247,.65); }
.rule-icon { width: 29px; height: 29px; flex-shrink: 0; border-radius: 8px; background: #f5e5e8; color: #97746e; display: inline-flex; align-items: center; justify-content: center; font-size: 14px; }
.rule-icon.holiday { color: #b25d6c; background: #fbeaed; }
.rule-icon.adjusted { color: #9f645c; background: #f9e6e9; }
.rule-card strong { display: block; font-family: var(--font-serif); font-size: 12.5px; color: #a8536e; font-weight: 700; margin-bottom: 3px; }
.rule-card p { margin: 0; color: #93878a; font-size: 12px; line-height: 1.85; }
.dialog-intro { display: flex; align-items: flex-start; gap: 7px; background: #fbeff1; border-radius: 9px; padding: 9px 10px; margin-bottom: 13px; }
.dialog-intro .el-icon { color: #a57f79; font-size: 13px; flex-shrink: 0; margin-top: 2px; }
.dialog-intro p { margin: 0; color: #856c72; font-size: 12px; line-height: 1.8; }
:deep(.holiday-dialog .el-form-item__label) { padding-bottom: 4px; line-height: 1.5; font-size: 12px; font-weight: 500; color: #c38b9d; }
:deep(.holiday-dialog .el-form-item) { margin-bottom: 15px; }
.type-picker { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; width: 100%; }
.type-picker button { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 3px; padding: 7px 3px 6px; border-radius: 9px; border: 1px solid #ecd1d6; background: #fcf6f7; cursor: pointer; transition: all .18s; color: #dcbcc6; }
.type-picker button span { width: 22px; height: 22px; display: inline-flex; align-items: center; justify-content: center; border-radius: 6px 6px 6px 2px; background: #f5e5e8; font-family: var(--font-serif); font-weight: 700; font-size: 12px; }
.type-picker button small { font-size: 12px; white-space: nowrap; }
.type-picker button.active { border-color: #d195a8; background: #faf2f5; color: #b13e63; box-shadow: 0 0 0 1px #d195a8 inset; font-weight: 600; }
.type-picker button.active span { background: #bc446a; color: #fceff1; }
.type-picker button.adjusted.active { border-color: #c0938c; background: #fcf0f2; color: #945a51; box-shadow: 0 0 0 1px #c0938c inset; }
.type-picker button.adjusted.active span { background: #ad7c75; color: #fdf4f6; }
.type-picker button.weekend.active { border-color: #e3c2cc; background: #faf2f5; color: #bb5374; box-shadow: 0 0 0 1px #e3c2cc inset; }
.type-picker button.weekend.active span { background: #cd8ba0; color: #fdf5f7; }
.type-picker button.workday.active { border-color: #ca9dab; background: #f9f3f5; color: #ba758b; box-shadow: 0 0 0 1px #ca9dab inset; }
.type-picker button.workday.active span { background: #d9b6c1; color: #fff; }
.type-picker button:disabled { opacity: .6; cursor: not-allowed; }
.dialog-foot { display: flex; justify-content: flex-end; gap: 8px; flex-wrap: wrap; }
.dialog-foot .btn { height: 37px; font-size: 12px; padding: 0 16px; }
.mini-spinner { width: 12px; height: 12px; border: 1.5px solid rgba(255, 255, 255,.4); border-top-color: #fff; border-radius: 50%; animation: spin .7s linear infinite; }
@media (max-width: 1050px) { .rule-notes { grid-template-columns: 1fr; } .rule-notes .rule-card { padding: 10px 13px; } .calendar-strip { grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 8px; } .strip-item { padding: 10px 9px; gap: 7px; } .strip-glyph { width: 28px; height: 28px; font-size: 14px; } .strip-item strong { font-size: 20px; } .strip-item small { font-size: 12px; } }
@media (max-width: 720px) { .calendar-strip { grid-template-columns: repeat(2, 1fr); } .holiday-toolbar .toolbar-group { align-items: stretch; } .holiday-toolbar .range-picker { width: 100% !important; flex-basis: 100%; } .holiday-toolbar .el-select, .holiday-toolbar .el-input { flex: 1; width: auto !important; min-width: 110px; } .result-count { margin-left: auto; } .holiday-dialog { max-width: calc(100vw - 20px) !important; margin: 12px auto; } .type-picker { gap: 4px; } .type-picker button small { font-size: 12px; } .dialog-foot .btn { flex: 1; } }
</style>
