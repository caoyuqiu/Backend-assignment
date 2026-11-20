<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import PageContainer from '@/components/PageContainer.vue';
import {
  getAdminAppeal,
  listAdminAppeals,
  listPublicSubjects,
  reviewAdminAppeal,
  type AppealAdminSummary,
  type AppealDetail,
  type AppealListQuery,
  type SubjectOption,
} from '@/api';
import { APPEAL_STATUS_LABEL, dictLabel, formatDateTime } from '@/utils/format';

const subjects = ref<SubjectOption[]>([]);
const rows = ref<AppealAdminSummary[]>([]);
const total = ref(0);
const loading = ref(false);

const filters = reactive({
  status: '',
  subject_id: '',
  keyword: '',
});
const dateRange = ref<[string, string] | null>(null);
const query = reactive({ page: 1, page_size: 20 });

const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<AppealDetail | null>(null);
const reviewSection = ref<HTMLElement | null>(null);
const reviewSaving = ref(false);
const reviewForm = reactive({
  decision: 'approved' as 'approved' | 'rejected',
  revised_score: undefined as number | undefined,
  review_comment: '',
});

const isPending = computed(() => detail.value?.appeal.status === 'pending');
const passScore = computed(() => {
  const grading = detail.value?.grading;
  if (!grading) return 0;
  return (grading.full_score * grading.pass_ratio) / 100;
});
const revisedPass = computed(() => {
  if (reviewForm.revised_score == null || !detail.value) return null;
  return reviewForm.revised_score >= passScore.value;
});

async function loadSubjects() {
  try {
    subjects.value = await listPublicSubjects();
  } catch {
    subjects.value = [];
  }
}

async function load() {
  loading.value = true;
  try {
    const params: AppealListQuery = {
      status: filters.status || undefined,
      subject_id: filters.subject_id || undefined,
      keyword: filters.keyword || undefined,
      page: query.page,
      page_size: query.page_size,
    };
    if (dateRange.value) {
      params.date_from = dateRange.value[0];
      params.date_to = dateRange.value[1];
    }
    const data = await listAdminAppeals(params);
    rows.value = data.items;
    total.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载申诉列表失败');
  } finally {
    loading.value = false;
  }
}

function search() {
  query.page = 1;
  void load();
}

function reset() {
  Object.assign(filters, { status: '', subject_id: '', keyword: '' });
  dateRange.value = null;
  query.page = 1;
  void load();
}

function onSizeChange() {
  query.page = 1;
  void load();
}

async function openDetail(row: AppealAdminSummary, focusReview = false) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  reviewForm.decision = 'approved';
  reviewForm.revised_score = undefined;
  reviewForm.review_comment = '';
  try {
    detail.value = await getAdminAppeal(row.id);
    if (focusReview && detail.value.appeal.status === 'pending') {
      await nextTick();
      reviewSection.value?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载申诉详情失败');
  } finally {
    detailLoading.value = false;
  }
}

function openReview(row: AppealAdminSummary) {
  void openDetail(row, true);
}

async function submitReview() {
  if (!detail.value) return;
  if (!reviewForm.review_comment.trim()) {
    ElMessage.warning('请填写复核意见');
    return;
  }
  if (reviewForm.decision === 'approved') {
    if (reviewForm.revised_score == null) {
      ElMessage.warning('请填写复核后得分');
      return;
    }
    if (reviewForm.revised_score === detail.value.appeal.original_score) {
      ElMessage.warning('复核后得分与原分相同，请选择“维持原分”');
      return;
    }
  }
  reviewSaving.value = true;
  try {
    await reviewAdminAppeal(detail.value.appeal.id, {
      decision: reviewForm.decision,
      revised_score: reviewForm.decision === 'approved' ? reviewForm.revised_score : undefined,
      review_comment: reviewForm.review_comment.trim(),
    });
    ElMessage.success(reviewForm.decision === 'approved' ? '复核通过，已改分' : '已维持原分');
    detailVisible.value = false;
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '提交复核失败');
  } finally {
    reviewSaving.value = false;
  }
}

function statusTagType(status: string): 'success' | 'warning' | 'danger' | 'info' {
  if (status === 'approved') return 'success';
  if (status === 'pending') return 'warning';
  return 'danger';
}

function answerText(value: unknown): string {
  if (value == null || value === '') return '未作答';
  if (typeof value === 'string') return value;
  if (Array.isArray(value)) return value.map((item) => String(item)).join('、');
  if (typeof value === 'object') return JSON.stringify(value, null, 2);
  return String(value);
}

function resultLabel(isCorrect: boolean | null | undefined): string {
  if (isCorrect == null) return '-';
  return isCorrect ? '达标' : '未达标';
}

onMounted(() => {
  void loadSubjects();
  void load();
});
</script>

<template>
  <PageContainer title="批改复核" description="处理学员对简答 AI 评分的申诉，支持改分或维持原分（A12）">
    <el-card shadow="never">
      <div class="filter-panel">
        <div class="filter-grid">
          <el-select v-model="filters.status" placeholder="全部状态" clearable>
            <el-option label="待复核" value="pending" />
            <el-option label="已通过" value="approved" />
            <el-option label="已驳回" value="rejected" />
          </el-select>
          <el-select v-model="filters.subject_id" placeholder="全部学科" clearable>
            <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
          </el-select>
          <el-input
            v-model="filters.keyword"
            placeholder="学员昵称 / 题干关键词"
            clearable
            @keyup.enter="search"
          />
        </div>
        <div class="filter-actions">
          <div class="date-range">
            <el-date-picker
              v-model="dateRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              range-separator="至"
              start-placeholder="申诉开始日期"
              end-placeholder="申诉结束日期"
              style="width: 100%"
            />
          </div>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
          <span class="muted">共 {{ total }} 条申诉</span>
        </div>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="学员" min-width="130">
          <template #default="{ row }">{{ row.student_nickname || '-' }}</template>
        </el-table-column>
        <el-table-column label="题干" min-width="340" show-overflow-tooltip>
          <template #default="{ row }">{{ row.question_stem || '题目已删除' }}</template>
        </el-table-column>
        <el-table-column label="原分" width="80" align="center">
          <template #default="{ row }">{{ row.original_score }}</template>
        </el-table-column>
        <el-table-column label="原判" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.original_is_correct ? 'success' : 'danger'" size="small" effect="light">
              {{ row.original_is_correct ? '达标' : '未达标' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申诉时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small" effect="light">
              {{ dictLabel(APPEAL_STATUS_LABEL, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right" align="center" header-align="center">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button link type="primary" @click="openDetail(row)">查看</el-button>
              <el-button
                v-if="row.status === 'pending'"
                v-permission="'appeal.review'"
                link
                type="warning"
                @click="openReview(row)"
              >
                复核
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

    <el-dialog v-model="detailVisible" title="申诉详情" width="920px" top="4vh">
      <div v-loading="detailLoading" class="dialog-scroll">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="学员">
              {{ detail.student?.nickname || '-' }}
              <span v-if="detail.student?.phone_masked" class="muted-inline">
                {{ detail.student.phone_masked }}
              </span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="statusTagType(detail.appeal.status)" size="small" effect="light">
                {{ dictLabel(APPEAL_STATUS_LABEL, detail.appeal.status) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="原分">{{ detail.appeal.original_score }}</el-descriptions-item>
            <el-descriptions-item label="原判">
              <el-tag :type="detail.appeal.original_is_correct ? 'success' : 'danger'" size="small" effect="light">
                {{ detail.appeal.original_is_correct ? '达标' : '未达标' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="申诉时间">{{ formatDateTime(detail.appeal.created_at) }}</el-descriptions-item>
            <el-descriptions-item label="复核时间">{{ formatDateTime(detail.appeal.reviewed_at) }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.appeal.revised_score != null" label="复核后得分">
              {{ detail.appeal.revised_score }}
            </el-descriptions-item>
            <el-descriptions-item v-if="detail.appeal.revised_is_correct != null" label="复核后判定">
              <el-tag :type="detail.appeal.revised_is_correct ? 'success' : 'danger'" size="small" effect="light">
                {{ detail.appeal.revised_is_correct ? '达标' : '未达标' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item v-if="detail.appeal.review_comment" label="复核意见" :span="2">
              {{ detail.appeal.review_comment }}
            </el-descriptions-item>
          </el-descriptions>

          <div class="detail-block">
            <div class="section-title">申诉理由</div>
            <div class="detail-text">{{ detail.appeal.reason }}</div>
          </div>

          <div class="detail-block">
            <div class="section-title">题目</div>
            <div class="question-meta">
              <el-tag v-if="detail.question_snapshot.dimension_name" size="small" effect="plain">
                {{ detail.question_snapshot.dimension_name }}
              </el-tag>
              <span v-if="detail.question_snapshot.full_score != null" class="muted-inline">
                满分 {{ detail.question_snapshot.full_score }} 分 · 及格线
                {{ detail.question_snapshot.pass_ratio ?? 60 }}%
              </span>
            </div>
            <div class="detail-text">{{ detail.question_snapshot.stem || '-' }}</div>
            <div v-if="detail.question_snapshot.options.length" class="options">
              <div v-for="option in detail.question_snapshot.options" :key="option.key" class="option-row">
                <span class="option-key">{{ option.key }}</span>
                <span>{{ option.content }}</span>
                <el-tag v-if="option.correct" size="small" type="success" effect="light">正确</el-tag>
              </div>
            </div>
          </div>

          <div class="detail-block">
            <div class="section-title">学员答案</div>
            <div class="detail-text">{{ answerText(detail.practice_answer?.student_answer) }}</div>
          </div>

          <div class="detail-block">
            <div class="section-title">AI 判分</div>
            <div class="grading-row">
              <span class="score-strong">{{ detail.grading.score }}</span>
              <span class="muted-inline">/ {{ detail.grading.full_score }} 分</span>
              <el-tag :type="detail.grading.is_correct ? 'success' : 'danger'" size="small" effect="light">
                {{ resultLabel(detail.grading.is_correct) }}
              </el-tag>
              <span class="muted-inline">AI 评语：{{ detail.grading.ai_comment || '-' }}</span>
            </div>
          </div>

          <div v-if="detail.scoring_points.length" class="detail-block">
            <div class="section-title">采分点命中</div>
            <div v-for="(point, index) in detail.scoring_points" :key="index" class="point-row">
              <span class="point-index">{{ index + 1 }}</span>
              <span class="point-content">{{ point.content }}</span>
              <span class="point-score">{{ point.score }} 分</span>
              <el-tag v-if="point.hit === true" size="small" type="success" effect="light">已命中</el-tag>
              <el-tag v-else-if="point.hit === false" size="small" type="danger" effect="light">未命中</el-tag>
              <el-tag v-else size="small" type="info" effect="light">未标注</el-tag>
            </div>
          </div>

          <div v-if="detail.question_snapshot.reference_answer" class="detail-block">
            <div class="section-title">参考答案</div>
            <div class="detail-text">{{ detail.question_snapshot.reference_answer }}</div>
          </div>

          <div v-if="detail.question_snapshot.analysis" class="detail-block">
            <div class="section-title">解析</div>
            <div class="detail-text">{{ detail.question_snapshot.analysis }}</div>
          </div>

          <div v-if="isPending" ref="reviewSection" class="review-section">
            <el-divider content-position="left">复核处理</el-divider>
            <el-form label-width="100px">
              <el-form-item label="复核结果">
                <el-radio-group v-model="reviewForm.decision">
                  <el-radio value="approved">通过并改分</el-radio>
                  <el-radio value="rejected">驳回，维持原分</el-radio>
                </el-radio-group>
              </el-form-item>
              <el-form-item v-if="reviewForm.decision === 'approved'" label="复核后得分">
                <el-input-number
                  v-model="reviewForm.revised_score"
                  :min="0"
                  :max="detail.grading.full_score"
                  :precision="2"
                  :step="1"
                  controls-position="right"
                />
                <span class="form-hint">
                  及格线 {{ passScore.toFixed(1) }} 分
                  <el-tag v-if="revisedPass !== null" :type="revisedPass ? 'success' : 'danger'" size="small" class="ml">
                    {{ revisedPass ? '达标' : '未达标' }}
                  </el-tag>
                </span>
              </el-form-item>
              <el-form-item label="复核意见">
                <el-input
                  v-model="reviewForm.review_comment"
                  type="textarea"
                  :rows="3"
                  maxlength="2000"
                  show-word-limit
                  placeholder="请填写复核依据；改低分时也必须说明理由"
                />
              </el-form-item>
            </el-form>
          </div>
        </template>
        <el-empty v-else description="暂无数据" />
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button v-if="isPending" type="primary" :loading="reviewSaving" @click="submitReview">
          提交复核
        </el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
.filter-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.filter-grid {
  display: grid;
  grid-template-columns: 0.9fr 1.4fr 1.6fr;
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
.date-range {
  flex: 0 0 280px;
  width: 280px;
}
.date-range :deep(.el-date-editor) {
  width: 100% !important;
}
.muted {
  margin-left: auto;
  font-size: 12px;
  color: #a8abb2;
}
.muted-inline {
  margin-left: 8px;
  font-size: 12px;
  color: #909399;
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
  max-height: 72vh;
  overflow-y: auto;
  padding-right: 8px;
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
.question-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.options {
  margin-top: 10px;
}
.option-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 0;
  font-size: 13px;
  color: #303133;
}
.option-key {
  width: 24px;
  height: 24px;
  flex: 0 0 24px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #1677ff;
  background: #e8f3ff;
}
.grading-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f8fa;
}
.score-strong {
  font-size: 24px;
  font-weight: 700;
  color: #1f2d3d;
}
.point-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #fafbfc;
  margin-bottom: 8px;
  font-size: 13px;
}
.point-index {
  width: 22px;
  height: 22px;
  flex: 0 0 22px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #eef3fb;
  color: #5c7cae;
  font-size: 12px;
}
.point-content {
  flex: 1;
  color: #303133;
}
.point-score {
  color: #909399;
  font-size: 12px;
}
.form-hint {
  margin-left: 10px;
  font-size: 12px;
  color: #909399;
}
.ml {
  margin-left: 6px;
}
@media (max-width: 1080px) {
  .filter-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 768px) {
  .filter-grid {
    grid-template-columns: 1fr;
  }
  .filter-actions {
    flex-wrap: wrap;
  }
  .muted {
    margin-left: 0;
  }
}
</style>
