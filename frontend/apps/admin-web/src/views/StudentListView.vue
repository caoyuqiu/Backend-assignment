<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { ArrowDown, Download } from '@element-plus/icons-vue';
import PageContainer from '@/components/PageContainer.vue';
import { useAdminAuthStore } from '@/stores/auth';
import {
  applyPlaintextStudentExport,
  approveStudentExport,
  createMaskedStudentExport,
  downloadStudentExport,
  getStudent,
  listStudentExports,
  listStudentFootprints,
  listStudentInterviewSessions,
  listStudentPracticeSessions,
  listStudentPracticedQuestions,
  listStudents,
  updateStudentStatus,
  type FootprintBrief,
  type InterviewSessionBrief,
  type PracticeSessionBrief,
  type PracticedQuestionBrief,
  type StudentDetail,
  type StudentExportRequest,
  type StudentSummary,
} from '@/api';
import {
  DIFFICULTY_LABEL,
  EXPORT_FIELD_LABEL,
  EXPORT_STATUS_LABEL,
  EXPORT_TYPE_LABEL,
  QUESTION_TYPE_LABEL,
  SESSION_STATUS_LABEL,
  STUDENT_STATUS_LABEL,
  dictLabel,
  formatDateTime,
} from '@/utils/format';

const auth = useAdminAuthStore();
const currentAdminId = computed(() => auth.admin?.id ?? '');

const loading = ref(false);
const exporting = ref(false);
const rows = ref<StudentSummary[]>([]);
const total = ref(0);

const filters = reactive({ keyword: '', status: '' });
const query = reactive({ page: 1, page_size: 20 });

const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<StudentDetail | null>(null);

const statCards = computed(() => {
  const stats = detail.value?.stats;
  if (!stats) return [];
  return [
    { label: '学习天数', value: stats.learning_days },
    { label: '已学课程', value: stats.learned_course_count },
    { label: '做题数', value: stats.answered_count },
    { label: '面试数', value: stats.interview_count },
    { label: '待复习错题', value: stats.wrong_question_count },
  ];
});

const plaintextVisible = ref(false);
const plaintextSaving = ref(false);
const plaintextForm = reactive({ purpose: '' });

const exportRecordsVisible = ref(false);
const exportRecordsLoading = ref(false);
const exportRecords = ref<StudentExportRequest[]>([]);
const exportTotal = ref(0);
const exportFilters = reactive({
  export_type: '' as '' | 'masked' | 'plaintext',
  status: '' as '' | 'pending' | 'approved' | 'rejected' | 'expired',
});
const exportQuery = reactive({ page: 1, page_size: 20 });

const approvalVisible = ref(false);
const approvalSaving = ref(false);
const approvalTarget = ref<StudentExportRequest | null>(null);
const approvalForm = reactive({
  decision: 'approved' as 'approved' | 'rejected',
  comment: '',
});

const recordsVisible = ref(false);
const recordsLoading = ref(false);
const recordsType = ref<'footprint' | 'practice' | 'practiced' | 'interview'>('practice');
const recordsStudentId = ref('');
const footprintRows = ref<FootprintBrief[]>([]);
const practiceRows = ref<PracticeSessionBrief[]>([]);
const practicedRows = ref<PracticedQuestionBrief[]>([]);
const interviewRows = ref<InterviewSessionBrief[]>([]);
const recordsTotal = ref(0);
const recordsQuery = reactive({ page: 1, page_size: 10 });
const recordsTitle = computed(() => {
  if (recordsType.value === 'footprint') return '学习足迹';
  if (recordsType.value === 'practiced') return '刷题记录';
  if (recordsType.value === 'interview') return '面试记录';
  return '练习记录';
});

async function load() {
  loading.value = true;
  try {
    const data = await listStudents({
      keyword: filters.keyword || undefined,
      status: filters.status || undefined,
      page: query.page,
      page_size: query.page_size,
    });
    rows.value = data.items;
    total.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载学员列表失败');
  } finally {
    loading.value = false;
  }
}

function search() {
  query.page = 1;
  void load();
}

function reset() {
  filters.keyword = '';
  filters.status = '';
  query.page = 1;
  void load();
}

function onSizeChange() {
  query.page = 1;
  void load();
}

async function openDetail(id: string) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getStudent(id);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载学员详情失败');
  } finally {
    detailLoading.value = false;
  }
}

async function changeStatus(row: StudentSummary, target: 'active' | 'disabled') {
  if (target === 'disabled') {
    try {
      const { value } = await ElMessageBox.prompt('请输入禁用原因（选填）', `禁用学员：${row.nickname}`, {
        confirmButtonText: '确认禁用',
        cancelButtonText: '取消',
        inputPlaceholder: '例如：违规操作',
      });
      await updateStudentStatus(row.id, { status: 'disabled', disabled_reason: value || undefined });
    } catch (e) {
      if (e === 'cancel' || e === 'close') return;
      ElMessage.error(e instanceof Error ? e.message : '操作失败');
      return;
    }
  } else {
    try {
      await ElMessageBox.confirm(`确定启用学员「${row.nickname}」吗？`, '启用学员', { type: 'warning' });
      await updateStudentStatus(row.id, { status: 'active' });
    } catch (e) {
      if (e === 'cancel' || e === 'close') return;
      ElMessage.error(e instanceof Error ? e.message : '操作失败');
      return;
    }
  }
  ElMessage.success('操作成功');
  await load();
}

function today() {
  return new Date().toISOString().slice(0, 10);
}

function saveBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

async function exportMasked() {
  exporting.value = true;
  try {
    const request = await createMaskedStudentExport({
      keyword: filters.keyword || undefined,
      status: filters.status || undefined,
    });
    const response = await downloadStudentExport(request.id);
    saveBlob(response.data, `学员列表_脱敏_${today()}.xlsx`);
    ElMessage.success('脱敏导出成功');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '导出失败');
  } finally {
    exporting.value = false;
  }
}

function onExportCommand(command: string) {
  if (command === 'masked') {
    void exportMasked();
  } else if (command === 'plaintext') {
    plaintextForm.purpose = '';
    plaintextVisible.value = true;
  } else if (command === 'records') {
    void openExportRecords();
  }
}

async function submitPlaintext() {
  if (!plaintextForm.purpose.trim()) {
    ElMessage.warning('请填写导出用途');
    return;
  }
  plaintextSaving.value = true;
  try {
    await applyPlaintextStudentExport({
      filters: {
        keyword: filters.keyword || undefined,
        status: filters.status || undefined,
      },
      purpose: plaintextForm.purpose.trim(),
    });
    ElMessage.success('明文导出申请已提交，需另一名超级管理员审批');
    plaintextVisible.value = false;
    await openExportRecords();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '提交申请失败');
  } finally {
    plaintextSaving.value = false;
  }
}

async function openExportRecords() {
  exportRecordsVisible.value = true;
  exportQuery.page = 1;
  await loadExportRecords();
}

async function loadExportRecords() {
  exportRecordsLoading.value = true;
  try {
    const data = await listStudentExports({
      export_type: exportFilters.export_type || undefined,
      status: exportFilters.status || undefined,
      page: exportQuery.page,
      page_size: exportQuery.page_size,
    });
    exportRecords.value = data.items;
    exportTotal.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载导出记录失败');
  } finally {
    exportRecordsLoading.value = false;
  }
}

function onExportSizeChange() {
  exportQuery.page = 1;
  void loadExportRecords();
}

function exportStatusTagType(status: string): 'success' | 'warning' | 'danger' | 'info' {
  if (status === 'approved') return 'success';
  if (status === 'pending') return 'warning';
  if (status === 'rejected') return 'danger';
  return 'info';
}

function fieldScopeText(row: StudentExportRequest): string {
  return row.field_scope.map((field) => EXPORT_FIELD_LABEL[field] ?? field).join('、') || '-';
}

function canApproveRow(row: StudentExportRequest): boolean {
  return (
    row.export_type === 'plaintext' &&
    row.status === 'pending' &&
    auth.hasPermission('student.export_plaintext.approve') &&
    row.requested_by !== currentAdminId.value
  );
}

function canDownloadRow(row: StudentExportRequest): boolean {
  if (row.status !== 'approved') return false;
  if (row.export_type === 'plaintext') return row.requested_by === currentAdminId.value;
  return true;
}

function openApproval(row: StudentExportRequest) {
  approvalTarget.value = row;
  approvalForm.decision = 'approved';
  approvalForm.comment = '';
  approvalVisible.value = true;
}

async function submitApproval() {
  if (!approvalTarget.value) return;
  if (approvalForm.decision === 'rejected' && !approvalForm.comment.trim()) {
    ElMessage.warning('驳回时请填写原因');
    return;
  }
  approvalSaving.value = true;
  try {
    await approveStudentExport(approvalTarget.value.id, {
      decision: approvalForm.decision,
      comment: approvalForm.comment.trim() || undefined,
    });
    ElMessage.success(approvalForm.decision === 'approved' ? '已通过并生成明文文件' : '已驳回申请');
    approvalVisible.value = false;
    await loadExportRecords();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '审批失败');
  } finally {
    approvalSaving.value = false;
  }
}

async function downloadExportRecord(row: StudentExportRequest) {
  try {
    const response = await downloadStudentExport(row.id);
    const fileName =
      row.export_type === 'plaintext'
        ? `学员列表_明文_${today()}.xlsx`
        : `学员列表_脱敏_${today()}.xlsx`;
    saveBlob(response.data, fileName);
    ElMessage.success('下载成功');
    await loadExportRecords();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '下载失败');
  }
}

async function openRecords(studentId: string, type: 'footprint' | 'practice' | 'practiced' | 'interview') {
  recordsVisible.value = true;
  recordsType.value = type;
  recordsStudentId.value = studentId;
  recordsQuery.page = 1;
  footprintRows.value = [];
  practiceRows.value = [];
  practicedRows.value = [];
  interviewRows.value = [];
  await loadRecords();
}

async function loadRecords() {
  recordsLoading.value = true;
  try {
    const params = { page: recordsQuery.page, page_size: recordsQuery.page_size };
    if (recordsType.value === 'footprint') {
      const data = await listStudentFootprints(recordsStudentId.value, params);
      footprintRows.value = data.items;
      recordsTotal.value = data.total;
    } else if (recordsType.value === 'practice') {
      const data = await listStudentPracticeSessions(recordsStudentId.value, params);
      practiceRows.value = data.items;
      recordsTotal.value = data.total;
    } else if (recordsType.value === 'practiced') {
      const data = await listStudentPracticedQuestions(recordsStudentId.value, params);
      practicedRows.value = data.items;
      recordsTotal.value = data.total;
    } else {
      const data = await listStudentInterviewSessions(recordsStudentId.value, params);
      interviewRows.value = data.items;
      recordsTotal.value = data.total;
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载记录失败');
  } finally {
    recordsLoading.value = false;
  }
}

function onRecordsSizeChange() {
  recordsQuery.page = 1;
  void loadRecords();
}

function statusTagType(status: string): 'success' | 'danger' | 'warning' {
  if (status === 'active') return 'success';
  if (status === 'disabled') return 'danger';
  return 'warning';
}

onMounted(() => {
  void load();
});
</script>

<template>
  <PageContainer title="学员管理" description="查看学员、启用/禁用、学习记录与导出审批（A11）">
    <template #actions>
      <el-dropdown v-permission="'student.export_masked'" trigger="click" @command="onExportCommand">
        <el-button type="primary" plain :loading="exporting">
          <el-icon><Download /></el-icon>
          导出
          <el-icon class="el-icon--right"><ArrowDown /></el-icon>
        </el-button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="masked">脱敏导出（当前筛选）</el-dropdown-item>
            <el-dropdown-item
              v-if="auth.hasPermission('student.export_plaintext.apply')"
              command="plaintext"
            >
              申请明文导出
            </el-dropdown-item>
            <el-dropdown-item divided command="records">导出记录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </template>

    <el-card shadow="never">
      <div class="filter-row">
        <el-input
          v-model="filters.keyword"
          placeholder="昵称 / 手机号"
          clearable
          style="width: 220px"
          @keyup.enter="search"
        />
        <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 160px">
          <el-option label="正常" value="active" />
          <el-option label="已禁用" value="disabled" />
          <el-option label="注销中" value="cancelling" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="muted">共 {{ total }} 位学员</span>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="nickname" label="昵称" min-width="120" />
        <el-table-column prop="phone_masked" label="手机号" width="140" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="light">
              {{ dictLabel(STUDENT_STATUS_LABEL, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="learning_days" label="学习天数" width="100" align="center" />
        <el-table-column prop="answered_count" label="做题数" width="90" align="center" />
        <el-table-column prop="interview_count" label="面试数" width="90" align="center" />
        <el-table-column label="注册时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column label="最近登录" width="170">
          <template #default="{ row }">{{ formatDateTime(row.last_login_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
            <el-button
              v-if="row.status === 'active'"
              v-permission="'student.status'"
              link
              type="danger"
              @click="changeStatus(row, 'disabled')"
            >
              禁用
            </el-button>
            <el-button
              v-else-if="row.status === 'disabled'"
              v-permission="'student.status'"
              link
              type="success"
              @click="changeStatus(row, 'active')"
            >
              启用
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.page_size"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="onSizeChange"
        />
      </div>
    </el-card>

    <el-drawer v-model="detailVisible" title="学员详情" size="680px">
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="昵称">{{ detail.student.nickname }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ detail.student.phone_masked }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="statusTagType(detail.student.status)" effect="light">
                {{ dictLabel(STUDENT_STATUS_LABEL, detail.student.status) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="录音授权">
              {{ detail.student.recording_consent_status === 'allowed' ? '允许' : '已撤回' }}
            </el-descriptions-item>
            <el-descriptions-item label="注册时间">
              {{ formatDateTime(detail.student.created_at) }}
            </el-descriptions-item>
            <el-descriptions-item label="最近登录">
              {{ formatDateTime(detail.student.last_login_at) }}
            </el-descriptions-item>
            <el-descriptions-item v-if="detail.student.disabled_at" label="禁用时间">
              {{ formatDateTime(detail.student.disabled_at) }}
            </el-descriptions-item>
            <el-descriptions-item v-if="detail.student.disabled_reason" label="禁用原因">
              {{ detail.student.disabled_reason }}
            </el-descriptions-item>
          </el-descriptions>

          <div class="stat-grid">
            <div v-for="item in statCards" :key="item.label" class="stat-box">
              <div class="stat-num">{{ item.value }}</div>
              <div class="stat-label">{{ item.label }}</div>
            </div>
          </div>

          <div class="section-head">
            <h4 class="section-title">最近刷题</h4>
            <el-button link type="primary" @click="openRecords(detail.student.id, 'practiced')">
              查看全部
            </el-button>
          </div>
          <el-table :data="detail.recent_practiced_questions" size="small" empty-text="暂无刷题记录">
            <el-table-column label="题干" min-width="240" show-overflow-tooltip>
              <template #default="{ row }">{{ row.stem || '题目已删除' }}</template>
            </el-table-column>
            <el-table-column label="题型" width="70">
              <template #default="{ row }">{{ dictLabel(QUESTION_TYPE_LABEL, row.question_type) }}</template>
            </el-table-column>
            <el-table-column prop="stage_name" label="阶段" width="120" />
            <el-table-column label="最近结果" width="90">
              <template #default="{ row }">
                <el-tag v-if="row.last_is_correct === true" size="small" type="success" effect="light">答对</el-tag>
                <el-tag v-else-if="row.last_is_correct === false" size="small" type="danger" effect="light">答错</el-tag>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column prop="practice_count" label="练习次数" width="90" align="center" />
            <el-table-column label="最近练习时间" width="150">
              <template #default="{ row }">{{ formatDateTime(row.last_practiced_at) }}</template>
            </el-table-column>
          </el-table>

          <div class="section-head">
            <h4 class="section-title">最近练习会话</h4>
            <el-button link type="primary" @click="openRecords(detail.student.id, 'practice')">
              查看全部
            </el-button>
          </div>
          <el-table :data="detail.recent_practice_sessions" size="small" empty-text="暂无练习会话">
            <el-table-column prop="subject_name" label="学科" min-width="110" />
            <el-table-column prop="stage_name" label="阶段" min-width="110" />
            <el-table-column prop="total_questions" label="题数" width="70" align="center" />
            <el-table-column label="得分" width="100">
              <template #default="{ row }">{{ row.score }} / {{ row.max_score }}</template>
            </el-table-column>
            <el-table-column label="完成时间" width="150">
              <template #default="{ row }">{{ formatDateTime(row.completed_at) }}</template>
            </el-table-column>
          </el-table>

          <div class="section-head">
            <h4 class="section-title">最近面试</h4>
            <el-button link type="primary" @click="openRecords(detail.student.id, 'interview')">
              查看全部
            </el-button>
          </div>
          <el-table :data="detail.recent_interview_sessions" size="small" empty-text="暂无面试记录">
            <el-table-column prop="subject_name" label="学科" min-width="110" />
            <el-table-column label="难度" width="80">
              <template #default="{ row }">{{ dictLabel(DIFFICULTY_LABEL, row.difficulty) }}</template>
            </el-table-column>
            <el-table-column prop="question_count" label="题数" width="70" align="center" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">{{ dictLabel(SESSION_STATUS_LABEL, row.status) }}</template>
            </el-table-column>
            <el-table-column label="总分" width="80">
              <template #default="{ row }">{{ row.total_score ?? '-' }}</template>
            </el-table-column>
            <el-table-column label="开始时间" width="150">
              <template #default="{ row }">{{ formatDateTime(row.started_at) }}</template>
            </el-table-column>
          </el-table>

          <div class="section-head">
            <h4 class="section-title">最近学习足迹</h4>
            <el-button link type="primary" @click="openRecords(detail.student.id, 'footprint')">
              查看全部
            </el-button>
          </div>
          <el-table :data="detail.recent_footprints" size="small" empty-text="暂无学习足迹">
            <el-table-column label="课程" min-width="200">
              <template #default="{ row }">
                {{ row.course_title ?? '课程已删除' }}
                <el-tag v-if="row.course_deleted" size="small" type="info" effect="plain">已删除</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="点击时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.clicked_at) }}</template>
            </el-table-column>
          </el-table>
        </template>
        <el-empty v-else description="暂无数据" />
      </div>
    </el-drawer>

    <el-dialog v-model="plaintextVisible" title="申请明文导出" width="560px">
      <el-alert
        title="明文导出包含完整手机号，需要另一名超级管理员审批；文件 24 小时内有效且仅可下载 1 次。"
        type="warning"
        :closable="false"
        show-icon
        class="mb"
      />
      <el-form label-width="90px">
        <el-form-item label="导出范围">
          <div class="scope-text">
            关键词：{{ filters.keyword || '不限' }}；状态：{{ filters.status || '全部' }}
          </div>
        </el-form-item>
        <el-form-item label="导出用途">
          <el-input
            v-model="plaintextForm.purpose"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请说明用途，例如：核对学员学习情况、客服回访等"
          />
        </el-form-item>
        <el-form-item label="导出字段">
          <div class="scope-text">昵称、手机号、注册时间、学习天数、刷题数、面试数（默认全部）</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="plaintextVisible = false">取消</el-button>
        <el-button type="primary" :loading="plaintextSaving" @click="submitPlaintext">提交申请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="exportRecordsVisible" title="导出记录" width="1080px" top="5vh">
      <div class="export-hint">
        脱敏导出可由有导出权限的账号下载；明文导出仅申请人本人可下载，审批人不能代下载。
      </div>
      <div class="export-filter-row">
        <el-select v-model="exportFilters.export_type" placeholder="全部类型" clearable style="width: 150px" @change="loadExportRecords">
          <el-option label="脱敏导出" value="masked" />
          <el-option label="明文导出" value="plaintext" />
        </el-select>
        <el-select v-model="exportFilters.status" placeholder="全部状态" clearable style="width: 150px" @change="loadExportRecords">
          <el-option label="待审批" value="pending" />
          <el-option label="已通过" value="approved" />
          <el-option label="已驳回" value="rejected" />
          <el-option label="已过期" value="expired" />
        </el-select>
        <span class="muted">共 {{ exportTotal }} 条记录</span>
      </div>
      <el-table v-loading="exportRecordsLoading" :data="exportRecords" size="small" empty-text="暂无导出记录">
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag :type="row.export_type === 'plaintext' ? 'warning' : 'primary'" size="small" effect="light">
              {{ dictLabel(EXPORT_TYPE_LABEL, row.export_type) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="exportStatusTagType(row.status)" size="small" effect="light">
              {{ dictLabel(EXPORT_STATUS_LABEL, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请人" width="110">
          <template #default="{ row }">{{ row.requested_by_name || '-' }}</template>
        </el-table-column>
        <el-table-column label="用途" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.purpose || '-' }}</template>
        </el-table-column>
        <el-table-column label="导出字段" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ fieldScopeText(row) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column label="有效期至" width="150">
          <template #default="{ row }">{{ formatDateTime(row.file_expires_at) }}</template>
        </el-table-column>
        <el-table-column prop="download_count" label="下载次数" width="90" align="center" />
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="canApproveRow(row)"
              link
              type="warning"
              @click="openApproval(row)"
            >
              审批
            </el-button>
            <el-button
              v-if="canDownloadRow(row)"
              link
              type="primary"
              @click="downloadExportRecord(row)"
            >
              下载
            </el-button>
            <span v-if="!canApproveRow(row) && !canDownloadRow(row)" class="muted">-</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="exportQuery.page"
          v-model:page-size="exportQuery.page_size"
          :total="exportTotal"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadExportRecords"
          @size-change="onExportSizeChange"
        />
      </div>
    </el-dialog>

    <el-dialog v-model="approvalVisible" title="审批明文导出" width="520px">
      <el-descriptions v-if="approvalTarget" :column="1" border class="mb">
        <el-descriptions-item label="申请人">{{ approvalTarget.requested_by_name || '-' }}</el-descriptions-item>
        <el-descriptions-item label="用途">{{ approvalTarget.purpose || '-' }}</el-descriptions-item>
        <el-descriptions-item label="导出字段">{{ fieldScopeText(approvalTarget) }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ formatDateTime(approvalTarget.created_at) }}</el-descriptions-item>
      </el-descriptions>
      <el-radio-group v-model="approvalForm.decision">
        <el-radio value="approved">通过并生成文件</el-radio>
        <el-radio value="rejected">驳回</el-radio>
      </el-radio-group>
      <el-input
        v-model="approvalForm.comment"
        type="textarea"
        :rows="3"
        class="approval-comment"
        :placeholder="approvalForm.decision === 'rejected' ? '驳回原因（必填）' : '审批意见（选填）'"
      />
      <template #footer>
        <el-button @click="approvalVisible = false">取消</el-button>
        <el-button type="primary" :loading="approvalSaving" @click="submitApproval">提交审批</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="recordsVisible" :title="recordsTitle" width="900px" top="8vh">
      <div v-loading="recordsLoading">
        <el-table v-if="recordsType === 'practice'" :data="practiceRows" size="small" empty-text="暂无练习记录">
          <el-table-column prop="subject_name" label="学科" min-width="120" />
          <el-table-column prop="stage_name" label="阶段" min-width="120" />
          <el-table-column prop="total_questions" label="题数" width="70" align="center" />
          <el-table-column label="答对 / 答错" width="110" align="center">
            <template #default="{ row }">{{ row.correct_count }} / {{ row.wrong_count }}</template>
          </el-table-column>
          <el-table-column label="得分" width="110">
            <template #default="{ row }">{{ row.score }} / {{ row.max_score }}</template>
          </el-table-column>
          <el-table-column label="完成时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.completed_at) }}</template>
          </el-table-column>
        </el-table>

        <el-table v-else-if="recordsType === 'practiced'" :data="practicedRows" size="small" empty-text="暂无刷题记录">
          <el-table-column label="题干" min-width="260" show-overflow-tooltip>
            <template #default="{ row }">{{ row.stem || '题目已删除' }}</template>
          </el-table-column>
          <el-table-column prop="subject_name" label="学科" width="130" />
          <el-table-column prop="stage_name" label="阶段" width="120" />
          <el-table-column label="题型" width="70">
            <template #default="{ row }">{{ dictLabel(QUESTION_TYPE_LABEL, row.question_type) }}</template>
          </el-table-column>
          <el-table-column label="最近结果" width="90">
            <template #default="{ row }">
              <el-tag v-if="row.last_is_correct === true" size="small" type="success" effect="light">答对</el-tag>
              <el-tag v-else-if="row.last_is_correct === false" size="small" type="danger" effect="light">答错</el-tag>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column prop="practice_count" label="练习次数" width="90" align="center" />
          <el-table-column label="最近练习时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.last_practiced_at) }}</template>
          </el-table-column>
        </el-table>

        <el-table v-else-if="recordsType === 'interview'" :data="interviewRows" size="small" empty-text="暂无面试记录">
          <el-table-column prop="subject_name" label="学科" min-width="120" />
          <el-table-column label="难度" width="80">
            <template #default="{ row }">{{ dictLabel(DIFFICULTY_LABEL, row.difficulty) }}</template>
          </el-table-column>
          <el-table-column prop="question_count" label="题数" width="70" align="center" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">{{ dictLabel(SESSION_STATUS_LABEL, row.status) }}</template>
          </el-table-column>
          <el-table-column label="总分" width="80">
            <template #default="{ row }">{{ row.total_score ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="开始时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.started_at) }}</template>
          </el-table-column>
          <el-table-column label="结束时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.ended_at) }}</template>
          </el-table-column>
        </el-table>

        <el-table v-else :data="footprintRows" size="small" empty-text="暂无学习足迹">
          <el-table-column prop="subject_name" label="学科" min-width="120" />
          <el-table-column label="课程" min-width="260">
            <template #default="{ row }">
              {{ row.course_title ?? '课程已删除' }}
              <el-tag v-if="row.course_deleted" size="small" type="info" effect="plain">已删除</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="点击时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.clicked_at) }}</template>
          </el-table-column>
        </el-table>

        <div class="pager">
          <el-pagination
            v-model:current-page="recordsQuery.page"
            v-model:page-size="recordsQuery.page_size"
            :total="recordsTotal"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next"
            @current-change="loadRecords"
            @size-change="onRecordsSizeChange"
          />
        </div>
      </div>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}
.muted {
  margin-left: auto;
  font-size: 12px;
  color: #a8abb2;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.stat-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 10px;
  margin-top: 16px;
}
.stat-box {
  padding: 12px;
  border-radius: 8px;
  background: #f5f7fa;
  text-align: center;
}
.stat-num {
  font-size: 20px;
  font-weight: 700;
  color: #1f2329;
}
.stat-label {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 20px 0 8px;
}
.section-title {
  margin: 0;
  font-size: 14px;
  color: #303133;
}
.export-hint {
  margin-bottom: 12px;
  padding: 8px 12px;
  border-radius: 6px;
  background: #f4f8ff;
  font-size: 12px;
  color: #5b6b85;
  line-height: 1.5;
}
.export-filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}
.export-filter-row .muted {
  margin-left: auto;
}
.scope-text {
  width: 100%;
  padding: 8px 12px;
  border-radius: 6px;
  background: #f7f8fa;
  font-size: 13px;
  color: #606c80;
  line-height: 1.6;
}
.approval-comment {
  margin-top: 14px;
}
.mb {
  margin-bottom: 14px;
}
</style>
