<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import {
  getPracticeSession,
  listPracticeSessions,
  type PracticeSessionDetail,
  type PracticeSessionSummary,
} from '@/api';
import WorkspaceShell from '@/components/WorkspaceShell.vue';

const MODE_LABEL: Record<string, string> = {
  sequence: '顺序练习',
  random: '随机练习',
  wrong_review: '错题重练',
  single_wrong: '单题重练',
};
const STATUS_LABEL: Record<string, string> = {
  graded: '已判分',
  quota_exhausted: '额度用尽',
  failed: '判分失败',
  unanswered: '未作答',
};
const STATUS_TAG: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
  graded: 'success',
  quota_exhausted: 'warning',
  failed: 'danger',
  unanswered: 'info',
};

const sessions = ref<PracticeSessionSummary[]>([]);
const total = ref(0);
const loading = ref(false);
const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<PracticeSessionDetail | null>(null);
const query = reactive({ page: 1, page_size: 8 });

function modeLabel(mode: string) {
  return MODE_LABEL[mode] ?? mode;
}

function statusLabel(status: string) {
  return STATUS_LABEL[status] ?? status;
}

function statusTag(status: string) {
  return STATUS_TAG[status] ?? 'info';
}

function formatDateTime(value: string | null) {
  if (!value) return '-';
  return new Date(value).toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-');
}

function formatDuration(seconds: number) {
  const value = Math.max(0, seconds);
  const minutes = Math.floor(value / 60);
  const rest = value % 60;
  return minutes > 0 ? `${minutes} 分 ${rest} 秒` : `${rest} 秒`;
}

async function load() {
  loading.value = true;
  try {
    const result = await listPracticeSessions({
      page: query.page,
      page_size: query.page_size,
    });
    sessions.value = result.items;
    total.value = result.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '练习记录加载失败');
  } finally {
    loading.value = false;
  }
}

async function openDetail(session: PracticeSessionSummary) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getPracticeSession(session.id);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '练习结果加载失败');
  } finally {
    detailLoading.value = false;
  }
}

onMounted(() => {
  void load();
});
</script>

<template>
  <WorkspaceShell module="练习记录" eyebrow="PRACTICE HISTORY" :context="`共 ${total} 次练习`">
  <div class="history-page">
    <div class="bank-tabs">
      <router-link to="/question-bank" class="bank-tab">题库练习</router-link>
      <router-link to="/wrong-questions" class="bank-tab">错题本</router-link>
      <router-link to="/practice-history" class="bank-tab active">练习记录</router-link>
    </div>

    <div class="history-head">
      <div>
        <span class="eyebrow">练习复盘</span>
        <h1>每次练习都有据可查</h1>
        <p>交卷后自动保存会话与逐题作答，可回看得分、错题与薄弱维度。</p>
      </div>
      <span class="history-total">共 {{ total }} 次</span>
    </div>

    <div v-loading="loading" class="history-list">
      <button
        v-for="session in sessions"
        :key="session.id"
        type="button"
        class="history-card"
        @click="openDetail(session)"
      >
        <div class="history-top">
          <el-tag size="small" effect="plain">{{ modeLabel(session.mode) }}</el-tag>
          <span class="history-subject">{{ session.subject_name || '综合练习' }}</span>
          <span v-if="session.stage_name" class="history-stage">· {{ session.stage_name }}</span>
          <span class="history-time">{{ formatDateTime(session.completed_at) }}</span>
        </div>
        <div class="history-body">
          <div class="history-score">
            <b>{{ Number(session.score).toFixed(1) }}</b>
            <span>/ {{ Number(session.max_score).toFixed(1) }} 分</span>
          </div>
          <div class="history-stats">
            <span>作答 {{ session.answered_count }} / {{ session.total_questions }}</span>
            <span>答对 {{ session.correct_count }}</span>
            <span>答错 {{ session.wrong_count }}</span>
            <span>未答 {{ session.unanswered_count }}</span>
            <span>用时 {{ formatDuration(session.duration_seconds) }}</span>
          </div>
        </div>
      </button>
      <el-empty v-if="!loading && !sessions.length" description="暂无练习记录">
        <router-link to="/question-bank">
          <el-button type="primary">去题库练习</el-button>
        </router-link>
      </el-empty>
    </div>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.page_size"
        :total="total"
        :page-sizes="[8, 16, 30]"
        layout="total, sizes, prev, pager, next"
        @current-change="load"
        @size-change="() => { query.page = 1; load(); }"
      />
    </div>

    <el-dialog v-model="detailVisible" title="练习结果" width="780px">
      <div v-if="detailLoading" class="dialog-loading">
        <el-skeleton :rows="7" animated />
      </div>
      <template v-else-if="detail">
        <div class="detail-summary">
          <div>
            <b>{{ Number(detail.session.score).toFixed(1) }}</b>
            <span>/ {{ Number(detail.session.max_score).toFixed(1) }} 分</span>
          </div>
          <p>
            {{ detail.session.subject_name }} · {{ modeLabel(detail.session.mode) }} ·
            {{ formatDateTime(detail.session.completed_at) }}
          </p>
        </div>
        <div v-if="detail.weak_dimensions.length" class="weak-row">
          <span>薄弱维度</span>
          <el-tag
            v-for="item in detail.weak_dimensions"
            :key="item.dimension_id"
            size="small"
            type="warning"
            effect="plain"
          >
            {{ item.dimension_name || '未命名维度' }} · 错 {{ item.wrong_count }} 题
          </el-tag>
        </div>
        <el-table :data="detail.answers" size="small" max-height="420">
          <el-table-column prop="question_order" label="#" width="46" />
          <el-table-column label="题目" min-width="280">
            <template #default="{ row }">
              <span class="answer-stem">{{ row.stem || '题目快照缺失' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="92">
            <template #default="{ row }">
              <el-tag :type="statusTag(row.grading_status)" size="small" effect="plain">
                {{ statusLabel(row.grading_status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="得分" width="92" align="center">
            <template #default="{ row }">{{ row.score }} / {{ row.full_score }}</template>
          </el-table-column>
        </el-table>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
  </WorkspaceShell>
</template>

<style scoped>
.history-page {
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
.history-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 18px;
}
.eyebrow {
  color: var(--ys-primary);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.history-head h1 {
  margin-top: 8px;
  font-size: 29px;
  letter-spacing: -0.03em;
}
.history-head p {
  margin-top: 7px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.history-total {
  color: #9aa1b2;
  font-size: 11.5px;
}
.history-list {
  display: grid;
  gap: 10px;
  min-height: 80px;
}
.history-card {
  width: 100%;
  padding: 16px 18px;
  border: 1px solid #e9ecf3;
  border-radius: 14px;
  background: #fff;
  text-align: left;
  cursor: pointer;
  transition: all 0.18s ease;
}
.history-card:hover {
  border-color: #c7d2fe;
  box-shadow: 0 6px 18px rgba(31, 45, 61, 0.05);
}
.history-top {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
}
.history-subject {
  color: var(--ys-text-2);
  font-size: 12.5px;
  font-weight: 600;
}
.history-stage {
  color: #9aa1b2;
  font-size: 11px;
}
.history-time {
  margin-left: auto;
  color: #b1b7c6;
  font-size: 10.5px;
}
.history-body {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  margin-top: 12px;
}
.history-score b {
  color: var(--ys-primary);
  font-size: 26px;
}
.history-score span {
  color: #9aa1b2;
  font-size: 11px;
}
.history-stats {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  color: #7b8296;
  font-size: 11px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.dialog-loading {
  padding: 15px 0;
}
.detail-summary {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 13px;
  border-bottom: 1px solid #f0f2f6;
}
.detail-summary b {
  color: var(--ys-primary);
  font-size: 28px;
}
.detail-summary span {
  color: #9aa1b2;
  font-size: 11px;
}
.detail-summary p {
  color: var(--ys-muted);
  font-size: 11.5px;
}
.weak-row {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
  margin: 13px 0;
  color: #9aa1b2;
  font-size: 10.5px;
}
.answer-stem {
  color: var(--ys-text-2);
  font-size: 12px;
  line-height: 1.5;
}
@media (max-width: 700px) {
  .history-head,
  .history-body {
    align-items: flex-start;
    flex-direction: column;
  }
  .history-time {
    margin-left: 0;
  }
}
</style>
