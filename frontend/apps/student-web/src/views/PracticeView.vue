<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import {
  createAppeal,
  gradePractice,
  resetStagePracticeRecords,
  startPractice,
  submitPractice,
  type PracticeGrade,
  type PracticeQuestion,
  type PracticeSessionSummary,
  type PracticeStart,
} from '@/api';

const route = useRoute();
const router = useRouter();

const QUESTION_TYPE_LABEL: Record<string, string> = {
  single_choice: '单选',
  multiple_choice: '多选',
  true_false: '判断',
  short_answer: '简答',
};
const DIFFICULTY_LABEL: Record<string, string> = {
  easy: '简单',
  medium: '中等',
  hard: '困难',
};

const practice = ref<PracticeStart | null>(null);
const loading = ref(false);
const submitting = ref(false);
const error = ref<string | null>(null);
const index = ref(0);
const result = ref<PracticeGrade | null>(null);
const grading = ref(false);
const finished = ref(false);
const recordGenerated = ref(false);
const submittedSession = ref<PracticeSessionSummary | null>(null);
const history = ref<Array<{ question: PracticeQuestion; result: PracticeGrade; answer: unknown }>>([]);
const clientSessionKey = ref('');
const startedAtMs = ref(0);

const singleAnswer = ref('');
const multipleAnswer = ref<string[]>([]);
const booleanAnswer = ref<boolean | null>(null);
const shortAnswer = ref('');

const appealVisible = ref(false);
const appealReason = ref('');
const appealSubmitting = ref(false);

const stageId = computed(() => String(route.params.stageId ?? ''));
const mode = computed<'sequence' | 'random' | 'wrong_review' | 'single_wrong'>(() => {
  const value = String(route.query.mode ?? '');
  if (value === 'random' || value === 'wrong_review' || value === 'single_wrong') return value;
  return 'sequence';
});
const isWrongMode = computed(() => mode.value === 'wrong_review' || mode.value === 'single_wrong');
const modeLabel = computed(() => {
  if (mode.value === 'random') return '随机练习';
  if (mode.value === 'wrong_review') return '错题重练';
  if (mode.value === 'single_wrong') return '单题重练';
  return '顺序练习';
});
const stageName = computed(() => {
  if (isWrongMode.value) return '错题重练';
  return String(route.query.stage ?? '阶段练习');
});
const currentQuestion = computed(() => practice.value?.questions[index.value] ?? null);
const total = computed(() => practice.value?.questions.length ?? 0);
const isLastQuestion = computed(() => index.value >= total.value - 1);
const selectedMultipleKeys = computed(() =>
  currentQuestion.value?.question_type === 'multiple_choice'
    ? [...multipleAnswer.value].sort()
    : [],
);
const missedMultipleKeys = computed(() => {
  if (currentQuestion.value?.question_type !== 'multiple_choice' || !result.value) return [];
  return correctKeys().filter((key) => !multipleAnswer.value.includes(key)).sort();
});
const wrongMultipleKeys = computed(() => {
  if (currentQuestion.value?.question_type !== 'multiple_choice' || !result.value) return [];
  return multipleAnswer.value.filter((key) => !correctKeys().includes(key)).sort();
});
const progressPercent = computed(() =>
  total.value ? Math.round(((index.value + (result.value ? 1 : 0)) * 100) / total.value) : 0,
);
const answeredCount = computed(() => history.value.length);
const correctCount = computed(() => history.value.filter((item) => item.result.is_correct).length);
const totalScore = computed(() =>
  history.value.reduce((sum, item) => sum + Number(item.result.score || 0), 0),
);
const maxScore = computed(() =>
  history.value.reduce((sum, item) => sum + Number(item.result.full_score || 0), 0),
);
const accuracy = computed(() =>
  answeredCount.value ? Math.round((correctCount.value / answeredCount.value) * 100) : 0,
);
const fullyPracticed = computed(() => !!error.value && error.value.includes('全部练过'));

function typeLabel(value: string) {
  return QUESTION_TYPE_LABEL[value] ?? value;
}

function difficultyLabel(value: string) {
  return DIFFICULTY_LABEL[value] ?? value;
}

function resetAnswer() {
  singleAnswer.value = '';
  multipleAnswer.value = [];
  booleanAnswer.value = null;
  shortAnswer.value = '';
}

function restoreAnswer(answer: unknown) {
  resetAnswer();
  if (!currentQuestion.value || answer == null) return;
  if (currentQuestion.value.question_type === 'multiple_choice') {
    multipleAnswer.value = Array.isArray(answer) ? answer.map(String) : [];
  } else if (currentQuestion.value.question_type === 'true_false') {
    booleanAnswer.value = typeof answer === 'boolean' ? answer : null;
  } else if (currentQuestion.value.question_type === 'short_answer') {
    shortAnswer.value = String(answer);
  } else {
    singleAnswer.value = String(answer);
  }
}

function resetState(startIndex = 0, answers: PracticeStart['answers'] = []) {
  index.value = Math.max(0, startIndex);
  result.value = null;
  finished.value = false;
  recordGenerated.value = false;
  submittedSession.value = null;
  history.value = answers.flatMap((item) => {
    const question = practice.value?.questions.find((entry) => entry.id === item.question_id);
    return question ? [{ question, result: item.result, answer: item.answer }] : [];
  });
  const currentAnswer = history.value.find(
    (item) => item.question.id === practice.value?.questions[index.value]?.id,
  );
  if (currentAnswer) {
    result.value = currentAnswer.result;
    restoreAnswer(currentAnswer.answer);
  } else {
    resetAnswer();
  }
}

async function start() {
  loading.value = true;
  error.value = null;
  submittedSession.value = null;
  try {
    clientSessionKey.value = crypto.randomUUID();
    startedAtMs.value = Date.now();
    const payload: Parameters<typeof startPractice>[0] = {
      client_session_key: clientSessionKey.value,
      mode: mode.value,
    };
    if (!isWrongMode.value) {
      payload.stage_id = stageId.value;
    }
    if (mode.value === 'wrong_review' && route.query.subject) {
      payload.subject_id = String(route.query.subject);
    }
    if (mode.value === 'single_wrong' && route.query.question_id) {
      payload.question_id = String(route.query.question_id);
    }
    practice.value = await startPractice(payload);
    clientSessionKey.value = practice.value.client_session_key;
    startedAtMs.value = new Date(practice.value.started_at).getTime();
    resetState(practice.value.start_index ?? 0, practice.value.answers ?? []);
  } catch (e) {
    error.value = e instanceof Error ? e.message : '练习加载失败';
    practice.value = null;
  } finally {
    loading.value = false;
  }
}

function navigateTo(targetIndex: number) {
  if (!practice.value || targetIndex < 0 || targetIndex >= total.value) return;
  index.value = targetIndex;
  const entry = history.value.find(
    (item) => item.question.id === practice.value?.questions[targetIndex]?.id,
  );
  result.value = entry?.result ?? null;
  if (entry) {
    restoreAnswer(entry.answer);
  } else {
    resetAnswer();
  }
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

function previous() {
  if (index.value <= 0) return;
  navigateTo(index.value - 1);
}

function optionSelected(key: string) {
  if (!currentQuestion.value || result.value) return;
  if (currentQuestion.value.question_type === 'multiple_choice') {
    const indexOf = multipleAnswer.value.indexOf(key);
    if (indexOf >= 0) {
      multipleAnswer.value.splice(indexOf, 1);
    } else {
      multipleAnswer.value.push(key);
    }
    return;
  }
  singleAnswer.value = key;
}

function correctKeys(): string[] {
  if (!result.value) return [];
  const answer = result.value.correct_answer;
  if (Array.isArray(answer)) return answer.map(String);
  if (typeof answer === 'string') return [answer];
  return [];
}

function optionClass(option: { key: string }) {
  if (!result.value) {
    const selected =
      currentQuestion.value?.question_type === 'multiple_choice'
        ? multipleAnswer.value.includes(option.key)
        : singleAnswer.value === option.key;
    return { selected };
  }
  const correct = correctKeys().includes(option.key);
  const selected =
    currentQuestion.value?.question_type === 'multiple_choice'
      ? multipleAnswer.value.includes(option.key)
      : singleAnswer.value === option.key;
  const multiple = currentQuestion.value?.question_type === 'multiple_choice';
  return {
    correct: correct && (!multiple || selected),
    missed: multiple && !selected && correct,
    wrong: selected && !correct,
    selected,
  };
}

function optionReviewStatus(optionKey: string): { label: string; type: string } | null {
  if (!result.value || currentQuestion.value?.question_type !== 'multiple_choice') {
    return null;
  }
  const correct = correctKeys().includes(optionKey);
  const selected = multipleAnswer.value.includes(optionKey);
  if (selected && correct) return { label: '已选 · 正确', type: 'ok' };
  if (!selected && correct) return { label: '漏选', type: 'miss' };
  if (selected && !correct) return { label: '错选', type: 'bad' };
  return null;
}

function correctAnswerText(): string {
  if (!result.value) return '-';
  const answer = result.value.correct_answer;
  if (Array.isArray(answer)) return answer.join('、');
  if (typeof answer === 'boolean') return answer ? '正确' : '错误';
  if (typeof answer === 'string') return answer;
  return '-';
}

function resultLabel() {
  if (!result.value) return '';
  if (result.value.grading_status === 'quota_exhausted') return '今日简答额度已用完';
  if (result.value.is_correct) return '回答正确';
  if (Number(result.value.score) > 0) return '部分得分';
  return '回答错误';
}

function resultTagType(): 'success' | 'warning' | 'danger' | 'info' {
  if (result.value?.grading_status === 'quota_exhausted') return 'info';
  if (result.value?.is_correct) return 'success';
  if (Number(result.value?.score ?? 0) > 0) return 'warning';
  return 'danger';
}

const canAppeal = computed(() =>
  !!result.value
  && result.value.grading_status === 'graded'
  && !!result.value.short_answer_grading_id
  && !!result.value.appeal_eligible_until
  && !result.value.appeal_submitted,
);

function openAppeal() {
  appealReason.value = '';
  appealVisible.value = true;
}

async function submitAppeal() {
  if (!result.value?.short_answer_grading_id || appealSubmitting.value) return;
  const reason = appealReason.value.trim();
  if (!reason) {
    ElMessage.warning('请填写申诉理由');
    return;
  }
  if (reason.length > 2000) {
    ElMessage.warning('申诉理由不能超过 2000 字');
    return;
  }
  appealSubmitting.value = true;
  try {
    await createAppeal({
      short_answer_grading_id: result.value.short_answer_grading_id,
      reason,
    });
    result.value.appeal_submitted = true;
    appealVisible.value = false;
    ElMessage.success('申诉已提交，请等待复核');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '提交申诉失败');
  } finally {
    appealSubmitting.value = false;
  }
}

function buildAnswer(): unknown {
  if (!currentQuestion.value) return null;
  if (currentQuestion.value.question_type === 'multiple_choice') {
    return [...multipleAnswer.value];
  }
  if (currentQuestion.value.question_type === 'true_false') {
    return booleanAnswer.value;
  }
  if (currentQuestion.value.question_type === 'short_answer') {
    return shortAnswer.value.trim();
  }
  return singleAnswer.value;
}

function validateAnswer(): boolean {
  if (!currentQuestion.value) return false;
  const type = currentQuestion.value.question_type;
  if (type === 'multiple_choice' && multipleAnswer.value.length === 0) {
    ElMessage.warning('请选择答案');
    return false;
  }
  if (type === 'true_false' && booleanAnswer.value === null) {
    ElMessage.warning('请选择答案');
    return false;
  }
  if (type === 'short_answer' && !shortAnswer.value.trim()) {
    ElMessage.warning('请输入答案');
    return false;
  }
  if ((type === 'single_choice' || type === 'multiple_choice') && singleAnswer.value === '' && multipleAnswer.value.length === 0) {
    ElMessage.warning('请选择答案');
    return false;
  }
  return true;
}

async function submit() {
  if (!practice.value || !currentQuestion.value || grading.value || result.value) return;
  if (!validateAnswer()) return;
  const answer = buildAnswer();
  grading.value = true;
  try {
    const grade = await gradePractice({
      practice_ticket: practice.value.practice_ticket,
      client_session_key: clientSessionKey.value,
      question_id: currentQuestion.value.id,
      answer,
    });
    result.value = grade;
    if (practice.value) practice.value.short_answer_quota = grade.quota;
    history.value.push({ question: currentQuestion.value, result: grade, answer });
    if (isLastQuestion.value) {
      await createRecord();
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '判分失败');
  } finally {
    grading.value = false;
  }
}

async function createRecord(): Promise<boolean> {
  if (!practice.value || submitting.value) return false;
  if (submittedSession.value) {
    recordGenerated.value = true;
    return true;
  }
  if (!history.value.length) {
    ElMessage.warning('请至少完成一道题后再交卷');
    return false;
  }
  submitting.value = true;
  try {
    const completedAt = new Date();
    const answerMap = new Map(history.value.map((item) => [item.question.id, item]));
    const submission = await submitPractice({
      practice_ticket: practice.value.practice_ticket,
      client_session_key: clientSessionKey.value,
      answers: practice.value.questions.map((question) => {
        const entry = answerMap.get(question.id);
        return {
          question_id: question.id,
          question_order: question.question_order,
          answer: entry?.answer ?? null,
          short_answer_grading_id: entry?.result.short_answer_grading_id ?? null,
          answered_at: entry ? completedAt.toISOString() : null,
        };
      }),
      started_at: new Date(startedAtMs.value).toISOString(),
      completed_at: completedAt.toISOString(),
      duration_seconds: Math.max(0, Math.round((completedAt.getTime() - startedAtMs.value) / 1000)),
    });
    submittedSession.value = submission.session;
    recordGenerated.value = true;
    return true;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '交卷失败，可重试');
    return false;
  } finally {
    submitting.value = false;
  }
}

function viewResults() {
  if (!submittedSession.value) return;
  finished.value = true;
}

async function next() {
  if (!result.value) return;
  if (isLastQuestion.value) {
    if (submittedSession.value || recordGenerated.value) {
      viewResults();
      return;
    }
    if (await createRecord()) {
      viewResults();
    }
    return;
  }
  navigateTo(index.value + 1);
}

async function restart() {
  if (!isWrongMode.value) {
    try {
      await ElMessageBox.confirm(
        '重新练习会清除本阶段已练进度，并从第一题开始。是否继续？',
        '重置进度并重练',
        { type: 'warning', confirmButtonText: '重置并重练', cancelButtonText: '取消' },
      );
    } catch {
      return;
    }
    try {
      await resetStagePracticeRecords(stageId.value);
      ElMessage.success('本阶段练习进度已重置');
    } catch (e) {
      ElMessage.error(e instanceof Error ? e.message : '重置失败');
      return;
    }
  }
  await start();
}

function backToBank() {
  void router.push('/question-bank');
}

async function exitPractice() {
  try {
    await ElMessageBox.confirm(
      '当前练习进度已自动保存，下次进入可继续作答。确定退出练习吗？',
      '退出练习',
      { type: 'warning', confirmButtonText: '确认退出', cancelButtonText: '继续练习' },
    );
  } catch {
    return;
  }
  backToBank();
}

onMounted(() => {
  if (!isWrongMode.value && !stageId.value) {
    error.value = '缺少阶段参数';
    return;
  }
  if (mode.value === 'single_wrong' && !route.query.question_id) {
    error.value = '缺少错题参数';
    return;
  }
  void start();
});
</script>

<template>
  <div class="practice-shell">
    <header class="practice-bar">
      <div class="container practice-bar-inner">
        <div class="practice-brand">
          <span class="practice-brand-mark">☁</span>
          <span>
            云枢智学
            <small>PRACTICE</small>
          </span>
        </div>
        <div class="practice-title">
          <span>{{ stageName }}</span>
          <el-tag size="small" effect="plain">{{ modeLabel }}</el-tag>
          <el-tag v-if="practice" size="small" effect="plain" type="info">
            简答额度 {{ practice.short_answer_quota.remaining }} / {{ practice.short_answer_quota.daily_limit }}
          </el-tag>
        </div>
        <div class="practice-bar-right">
          <div v-if="practice && !finished" class="practice-count">
            第 {{ index + 1 }} / {{ total }} 题
          </div>
          <button class="exit-practice" type="button" @click="exitPractice">退出练习</button>
        </div>
      </div>
    </header>

    <main class="container practice-page">
    <div v-if="loading" class="state-card">
      <el-skeleton :rows="6" animated />
    </div>

    <div v-else-if="error" class="state-card error-card">
      <h2>练习加载失败</h2>
      <p>{{ error }}</p>
      <div class="state-actions">
        <el-button @click="backToBank">返回题库</el-button>
        <el-button v-if="fullyPracticed" type="primary" @click="restart">重置进度并重练</el-button>
        <el-button v-else type="primary" @click="start">重新加载</el-button>
      </div>
    </div>

    <div v-else-if="finished" class="result-card">
      <div class="result-icon">🎉</div>
      <h1>练习完成</h1>
      <p>本次共完成 {{ submittedSession?.answered_count ?? answeredCount }} 道题，成绩已保存。</p>
      <div class="result-stats">
        <div><b>{{ submittedSession?.correct_count ?? correctCount }}</b><span>答对题数</span></div>
        <div>
          <b>
            {{ submittedSession?.answered_count
              ? Math.round(((submittedSession.correct_count ?? 0) * 100) / submittedSession.answered_count)
              : accuracy }}%
          </b>
          <span>正确率</span>
        </div>
        <div><b>{{ Number(submittedSession?.score ?? totalScore).toFixed(1) }}</b><span>得分</span></div>
        <div><b>{{ Number(submittedSession?.max_score ?? maxScore).toFixed(1) }}</b><span>满分</span></div>
      </div>
      <div class="result-list">
        <div v-for="(item, index) in history" :key="item.question.id" class="result-row">
          <span class="result-order">{{ index + 1 }}</span>
          <span class="result-stem">{{ item.question.stem }}</span>
          <el-tag :type="item.result.is_correct ? 'success' : Number(item.result.score) > 0 ? 'warning' : 'danger'" size="small">
            {{ item.result.is_correct ? '正确' : Number(item.result.score) > 0 ? '部分得分' : '错误' }}
          </el-tag>
          <span class="result-score">{{ item.result.score }} / {{ item.result.full_score }}</span>
        </div>
      </div>
      <div class="state-actions">
        <el-button @click="backToBank">返回题库</el-button>
        <el-button type="primary" @click="restart">{{ isWrongMode ? '再练一遍' : '重置进度并重练' }}</el-button>
      </div>
    </div>

    <template v-else-if="currentQuestion">
      <div class="progress-line">
        <div class="progress-bar" :style="{ width: `${progressPercent}%` }" />
      </div>

      <div class="question-card">
        <div class="question-tags">
          <el-tag size="small" effect="plain">{{ typeLabel(currentQuestion.question_type) }}</el-tag>
          <el-tag size="small" effect="plain">{{ difficultyLabel(currentQuestion.difficulty) }}</el-tag>
          <el-tag v-if="currentQuestion.dimension_name" size="small" effect="plain">
            {{ currentQuestion.dimension_name }}
          </el-tag>
          <span class="question-score">满分 {{ currentQuestion.full_score }} 分</span>
        </div>

        <h1 class="question-stem">{{ currentQuestion.stem }}</h1>

        <div v-if="currentQuestion.question_type === 'single_choice' || currentQuestion.question_type === 'multiple_choice'" class="option-list">
          <button
            v-for="option in currentQuestion.options"
            :key="option.key"
            type="button"
            class="option-item"
            :class="optionClass(option)"
            :disabled="!!result"
            @click="optionSelected(option.key)"
          >
            <span class="option-key">{{ option.key }}</span>
            <span class="option-content">{{ option.content }}</span>
            <span
              v-if="optionReviewStatus(option.key)"
              class="option-review"
              :class="optionReviewStatus(option.key)?.type"
            >
              {{ optionReviewStatus(option.key)?.label }}
            </span>
          </button>
        </div>

        <div v-else-if="currentQuestion.question_type === 'true_false'" class="true-false">
          <button
            type="button"
            class="option-item"
            :class="{ selected: booleanAnswer === true, correct: result && result.correct_answer === true, wrong: result && booleanAnswer === true && result.correct_answer !== true }"
            :disabled="!!result"
            @click="booleanAnswer = true"
          >
            <span class="option-key">✓</span>
            <span class="option-content">正确</span>
          </button>
          <button
            type="button"
            class="option-item"
            :class="{ selected: booleanAnswer === false, correct: result && result.correct_answer === false, wrong: result && booleanAnswer === false && result.correct_answer !== false }"
            :disabled="!!result"
            @click="booleanAnswer = false"
          >
            <span class="option-key">×</span>
            <span class="option-content">错误</span>
          </button>
        </div>

        <div v-else class="short-answer">
          <textarea
            v-model="shortAnswer"
            :disabled="!!result"
            placeholder="请输入你的答案，可以从概念、流程、要点等方面作答"
            maxlength="5000"
          />
          <div class="short-hint">简答题当前使用本地模拟判分，后续将接入大模型语义评分。</div>
        </div>

        <div v-if="!result" class="submit-row">
          <el-button v-if="index > 0" @click="previous">上一题</el-button>
          <el-button type="primary" size="large" :loading="grading" @click="submit">
            提交答案
          </el-button>
        </div>

        <div v-else class="feedback">
          <div class="feedback-head">
            <el-tag :type="resultTagType()" effect="light">{{ resultLabel() }}</el-tag>
            <span v-if="result.grading_status !== 'quota_exhausted'" class="feedback-score">
              得分 {{ result.score }} / {{ result.full_score }}
            </span>
            <span v-else class="feedback-score">未判分 · 不扣简答额度</span>
          </div>

          <el-alert
            v-if="result.grading_status === 'quota_exhausted'"
            title="今日简答判分额度已用完"
            description="本题已保存答案，但不判分、不计入错题本和能力统计，可先对照参考答案复习。"
            type="warning"
            :closable="false"
            class="quota-alert"
          />

          <div v-if="currentQuestion.question_type !== 'short_answer'" class="feedback-block">
            <div class="feedback-label">正确答案</div>
            <div class="feedback-value">{{ correctAnswerText() }}</div>
            <div
              v-if="currentQuestion.question_type === 'multiple_choice'"
              class="multi-summary"
            >
              <span>你的选择：{{ selectedMultipleKeys.join('、') || '未选择' }}</span>
              <span v-if="missedMultipleKeys.length" class="summary-miss">
                漏选：{{ missedMultipleKeys.join('、') }}
              </span>
              <span v-if="wrongMultipleKeys.length" class="summary-wrong">
                错选：{{ wrongMultipleKeys.join('、') }}
              </span>
            </div>
          </div>

          <div v-if="result.analysis" class="feedback-block">
            <div class="feedback-label">解析</div>
            <div class="feedback-value pre">{{ result.analysis }}</div>
          </div>

          <div v-if="result.reference_answer" class="feedback-block">
            <div class="feedback-label">参考答案</div>
            <div class="feedback-value pre">{{ result.reference_answer }}</div>
          </div>

          <div v-if="result.ai_comment" class="feedback-block">
            <div class="feedback-label">判分说明</div>
            <div class="feedback-value pre">{{ result.ai_comment }}</div>
          </div>

          <div v-if="result.hit_points && result.hit_points.length" class="feedback-block">
            <div class="feedback-label">采分点</div>
            <div class="hit-points">
              <div v-for="(point, pointIndex) in result.hit_points" :key="pointIndex" class="hit-point">
                <span>{{ point.content }}</span>
                <span>{{ point.score }} 分</span>
                <el-tag size="small" :type="point.hit ? 'success' : 'info'" effect="light">
                  {{ point.hit ? '已命中' : '未命中' }}
                </el-tag>
              </div>
            </div>
          </div>

          <div v-if="currentQuestion.question_type === 'short_answer'" class="appeal-row">
            <el-button
              v-if="canAppeal"
              link
              type="primary"
              @click="openAppeal"
            >
              对本次评分有异议？提交申诉
            </el-button>
            <span v-else-if="result.appeal_submitted" class="appeal-submitted">申诉已提交，等待复核</span>
          </div>

          <div class="feedback-actions">
            <el-button v-if="index > 0" @click="previous">上一题</el-button>
            <el-button
              type="primary"
              size="large"
              :loading="submitting"
              @click="next"
            >
              {{ isLastQuestion
                ? recordGenerated
                  ? '查看练习结果'
                  : '交卷并查看结果'
                : '下一题' }}
            </el-button>
          </div>
          <div v-if="recordGenerated" class="record-hint">
            本阶段练习记录已生成
            <el-button link type="primary" @click="viewResults">查看练习结果</el-button>
          </div>
        </div>
      </div>
    </template>

    <el-dialog v-model="appealVisible" title="提交简答申诉" width="520px">
      <div class="appeal-copy">
        <p>申诉将提交给后台人工复核。每道简答题仅可申诉一次，请简要说明你认为评分不准确的原因。</p>
        <el-input
          v-model="appealReason"
          type="textarea"
          :rows="5"
          maxlength="2000"
          show-word-limit
          placeholder="请填写申诉理由，建议至少 10 个字"
        />
      </div>
      <template #footer>
        <el-button @click="appealVisible = false">取消</el-button>
        <el-button type="primary" :loading="appealSubmitting" @click="submitAppeal">
          提交申诉
        </el-button>
      </template>
    </el-dialog>
    </main>
  </div>
</template>

<style scoped>
.practice-shell {
  min-height: 100vh;
  background: var(--ys-bg);
}
.practice-bar {
  position: sticky;
  top: 0;
  z-index: 30;
  border-bottom: 1px solid #e9ecf3;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: saturate(180%) blur(12px);
}
.practice-bar-inner {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 22px;
}
.practice-brand {
  display: flex;
  align-items: center;
  gap: 9px;
  flex: 0 0 auto;
  color: var(--ys-text);
  font-size: 15px;
  font-weight: 800;
  letter-spacing: -0.02em;
}
.practice-brand small {
  display: block;
  color: #b1b7c6;
  font-size: 8px;
  font-weight: 600;
  letter-spacing: 0.12em;
}
.practice-brand-mark {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--ys-primary-soft);
  color: var(--ys-primary);
  font-size: 16px;
}
.practice-page {
  padding: 30px 0 40px;
}
.practice-title {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  font-size: 15px;
  font-weight: 650;
}
.practice-bar-right {
  display: flex;
  align-items: center;
  gap: 13px;
  margin-left: auto;
  flex: 0 0 auto;
}
.practice-count {
  margin-left: 0;
  color: var(--ys-muted);
  font-size: 12px;
}
.exit-practice {
  padding: 7px 12px;
  border: 1px solid #e7eaf2;
  border-radius: 9px;
  background: #fff;
  color: #7b8296;
  font-size: 12px;
  cursor: pointer;
}
.exit-practice:hover {
  border-color: #fca5a5;
  color: #b91c1c;
  background: #fff7f7;
}
.progress-line {
  height: 6px;
  margin-bottom: 18px;
  overflow: hidden;
  border-radius: 999px;
  background: #e9ecf5;
}
.progress-bar {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #6366f1, #a78bfa);
  transition: width 0.3s ease;
}
.question-card {
  padding: 28px 30px;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 4px 18px rgba(31, 45, 61, 0.04);
}
.question-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.question-score {
  color: #9aa1b2;
  font-size: 11.5px;
}
.question-stem {
  margin-top: 16px;
  color: var(--ys-text);
  font-size: 19px;
  line-height: 1.75;
  white-space: pre-wrap;
}
.option-list,
.true-false {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 22px;
}
.true-false {
  flex-direction: row;
}
.true-false .option-item {
  flex: 1;
}
.option-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 13px 15px;
  text-align: left;
  border: 1px solid #e7eaf2;
  border-radius: 11px;
  background: #fff;
  color: var(--ys-text-2);
  font-size: 13.5px;
  cursor: pointer;
  transition: border-color 0.16s ease, background 0.16s ease, box-shadow 0.16s ease;
}
.option-item:hover:not(:disabled) {
  border-color: #c7d2fe;
  background: #fafbff;
}
.option-item:disabled {
  cursor: default;
}
.option-item.selected {
  border-color: #818cf8;
  background: var(--ys-primary-soft);
}
.option-item.correct {
  border-color: #6ee7b7;
  background: #ecfdf5;
}
.option-item.missed {
  border-color: #fcd34d;
  background: #fffbeb;
}
.option-item.wrong {
  border-color: #fca5a5;
  background: #fef2f2;
}
.option-key {
  width: 26px;
  height: 26px;
  flex: 0 0 26px;
  display: grid;
  place-items: center;
  border-radius: 7px;
  background: #eef0ff;
  color: var(--ys-primary);
  font-size: 12px;
  font-weight: 700;
}
.option-item.correct .option-key {
  background: #d1fae5;
  color: #059669;
}
.option-item.missed .option-key {
  background: #fef3c7;
  color: #b45309;
}
.option-item.wrong .option-key {
  background: #fee2e2;
  color: #dc2626;
}
.option-content {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
  line-height: 1.6;
}
.option-review {
  flex: 0 0 auto;
  padding: 3px 7px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
  white-space: nowrap;
}
.option-review.ok {
  background: #d1fae5;
  color: #047857;
}
.option-review.miss {
  background: #fef3c7;
  color: #b45309;
}
.option-review.bad {
  background: #fee2e2;
  color: #b91c1c;
}
.short-answer {
  margin-top: 22px;
}
.short-answer textarea {
  width: 100%;
  min-height: 150px;
  resize: vertical;
  padding: 14px 15px;
  border: 1px solid #e7eaf2;
  border-radius: 11px;
  background: #fff;
  color: var(--ys-text);
  font-family: inherit;
  font-size: 13.5px;
  line-height: 1.7;
  outline: none;
}
.short-answer textarea:focus {
  border-color: #a5b4fc;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.1);
}
.short-hint {
  margin-top: 7px;
  color: #9aa1b2;
  font-size: 11.5px;
}
.submit-row {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 24px;
}
.submit-row .el-button + .el-button {
  margin-left: 0;
}
.feedback-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 24px;
}
.feedback-actions .el-button + .el-button {
  margin-left: 0;
}
.record-hint {
  margin-top: 9px;
  color: #047857;
  font-size: 11.5px;
  text-align: right;
}
.multi-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  margin-top: 9px;
  color: var(--ys-muted);
  font-size: 11.5px;
}
.summary-miss {
  color: #b45309;
}
.summary-wrong {
  color: #b91c1c;
}
.quota-alert {
  margin-top: 14px;
}
.appeal-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.appeal-submitted {
  color: #9aa1b2;
  font-size: 11.5px;
}
.appeal-copy p {
  margin-bottom: 12px;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.7;
}
.feedback {
  margin-top: 24px;
  padding-top: 20px;
  border-top: 1px solid #f0f2f6;
}
.feedback-head {
  display: flex;
  align-items: center;
  gap: 12px;
}
.feedback-score {
  color: var(--ys-primary);
  font-size: 15px;
  font-weight: 650;
}
.feedback-block {
  margin-top: 16px;
}
.feedback-label {
  margin-bottom: 6px;
  color: #9aa1b2;
  font-size: 11.5px;
}
.feedback-value {
  padding: 10px 12px;
  border-radius: 8px;
  background: #f8f9fc;
  color: var(--ys-text-2);
  font-size: 12.5px;
  line-height: 1.7;
}
.feedback-value.pre {
  white-space: pre-wrap;
}
.hit-points {
  display: flex;
  flex-direction: column;
  gap: 7px;
}
.hit-point {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f8f9fc;
  color: var(--ys-text-2);
  font-size: 12px;
}
.hit-point span:first-child {
  flex: 1;
}
.hit-point span:nth-child(2) {
  color: #9aa1b2;
}
.state-card {
  padding: 44px 24px;
  text-align: center;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
}
.state-card h2 {
  font-size: 19px;
}
.state-card p {
  margin-top: 8px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.state-actions {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-top: 20px;
}
.result-card {
  max-width: 780px;
  margin: 0 auto;
  padding: 40px 34px 32px;
  text-align: center;
  border: 1px solid #e9ecf3;
  border-radius: 20px;
  background: #fff;
  box-shadow: 0 10px 32px rgba(31, 45, 61, 0.06);
}
.result-icon {
  font-size: 44px;
}
.result-card h1 {
  margin-top: 10px;
  font-size: 26px;
}
.result-card > p {
  margin-top: 8px;
  color: var(--ys-muted);
  font-size: 13px;
}
.result-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-top: 24px;
}
.result-stats div {
  padding: 14px 8px;
  border-radius: 11px;
  background: #f8f9fc;
}
.result-stats b {
  display: block;
  font-size: 22px;
  color: var(--ys-primary);
}
.result-stats span {
  color: #9aa1b2;
  font-size: 11.5px;
}
.result-list {
  margin-top: 24px;
  text-align: left;
  border-top: 1px solid #f0f2f6;
}
.result-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 0;
  border-bottom: 1px dashed #f0f2f6;
  font-size: 12.5px;
}
.result-order {
  width: 24px;
  color: #9aa1b2;
  font-size: 11px;
}
.result-stem {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  color: var(--ys-text-2);
  text-overflow: ellipsis;
  white-space: nowrap;
}
.result-score {
  color: #9aa1b2;
  font-size: 11.5px;
}
@media (max-width: 828px) {
  .practice-bar-inner {
    height: auto;
    flex-wrap: wrap;
    gap: 8px 14px;
    padding: 11px 0;
  }
  .practice-title {
    order: 3;
    width: 100%;
  }
  .practice-bar-right {
    margin-left: auto;
  }
  .question-card {
    padding: 22px 18px;
  }
  .question-stem {
    font-size: 17px;
  }
  .true-false {
    flex-direction: column;
  }
  .result-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 560px) {
  .option-item {
    align-items: flex-start;
    gap: 8px;
    padding: 12px;
  }
  .option-key {
    margin-top: 1px;
  }
  .option-review {
    font-size: 9.5px;
    padding: 3px 6px;
  }
  .feedback-actions {
    flex-wrap: wrap;
  }
  .feedback-actions .el-button {
    margin-left: 0;
  }
  .result-row {
    flex-wrap: wrap;
  }
  .result-stem {
    white-space: normal;
  }
}
</style>
