<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import {
  getQuestionBankSubject,
  listQuestionBankSubjects,
  resetStagePracticeRecords,
  type QuestionBankStage,
  type QuestionBankSubject,
  type QuestionBankSubjectDetail,
} from '@/api';
import PageContainer from '@/components/PageContainer.vue';
import WorkspaceShell from '@/components/WorkspaceShell.vue';

const SUBJECT_ICONS: Record<string, string> = {
  '1': '🤖',
  '2': '🧠',
  '3': '🦾',
  '4': '🔧',
  '5': '🧪',
  '6': '🛠️',
  '7': '🎨',
  '8': '🎬',
};

const router = useRouter();
const subjects = ref<QuestionBankSubject[]>([]);
const subjectDetail = ref<QuestionBankSubjectDetail | null>(null);
const loadingSubjects = ref(false);
const loadingSubject = ref(false);
const error = ref<string | null>(null);

const modeVisible = ref(false);
const modeStage = ref<QuestionBankStage | null>(null);
const mode = ref<'sequence' | 'random'>('sequence');

const totalPublished = computed(() =>
  subjects.value.reduce((sum, item) => sum + item.published_question_count, 0),
);
const modeAllPracticed = computed(
  () =>
    !!modeStage.value &&
    modeStage.value.published_question_count > 0 &&
    modeStage.value.practiced_question_count >= modeStage.value.published_question_count,
);

function iconFor(subjectId: string) {
  return SUBJECT_ICONS[subjectId] ?? '📚';
}

async function loadSubjects() {
  loadingSubjects.value = true;
  error.value = null;
  try {
    subjects.value = await listQuestionBankSubjects();
  } catch (e) {
    error.value = e instanceof Error ? e.message : '题库加载失败';
  } finally {
    loadingSubjects.value = false;
  }
}

async function openSubject(item: QuestionBankSubject) {
  loadingSubject.value = true;
  error.value = null;
  subjectDetail.value = null;
  try {
    subjectDetail.value = await getQuestionBankSubject(item.subject.id);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '学科题库加载失败');
  } finally {
    loadingSubject.value = false;
  }
}

function backToSubjects() {
  subjectDetail.value = null;
  error.value = null;
}

function openMode(stage: QuestionBankStage) {
  if (stage.published_question_count === 0) {
    ElMessage.warning('该阶段暂无可练习题目');
    return;
  }
  modeStage.value = stage;
  mode.value = 'sequence';
  modeVisible.value = true;
}

function startPractice() {
  if (!modeStage.value) return;
  if (modeAllPracticed.value) {
    ElMessage.warning('本阶段题目已全部练过，请先重置练习记录');
    return;
  }
  const stage = modeStage.value;
  modeVisible.value = false;
  void router.push({
    name: 'practice',
    params: { stageId: stage.id },
    query: {
      mode: mode.value,
      stage: stage.name,
      subject: subjectDetail.value?.subject.name ?? '',
    },
  });
}

async function resetStage() {
  if (!modeStage.value) return;
  const stage = modeStage.value;
  try {
    await ElMessageBox.confirm(
      `确定清除「${stage.name}」的已练进度吗？简答判分和申诉记录会保留，仅题库进度归零。`,
      '重置本阶段练习记录',
      { type: 'warning', confirmButtonText: '重置进度', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  try {
    await resetStagePracticeRecords(stage.id);
    ElMessage.success('本阶段练习记录已重置');
    modeVisible.value = false;
    if (subjectDetail.value) {
      subjectDetail.value = await getQuestionBankSubject(subjectDetail.value.subject.id);
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '重置失败');
  }
}

onMounted(() => {
  void loadSubjects();
});
</script>

<template>
  <WorkspaceShell
    module="题库中心"
    eyebrow="QUESTION BANK"
    :context="`${subjects.length} 个学科 · ${totalPublished} 道题`"
  >
  <PageContainer title="题库中心" description="按学科与阶段进入练习，提交后即时判分">
    <div class="bank-tabs">
      <router-link to="/question-bank" class="bank-tab active">题库练习</router-link>
      <router-link to="/wrong-questions" class="bank-tab">错题本</router-link>
      <router-link to="/practice-history" class="bank-tab">练习记录</router-link>
    </div>

    <div v-if="loadingSubjects" class="loading-box">
      <el-skeleton :rows="6" animated />
    </div>

    <div v-else-if="error" class="load-error">
      <span>{{ error }}</span>
      <el-button size="small" @click="loadSubjects">重新加载</el-button>
    </div>

    <template v-else-if="!subjectDetail">
      <div class="bank-head">
        <div>
          <h2>选择学科开始练习</h2>
          <p>共 {{ subjects.length }} 个学科 · {{ totalPublished }} 道已上架题目</p>
        </div>
        <div class="bank-hint">客观题即时判分，简答题当前使用本地模拟判分</div>
      </div>
      <div class="subject-grid">
        <button
          v-for="item in subjects"
          :key="item.subject.id"
          type="button"
          class="subject-card"
          @click="openSubject(item)"
        >
          <div class="subject-icon">{{ iconFor(item.subject.id) }}</div>
          <h3>{{ item.subject.name }}</h3>
          <p>{{ item.subject.description || '阶段化题库，按阶段逐步练习。' }}</p>
          <div class="subject-meta">
            <span>{{ item.published_question_count }} 道题</span>
            <span>已练 {{ item.practiced_question_count }} 道</span>
          </div>
          <div class="mini-track">
            <div class="mini-fill" :style="{ width: `${item.progress_percent}%` }" />
          </div>
        </button>
      </div>
    </template>

    <template v-else>
      <div v-loading="loadingSubject" class="subject-detail">
        <div class="subject-detail-head">
          <button class="back-btn" type="button" @click="backToSubjects">← 全部学科</button>
          <div class="subject-title">
            <span class="subject-icon subject-icon-small">{{ iconFor(subjectDetail.subject.id) }}</span>
            <div>
              <h2>{{ subjectDetail.subject.name }}</h2>
              <p>{{ subjectDetail.subject.description || '按阶段练习，逐题巩固知识点。' }}</p>
            </div>
          </div>
        </div>

        <div class="stage-grid">
          <article v-for="stage in subjectDetail.stages" :key="stage.id" class="stage-card">
            <div class="stage-head">
              <div>
                <h3>{{ stage.name }}</h3>
                <p>{{ stage.description || '该阶段题库' }}</p>
              </div>
              <span class="stage-count">{{ stage.published_question_count }} 题</span>
            </div>
            <div class="stage-progress">
              <div class="mini-track">
                <div class="mini-fill" :style="{ width: `${stage.progress_percent}%` }" />
              </div>
              <span>已练 {{ stage.practiced_question_count }} / {{ stage.published_question_count }}</span>
            </div>
            <div class="stage-actions">
              <span class="stage-tip">进入练习后可逐题作答并查看判分</span>
              <el-button
                type="primary"
                :disabled="stage.published_question_count === 0"
                @click="openMode(stage)"
              >
                开始练习
              </el-button>
            </div>
          </article>
        </div>
      </div>
    </template>

    <el-dialog v-model="modeVisible" title="开始练习" width="460px">
      <div class="mode-copy">
        {{ modeStage?.name }} · 共 {{ modeStage?.published_question_count ?? 0 }} 道题
      </div>
      <div class="mode-progress">
        <span>
          已练 {{ modeStage?.practiced_question_count ?? 0 }} /
          {{ modeStage?.published_question_count ?? 0 }} 题
        </span>
        <el-button v-if="(modeStage?.practiced_question_count ?? 0) > 0" link type="danger" @click="resetStage">
          重置本阶段练习记录
        </el-button>
      </div>
      <el-alert
        v-if="modeAllPracticed"
        title="本阶段题目已全部练过，请先重置练习记录后再开始。"
        type="warning"
        :closable="false"
        show-icon
        class="mode-alert"
      />
      <div v-else class="mode-resume">
        {{
          mode === 'sequence'
            ? '顺序练习会从第一道未练题开始。'
            : '随机练习会优先出现未练题目。'
        }}
      </div>
      <el-radio-group v-model="mode" class="mode-group">
        <el-radio value="sequence">顺序练习</el-radio>
        <el-radio value="random">随机练习</el-radio>
      </el-radio-group>
      <div class="mode-hint">
        客观题提交后即时判分；简答题当前使用本地模拟判分，会根据参考答案覆盖度给出分数。
      </div>
      <template #footer>
        <el-button @click="modeVisible = false">取消</el-button>
        <el-button type="primary" :disabled="modeAllPracticed" @click="startPractice">开始练习</el-button>
      </template>
    </el-dialog>
  </PageContainer>
  </WorkspaceShell>
</template>

<style scoped>
.loading-box {
  padding: 24px;
  border-radius: 16px;
  background: #fff;
}
.load-error {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  border: 1px solid #fde2e2;
  border-radius: 12px;
  background: #fff7f7;
  color: var(--ys-red);
  font-size: 13px;
}
.bank-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 18px;
}
.bank-head h2 {
  font-size: 21px;
}
.bank-head p {
  margin-top: 5px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.bank-hint {
  color: #9aa1b2;
  font-size: 11.5px;
  text-align: right;
}
.subject-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}
.subject-card {
  min-height: 196px;
  padding: 18px;
  text-align: left;
  border: 1px solid #e9ecf3;
  border-radius: 15px;
  background: #fff;
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}
.subject-card:hover {
  transform: translateY(-3px);
  border-color: #c7d2fe;
  box-shadow: 0 10px 26px rgba(31, 45, 61, 0.1);
}
.subject-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: var(--ys-primary-soft);
  font-size: 21px;
}
.subject-icon-small {
  width: 46px;
  height: 46px;
  flex: 0 0 46px;
  font-size: 22px;
}
.subject-card h3 {
  margin-top: 13px;
  font-size: 15px;
  line-height: 1.4;
}
.subject-card p {
  display: -webkit-box;
  margin-top: 6px;
  overflow: hidden;
  color: var(--ys-muted);
  font-size: 12px;
  line-height: 1.6;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.subject-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 14px;
  color: #9aa1b2;
  font-size: 11px;
}
.mini-track {
  height: 5px;
  margin-top: 7px;
  overflow: hidden;
  border-radius: 999px;
  background: #eef0f7;
}
.mini-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #6366f1, #a78bfa);
  transition: width 0.3s ease;
}
.subject-detail-head {
  display: flex;
  align-items: flex-start;
  gap: 18px;
  margin-bottom: 18px;
}
.back-btn {
  flex: 0 0 auto;
  padding: 7px 12px;
  border: 1px solid #e7eaf2;
  border-radius: 9px;
  background: #fff;
  color: var(--ys-muted);
  font-size: 12px;
  cursor: pointer;
}
.back-btn:hover {
  color: var(--ys-primary);
  border-color: #c7d2fe;
}
.subject-title {
  display: flex;
  align-items: center;
  gap: 12px;
}
.subject-title h2 {
  font-size: 21px;
}
.subject-title p {
  margin-top: 4px;
  color: var(--ys-muted);
  font-size: 12px;
}
.stage-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}
.stage-card {
  display: flex;
  flex-direction: column;
  padding: 18px;
  border: 1px solid #e9ecf3;
  border-radius: 14px;
  background: #fff;
}
.stage-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}
.stage-head h3 {
  font-size: 15px;
}
.stage-head p {
  margin-top: 4px;
  color: var(--ys-muted);
  font-size: 12px;
  line-height: 1.6;
}
.stage-count {
  flex: 0 0 auto;
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--ys-primary-soft);
  color: var(--ys-primary);
  font-size: 11px;
  font-weight: 600;
}
.stage-progress {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
  color: #9aa1b2;
  font-size: 11px;
}
.stage-progress .mini-track {
  flex: 1;
  margin-top: 0;
}
.stage-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: auto;
  padding-top: 16px;
}
.stage-tip {
  color: #a5abb9;
  font-size: 11px;
  line-height: 1.5;
}
.mode-copy {
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f8fc;
  color: var(--ys-text-2);
  font-size: 13px;
}
.mode-progress {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 10px;
  color: #8b93a7;
  font-size: 11.5px;
}
.mode-progress :deep(.el-button) {
  padding: 0;
  font-size: 11.5px;
}
.mode-resume {
  margin-top: 10px;
  color: var(--ys-primary);
  font-size: 11.5px;
}
.mode-alert {
  margin-top: 12px;
}
.mode-group {
  display: flex;
  gap: 22px;
  margin-top: 18px;
}
.mode-hint {
  margin-top: 14px;
  color: #9aa1b2;
  font-size: 11.5px;
  line-height: 1.7;
}
@media (max-width: 1100px) {
  .subject-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
@media (max-width: 820px) {
  .subject-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .stage-grid {
    grid-template-columns: 1fr;
  }
  .bank-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
  }
  .bank-hint {
    text-align: left;
  }
}
@media (max-width: 560px) {
  .subject-grid {
    grid-template-columns: 1fr;
  }
  .subject-detail-head {
    flex-direction: column;
  }
  .stage-actions {
    align-items: flex-start;
    flex-direction: column;
  }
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
</style>
