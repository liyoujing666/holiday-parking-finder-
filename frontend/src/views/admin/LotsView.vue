<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Coin, Delete, EditPen, Location, OfficeBuilding, Plus, Refresh, Search, View } from '@element-plus/icons-vue'
import { createAdminLot, deleteAdminLot, getAdminLot, getAdminLots, updateAdminLot } from '@/api'
import { LOT_STATUS, priceText, shortDateTime } from '@/utils/format'

const DISTRICTS = ['姑苏区', '虎丘区', '吴中区', '相城区', '吴江区', '工业园区', '常熟市', '张家港市', '太仓市', '昆山市']
const STATUS_OPTIONS = [{ value: 'OPEN', label: '正常开放' }, { value: 'MAINTENANCE', label: '维护中' }, { value: 'CLOSED', label: '暂停开放' }]
const filters = reactive({ keyword: '', district: '', status: '' })
const loading = ref(false)
const loaded = ref(false)
const error = ref('')
const records = ref([])
const total = ref(0)
const page = ref(1)
const size = 8

const dialogVisible = ref(false)
const editingId = ref(null)
const detailLoading = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const blankForm = () => ({ code: '', name: '', district: '姑苏区', address: '', longitude: 120.62, latitude: 31.31, totalSpaces: 100, freeSpaces: 50, pricePerHour: 8, dailyCap: 60, openHours: '07:00-22:00', hasCharging: false, hasAccessible: false, hasGuard: true, operator: '', dataSource: '后台录入', notice: '', status: 'OPEN' })
const form = reactive(blankForm())
const dialogTitle = ref('新增停车场')

function checkHours(rule, value, callback) {
  const text = String(value || '').trim()
  const match = /^((?:[01]\d|2[0-3]):[0-5]\d)-((?:[01]\d|2[0-3]):[0-5]\d|24:00)$/.exec(text)
  if (!match) return callback(new Error('请按 HH:mm-HH:mm 格式填写，例如 07:00-22:00'))
  const minutes = (s) => Number(s.slice(0, 2)) * 60 + Number(s.slice(3, 5))
  if (minutes(match[2]) <= minutes(match[1])) return callback(new Error('结束时间必须晚于开始时间，例如 07:00-22:00'))
  callback()
}
function checkFree(rule, value, callback) {
  if (value == null || value === '') return callback(new Error('请填写当前余位'))
  if (Number(value) < 0 || !Number.isInteger(Number(value))) return callback(new Error('当前余位必须是非负整数'))
  if (Number(value) > Number(form.totalSpaces)) return callback(new Error('当前余位不能超过总泊位数'))
  callback()
}
const rules = {
  code: [{ required: true, message: '请填写停车场编号', trigger: 'blur' }, { pattern: /^[A-Za-z0-9_-]{2,30}$/, message: '编号为 2–30 位字母、数字、下划线或短横线', trigger: 'blur' }],
  name: [{ required: true, message: '请填写停车场名称', trigger: 'blur' }, { max: 80, message: '名称不能超过 80 个字符', trigger: 'blur' }],
  district: [{ required: true, message: '请选择所在区县', trigger: 'change' }],
  address: [{ required: true, message: '请填写详细地址', trigger: 'blur' }, { max: 160, message: '地址不能超过 160 个字符', trigger: 'blur' }],
  longitude: [{ required: true, message: '请填写经度', trigger: 'change' }, { type: 'number', min: 73, max: 136, message: '经度需在 73–136 之间', trigger: 'change' }],
  latitude: [{ required: true, message: '请填写纬度', trigger: 'change' }, { type: 'number', min: 3, max: 54, message: '纬度需在 3–54 之间', trigger: 'change' }],
  totalSpaces: [{ required: true, message: '请填写总泊位数', trigger: 'change' }, { type: 'integer', min: 1, max: 20000, message: '总泊位为 1–20000 的整数', trigger: 'change' }],
  freeSpaces: [{ validator: checkFree, trigger: ['blur', 'change'] }],
  pricePerHour: [{ required: true, message: '请填写每小时价格', trigger: 'change' }, { type: 'number', min: 0, max: 999.99, message: '价格需在 0–999.99 元之间', trigger: 'change' }],
  dailyCap: [{ required: true, message: '请填写日封顶价（0 为不封顶）', trigger: 'change' }, { type: 'number', min: 0, max: 999.99, message: '日封顶价需在 0–999.99 元之间', trigger: 'change' }],
  openHours: [{ required: true, message: '请填写开放时段', trigger: 'blur' }, { validator: checkHours, trigger: 'blur' }],
  operator: [{ max: 80, message: '运营管理方不能超过 80 个字符', trigger: 'blur' }],
  dataSource: [{ max: 120, message: '数据来源说明不能超过 120 个字符', trigger: 'blur' }],
  notice: [{ max: 240, message: '服务提示不能超过 240 个字符', trigger: 'blur' }],
}

async function load(targetPage = page.value) {
  loading.value = true
  error.value = ''
  try {
    const data = await getAdminLots({ keyword: filters.keyword.trim() || undefined, district: filters.district || undefined, status: filters.status || undefined, page: targetPage, size })
    records.value = data.records || []
    total.value = data.total || 0
    page.value = data.page || targetPage
    loaded.value = true
  } catch (err) { error.value = err.message || '停车场列表加载失败' } finally { loading.value = false }
}
function search() { page.value = 1; load(1) }
function resetFilters() { filters.keyword = ''; filters.district = ''; filters.status = ''; page.value = 1; load(1) }
function assignForm(source) { Object.assign(form, blankForm(), source) }
function prepareForm() { nextTick(() => formRef.value?.clearValidate()) }
function openCreate() {
  editingId.value = null
  dialogTitle.value = '新增停车场'
  assignForm({})
  dialogVisible.value = true
  prepareForm()
}
async function openEdit(row) {
  editingId.value = row.id
  dialogTitle.value = '编辑停车场'
  dialogVisible.value = true
  detailLoading.value = true
  assignForm(row)
  prepareForm()
  try { const latest = await getAdminLot(row.id); if (dialogVisible.value) { assignForm(latest); prepareForm() } } catch (err) { ElMessage.error(err.message || '最新信息加载失败'); dialogVisible.value = false } finally { detailLoading.value = false }
}
async function submitForm() {
  if (submitting.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const payload = {
      ...form,
      code: form.code.trim(), name: form.name.trim(), district: form.district, address: form.address.trim(), openHours: form.openHours.trim(),
      operator: (form.operator || '').trim(), dataSource: (form.dataSource || '').trim(), notice: (form.notice || '').trim(),
      hasCharging: Boolean(form.hasCharging), hasAccessible: Boolean(form.hasAccessible), hasGuard: Boolean(form.hasGuard),
    }
    if (editingId.value) { await updateAdminLot(editingId.value, payload); ElMessage.success(`已保存「${payload.name}」的修改`) } else { await createAdminLot(payload); ElMessage.success(`已新增「${payload.name}」，预测模型已自动初始化`) }
    dialogVisible.value = false
    await load(editingId.value ? page.value : 1)
  } catch (err) { ElMessage.error(err.message || '保存失败，请稍后重试') } finally { submitting.value = false }
}
async function removeLot(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.name}」吗？该车场的 72 条分时预测模式、车主收藏和上报记录会一并删除，此操作无法撤销。`, '删除停车场', { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning', confirmButtonClass: 'el-button--danger' })
  } catch { return }
  try {
    await deleteAdminLot(row.id)
    ElMessage.success(`已删除「${row.name}」`)
    const nextPage = records.value.length === 1 && page.value > 1 ? page.value - 1 : page.value
    await load(nextPage)
  } catch (err) { ElMessage.error(err.message || '删除失败，请稍后重试') }
}
onMounted(() => load(1))
</script>

<template>
  <div class="lots-admin">
    <div class="admin-page-head">
      <div><span class="kicker">PLACES & SPACES · 供给管理</span><h1>停车场管理</h1><p>维护车场档案、实时余位、价格与运营状态。每一次修改，都会即时作用于前台查询、推荐与余位预测。</p></div>
      <div class="admin-head-actions"><button type="button" class="btn btn-ghost btn-sm" :disabled="loading" @click="load(page)"><el-icon><Refresh /></el-icon>刷新</button><button type="button" class="btn btn-primary btn-sm" @click="openCreate"><el-icon><Plus /></el-icon>新增停车场</button></div>
    </div>

    <div class="admin-card admin-toolbar lots-toolbar">
      <div class="toolbar-group">
        <el-input v-model="filters.keyword" placeholder="搜索名称、编号或地址" clearable :prefix-icon="Search" @keyup.enter="search" @clear="search" />
        <el-select v-model="filters.district" placeholder="全部区县" clearable @change="search"><el-option v-for="d in DISTRICTS" :key="d" :label="d" :value="d" /></el-select>
        <el-select v-model="filters.status" placeholder="全部运营状态" clearable @change="search"><el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" /></el-select>
      </div>
      <div class="toolbar-group">
        <button type="button" class="btn btn-primary btn-sm" @click="search"><el-icon><Search /></el-icon>查询</button>
        <button type="button" class="btn btn-ghost btn-sm" @click="resetFilters">重置</button>
      </div>
    </div>

    <div class="admin-card admin-table-card">
      <div class="table-caption"><div><el-icon><OfficeBuilding /></el-icon><span>车场档案</span><small>共 <b>{{ total }}</b> 座车场满足当前条件</small></div><small>余位和价格更新后，前台无需重启即可生效</small></div>
      <div v-if="error" class="admin-error"><strong>停车场列表没能加载出来</strong><span>{{ error }}</span><button type="button" class="btn btn-ghost btn-sm" @click="load(page)">重新加载</button></div>
      <template v-else>
        <div v-if="loading && !loaded" class="admin-loading"><el-skeleton :rows="7" animated /></div>
        <template v-else>
          <div class="admin-table-wrap">
            <el-table :data="records" v-loading="loading" element-loading-text="正在读取车场档案…" style="width: 100%">
              <el-table-column label="停车场" min-width="240">
                <template #default="{ row }"><div class="lot-main"><span class="lot-seal">{{ (row.name || '停').slice(0, 1) }}</span><div><strong>{{ row.name }}</strong><p><code>{{ row.code }}</code><em v-if="row.hasCharging">充电</em><em v-if="row.hasAccessible">无障碍</em><em v-if="row.hasGuard">值守</em></p></div></div></template>
              </el-table-column>
              <el-table-column label="位置" min-width="175"><template #default="{ row }"><div class="place-cell"><span><el-icon><Location /></el-icon>{{ row.district }}</span><small>{{ row.address }}</small></div></template></el-table-column>
              <el-table-column label="实时余位 / 总泊位" min-width="166"><template #default="{ row }"><div class="spaces-cell"><div><strong :class="{ low: row.freeSpaces <= row.totalSpaces * 0.15 }">{{ row.freeSpaces }}</strong><span>/ {{ row.totalSpaces }}</span>
                <small>{{ row.totalSpaces ? Math.round((row.totalSpaces - row.freeSpaces) / row.totalSpaces * 100) : 0 }}% 占用</small></div><div class="mini-track"><i :style="{ width: Math.min(100, row.totalSpaces ? row.freeSpaces / row.totalSpaces * 100 : 0) + '%' }"></i></div></div></template></el-table-column>
              <el-table-column label="停车价格" min-width="118"><template #default="{ row }"><div class="fee-cell"><strong>{{ priceText(row.pricePerHour) }}<small>/小时</small></strong><span>日封顶 {{ Number(row.dailyCap) > 0 ? priceText(row.dailyCap) : '不封顶' }}</span></div></template></el-table-column>
              <el-table-column label="开放时段" width="112"><template #default="{ row }"><span class="hours-cell">{{ row.openHours }}</span></template></el-table-column>
              <el-table-column label="运营状态" width="100"><template #default="{ row }"><span class="admin-status" :class="(row.status || '').toLowerCase()">{{ LOT_STATUS[row.status]?.label || row.status }}</span></template></el-table-column>
              <el-table-column label="操作" width="183" fixed="right">
                <template #default="{ row }"><div class="lot-actions"><RouterLink :to="`/lots/${row.id}`" target="_blank" class="icon-action" title="前台查看"><el-icon><View /></el-icon></RouterLink><button type="button" class="icon-action edit" title="编辑停车场" @click="openEdit(row)"><el-icon><EditPen /></el-icon><span>编辑</span></button><button type="button" class="icon-action del" title="删除停车场" @click="removeLot(row)"><el-icon><Delete /></el-icon><span>删除</span></button></div></template>
              </el-table-column>
              <template #empty><div class="admin-empty"><span>位</span><strong>没有符合条件的停车场</strong>可以调整关键词或筛选条件，也可以直接新增一座停车场。</div></template>
            </el-table>
          </div>
          <div v-if="total > 0" class="admin-pager"><small>第 {{ (page - 1) * size + 1 }}–{{ Math.min(total, page * size) }} 条，共 {{ total }} 座 · 每页 {{ size }} 座</small><el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="prev, pager, next" background @current-change="load" /></div>
        </template>
      </template>
    </div>

    <div class="model-hint"><span class="hint-glyph"><el-icon><Coin /></el-icon></span><p><strong>关于新停车场与预测模式</strong>　新增车场时，系统会自动生成工作日 / 周末 / 节假日各 24 个时段的默认双峰预测模式，并标记为暂无历史样本；修改总泊位或实时余位不会删除历史模式。删除车场会级联清理其预测模式、收藏与上报记录。</p></div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="740px" align-center append-to-body class="admin-dialog lot-dialog" :close-on-click-modal="!submitting" :close-on-press-escape="!submitting" :show-close="!submitting" destroy-on-close>
      <div v-if="detailLoading" class="admin-loading"><el-skeleton :rows="6" animated /></div>
      <el-form v-else ref="formRef" :model="form" :rules="rules" label-position="top" status-icon @submit.prevent="submitForm">
        <div class="form-section-label"><span>01</span> 基础档案与位置</div>
        <div class="admin-form-grid">
          <el-form-item label="停车场编号" prop="code"><el-input v-model="form.code" placeholder="如 GUSU-038" maxlength="30" /></el-form-item>
          <el-form-item label="停车场名称" prop="name"><el-input v-model="form.name" placeholder="请输入对外展示名称" maxlength="80" /></el-form-item>
          <el-form-item label="所在区县" prop="district"><el-select v-model="form.district" placeholder="请选择区县" style="width: 100%"><el-option v-for="d in DISTRICTS" :key="d" :label="d" :value="d" /></el-select></el-form-item>
          <el-form-item label="详细地址" prop="address"><el-input v-model="form.address" placeholder="道路、门牌号或地标" maxlength="160" /></el-form-item>
          <el-form-item label="经度（GCJ-02 / WGS-84，73–136）" prop="longitude"><el-input-number v-model="form.longitude" :min="73" :max="136" :step="0.001" :precision="6" controls-position="right" style="width: 100%" /></el-form-item>
          <el-form-item label="纬度（3–54）" prop="latitude"><el-input-number v-model="form.latitude" :min="3" :max="54" :step="0.001" :precision="6" controls-position="right" style="width: 100%" /></el-form-item>
          <el-form-item label="运营管理方（选填）" prop="operator"><el-input v-model="form.operator" placeholder="如 苏州静态交通运营公司" maxlength="80" /></el-form-item>
          <el-form-item label="运营状态" prop="status"><el-select v-model="form.status" style="width: 100%"><el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" /></el-select></el-form-item>
        </div>

        <div class="form-section-label"><span>02</span> 泊位、价格与开放时间</div>
        <div class="admin-form-grid three">
          <el-form-item label="总泊位数" prop="totalSpaces"><el-input-number v-model="form.totalSpaces" :min="1" :max="20000" :step="1" :precision="0" controls-position="right" style="width: 100%" @change="formRef?.validateField('freeSpaces')" /></el-form-item>
          <el-form-item label="当前实时余位" prop="freeSpaces"><el-input-number v-model="form.freeSpaces" :min="0" :max="20000" :step="1" :precision="0" controls-position="right" style="width: 100%" /></el-form-item>
          <el-form-item label="每小时价格（元）" prop="pricePerHour"><el-input-number v-model="form.pricePerHour" :min="0" :max="999.99" :step="0.5" :precision="2" controls-position="right" style="width: 100%" /></el-form-item>
          <el-form-item label="日封顶价（元，0 为不封顶）" prop="dailyCap"><el-input-number v-model="form.dailyCap" :min="0" :max="999.99" :step="5" :precision="2" controls-position="right" style="width: 100%" /></el-form-item>
          <el-form-item label="开放时段（HH:mm-HH:mm）" prop="openHours"><el-input v-model="form.openHours" placeholder="例如 07:00-22:00" maxlength="20" /></el-form-item>
          <div class="facility-block"><span class="facility-label">配套设施</span><div class="facility-checks"><el-checkbox v-model="form.hasCharging">充电桩</el-checkbox><el-checkbox v-model="form.hasAccessible">无障碍泊位</el-checkbox><el-checkbox v-model="form.hasGuard">人员值守</el-checkbox></div></div>
        </div>

        <div class="form-section-label"><span>03</span> 数据说明与服务提示（选填）</div>
        <div class="admin-form-grid">
          <el-form-item label="数据来源说明" prop="dataSource"><el-input v-model="form.dataSource" placeholder="如 运营方提供、公开信息整理" maxlength="120" /></el-form-item>
          <el-form-item label="提示语" prop="notice"><el-input v-model="form.notice" placeholder="如 节假日车位紧张，建议错峰前往" maxlength="240" /></el-form-item>
        </div>
      </el-form>
      <template #footer><div class="dialog-foot"><button type="button" class="btn btn-ghost btn-sm" :disabled="submitting" @click="dialogVisible = false">取消</button><button type="button" class="btn btn-primary btn-sm" :disabled="submitting || detailLoading" @click="submitForm"><span v-if="submitting" class="mini-spinner"></span>{{ submitting ? '正在保存…' : (editingId ? '保存修改' : '新增并初始化预测模式') }}</button></div></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.lots-toolbar { padding: 13px 17px; }
.lots-toolbar .toolbar-group:last-child { margin-left: auto; }
.lots-toolbar .btn-sm { height: 33px; padding: 0 14px; font-size: 12px; }
.table-caption { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 7px; padding: 14px 19px 12px; border-bottom: 1px solid #f3dee2; }
.table-caption > div { display: flex; align-items: center; gap: 6px; }
.table-caption .el-icon { color: #a17872; font-size: 15px; }
.table-caption span { font-family: var(--font-serif); font-weight: 700; color: #974861; font-size: 14px; }
.table-caption small { color: #e9d5db; font-size: 12px; }
.table-caption b { color: #b74468; font-family: Georgia, serif; font-size: 12px; padding: 0 2px; }
.table-caption > small { font-size: 12px; }
.lot-main { display: flex; align-items: center; gap: 8px; }
.lot-seal { width: 32px; height: 32px; flex-shrink: 0; display: inline-flex; align-items: center; justify-content: center; border-radius: 9px 9px 9px 3px; background: #f9f3f5; border: 1px solid #efdde3; color: #ba4b6e; font-family: var(--font-serif); font-size: 14px; font-weight: 700; }
.lot-main > div { min-width: 0; }
.lot-main strong { display: block; max-width: 214px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; font-family: var(--font-serif); color: #833b52; font-size: 13px; font-weight: 700; line-height: 1.5; }
.lot-main p { display: flex; align-items: center; flex-wrap: wrap; gap: 3px; margin: 2px 0 0; }
.lot-main code { font-family: Consolas, Menlo, monospace; font-size: 12px; color: #996a62; background: #f9e7ea; padding: 0 4px; border-radius: 3px; line-height: 1.65; }
.lot-main em { font-style: normal; font-size: 12px; color: #dcbcc6; border: 1px solid #e4dfe0; border-radius: 4px; padding: 0 3px; line-height: 1.55; }
.place-cell > span { display: flex; align-items: center; gap: 3px; color: #b85675; font-size: 12px; font-weight: 600; line-height: 1.5; }
.place-cell .el-icon { font-size: 12px; color: #a6807b; }
.place-cell small { display: block; max-width: 170px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; color: #e4cdd4; font-size: 12px; line-height: 1.6; }
.spaces-cell > div:first-child { display: flex; align-items: baseline; gap: 2px; }
.spaces-cell strong { font-family: Georgia, serif; font-size: 19px; font-weight: 700; color: #b24165; line-height: 1.15; }
.spaces-cell strong.low { color: #b96474; }
.spaces-cell span { color: #d8b4c0; font-family: Georgia, serif; font-size: 12px; }
.spaces-cell small { color: #998e91; font-size: 12px; margin-left: 5px; }
.mini-track { width: 96px; height: 4px; background: #f5e1e4; border-radius: 4px; margin-top: 5px; overflow: hidden; }
.mini-track i { display: block; height: 100%; border-radius: 4px; background: linear-gradient(90deg, #ead0d8, #bf4d71); transition: width .3s ease; }
.fee-cell strong { display: block; font-family: Georgia, serif; color: #825953; font-size: 16px; font-weight: 700; line-height: 1.3; }
.fee-cell strong small { font-family: var(--font-sans); font-weight: 400; font-size: 12px; color: #a08f94; margin-left: 1px; }
.fee-cell span { display: block; color: #9b9294; font-size: 12px; margin-top: 2px; }
.hours-cell { color: #b87288; font-family: Consolas, Menlo, monospace; font-size: 12px; white-space: nowrap; }
.lot-actions { display: flex; align-items: center; gap: 3px; }
.icon-action { display: inline-flex; align-items: center; justify-content: center; gap: 2px; border: 1px solid transparent; background: transparent; padding: 5px 5px; border-color: #eacbd0; border-radius: 6px; font-size: 12px; cursor: pointer; color: #ddbec8; line-height: 1.3; transition: all .18s; }
.icon-action:hover { background: #f9f3f5; border-color: #e6c8d2; color: #b03e62; }
.icon-action.edit { color: #b84469; background: #faf2f5; border-color: #f0dbe2; }
.icon-action.edit:hover { background: #b23f63; color: #fff; border-color: #b23f63; }
.icon-action.del { color: #ae5868; background: #fdf3f5; border-color: #f0dcdf; }
.icon-action.del:hover { background: #b75a6b; color: #fff; border-color: #b75a6b; }
.icon-action .el-icon { font-size: 12px; }
.model-hint { display: flex; align-items: flex-start; gap: 9px; margin-top: 13px; padding: 12px 14px; background: rgba(252, 243, 244,.62); border: 1px solid #edcfd4; border-radius: 12px; }
.hint-glyph { width: 25px; height: 25px; flex-shrink: 0; display: inline-flex; align-items: center; justify-content: center; border-radius: 7px; background: #f5dee2; color: #a0726b; font-size: 13px; }
.model-hint p { margin: 0; color: #8f7c81; font-size: 12px; line-height: 1.85; }
.model-hint strong { color: #84605a; font-weight: 600; }
.form-section-label { display: flex; align-items: center; gap: 6px; color: #ba758b; font-family: var(--font-serif); font-size: 13px; font-weight: 700; padding: 5px 0 10px; margin-top: 3px; border-bottom: 1px dashed #eed3d8; margin-bottom: 12px; }
.form-section-label:not(:first-child) { margin-top: 4px; }
.form-section-label span { font-family: Georgia, serif; color: #b18b85; font-size: 12px; letter-spacing: .03em; }
:deep(.lot-dialog .el-form-item) { margin-bottom: 14px; }
:deep(.lot-dialog .el-form-item__label) { padding-bottom: 4px; line-height: 1.5; font-size: 12px; font-weight: 500; color: #c690a1; }
:deep(.lot-dialog .el-input-number .el-input__inner) { text-align: left; }
:deep(.lot-dialog .el-checkbox) { height: 32px; margin-right: 13px; }
:deep(.lot-dialog .el-checkbox__label) { font-size: 12px; color: #b56c83; }
.facility-block { grid-column: span 2; }
.facility-label { display: block; font-size: 12px; font-weight: 500; color: #c690a1; margin-bottom: 6px; line-height: 1.5; }
.facility-checks { display: flex; align-items: center; flex-wrap: wrap; gap: 0 3px; min-height: 32px; }
.admin-form-grid.three { grid-template-columns: repeat(3, 1fr); }
.dialog-foot { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 8px; }
.dialog-foot .btn { height: 37px; font-size: 12px; padding: 0 16px; }
.mini-spinner { width: 12px; height: 12px; border: 1.5px solid rgba(255, 255, 255,.4); border-top-color: #fff; border-radius: 50%; animation: spin .7s linear infinite; }
@media (max-width: 860px) { .lots-toolbar .toolbar-group:first-child { flex-basis: 100%; } .lots-toolbar .toolbar-group:last-child { margin-left: 0; } .admin-form-grid.three { grid-template-columns: 1fr 1fr; } .facility-block { grid-column: span 2; } }
@media (max-width: 700px) { .lots-toolbar .toolbar-group { width: 100%; } .lots-toolbar .el-input, .lots-toolbar .el-select { min-width: 100px; } .lots-toolbar .btn-sm { flex: 1; } .lot-dialog { max-width: calc(100vw - 20px) !important; margin: 12px auto; } .admin-form-grid.three { grid-template-columns: 1fr; } .facility-block { grid-column: span 1; } .lot-dialog :deep(.el-dialog__body) { max-height: 67vh; overflow-y: auto; } .dialog-foot .btn { flex: 1; padding: 0 8px; } .table-caption > small { display: none; } }
</style>
