<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell, Check, CircleCheck, CircleClose, Clock, Refresh, Search, User } from '@element-plus/icons-vue'
import { getAdminReports, reviewReport } from '@/api'
import { LOT_STATUS, REPORT_STATUS, dateTime, shortDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const validStatus = ['PENDING', 'APPROVED', 'REJECTED']
const initialStatus = validStatus.includes(String(route.query.status || '').toUpperCase()) ? String(route.query.status).toUpperCase() : ''
const filters = reactive({ status: initialStatus })
const loading = ref(false)
const loaded = ref(false)
const error = ref('')
const records = ref([])
const total = ref(0)
const page = ref(1)
const size = 8
const focusId = ref(Number(route.query.focus) || null)
const tabs = [{ value: '', label: '全部上报' }, { value: 'PENDING', label: '待审核' }, { value: 'APPROVED', label: '已采纳' }, { value: 'REJECTED', label: '已驳回' }]

const dialogVisible = ref(false)
const selected = ref(null)
const submitting = ref(false)
const reviewForm = reactive({ status: 'APPROVED', reviewNote: '' })
const isPending = computed(() => selected.value?.status === 'PENDING')
const dialogTitle = computed(() => isPending.value ? '核实并审核上报' : '上报详情')
const statusInfo = computed(() => REPORT_STATUS[selected.value?.status] || { label: selected.value?.status || '未知' })
const approvalBlocked = computed(() => selected.value && Number(selected.value.reportedFree) > Number(selected.value.totalSpaces))

async function load(targetPage = page.value) {
  loading.value = true
  error.value = ''
  try {
    const data = await getAdminReports({ status: filters.status || undefined, page: targetPage, size })
    records.value = data.records || []
    total.value = data.total || 0
    page.value = data.page || targetPage
    loaded.value = true
    if (focusId.value) {
      const target = records.value.find((r) => Number(r.id) === focusId.value)
      if (target) { openDialog(target); focusId.value = null }
    }
  } catch (err) { error.value = err.message || '上报列表加载失败' } finally { loading.value = false }
}
function changeTab(value) { if (filters.status === value) return; filters.status = value; page.value = 1; router.replace({ path: route.path, query: value ? { status: value } : {} }); load(1) }
function openDialog(row) { selected.value = row; reviewForm.status = 'APPROVED'; reviewForm.reviewNote = ''; dialogVisible.value = true }
function review(row, status) { selected.value = row; reviewForm.status = status; reviewForm.reviewNote = ''; dialogVisible.value = true }
function closeDialog() { if (!submitting.value) dialogVisible.value = false }
async function submitReview() {
  if (!selected.value || !isPending.value || submitting.value) return
  if (!['APPROVED', 'REJECTED'].includes(reviewForm.status)) { ElMessage.warning('请选择通过或驳回'); return }
  submitting.value = true
  try {
    const approved = reviewForm.status === 'APPROVED'
    await reviewReport(selected.value.id, { status: reviewForm.status, reviewNote: reviewForm.reviewNote.trim() || undefined })
    ElMessage.success(approved ? `已采纳，车场余位已同步为 ${selected.value.reportedFree} 个` : '已驳回该条上报')
    dialogVisible.value = false
    const nextPage = records.value.length === 1 && page.value > 1 ? page.value - 1 : page.value
    await load(nextPage)
  } catch (err) { ElMessage.error(err.message || '审核提交失败，请稍后重试') } finally { submitting.value = false }
}
function rowClass({ row }) { return Number(row.id) === focusId.value ? 'focus-row' : '' }
watch(() => filters.status, () => load(1))
onMounted(() => load(1))
</script>

<template>
  <div class="reports-admin">
    <div class="admin-page-head">
      <div><span class="kicker">REVIEW DESK · 共建可信数据</span><h1>余位上报审核</h1><p>核实车主提交的现场空位信息。通过后，停车场实时余位会同步更新；无论采纳还是驳回，都请留下一句清晰的说明。</p></div>
      <div class="admin-head-actions"><button type="button" class="btn btn-ghost btn-sm" :disabled="loading" @click="load(page)"><el-icon><Refresh /></el-icon>刷新列表</button></div>
    </div>

    <div class="report-notice"><span class="notice-seal"><el-icon><Bell /></el-icon></span><p><strong>审核须知</strong>　只有“待审核”记录可以通过或驳回；若上报空位数超过车场总泊位，通过会被拒绝，请先核实后驳回并填写原因。已被其他管理员处理的记录会自动提示刷新。</p></div>

    <div class="admin-toolbar admin-card report-toolbar">
      <div class="filter-tabs" role="tablist" aria-label="上报状态筛选">
        <button v-for="tab in tabs" :key="tab.value" type="button" role="tab" :aria-selected="filters.status === tab.value" :class="{ active: filters.status === tab.value }" @click="changeTab(tab.value)">{{ tab.label }}</button>
      </div>
      <span class="result-count">共找到 <strong>{{ total }}</strong> 条记录</span>
    </div>

    <div class="admin-card admin-table-card">
      <div v-if="error" class="admin-error"><strong>上报列表没能加载出来</strong><span>{{ error }}</span><button type="button" class="btn btn-ghost btn-sm" @click="load(page)">重新加载</button></div>
      <template v-else>
        <div v-if="loading && !loaded" class="admin-loading"><el-skeleton :rows="7" animated /></div>
        <template v-else>
          <div class="admin-table-wrap">
            <el-table :data="records" :row-class-name="rowClass" v-loading="loading" element-loading-text="正在整理上报记录…" style="width: 100%">
              <el-table-column label="上报车主" min-width="144">
                <template #default="{ row }"><div class="person-cell"><span class="person-avatar">{{ (row.nickname || row.username || '车').slice(0, 1) }}</span><div><strong>{{ row.nickname || row.username || '热心车主' }}</strong><small>@{{ row.username || '—' }}</small></div></div></template>
              </el-table-column>
              <el-table-column label="涉及停车场" min-width="188">
                <template #default="{ row }"><div class="lot-cell"><strong>{{ row.lotName }}</strong><small>{{ row.lotDistrict || '苏州' }} · {{ row.lotCode || '#' + row.lotId }}</small></div></template>
              </el-table-column>
              <el-table-column label="上报空位" width="105" align="center">
                <template #default="{ row }"><span class="reported-num">{{ row.reportedFree }}<small>个</small></span></template>
              </el-table-column>
              <el-table-column label="车场当前 / 总泊位" min-width="150">
                <template #default="{ row }"><div class="compare-cell"><span>当前 <b>{{ row.currentFreeSpaces }}</b></span><span>/ {{ row.totalSpaces }}</span><em v-if="Number(row.reportedFree) > Number(row.totalSpaces)" class="warn-tag">超总泊位</em></div></template>
              </el-table-column>
              <el-table-column label="提交时间" width="126"><template #default="{ row }"><span class="time-cell">{{ shortDateTime(row.createdAt) }}</span></template></el-table-column>
              <el-table-column label="状态" width="98"><template #default="{ row }"><span class="admin-status" :class="(row.status || '').toLowerCase()">{{ REPORT_STATUS[row.status]?.label || row.status }}</span></template></el-table-column>
              <el-table-column label="操作" width="168" fixed="right">
                <template #default="{ row }">
                  <div v-if="row.status === 'PENDING'" class="row-actions"><button type="button" class="row-btn approve" @click="review(row, 'APPROVED')"><el-icon><Check /></el-icon>通过</button><button type="button" class="row-btn reject" @click="review(row, 'REJECTED')"><el-icon><CircleClose /></el-icon>驳回</button></div>
                  <button v-else type="button" class="admin-action-link" @click="openDialog(row)">查看详情 <el-icon><Clock /></el-icon></button>
                </template>
              </el-table-column>
              <template #empty><div class="admin-empty"><span>笺</span><strong>这里暂时没有上报记录</strong>更换筛选条件，或等待车主分享新的现场余位。</div></template>
            </el-table>
          </div>
          <div v-if="total > 0" class="admin-pager"><small>第 {{ (page - 1) * size + 1 }}–{{ Math.min(total, page * size) }} 条，共 {{ total }} 条 · 每页 {{ size }} 条</small><el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="prev, pager, next" background @current-change="load" /></div>
        </template>
      </template>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="560px" align-center append-to-body class="admin-dialog report-dialog" :close-on-click-modal="!isPending" :close-on-press-escape="!submitting" :show-close="!submitting">
      <template v-if="selected">
        <div class="dialog-lot-banner"><div><span>上报涉及车场</span><h3>{{ selected.lotName }}</h3><p>{{ selected.lotDistrict || '苏州' }} · {{ selected.lotCode || '编号 ' + selected.lotId }} <i></i> {{ LOT_STATUS[selected.lotStatus]?.label || selected.lotStatus || '运营状态未知' }}</p></div><span class="admin-status" :class="(selected.status || '').toLowerCase()">{{ statusInfo.label }}</span></div>
        <div class="compare-board">
          <div><small>车主上报空位</small><strong>{{ selected.reportedFree }}<em>个</em></strong><span>{{ selected.nickname || selected.username || '热心车主' }} 于 {{ shortDateTime(selected.createdAt) }} 上报</span></div>
          <span class="arrow">→</span>
          <div><small>通过后车场余位将变为</small><strong>{{ selected.reportedFree }}<em>个</em></strong><span>车场现有 {{ selected.currentFreeSpaces }} 个空位 / 总泊位 {{ selected.totalSpaces }} 个</span></div>
        </div>
        <div v-if="selected.remark" class="remark-quote"><el-icon><User /></el-icon><p><strong>车主备注</strong>“{{ selected.remark }}”</p></div>
        <div v-if="approvalBlocked" class="blocked-warning"><strong>无法直接通过：</strong>车主上报的 {{ selected.reportedFree }} 个空位超过车场总泊位 {{ selected.totalSpaces }} 个，请驳回并说明原因。</div>
        <template v-if="isPending">
          <div class="review-label">审核结果 <em>*</em></div>
          <div class="review-choices">
            <button type="button" class="review-choice approve" :class="{ selected: reviewForm.status === 'APPROVED' }" :disabled="approvalBlocked || submitting" @click="reviewForm.status = 'APPROVED'"><span class="choice-icon"><el-icon><CircleCheck /></el-icon></span><div><strong>通过并采纳</strong><small>将车场实时余位同步为 {{ selected.reportedFree }} 个</small></div><i class="radio-dot"></i></button>
            <button type="button" class="review-choice reject" :class="{ selected: reviewForm.status === 'REJECTED' }" :disabled="submitting" @click="reviewForm.status = 'REJECTED'"><span class="choice-icon"><el-icon><CircleClose /></el-icon></span><div><strong>驳回上报</strong><small>不修改车场余位，并记录驳回原因</small></div><i class="radio-dot"></i></button>
          </div>
          <div class="review-label note-label">审核说明 <small>{{ reviewForm.status === 'APPROVED' ? '选填，可补充核实情况' : '建议填写驳回原因，便于车主理解' }}</small></div>
          <el-input v-model="reviewForm.reviewNote" type="textarea" :rows="3" maxlength="200" show-word-limit resize="none" :placeholder="reviewForm.status === 'APPROVED' ? '例如：已与现场工作人员核实，感谢分享。' : '例如：上报的空位数与现场实际情况不符，请下次核实后重新提交。'" />
        </template>
        <template v-else>
          <div class="processed-box"><div class="processed-title"><span class="admin-status" :class="selected.status.toLowerCase()">{{ statusInfo.label }}</span><small>审核完成于 {{ shortDateTime(selected.reviewedAt) }}</small></div><div class="admin-info-row"><label>审核说明</label><div>{{ selected.reviewNote || '管理员未填写额外说明' }}</div></div><div v-if="selected.status === 'APPROVED'" class="approved-effect">该上报已采纳，车场当前实时余位已同步更新。若之后有新变化，可在停车场管理中继续调整。</div></div>
        </template>
      </template>
      <template #footer>
        <div v-if="isPending" class="dialog-foot"><button type="button" class="btn btn-ghost btn-sm" :disabled="submitting" @click="dialogVisible = false">再核实一下</button><button type="button" class="btn btn-sm" :class="reviewForm.status === 'REJECTED' ? 'btn-vermilion' : 'btn-primary'" :disabled="submitting || (reviewForm.status === 'APPROVED' && approvalBlocked)" @click="submitReview"><span v-if="submitting" class="mini-spinner"></span>{{ submitting ? '正在提交…' : (reviewForm.status === 'APPROVED' ? '确认通过并同步余位' : '确认驳回该上报') }}</button></div>
        <div v-else class="dialog-foot"><button type="button" class="btn btn-primary btn-sm" @click="dialogVisible = false">知道了</button></div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.report-notice { display: flex; align-items: flex-start; gap: 10px; padding: 11px 15px; margin-bottom: 13px; background: #fcf0f2; border: 1px solid #f0cdd3; border-radius: 12px; }
.notice-seal { width: 26px; height: 26px; flex-shrink: 0; display: inline-flex; align-items: center; justify-content: center; border-radius: 7px; color: #a5756d; background: #f5dade; font-size: 14px; }
.report-notice p { margin: 0; color: #886c74; font-size: 12px; line-height: 1.85; }
.report-notice strong { color: #865851; font-weight: 600; }
.report-toolbar { padding: 12px 17px; }
.filter-tabs { display: flex; align-items: center; gap: 4px; flex-wrap: wrap; }
.filter-tabs button { border: 1px solid transparent; background: transparent; border-radius: 9px; padding: 6px 13px; cursor: pointer; color: #897d80; font-size: 12px; font-weight: 500; transition: all .2s; }
.filter-tabs button:hover { color: var(--jade); background: #f4f1f2; }
.filter-tabs button.active { color: #fdf5f7; background: var(--jade); box-shadow: 0 5px 11px -7px rgba(155, 54, 86,.62); font-weight: 600; }
.result-count { color: #958a8d; font-size: 12px; }
.result-count strong { font-family: Georgia, serif; font-size: 14px; color: #bd798e; padding: 0 2px; }
.person-cell { display: flex; align-items: center; gap: 7px; }
.person-avatar { width: 28px; height: 28px; border-radius: 8px 8px 8px 3px; background: #f9f1f4; color: #bc5475; display: inline-flex; align-items: center; justify-content: center; font-family: var(--font-serif); font-size: 12px; font-weight: 700; flex-shrink: 0; }
.person-cell strong { display: block; font-size: 12px; font-weight: 600; color: var(--ink); line-height: 1.5; max-width: 100px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.person-cell small { display: block; color: #a1989a; font-size: 12px; line-height: 1.5; max-width: 100px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.lot-cell strong { display: block; max-width: 180px; font-family: var(--font-serif); font-size: 12.5px; font-weight: 700; color: #8c4259; line-height: 1.5; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.lot-cell small { display: block; color: #9d9295; font-size: 12px; line-height: 1.6; }
.reported-num { font-family: Georgia, serif; font-size: 20px; font-weight: 700; color: #ac3d60; line-height: 1; }
.reported-num small { font-family: var(--font-sans); font-size: 12px; font-weight: 400; color: #e5cdd5; margin-left: 3px; }
.compare-cell { display: flex; align-items: center; flex-wrap: wrap; gap: 3px 4px; font-size: 12px; color: #94898c; }
.compare-cell b { font-family: Georgia, serif; font-size: 14px; color: #bc778d; font-weight: 600; }
.warn-tag { font-style: normal; font-size: 12px; padding: 0 5px; color: #ad5868; background: #f9ebee; border-radius: 5px; line-height: 1.6; }
.time-cell { font-size: 12px; color: #dbbbc5; white-space: nowrap; }
.row-actions { display: flex; gap: 5px; }
.row-btn { display: inline-flex; align-items: center; gap: 2px; font-size: 12px; padding: 4px 8px; border-radius: 7px; border: 1px solid transparent; cursor: pointer; font-weight: 600; transition: all .18s; white-space: nowrap; }
.row-btn.approve { color: #b23f63; background: #f9f2f4; border-color: #edd7de; }
.row-btn.approve:hover { background: #b23f63; color: #fff; }
.row-btn.reject { color: #b05767; background: #fcf5f7; border-color: #efd9dd; }
.row-btn.reject:hover { background: #b65a6b; color: #fff; }
:deep(.el-table .focus-row td.el-table__cell) { background: #fdf3f5 !important; }
:deep(.el-table .el-table__row) { transition: background .2s; }
:deep(.el-loading-mask) { background-color: rgba(253, 245, 247,.7); }
.dialog-lot-banner { display: flex; justify-content: space-between; align-items: flex-start; gap: 9px; padding: 2px 0 13px; border-bottom: 1px dashed #eed2d7; }
.dialog-lot-banner > div > span { font-size: 12px; color: #9c888d; letter-spacing: .06em; }
.dialog-lot-banner h3 { margin: 3px 0 3px; font-family: var(--font-serif); font-size: 19px; font-weight: 700; color: var(--ink); }
.dialog-lot-banner p { margin: 0; color: #968a8d; font-size: 12px; }
.dialog-lot-banner p i { display: inline-block; width: 3px; height: 3px; background: #b9a29f; border-radius: 50%; vertical-align: middle; margin: 0 4px; }
.compare-board { display: flex; align-items: center; justify-content: space-between; gap: 7px; padding: 13px 0 12px; }
.compare-board > div { flex: 1; min-width: 0; padding: 10px 11px; border-radius: 10px; background: #fbf4f5; border: 1px solid #f1dade; }
.compare-board > div:last-child { background: #faf3f5; border-color: #f2e1e7; }
.compare-board small { display: block; color: #8f8386; font-size: 12px; }
.compare-board strong { display: block; margin: 2px 0 1px; font-family: Georgia, serif; font-size: 25px; line-height: 1.25; color: #ae3d61; }
.compare-board strong em { font-family: var(--font-sans); font-style: normal; font-size: 12px; font-weight: 400; color: #e3c9d1; margin-left: 3px; }
.compare-board span { display: block; color: #9b9294; font-size: 12px; line-height: 1.7; }
.compare-board > .arrow { font-family: Georgia, serif; color: #b9a29e; font-size: 18px; flex: 0 0 auto; }
.remark-quote { display: flex; gap: 7px; padding: 8px 11px; border-radius: 8px; background: #fcf1f3; color: #a07b75; margin-bottom: 11px; }
.remark-quote .el-icon { margin-top: 3px; font-size: 12px; flex-shrink: 0; }
.remark-quote p { margin: 0; color: #7a5d65; font-size: 12px; line-height: 1.75; overflow-wrap: anywhere; }
.remark-quote strong { display: block; font-size: 12px; color: #9f7a75; font-weight: 600; letter-spacing: .04em; margin-bottom: 1px; }
.blocked-warning { padding: 9px 11px; border-radius: 8px; border-left: 3px solid var(--vermilion); background: #fcf4f6; color: #a15664; font-size: 12px; line-height: 1.8; margin-bottom: 12px; }
.review-label { margin: 1px 0 7px; color: #ae5a75; font-size: 12px; font-weight: 600; }
.review-label em { color: var(--vermilion); font-style: normal; }
.review-label small { margin-left: 5px; font-size: 12px; font-weight: 400; color: #9a9294; }
.review-label.note-label { margin-top: 12px; margin-bottom: 6px; }
.review-choices { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.review-choice { display: flex; align-items: flex-start; gap: 7px; position: relative; text-align: left; font-family: inherit; padding: 10px 8px; background: #fcf6f7; border: 1px solid #eed5d9; border-radius: 10px; cursor: pointer; transition: all .18s; }
.review-choice .choice-icon { font-size: 17px; display: inline-flex; margin-top: 0; color: #c190a0; flex-shrink: 0; }
.review-choice strong { display: block; font-size: 12px; font-weight: 600; color: var(--ink); line-height: 1.45; }
.review-choice small { display: block; font-size: 12px; color: #9c9294; line-height: 1.7; margin-top: 2px; }
.review-choice .radio-dot { width: 11px; height: 11px; border-radius: 50%; border: 1px solid #cfc6c9; flex-shrink: 0; margin-top: 3px; margin-left: auto; }
.review-choice.approve.selected { border-color: #deb8c4; background: #faf2f5; box-shadow: 0 0 0 1px #deb8c4 inset; }
.review-choice.approve.selected .choice-icon, .review-choice.approve.selected strong { color: #b03c60; }
.review-choice.approve.selected .radio-dot { border-color: #bf5073; background: #bf5073; box-shadow: inset 0 0 0 2px #faf2f5; }
.review-choice.reject.selected { border-color: #c88d98; background: #fdf9f9; box-shadow: 0 0 0 1px #c88d98 inset; }
.review-choice.reject.selected .choice-icon, .review-choice.reject.selected strong { color: #b15969; }
.review-choice.reject.selected .radio-dot { border-color: #b66776; background: #b66776; box-shadow: inset 0 0 0 2px #fdf9f9; }
.review-choice:disabled { opacity: .45; cursor: not-allowed; }
.processed-box { margin-top: 3px; padding: 12px 13px; border-radius: 11px; background: #fbf4f5; border: 1px solid #f0d7db; }
.processed-title { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 7px; }
.processed-title small { color: #999092; font-size: 12px; }
.processed-box .admin-info-row { padding: 6px 0; }
.approved-effect { margin-top: 8px; padding-top: 8px; border-top: 1px dashed #e9c9cf; font-size: 12px; line-height: 1.8; color: #c78b9e; }
.dialog-foot { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 8px; }
.dialog-foot .btn { font-size: 12px; height: 37px; padding: 0 16px; }
.mini-spinner { width: 12px; height: 12px; border: 1.5px solid rgba(255, 255, 255,.4); border-top-color: #fff; border-radius: 50%; animation: spin .7s linear infinite; }
@media (max-width: 700px) {
  .report-notice { padding: 10px 11px; }
  .report-toolbar { align-items: center; }
  .filter-tabs { width: 100%; }
  .filter-tabs button { flex: 1; padding: 7px 8px; font-size: 12px; }
  .review-choices { grid-template-columns: 1fr; }
  .compare-board { align-items: stretch; }
  .compare-board > .arrow { align-self: center; font-size: 13px; }
  .compare-board strong { font-size: 22px; }
  .report-dialog { max-width: calc(100vw - 24px) !important; margin: 12px auto; }
  .dialog-foot .btn { flex: 1; padding: 0 9px; font-size: 12px; }
}
</style>
