<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Download, Plus, Upload } from '@element-plus/icons-vue';
import { ApiError } from '@yunshu/shared';
import PageContainer from '@/components/PageContainer.vue';
import {
  createAdminInterviewQuestion,
  downloadInterviewQuestionTemplate,
  getAdminInterviewQuestion,
  importAdminInterviewQuestions,
  listAdminInterviewQuestions,
  listAdminSubjects,
  listPublicDimensions,
  offlineAdminInterviewQuestion,
  resubmitAdminInterviewQuestion,
  reviewAdminInterviewQuestion,
  updateAdminInterviewQuestion,
  type DimensionOption,
  type InterviewQuestion,
  type InterviewQuestionPayload,
  type QuestionImportRowError,
  type SubjectAdmin,
} from '@/api';
import {
  DIFFICULTY_LABEL,
  INTERVIEW_SOURCE_LABEL,
  QUESTION_STATUS_LABEL,
  dictLabel,
  formatDateTime,
} from '@/utils/format';

const subjects = ref<SubjectAdmin[]>([]);
const dimensions = ref<DimensionOption[]>([]);
const rows = ref<InterviewQuestion[]>([]);
const total = ref(0);
const loading = ref(false);

const filters = reactive({
  status: '',
  subject_id: '',
  difficulty: '',
  dimension_id: '',
  keyword: '',
});
const query = reactive({ page: 1, page_size: 20 });

const dialogVisible = ref(false);
const dialogMode = ref<'create' | 'edit'>('create');
const dialogLoading = ref(false);
const saving = ref(false);
const form = reactive({
  id: '',
  subject_id: '',
  difficulty: 'medium',
  dimension_id: '',
  stem: '',
  reference_points: '',
});

const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<InterviewQuestion | null>(null);

const reviewVisible = ref(false);
const reviewTarget = ref<InterviewQuestion | null>(null);
const reviewForm = reactive({ decision: 'approved', remark: '' });
const reviewSaving = ref(false);

const fileInput = ref<HTMLInputElement | null>(null);
const importing = ref(false);
const downloading = ref(false);
const importErrorVisible = ref(false);
const importErrors = ref<QuestionImportRowError[]>([]);
const importErrorTitle = ref('');

async function loadSubjects() {
  try {
    subjects.value = await listAdminSubjects();
  } catch {
    subjects.value = [];
  }
}

async function loadDimensions() {
  try {
    dimensions.value = await listPublicDimensions();
  } catch {
    dimensions.value = [];
  }
}

async function load() {
  loading.value = true;
  try {
    const data = await listAdminInterviewQuestions({
      status: filters.status || undefined,
      subject_id: filters.subject_id || undefined,
      difficulty: filters.difficulty || undefined,
      dimension_id: filters.dimension_id || undefined,
      keyword: filters.keyword || undefined,
      page: query.page,
      page_size: query.page_size,
    });
    rows.value = data.items;
    total.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载面试题失败');
  } finally {
    loading.value = false;
  }
}

function search() {
  query.page = 1;
  void load();
}

function reset() {
  Object.assign(filters, {
    status: '',
    subject_id: '',
    difficulty: '',
    dimension_id: '',
    keyword: '',
  });
  query.page = 1;
  void load();
}

function onSizeChange() {
  query.page = 1;
  void load();
}

function resetForm() {
  Object.assign(form, {
    id: '',
    subject_id: '',
    difficulty: 'medium',
    dimension_id: '',
    stem: '',
    reference_points: '',
  });
}

function openCreate() {
  dialogMode.value = 'create';
  resetForm();
  form.subject_id = filters.subject_id || subjects.value[0]?.id || '';
  form.dimension_id = filters.dimension_id || dimensions.value[0]?.id || '';
  form.difficulty = filters.difficulty || 'medium';
  dialogVisible.value = true;
}

async function openEdit(row: InterviewQuestion) {
  dialogMode.value = 'edit';
  dialogVisible.value = true;
  dialogLoading.value = true;
  try {
    const data = await getAdminInterviewQuestion(row.id);
    Object.assign(form, {
      id: data.id,
      subject_id: data.subject_id,
      difficulty: data.difficulty,
      dimension_id: data.dimension_id,
      stem: data.stem,
      reference_points: data.reference_points ?? '',
    });
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载面试题详情失败');
    dialogVisible.value = false;
  } finally {
    dialogLoading.value = false;
  }
}

function validateForm(): boolean {
  if (!form.subject_id) {
    ElMessage.warning('请选择所属学科');
    return false;
  }
  if (!form.dimension_id) {
    ElMessage.warning('请选择能力维度');
    return false;
  }
  if (!form.stem.trim()) {
    ElMessage.warning('请输入题干');
    return false;
  }
  return true;
}

async function submit() {
  if (!validateForm()) return;
  saving.value = true;
  try {
    const payload: InterviewQuestionPayload = {
      subject_id: form.subject_id,
      difficulty: form.difficulty,
      dimension_id: form.dimension_id,
      stem: form.stem.trim(),
      reference_points: form.reference_points.trim() || undefined,
    };
    if (dialogMode.value === 'create') {
      await createAdminInterviewQuestion(payload);
      ElMessage.success('已新增面试题，等待审核');
    } else {
      await updateAdminInterviewQuestion(form.id, payload);
      ElMessage.success('已保存，面试题重新进入待审核');
    }
    dialogVisible.value = false;
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

async function openDetail(row: InterviewQuestion) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getAdminInterviewQuestion(row.id);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载面试题详情失败');
  } finally {
    detailLoading.value = false;
  }
}

function openReview(row: InterviewQuestion) {
  reviewTarget.value = row;
  reviewForm.decision = 'approved';
  reviewForm.remark = '';
  reviewVisible.value = true;
}

async function submitReview() {
  if (!reviewTarget.value) return;
  if (reviewForm.decision === 'rejected' && !reviewForm.remark.trim()) {
    ElMessage.warning('驳回时必须填写原因');
    return;
  }
  reviewSaving.value = true;
  try {
    await reviewAdminInterviewQuestion(reviewTarget.value.id, {
      decision: reviewForm.decision,
      remark: reviewForm.remark.trim() || undefined,
    });
    ElMessage.success(reviewForm.decision === 'approved' ? '审核通过并上架' : '已驳回');
    reviewVisible.value = false;
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '审核失败');
  } finally {
    reviewSaving.value = false;
  }
}

async function offline(row: InterviewQuestion) {
  try {
    await ElMessageBox.confirm(
      '下架后该面试题将不再被 AI 面试抽题，历史面试快照不受影响。是否继续？',
      '下架面试题',
      { type: 'warning', confirmButtonText: '下架', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  try {
    await offlineAdminInterviewQuestion(row.id);
    ElMessage.success('已下架');
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '下架失败');
  }
}

async function resubmit(row: InterviewQuestion) {
  try {
    await ElMessageBox.confirm('重新提交后该面试题将回到待审核状态。是否继续？', '重新提交', {
      type: 'warning',
      confirmButtonText: '重新提交',
      cancelButtonText: '取消',
    });
  } catch {
    return;
  }
  try {
    await resubmitAdminInterviewQuestion(row.id);
    ElMessage.success('已重新提交，等待审核');
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '重新提交失败');
  }
}

function triggerImport() {
  if (importing.value) return;
  fileInput.value?.click();
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = '';
  if (!file) return;
  importing.value = true;
  try {
    const result = await importAdminInterviewQuestions(file);
    ElMessage.success(`成功导入 ${result.success_count} 道面试题，已进入待审核`);
    query.page = 1;
    void load();
  } catch (e) {
    if (e instanceof ApiError) {
      const details = e.details as
        | { errors?: QuestionImportRowError[]; failure_count?: number }
        | undefined;
      if (details?.errors?.length) {
        importErrors.value = details.errors;
        importErrorTitle.value = `共 ${details.failure_count ?? details.errors.length} 行有误，整批未导入`;
        importErrorVisible.value = true;
      } else {
        ElMessage.error(e.message);
      }
    } else {
      ElMessage.error(e instanceof Error ? e.message : '导入失败');
    }
  } finally {
    importing.value = false;
  }
}

async function downloadTemplate() {
  downloading.value = true;
  try {
    const response = await downloadInterviewQuestionTemplate();
    const url = URL.createObjectURL(response.data);
    const link = document.createElement('a');
    link.href = url;
    link.download = '面试题导入模板.xlsx';
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '模板下载失败');
  } finally {
    downloading.value = false;
  }
}

function statusTagType(status: string): 'success' | 'warning' | 'danger' | 'info' {
  if (status === 'published') return 'success';
  if (status === 'pending_review') return 'warning';
  if (status === 'rejected') return 'danger';
  return 'info';
}

onMounted(() => {
  void loadSubjects();
  void loadDimensions();
  void load();
});
</script>

<template>
  <PageContainer title="面试题库" description="维护面试题、参考要点与能力维度，并完成审核上下架（A06）">
    <template #actions>
      <el-button
        v-permission="'interview_question.edit'"
        :icon="Download"
        :loading="downloading"
        @click="downloadTemplate"
      >
        下载模板
      </el-button>
      <el-button
        v-permission="'interview_question.edit'"
        :icon="Upload"
        :loading="importing"
        @click="triggerImport"
      >
        导入 Excel
      </el-button>
      <el-button v-permission="'interview_question.edit'" type="primary" :icon="Plus" @click="openCreate">
        新增面试题
      </el-button>
    </template>

    <input ref="fileInput" type="file" accept=".xlsx" class="hidden-file" @change="onFileChange" />

    <el-card shadow="never">
      <div class="filter-panel">
        <div class="filter-grid">
          <el-select v-model="filters.status" placeholder="全部状态" clearable>
            <el-option label="待审核" value="pending_review" />
            <el-option label="已上架" value="published" />
            <el-option label="已驳回" value="rejected" />
            <el-option label="已下架" value="offline" />
          </el-select>
          <el-select v-model="filters.subject_id" placeholder="全部学科" clearable>
            <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
          </el-select>
          <el-select v-model="filters.difficulty" placeholder="全部难度" clearable>
            <el-option label="简单" value="easy" />
            <el-option label="中等" value="medium" />
            <el-option label="困难" value="hard" />
          </el-select>
          <el-select v-model="filters.dimension_id" placeholder="全部维度" clearable>
            <el-option v-for="dimension in dimensions" :key="dimension.id" :label="dimension.name" :value="dimension.id" />
          </el-select>
        </div>
        <div class="filter-actions">
          <el-input
            v-model="filters.keyword"
            class="filter-keyword"
            placeholder="题干关键词"
            clearable
            @keyup.enter="search"
          />
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
          <span class="muted">共 {{ total }} 道面试题</span>
        </div>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="题干" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">{{ row.stem }}</template>
        </el-table-column>
        <el-table-column prop="subject_name" label="学科" min-width="160" />
        <el-table-column label="难度" width="65">
          <template #default="{ row }">{{ dictLabel(DIFFICULTY_LABEL, row.difficulty) }}</template>
        </el-table-column>
        <el-table-column prop="dimension_name" label="能力维度" width="95" />
        <el-table-column label="状态" width="85">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="light">
              {{ dictLabel(QUESTION_STATUS_LABEL, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="145">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right" align="center" header-align="center">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button link type="primary" @click="openDetail(row)">查看</el-button>
              <el-button
                v-if="row.status !== 'published'"
                v-permission="'interview_question.edit'"
                link
                type="primary"
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-if="row.status === 'pending_review'"
                v-permission="'interview_question.review'"
                link
                type="warning"
                @click="openReview(row)"
              >
                审核
              </el-button>
              <el-button
                v-if="row.status === 'published'"
                v-permission="'interview_question.review'"
                link
                type="danger"
                @click="offline(row)"
              >
                下架
              </el-button>
              <el-button
                v-if="row.status === 'rejected' || row.status === 'offline'"
                v-permission="'interview_question.edit'"
                link
                type="success"
                @click="resubmit(row)"
              >
                重新提交
              </el-button>
            </div>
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

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增面试题' : '编辑面试题'"
      width="820px"
      top="8vh"
    >
      <div v-loading="dialogLoading" class="dialog-scroll">
        <el-form label-width="90px">
          <el-row :gutter="12">
            <el-col :span="10">
              <el-form-item label="所属学科">
                <el-select v-model="form.subject_id" placeholder="请选择学科" style="width: 100%">
                  <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="7">
              <el-form-item label="难度">
                <el-select v-model="form.difficulty" style="width: 100%">
                  <el-option label="简单" value="easy" />
                  <el-option label="中等" value="medium" />
                  <el-option label="困难" value="hard" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="7">
              <el-form-item label="能力维度">
                <el-select v-model="form.dimension_id" placeholder="请选择" style="width: 100%">
                  <el-option v-for="dimension in dimensions" :key="dimension.id" :label="dimension.name" :value="dimension.id" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="题干">
            <el-input v-model="form.stem" type="textarea" :rows="5" placeholder="请输入面试题题干" />
          </el-form-item>
          <el-form-item label="参考要点">
            <el-input
              v-model="form.reference_points"
              type="textarea"
              :rows="9"
              placeholder="选填。建议分点整理参考答案，便于面试评分与人工复核"
            />
          </el-form-item>
          <div class="form-hint">保存后面试题进入待审核，审核通过后才会被 AI 面试抽题。</div>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="面试题详情" width="760px" top="6vh">
      <div v-loading="detailLoading" class="dialog-scroll">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="学科">{{ detail.subject_name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="难度">{{ dictLabel(DIFFICULTY_LABEL, detail.difficulty) }}</el-descriptions-item>
            <el-descriptions-item label="能力维度">{{ detail.dimension_name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="来源">{{ dictLabel(INTERVIEW_SOURCE_LABEL, detail.source_type) }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="statusTagType(detail.status)" effect="light">
                {{ dictLabel(QUESTION_STATUS_LABEL, detail.status) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(detail.created_at) }}</el-descriptions-item>
            <el-descriptions-item label="审核时间">{{ formatDateTime(detail.reviewed_at) }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.review_remark" label="审核意见">{{ detail.review_remark }}</el-descriptions-item>
          </el-descriptions>
          <div class="detail-block">
            <div class="section-title">题干</div>
            <div class="detail-text">{{ detail.stem }}</div>
          </div>
          <div v-if="detail.reference_points" class="detail-block">
            <div class="section-title">参考要点</div>
            <div class="detail-text">{{ detail.reference_points }}</div>
          </div>
        </template>
        <el-empty v-else description="暂无数据" />
      </div>
    </el-dialog>

    <el-dialog v-model="reviewVisible" title="审核面试题" width="480px">
      <div class="review-stem">{{ reviewTarget?.stem }}</div>
      <el-radio-group v-model="reviewForm.decision">
        <el-radio value="approved">通过并上架</el-radio>
        <el-radio value="rejected">驳回</el-radio>
      </el-radio-group>
      <el-input
        v-model="reviewForm.remark"
        type="textarea"
        :rows="3"
        class="review-remark"
        :placeholder="reviewForm.decision === 'rejected' ? '驳回原因（必填）' : '审核意见（选填）'"
      />
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="reviewSaving" @click="submitReview">提交审核</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importErrorVisible" title="导入失败" width="560px">
      <el-alert :title="importErrorTitle" type="error" :closable="false" show-icon class="mb" />
      <el-table :data="importErrors" size="small" max-height="320">
        <el-table-column prop="row" label="行号" width="80" align="center" />
        <el-table-column prop="message" label="错误原因" />
      </el-table>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
.hidden-file {
  display: none;
}
.filter-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.filter-grid {
  display: grid;
  grid-template-columns: 1fr 1.6fr 1fr 1.2fr;
  gap: 10px;
}
.filter-grid :deep(.el-select) {
  width: 100%;
}
.filter-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.filter-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
.filter-keyword {
  width: 280px;
}
.muted {
  margin-left: auto;
  font-size: 12px;
  color: #a8abb2;
}
@media (max-width: 1080px) {
  .filter-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 768px) {
  .filter-actions {
    flex-wrap: wrap;
  }
  .filter-keyword {
    width: 100%;
  }
  .muted {
    margin-left: 0;
  }
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.row-actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}
.row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
.dialog-scroll {
  max-height: 68vh;
  overflow-y: auto;
  padding-right: 8px;
}
.form-hint {
  padding-left: 90px;
  font-size: 12px;
  color: #909399;
}
.section-title {
  margin: 8px 0;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  padding-left: 8px;
  border-left: 3px solid #409eff;
}
.detail-block {
  margin-top: 16px;
}
.detail-text {
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f8fa;
  font-size: 13px;
  color: #303133;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}
.review-stem {
  margin-bottom: 14px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f8fa;
  font-size: 13px;
  color: #303133;
  line-height: 1.6;
  max-height: 120px;
  overflow-y: auto;
  white-space: pre-wrap;
}
.review-remark {
  margin-top: 12px;
}
.mb {
  margin-bottom: 12px;
}
</style>
