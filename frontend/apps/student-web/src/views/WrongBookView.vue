<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import type { AbilityDimension, Subject } from '@yunshu/shared';
import {
  batchWrongQuestions,
  fetchDimensions,
  fetchSubjects,
  getWrongQuestion,
  getWrongQuestionStats,
  listWrongQuestions,
  updateWrongQuestionStatus,
  type WrongQuestion,
  type WrongQuestionDetail,
  type WrongQuestionStats,
} from '@/api';
import WorkspaceShell from '@/components/WorkspaceShell.vue';

const ERROR_LEVEL_LABEL: Record<string, string> = {
  light: '轻度',
  medium: '中度',
  heavy: '重度',
};
const ERROR_LEVEL_TYPE: Record<string, 'info' | 'warning' | 'danger'> = {
  light: 'info',
  medium: 'warning',
  heavy: 'danger',
};

const router = useRouter();
const subjects = ref<Subject[]>([]);
const dimensions = ref<AbilityDimension[]>([]);
const stats = ref<WrongQuestionStats | null>(null);
const items = ref<WrongQuestion[]>([]);
const total = ref(0);
const loading = ref(false);
const error = ref<string | null>(null);
const activeStatus = ref<'pending_review' | 'mastered'>('pending_review');
const query = reactive({
  subject_id: '',
  dimension_id: '',
  error_level: '',
  page: 1,
  page_size: 10,
});
const selectedIds = ref<string[]>([]);
const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<WrongQuestionDetail | null>(null);
const acting = ref(false);

const pendingCount = computed(() => stats.value?.pending_review ?? 0);
const masteredCount = computed(() => stats.value?.mastered ?? 0);
const errorLevels = computed(() => stats.value?.error_levels ?? { light: 0, medium: 0, heavy: 0 });
const selectedCount = computed(() => selectedIds.value.length);

function levelLabel(level: string) {
  return ERROR_LEVEL_LABEL[level] ?? level;
}

function levelType(level: string) {
  return ERROR_LEVEL_TYPE[level] ?? 'info';
}

async function loadMeta() {
  try {
    const [subjectList, dimensionList] = await Promise.all([fetchSubjects(), fetchDimensions()]);
    subjects.value = subjectList;
    dimensions.value = dimensionList;
  } catch {
    subjects.value = [];
    dimensions.value = [];
  }
}

async function loadStats() {
  try {
    stats.value = await getWrongQuestionStats();
  } catch {
    stats.value = null;
  }
}

async function loadList() {
  loading.value = true;
  error.value = null;
  try {
    const result = await listWrongQuestions({
      status: activeStatus.value,
      subject_id: query.subject_id || undefined,
      dimension_id: query.dimension_id || undefined,
      error_level: query.error_level || undefined,
      page: query.page,
      page_size: query.page_size,
    });
    items.value = result.items;
    total.value = result.total;
    selectedIds.value = [];
  } catch (e) {
    error.value = e instanceof Error ? e.message : '错题加载失败';
  } finally {
    loading.value = false;
  }
}

function switchStatus(status: 'pending_review' | 'mastered') {
  activeStatus.value = status;
  query.page = 1;
  void loadList();
}

function applyFilters() {
  query.page = 1;
  void loadList();
}

function resetFilters() {
  query.subject_id = '';
  query.dimension_id = '';
  query.error_level = '';
  query.page = 1;
  void loadList();
}

function onSelectionChange(rows: WrongQuestion[]) {
  selectedIds.value = rows.map((row) => row.id);
}

async function openDetail(row: WrongQuestion) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getWrongQuestion(row.id);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '错题详情加载失败');
  } finally {
    detailLoading.value = false;
  }
}

async function markStatus(row: WrongQuestion, status: 'mastered' | 'removed') {
  const actionText = status === 'mastered' ? '标记为已掌握' : '从错题本移除';
  try {
    await ElMessageBox.confirm(`确定将这道错题${actionText}吗？`, '错题操作', {
      type: 'warning',
      confirmButtonText: '确定',
      cancelButtonText: '取消',
    });
  } catch {
    return;
  }
  acting.value = true;
  try {
    await updateWrongQuestionStatus(row.id, status);
    ElMessage.success(status === 'mastered' ? '已标记为掌握' : '已移出错题本');
    detailVisible.value = false;
    await Promise.all([loadStats(), loadList()]);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '操作失败');
  } finally {
    acting.value = false;
  }
}

async function batchAction(action: 'mark_mastered' | 'remove') {
  if (!selectedIds.value.length) return;
  const actionText = action === 'mark_mastered' ? '标记为已掌握' : '移出错题本';
  try {
    await ElMessageBox.confirm(
      `确定将选中的 ${selectedIds.value.length} 道错题${actionText}吗？`,
      '批量操作',
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  acting.value = true;
  try {
    const result = await batchWrongQuestions({
      action,
      wrong_question_ids: selectedIds.value,
    });
    if (result.failed_count > 0) {
      ElMessage.warning(`成功 ${result.success_count} 条，失败 ${result.failed_count} 条`);
    } else {
      ElMessage.success(`已处理 ${result.success_count} 道错题`);
    }
    await Promise.all([loadStats(), loadList()]);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '批量操作失败');
  } finally {
    acting.value = false;
  }
}

function practiceOne(row: WrongQuestion) {
  if (!row.question_available) {
    ElMessage.warning('题目已下架，无法重练');
    return;
  }
  void router.push({
    name: 'practice',
    params: { stageId: 'wrong' },
    query: {
      mode: 'single_wrong',
      question_id: row.question_id,
      stage: '错题重练',
    },
  });
}

function practiceAll() {
  if (!items.value.length) {
    ElMessage.warning('暂无可重练错题');
    return;
  }
  void router.push({
    name: 'practice',
    params: { stageId: 'wrong' },
    query: {
      mode: 'wrong_review',
      stage: '错题重练',
      subject: query.subject_id || undefined,
    },
  });
}

function formatDateTime(value: string | null) {
  if (!value) return '-';
  return new Date(value).toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-');
}

onMounted(() => {
  void Promise.all([loadMeta(), loadStats(), loadList()]);
});
</script>

<template>
  <WorkspaceShell
    module="错题本"
    eyebrow="WRONG QUESTIONS"
    :context="`待复习 ${pendingCount} · 已掌握 ${masteredCount}`"
  >
  <div class="wrong-page">
    <div class="bank-tabs">
      <router-link to="/question-bank" class="bank-tab">题库练习</router-link>
      <router-link to="/wrong-questions" class="bank-tab active">错题本</router-link>
      <router-link to="/practice-history" class="bank-tab">练习记录</router-link>
    </div>

    <div class="wrong-head">
      <div>
        <span class="eyebrow">错题复盘</span>
        <h1>把错题练成掌握</h1>
        <p>连续答对 3 次自动标记掌握；再次答错会自动回到待复习。</p>
      </div>
      <el-button type="primary" :disabled="activeStatus !== 'pending_review'" @click="practiceAll">
        错题重练
      </el-button>
    </div>

    <div class="stats-grid">
      <div class="stat-card">
        <b>{{ pendingCount }}</b>
        <span>待复习</span>
        <em>需要继续巩固</em>
      </div>
      <div class="stat-card">
        <b>{{ masteredCount }}</b>
        <span>已掌握</span>
        <em>连续答对 3 次</em>
      </div>
      <div class="stat-card light">
        <b>{{ errorLevels.light }}</b>
        <span>轻度错误</span>
        <em>累计答错 1 次</em>
      </div>
      <div class="stat-card medium">
        <b>{{ errorLevels.medium }}</b>
        <span>中度错误</span>
        <em>累计答错 2 次</em>
      </div>
      <div class="stat-card heavy">
        <b>{{ errorLevels.heavy }}</b>
        <span>重度错误</span>
        <em>累计答错 3 次及以上</em>
      </div>
    </div>

    <section class="wrong-card">
      <div class="tab-row">
        <div class="status-tabs">
          <button
            type="button"
            class="status-tab"
            :class="{ active: activeStatus === 'pending_review' }"
            @click="switchStatus('pending_review')"
          >
            待复习
            <span>{{ pendingCount }}</span>
          </button>
          <button
            type="button"
            class="status-tab"
            :class="{ active: activeStatus === 'mastered' }"
            @click="switchStatus('mastered')"
          >
            已掌握
            <span>{{ masteredCount }}</span>
          </button>
        </div>
        <div class="batch-actions" v-if="selectedCount">
          <span>已选 {{ selectedCount }} 项</span>
          <el-button size="small" :loading="acting" @click="batchAction('mark_mastered')">
            标记掌握
          </el-button>
          <el-button size="small" :loading="acting" @click="batchAction('remove')">
            移除
          </el-button>
        </div>
      </div>

      <div class="filter-row">
        <el-select v-model="query.subject_id" placeholder="全部学科" clearable style="width: 170px" @change="applyFilters">
          <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
        </el-select>
        <el-select v-model="query.dimension_id" placeholder="全部维度" clearable style="width: 150px" @change="applyFilters">
          <el-option v-for="dimension in dimensions" :key="dimension.id" :label="dimension.name" :value="dimension.id" />
        </el-select>
        <el-select
          v-if="activeStatus === 'pending_review'"
          v-model="query.error_level"
          placeholder="全部错误等级"
          clearable
          style="width: 150px"
          @change="applyFilters"
        >
          <el-option label="轻度" value="light" />
          <el-option label="中度" value="medium" />
          <el-option label="重度" value="heavy" />
        </el-select>
        <el-button @click="resetFilters">重置</el-button>
        <span class="filter-total">共 {{ total }} 道</span>
      </div>

      <div v-if="error" class="state-error">
        <span>{{ error }}</span>
        <el-button size="small" @click="loadList">重新加载</el-button>
      </div>

      <el-table
        v-else
        v-loading="loading"
        :data="items"
        empty-text="暂无错题，继续保持"
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="42" :selectable="(row: WrongQuestion) => row.status === 'pending_review'" />
        <el-table-column label="题目" min-width="300">
          <template #default="{ row }">
            <div class="question-cell">
              <div class="question-stem">{{ row.stem || '题目已删除' }}</div>
              <div class="question-meta">
                <span>{{ row.subject_name || '-' }}</span>
                <span v-if="row.stage_name">· {{ row.stage_name }}</span>
                <span v-if="row.dimension_name">· {{ row.dimension_name }}</span>
                <el-tag v-if="!row.question_available" size="small" type="info" effect="plain">
                  题目已下架
                </el-tag>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="错误等级" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="levelType(row.error_level)" size="small" effect="light">
              {{ levelLabel(row.error_level) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="累计答错" width="90" align="center">
          <template #default="{ row }">{{ row.wrong_count }} 次</template>
        </el-table-column>
        <el-table-column label="最近答错" width="160">
          <template #default="{ row }">{{ formatDateTime(row.last_wrong_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="210" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.status === 'pending_review' && row.question_available"
              link
              type="primary"
              @click="practiceOne(row)"
            >
              重练
            </el-button>
            <el-button
              v-if="row.status === 'pending_review'"
              link
              @click="markStatus(row, 'mastered')"
            >
              标记掌握
            </el-button>
            <el-button
              v-if="row.status === 'pending_review'"
              link
              type="danger"
              @click="markStatus(row, 'removed')"
            >
              移除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.page_size"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadList"
          @size-change="() => { query.page = 1; loadList(); }"
        />
      </div>
    </section>

    <el-dialog v-model="detailVisible" title="错题详情" width="680px">
      <div v-if="detailLoading" class="detail-loading">
        <el-skeleton :rows="6" animated />
      </div>
      <template v-else-if="detail">
        <div class="detail-head">
          <el-tag :type="levelType(detail.wrong_question.error_level)" effect="light">
            {{ levelLabel(detail.wrong_question.error_level) }}
          </el-tag>
          <span>{{ detail.wrong_question.subject_name }}</span>
          <span v-if="detail.wrong_question.dimension_name">· {{ detail.wrong_question.dimension_name }}</span>
          <span class="detail-wrong">累计答错 {{ detail.wrong_question.wrong_count }} 次</span>
        </div>
        <h3 class="detail-stem">{{ detail.wrong_question.stem || '题目已删除' }}</h3>
        <div v-if="detail.latest_answer" class="detail-answer">
          <div class="detail-label">最近一次作答</div>
          <div class="detail-row">
            <span>得分</span>
            <b>{{ detail.latest_answer.score }} / {{ detail.latest_answer.full_score }}</b>
          </div>
          <div v-if="detail.latest_answer.reference_answer" class="detail-block">
            <div class="detail-label">参考答案</div>
            <p>{{ detail.latest_answer.reference_answer }}</p>
          </div>
          <div v-if="detail.latest_answer.ai_comment" class="detail-block">
            <div class="detail-label">判分说明</div>
            <p>{{ detail.latest_answer.ai_comment }}</p>
          </div>
        </div>
        <el-empty v-else description="暂无最近作答记录" :image-size="60" />
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button
          v-if="detail?.wrong_question.status === 'pending_review' && detail.wrong_question.question_available"
          type="primary"
          @click="practiceOne(detail.wrong_question)"
        >
          开始重练
        </el-button>
      </template>
    </el-dialog>
  </div>
  </WorkspaceShell>
</template>

<style scoped>
.wrong-page {
  padding: 30px 0 12px;
}
.bank-tabs {
  display: inline-flex;
  gap: 4px;
  margin-bottom: 18px;
  padding: 3px;
  border-radius: 10px;
  background: #f2f4f9;
}
.bank-tab {
  padding: 7px 14px;
  border-radius: 8px;
  color: #7b8296;
  font-size: 12px;
  text-decoration: none;
}
.bank-tab.active {
  background: #fff;
  color: var(--ys-primary);
  font-weight: 700;
  box-shadow: 0 2px 7px rgba(31, 45, 61, 0.08);
}
.wrong-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 22px;
  margin-bottom: 18px;
}
.eyebrow {
  color: var(--ys-primary);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.wrong-head h1 {
  margin-top: 8px;
  font-size: 29px;
  letter-spacing: -0.03em;
}
.wrong-head p {
  margin-top: 7px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.stats-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 16px;
}
.stat-card {
  padding: 14px 16px;
  border: 1px solid #e9ecf3;
  border-radius: 13px;
  background: #fff;
}
.stat-card b {
  display: block;
  color: var(--ys-text);
  font-size: 24px;
  line-height: 1;
}
.stat-card span {
  display: block;
  margin-top: 7px;
  color: var(--ys-text-2);
  font-size: 12px;
}
.stat-card em {
  display: block;
  margin-top: 3px;
  color: #b1b7c6;
  font-size: 10.5px;
  font-style: normal;
}
.stat-card.light b {
  color: #64748b;
}
.stat-card.medium b {
  color: #d97706;
}
.stat-card.heavy b {
  color: #dc2626;
}
.wrong-card {
  padding: 20px 22px;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
}
.tab-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.status-tabs {
  display: flex;
  gap: 20px;
}
.status-tab {
  padding: 4px 0 9px;
  border: 0;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: #7b8296;
  font-size: 13px;
  cursor: pointer;
}
.status-tab span {
  margin-left: 4px;
  color: #b1b7c6;
  font-size: 10.5px;
}
.status-tab.active {
  border-bottom-color: var(--ys-primary);
  color: var(--ys-primary);
  font-weight: 700;
}
.batch-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #9aa1b2;
  font-size: 11.5px;
}
.filter-row {
  display: flex;
  align-items: center;
  gap: 9px;
  flex-wrap: wrap;
  margin: 14px 0;
}
.filter-total {
  margin-left: auto;
  color: #9aa1b2;
  font-size: 11.5px;
}
.state-error {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border-radius: 10px;
  background: #fff7f7;
  color: #b42318;
  font-size: 12px;
}
.question-cell {
  padding: 3px 0;
}
.question-stem {
  color: var(--ys-text);
  font-size: 12.5px;
  line-height: 1.6;
}
.question-meta {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-wrap: wrap;
  margin-top: 4px;
  color: #9aa1b2;
  font-size: 10.5px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  color: #9aa1b2;
  font-size: 11.5px;
}
.detail-wrong {
  margin-left: auto;
  color: #d97706;
}
.detail-stem {
  margin-top: 14px;
  color: var(--ys-text);
  font-size: 15px;
  line-height: 1.7;
}
.detail-answer {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid #f0f2f6;
}
.detail-label {
  color: #9aa1b2;
  font-size: 10.5px;
}
.detail-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 12px;
}
.detail-row b {
  color: var(--ys-primary);
  font-size: 17px;
}
.detail-block {
  margin-top: 14px;
}
.detail-block p {
  margin-top: 5px;
  color: var(--ys-text-2);
  font-size: 12.5px;
  line-height: 1.75;
  white-space: pre-wrap;
}
.detail-loading {
  padding: 14px 0;
}
@media (max-width: 1000px) {
  .stats-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
@media (max-width: 700px) {
  .wrong-head {
    align-items: flex-start;
    flex-direction: column;
  }
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .wrong-card {
    padding: 16px;
  }
  .filter-total {
    margin-left: 0;
  }
}
</style>
