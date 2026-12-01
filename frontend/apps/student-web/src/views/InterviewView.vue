<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import {
  answerInterview,
  finishInterview,
  getInterviewConfig,
  getInterviewReport,
  getInterviewSession,
  listInterviewReports,
  listInterviewSessions,
  startInterview,
  type InterviewConfig,
  type InterviewQuestion,
  type InterviewReport,
  type InterviewReportSummary,
  type InterviewSessionDetail,
  type InterviewSessionSummary,
} from '@/api';

const DIFFICULTY_LABEL: Record<string, string> = {
  easy: '简单',
  medium: '中等',
  hard: '困难',
};
const SESSION_STATUS_LABEL: Record<string, string> = {
  in_progress: '进行中',
  completed: '已完成',
  voided: '已作废',
};

type Mode = 'config' | 'session' | 'report';

const config = ref<InterviewConfig | null>(null);
const loading = ref(false);
const error = ref<string | null>(null);
const mode = ref<Mode>('config');
const starting = ref(false);
const form = reactive({
  subject_id: '',
  difficulty: '',
  question_count: 5,
});

const sessionDetail = ref<InterviewSessionDetail | null>(null);
const currentIndex = ref(-1);
const answerText = ref('');
const submitting = ref(false);
const currentResult = ref<{ score: number; ai_comment: string } | null>(null);
const finishing = ref(false);

interface ChatMessage {
  id: string;
  role: 'assistant' | 'user' | 'system';
  content: string;
  meta?: string;
  score?: number;
  comment?: string;
  questionId?: string;
}

const messages = ref<ChatMessage[]>([]);
const chatScroll = ref<HTMLElement | null>(null);

const QUESTION_SECONDS = 5 * 60;
const timeLeft = ref(QUESTION_SECONDS);
let timerId: number | null = null;

const report = ref<InterviewReport | null>(null);
const history = ref<InterviewSessionSummary[]>([]);
const historyTotal = ref(0);
const historyLoading = ref(false);
const historyQuery = reactive({ page: 1, page_size: 5 });

const reports = ref<InterviewReportSummary[]>([]);
const reportTotal = ref(0);
const reportLoading = ref(false);
const reportQuery = reactive({ subject_id: '', difficulty: '', page: 1, page_size: 5 });

const questions = computed<InterviewQuestion[]>(() => sessionDetail.value?.questions ?? []);
const currentQuestion = computed(() => questions.value[currentIndex.value] ?? null);
const answeredCount = computed(() => questions.value.filter((q) => q.answered_at).length);
const totalCount = computed(() => questions.value.length);
const allAnswered = computed(
  () => totalCount.value > 0 && answeredCount.value >= totalCount.value,
);
const currentProgress = computed(() =>
  totalCount.value ? Math.round((answeredCount.value * 100) / totalCount.value) : 0,
);
const subjectDifficulties = computed(() => {
  const subject = config.value?.subjects.find((item) => item.id === form.subject_id);
  return subject?.difficulties?.length ? subject.difficulties : config.value?.difficulties ?? [];
});

const RADAR_CENTER_X = 150;
const RADAR_CENTER_Y = 132;
const RADAR_RADIUS = 88;
const radarAxes = computed(() => {
  const dimensions = report.value?.dimensions ?? [];
  return dimensions.map((dimension, index) => {
    const angle = -Math.PI / 2 + (index * 2 * Math.PI) / Math.max(1, dimensions.length);
    const value = dimension.assessed && dimension.score != null
      ? Math.min(1, Math.max(0, dimension.score / 100))
      : 0;
    const cos = Math.cos(angle);
    const sin = Math.sin(angle);
    return {
      ...dimension,
      axisX: RADAR_CENTER_X + cos * RADAR_RADIUS,
      axisY: RADAR_CENTER_Y + sin * RADAR_RADIUS,
      pointX: RADAR_CENTER_X + cos * RADAR_RADIUS * value,
      pointY: RADAR_CENTER_Y + sin * RADAR_RADIUS * value,
      labelX: RADAR_CENTER_X + cos * (RADAR_RADIUS + 30),
      labelY: RADAR_CENTER_Y + sin * (RADAR_RADIUS + 30),
      textAnchor: cos > 0.35 ? 'start' : cos < -0.35 ? 'end' : 'middle',
    };
  });
});
const radarGridPolygons = computed(() =>
  [0.25, 0.5, 0.75, 1].map((level) => radarAxes.value
    .map((axis) => {
      const angle = Math.atan2(axis.axisY - RADAR_CENTER_Y, axis.axisX - RADAR_CENTER_X);
      return `${RADAR_CENTER_X + Math.cos(angle) * RADAR_RADIUS * level},${RADAR_CENTER_Y + Math.sin(angle) * RADAR_RADIUS * level}`;
    })
    .join(' ')),
);
const radarPolygon = computed(() =>
  radarAxes.value.map((axis) => `${axis.pointX},${axis.pointY}`).join(' '),
);

function difficultyLabel(value: string) {
  return DIFFICULTY_LABEL[value] ?? value;
}

function statusLabel(value: string) {
  return SESSION_STATUS_LABEL[value] ?? value;
}

function formatDateTime(value: string | null) {
  return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '-';
}

function statusTagType(value: string): 'success' | 'warning' | 'info' {
  if (value === 'completed') return 'success';
  if (value === 'in_progress') return 'warning';
  return 'info';
}

function formatTime(seconds: number) {
  const safe = Math.max(0, seconds);
  return `${String(Math.floor(safe / 60)).padStart(2, '0')}:${String(safe % 60).padStart(2, '0')}`;
}

function stopTimer() {
  if (timerId !== null) {
    window.clearInterval(timerId);
    timerId = null;
  }
}

function startTimer() {
  stopTimer();
  timeLeft.value = QUESTION_SECONDS;
  timerId = window.setInterval(() => {
    timeLeft.value -= 1;
    if (timeLeft.value <= 0) {
      timeLeft.value = 0;
      stopTimer();
    }
  }, 1000);
}

function scrollChatToBottom() {
  void nextTick(() => {
    if (chatScroll.value) {
      chatScroll.value.scrollTop = chatScroll.value.scrollHeight;
    }
  });
}

function pushQuestionMessage(question: InterviewQuestion) {
  messages.value.push({
    id: `assistant-${question.interview_question_id}`,
    role: 'assistant',
    content: question.stem,
    meta: `第 ${question.question_order} 题${question.dimension_name ? ` · ${question.dimension_name}` : ''}`,
    questionId: question.interview_question_id,
  });
}

function pushAnswerFeedback(question: InterviewQuestion, answer: string) {
  messages.value.push({
    id: `user-${question.interview_question_id}`,
    role: 'user',
    content: answer,
  });
  messages.value.push({
    id: `feedback-${question.interview_question_id}`,
    role: 'assistant',
    content: question.ai_comment || '本题已完成评分。',
    meta: '面试官点评',
    score: question.score ?? 0,
    comment: question.ai_comment ?? undefined,
    questionId: question.interview_question_id,
  });
  scrollChatToBottom();
}

function buildChatMessages() {
  messages.value = [];
  for (const question of questions.value) {
    if (question.answered_at) {
      pushQuestionMessage(question);
      if (question.student_answer) {
        messages.value.push({
          id: `user-${question.interview_question_id}`,
          role: 'user',
          content: question.student_answer,
        });
      }
      messages.value.push({
        id: `feedback-${question.interview_question_id}`,
        role: 'assistant',
        content: question.ai_comment || '本题已完成评分。',
        meta: '面试官点评',
        score: question.score ?? 0,
        comment: question.ai_comment ?? undefined,
        questionId: question.interview_question_id,
      });
      continue;
    }
    if (question.interview_question_id === currentQuestion.value?.interview_question_id) {
      pushQuestionMessage(question);
    }
    break;
  }
  if (currentIndex.value < 0 && totalCount.value > 0) {
    messages.value.push({
      id: 'system-all-answered',
      role: 'system',
      content: '所有题目已作答，生成报告后可查看六维能力分析。',
    });
  }
  scrollChatToBottom();
}

async function loadConfig() {
  loading.value = true;
  error.value = null;
  try {
    config.value = await getInterviewConfig();
    if (config.value.subjects.length > 0) {
      const firstSubject = config.value.subjects[0];
      form.subject_id = firstSubject.id;
      form.difficulty = firstSubject.difficulties[0] ?? config.value.difficulties[0] ?? '';
    } else {
      form.difficulty = '';
    }
    form.question_count = config.value.question_counts.includes(10)
      ? 10
      : config.value.question_counts[0] ?? 10;
    await Promise.all([loadHistory(), loadReports()]);
  } catch (e) {
    error.value = e instanceof Error ? e.message : '面试配置加载失败';
  } finally {
    loading.value = false;
  }
}

function onSubjectChange() {
  if (!subjectDifficulties.value.includes(form.difficulty)) {
    form.difficulty = subjectDifficulties.value[0] ?? '';
  }
}

async function loadHistory() {
  historyLoading.value = true;
  try {
    const data = await listInterviewSessions({
      page: historyQuery.page,
      page_size: historyQuery.page_size,
    });
    history.value = data.items;
    historyTotal.value = data.total;
  } catch {
    history.value = [];
    historyTotal.value = 0;
  } finally {
    historyLoading.value = false;
  }
}

async function loadReports() {
  reportLoading.value = true;
  try {
    const data = await listInterviewReports({
      subject_id: reportQuery.subject_id || undefined,
      difficulty: reportQuery.difficulty || undefined,
      page: reportQuery.page,
      page_size: reportQuery.page_size,
    });
    reports.value = data.items;
    reportTotal.value = data.total;
  } catch {
    reports.value = [];
    reportTotal.value = 0;
  } finally {
    reportLoading.value = false;
  }
}

function applyReportFilters() {
  reportQuery.page = 1;
  void loadReports();
}

async function start() {
  if (!form.subject_id || !form.difficulty) {
    ElMessage.warning('请选择面试方向与难度');
    return;
  }
  starting.value = true;
  try {
    const result = await startInterview({
      client_session_key: crypto.randomUUID(),
      subject_id: form.subject_id,
      difficulty: form.difficulty,
      question_count: form.question_count,
      recording_consent: false,
    });
    sessionDetail.value = {
      session: result.session,
      questions: result.questions,
      quota: result.quota,
      expired: false,
      report: null,
    };
    currentIndex.value = result.questions.findIndex((q) => !q.answered_at);
    answerText.value = '';
    currentResult.value = null;
    mode.value = 'session';
    if (currentIndex.value >= 0) startTimer();
    buildChatMessages();
    if (config.value) config.value.quota = result.quota;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '开始面试失败');
  } finally {
    starting.value = false;
  }
}

async function resume(sessionId: string) {
  try {
    const detail = await getInterviewSession(sessionId);
    if (detail.expired) {
      ElMessage.warning('该面试会话已过期，已作废');
      await loadHistory();
      return;
    }
    sessionDetail.value = detail;
    currentIndex.value = detail.questions.findIndex((q) => !q.answered_at);
    answerText.value = '';
    currentResult.value = null;
    mode.value = 'session';
    if (currentIndex.value >= 0) startTimer();
    buildChatMessages();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '恢复面试失败');
  }
}

async function submitAnswer() {
  if (!sessionDetail.value || !currentQuestion.value || submitting.value) return;
  const text = answerText.value.trim();
  if (!text) {
    ElMessage.warning('请输入回答');
    return;
  }
  submitting.value = true;
  try {
    const result = await answerInterview(sessionDetail.value.session.id, {
      interview_question_id: currentQuestion.value.interview_question_id,
      answer: text,
      answer_source: 'text',
    });
    currentQuestion.value.student_answer = text;
    currentQuestion.value.answer_source = 'text';
    currentQuestion.value.score = result.score;
    currentQuestion.value.ai_comment = result.ai_comment;
    currentQuestion.value.answered_at = result.answered_at;
    currentQuestion.value.graded_at = result.graded_at;
    currentResult.value = { score: result.score, ai_comment: result.ai_comment };
    pushAnswerFeedback(currentQuestion.value, text);
    answerText.value = '';
    stopTimer();
    if (sessionDetail.value) sessionDetail.value.quota = result.quota;
    if (config.value) config.value.quota = result.quota;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '提交回答失败');
  } finally {
    submitting.value = false;
  }
}

function nextQuestion() {
  if (!sessionDetail.value) return;
  for (let i = currentIndex.value + 1; i < questions.value.length; i += 1) {
    if (!questions.value[i].answered_at) {
      currentIndex.value = i;
      answerText.value = '';
      currentResult.value = null;
      startTimer();
      pushQuestionMessage(questions.value[i]);
      scrollChatToBottom();
      return;
    }
  }
  const firstUnanswered = questions.value.findIndex((q) => !q.answered_at);
  if (firstUnanswered >= 0) {
    currentIndex.value = firstUnanswered;
    answerText.value = '';
    currentResult.value = null;
    startTimer();
    pushQuestionMessage(questions.value[firstUnanswered]);
    scrollChatToBottom();
    return;
  }
  currentIndex.value = -1;
  currentResult.value = null;
  answerText.value = '';
  stopTimer();
  messages.value.push({
    id: 'system-all-answered',
    role: 'system',
    content: '所有题目已作答，生成报告后可查看六维能力分析。',
  });
  scrollChatToBottom();
}

async function finish() {
  if (!sessionDetail.value || finishing.value) return;
  try {
    await ElMessageBox.confirm(
      answeredCount.value === 0
        ? '本场还没有作答，结束后将作废且不生成报告。是否继续？'
        : '结束后将生成本场面试报告，且不能继续作答。是否继续？',
      '结束面试',
      { type: 'warning', confirmButtonText: '结束面试', cancelButtonText: '继续作答' },
    );
  } catch {
    return;
  }
  finishing.value = true;
  try {
    const result = await finishInterview(sessionDetail.value.session.id);
    stopTimer();
    if (result.report) {
      report.value = result.report;
      mode.value = 'report';
      ElMessage.success('面试报告已生成');
    } else {
      ElMessage.info(result.message);
      backToConfig();
      return;
    }
    await Promise.all([loadHistory(), loadReports()]);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '结束面试失败');
  } finally {
    finishing.value = false;
  }
}

async function viewReport(reportId: string) {
  try {
    report.value = await getInterviewReport(reportId);
    mode.value = 'report';
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '报告加载失败');
  }
}

function backToConfig() {
  stopTimer();
  mode.value = 'config';
  sessionDetail.value = null;
  report.value = null;
  currentResult.value = null;
  answerText.value = '';
  messages.value = [];
  void loadConfig();
}

async function exitInterview() {
  try {
    await ElMessageBox.confirm(
      '当前面试进度已保存，下次可从面试记录继续。确定退出面试吗？',
      '退出面试',
      { type: 'warning', confirmButtonText: '确认退出', cancelButtonText: '继续面试' },
    );
  } catch {
    return;
  }
  backToConfig();
}

onMounted(() => {
  void loadConfig();
});

onUnmounted(() => {
  stopTimer();
});
</script>

<template>
  <div class="interview-shell">
    <header class="interview-site-bar">
      <div class="container interview-site-inner">
        <div class="interview-brand">
          <span class="interview-brand-mark">☁</span>
          <span>
            云枢智学
            <small>AI INTERVIEW</small>
          </span>
        </div>
        <div class="interview-bar-context">
          <template v-if="mode === 'session' && sessionDetail">
            <b>{{ sessionDetail.session.subject_name }}</b>
            <el-tag size="small" effect="plain">
              {{ difficultyLabel(sessionDetail.session.difficulty) }}
            </el-tag>
            <span>{{ sessionDetail.session.question_count }} 题</span>
            <span class="bar-divider">·</span>
            <span>{{ allAnswered ? '已完成全部题目' : `已作答 ${answeredCount} / ${totalCount}` }}</span>
          </template>
          <template v-else-if="mode === 'report' && report">
            <b>{{ report.subject_name }}</b>
            <el-tag size="small" effect="plain">{{ difficultyLabel(report.difficulty) }}</el-tag>
            <span>面试报告</span>
          </template>
          <template v-else>
            <b>AI 模拟面试</b>
            <span>文本作答 · 本地模拟评分</span>
          </template>
        </div>
        <div class="interview-bar-actions">
          <button
            v-if="mode === 'session'"
            class="exit-interview"
            type="button"
            @click="exitInterview"
          >
            退出面试
          </button>
          <button
            v-else-if="mode === 'report'"
            class="exit-interview"
            type="button"
            @click="backToConfig"
          >
            返回面试首页
          </button>
          <router-link v-else to="/" class="exit-interview exit-link">返回首页</router-link>
        </div>
      </div>
    </header>

    <main class="container interview-page" :class="{ 'session-mode': mode === 'session' }">
    <div v-if="loading" class="state-card">
      <el-skeleton :rows="6" animated />
    </div>

    <div v-else-if="error" class="state-card">
      <h2>面试配置加载失败</h2>
      <p>{{ error }}</p>
      <el-button type="primary" @click="loadConfig">重新加载</el-button>
    </div>

    <template v-else-if="mode === 'config' && config">
      <div class="page-head">
        <div>
          <span class="eyebrow">AI 模拟面试</span>
          <h1>把知识，练成能说出口的答案</h1>
          <p>按方向与难度抽题，逐题文本作答，结束后面向 6 个能力维度生成报告。</p>
        </div>
        <div class="quota-card">
          <span>今日面试额度</span>
          <b>{{ config.quota.remaining }} / {{ config.quota.daily_limit }}</b>
          <small>已使用 {{ config.quota.used }} 次</small>
        </div>
      </div>

      <div v-if="config.subjects.length === 0" class="empty-panel">
        <div class="empty-icon">🎙️</div>
        <h2>暂无可面试的方向</h2>
        <p>当前没有已上架的面试题，请先在管理端审核上架面试题。</p>
      </div>

      <template v-else>
        <section class="start-card">
          <div class="start-form">
            <div class="field">
              <label>面试方向</label>
              <el-select
                v-model="form.subject_id"
                placeholder="请选择方向"
                style="width: 100%"
                @change="onSubjectChange"
              >
                <el-option
                  v-for="subject in config.subjects"
                  :key="subject.id"
                  :label="subject.name"
                  :value="subject.id"
                />
              </el-select>
            </div>
            <div class="field">
              <label>难度</label>
              <el-select
                v-model="form.difficulty"
                placeholder="请选择难度"
                :disabled="subjectDifficulties.length === 0"
                style="width: 100%"
              >
                <el-option
                  v-for="difficulty in subjectDifficulties"
                  :key="difficulty"
                  :label="difficultyLabel(difficulty)"
                  :value="difficulty"
                />
              </el-select>
            </div>
            <div class="field">
              <label>题量</label>
              <el-select v-model="form.question_count" style="width: 100%">
                <el-option
                  v-for="count in config.question_counts"
                  :key="count"
                  :label="`${count} 题`"
                  :value="count"
                />
              </el-select>
            </div>
          </div>
          <div class="start-actions">
            <div class="start-note">
              当前为文本面试，不录音、不做语音识别；评分使用本地模拟，后续可接入大模型。
            </div>
            <el-button
              type="primary"
              size="large"
              :loading="starting"
              :disabled="config.quota.remaining <= 0"
              @click="start"
            >
              {{ config.quota.remaining <= 0 ? '今日额度已用完' : '开始面试' }}
            </el-button>
          </div>
        </section>

        <section class="report-card">
          <div class="section-head">
            <div>
              <h2>面试报告</h2>
              <p>按方向与难度查看能力报告，报告中包含与上一场同方向同难度的对比</p>
            </div>
            <span class="muted">共 {{ reportTotal }} 份</span>
          </div>
          <div class="report-filters">
            <el-select
              v-model="reportQuery.subject_id"
              clearable
              placeholder="全部方向"
              style="width: 180px"
              @change="applyReportFilters"
            >
              <el-option
                v-for="subject in config.subjects"
                :key="subject.id"
                :label="subject.name"
                :value="subject.id"
              />
            </el-select>
            <el-select
              v-model="reportQuery.difficulty"
              clearable
              placeholder="全部难度"
              style="width: 130px"
              @change="applyReportFilters"
            >
              <el-option
                v-for="difficulty in config.difficulties"
                :key="difficulty"
                :label="difficultyLabel(difficulty)"
                :value="difficulty"
              />
            </el-select>
          </div>
          <div v-loading="reportLoading" class="report-list">
            <button
              v-for="item in reports"
              :key="item.id"
              type="button"
              class="report-row"
              @click="viewReport(item.id)"
            >
              <div class="report-row-main">
                <div class="report-row-title">
                  <b>{{ item.subject_name }}</b>
                  <el-tag size="small" effect="plain">{{ difficultyLabel(item.difficulty) }}</el-tag>
                  <span>{{ formatDateTime(item.generated_at) }}</span>
                </div>
                <div class="report-row-meta">
                  <span>考察 {{ item.dimension_count }} 个维度</span>
                  <span>6 维能力报告</span>
                </div>
              </div>
              <div class="report-row-score">
                <b>{{ item.total_score }}</b>
                <span>分</span>
              </div>
              <span class="report-row-arrow">→</span>
            </button>
            <el-empty
              v-if="!reportLoading && !reports.length"
              description="暂无面试报告"
              :image-size="70"
            />
          </div>
          <div v-if="reportTotal > reportQuery.page_size" class="pager">
            <el-pagination
              v-model:current-page="reportQuery.page"
              v-model:page-size="reportQuery.page_size"
              :total="reportTotal"
              :page-sizes="[5, 10, 20]"
              layout="total, sizes, prev, pager, next"
              @current-change="loadReports"
              @size-change="() => { reportQuery.page = 1; loadReports(); }"
            />
          </div>
        </section>

        <section class="history-card">
          <div class="section-head">
            <div>
              <h2>面试记录</h2>
              <p>继续未完成的面试，或查看已完成报告</p>
            </div>
            <span class="muted">共 {{ historyTotal }} 场</span>
          </div>
          <el-table v-loading="historyLoading" :data="history" size="small" empty-text="暂无面试记录">
            <el-table-column prop="subject_name" label="方向" min-width="160" />
            <el-table-column label="难度" width="80">
              <template #default="{ row }">{{ difficultyLabel(row.difficulty) }}</template>
            </el-table-column>
            <el-table-column prop="question_count" label="题量" width="70" align="center" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.status)" size="small" effect="light">
                  {{ statusLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="总分" width="80" align="center">
              <template #default="{ row }">{{ row.total_score ?? '-' }}</template>
            </el-table-column>
            <el-table-column label="开始时间" width="160">
              <template #default="{ row }">{{ row.started_at ? new Date(row.started_at).toLocaleString('zh-CN') : '-' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="130" align="center">
              <template #default="{ row }">
                <el-button v-if="row.status === 'in_progress'" link type="primary" @click="resume(row.id)">
                  继续面试
                </el-button>
                <el-button
                  v-else-if="row.status === 'completed' && row.report_id"
                  link
                  type="primary"
                  @click="viewReport(row.report_id)"
                >
                  查看报告
                </el-button>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="pager">
            <el-pagination
              v-model:current-page="historyQuery.page"
              v-model:page-size="historyQuery.page_size"
              :total="historyTotal"
              :page-sizes="[5, 10, 20]"
              layout="total, sizes, prev, pager, next"
              @current-change="loadHistory"
              @size-change="() => { historyQuery.page = 1; loadHistory(); }"
            />
          </div>
        </section>
      </template>
    </template>

    <template v-else-if="mode === 'session' && sessionDetail">
      <div class="interview-chat-layout">
        <div class="chat-progress">
          <i :style="{ width: `${currentProgress}%` }" />
        </div>
        <div ref="chatScroll" class="chat-scroll">
          <div class="chat-scroll-inner">
            <div class="chat-date">云枢 AI 面试</div>
            <div
              v-for="message in messages"
              :key="message.id"
              class="chat-message"
              :class="message.role"
            >
              <template v-if="message.role === 'assistant'">
                <div class="chat-avatar">AI</div>
                <div class="chat-bubble assistant-bubble">
                  <div v-if="message.meta" class="chat-meta">{{ message.meta }}</div>
                  <div class="chat-text">{{ message.content }}</div>
                  <div v-if="message.score != null" class="chat-feedback-actions">
                    <span class="chat-score">{{ message.score }} / 10</span>
                  </div>
                </div>
              </template>
              <div v-else-if="message.role === 'user'" class="chat-bubble user-bubble">
                {{ message.content }}
              </div>
              <div v-else class="chat-system">{{ message.content }}</div>
            </div>
          </div>
        </div>

        <div class="chat-composer">
          <div class="chat-composer-inner">
            <div v-if="currentIndex >= 0 && !currentResult" class="composer-box">
              <textarea
                v-model="answerText"
                :disabled="submitting"
                maxlength="5000"
                placeholder="输入你的回答，建议结合概念、原理、流程和项目经验展开"
                @keydown.enter.exact.prevent="submitAnswer"
              />
              <div class="composer-bar">
                <div class="composer-tools">
                  <span
                    class="composer-timer"
                    :class="{ overdue: timeLeft === 0 }"
                  >
                    {{ timeLeft === 0 ? '已超时 · 可继续作答' : `剩余 ${formatTime(timeLeft)}` }}
                  </span>
                  <span class="composer-hint">Enter 发送 · Shift+Enter 换行</span>
                </div>
                <el-button type="primary" :loading="submitting" @click="submitAnswer">
                  发送
                </el-button>
              </div>
            </div>
            <div v-else-if="allAnswered" class="composer-finish">
              <div>
                <b>所有题目已作答</b>
                <span>生成报告后可查看六维能力分析</span>
              </div>
              <el-button type="primary" :loading="finishing" @click="finish">
                生成面试报告
              </el-button>
            </div>
            <div v-else class="composer-next">
              <span>本题评分已生成</span>
              <el-button type="primary" @click="nextQuestion">继续下一题</el-button>
            </div>
            <div class="composer-footer">
              <button type="button" class="early-finish" @click="finish">提前结束面试</button>
              <span>已作答 {{ answeredCount }} / {{ totalCount }} 题</span>
            </div>
          </div>
        </div>
      </div>
    </template>

    <template v-else-if="mode === 'report' && report">
      <div class="report-head">
        <div>
          <span class="eyebrow">面试报告</span>
          <h1>{{ report.subject_name }} · {{ difficultyLabel(report.difficulty) }}</h1>
          <p>共考察 {{ report.dimension_count }} 个能力维度 · {{ report.dimensions.filter((d) => d.assessed).length }} 个维度有数据</p>
        </div>
        <div class="total-score">
          <b>{{ report.total_score }}</b>
          <span>综合得分</span>
        </div>
      </div>

      <section v-if="report.history_comparison" class="comparison-card">
        <div class="section-head">
          <h2>与上一场对比</h2>
          <span class="muted">同方向 · 同难度</span>
        </div>
        <div class="comparison-summary">
          <div>
            <span>上一场总分</span>
            <b>{{ report.history_comparison.previous_total_score ?? '—' }}</b>
          </div>
          <div>
            <span>本场总分</span>
            <b>{{ report.total_score }}</b>
          </div>
          <div>
            <span>变化</span>
            <b
              :class="{
                up: (report.history_comparison.score_delta ?? 0) > 0,
                down: (report.history_comparison.score_delta ?? 0) < 0,
              }"
            >
              {{ report.history_comparison.score_delta == null
                ? '—'
                : `${report.history_comparison.score_delta > 0 ? '+' : ''}${report.history_comparison.score_delta}` }}
            </b>
          </div>
        </div>
        <div class="delta-grid">
          <div
            v-for="item in report.history_comparison.dimension_deltas"
            :key="item.dimension_id"
            class="delta-item"
          >
            <span>{{ report.dimensions.find((d) => d.dimension_id === item.dimension_id)?.name || '维度' }}</span>
            <b>{{ item.current_score ?? '—' }}</b>
            <em :class="{ up: (item.delta ?? 0) > 0, down: (item.delta ?? 0) < 0 }">
              {{ item.delta == null ? '无对比' : `${item.delta > 0 ? '+' : ''}${item.delta}` }}
            </em>
          </div>
        </div>
      </section>

      <section class="dimension-card">
        <div class="section-head">
          <h2>能力维度</h2>
          <span class="muted">未考察维度不参与总分</span>
        </div>
        <div class="dimension-body">
          <div class="radar-wrap">
            <svg class="radar" viewBox="0 0 300 264" role="img" aria-label="六维能力雷达图">
              <polygon
                v-for="(points, index) in radarGridPolygons"
                :key="index"
                :points="points"
                fill="none"
                stroke="#e6e9f2"
                stroke-width="1"
              />
              <line
                v-for="axis in radarAxes"
                :key="`axis-${axis.dimension_id}`"
                :x1="RADAR_CENTER_X"
                :y1="RADAR_CENTER_Y"
                :x2="axis.axisX"
                :y2="axis.axisY"
                stroke="#e6e9f2"
                stroke-width="1"
              />
              <polygon
                :points="radarPolygon"
                fill="rgba(99, 102, 241, 0.16)"
                stroke="#6366f1"
                stroke-width="2"
                stroke-linejoin="round"
              />
              <circle
                v-for="axis in radarAxes"
                :key="`point-${axis.dimension_id}`"
                :cx="axis.pointX"
                :cy="axis.pointY"
                r="3.5"
                :fill="axis.color"
                stroke="#fff"
                stroke-width="1.5"
              />
              <text
                v-for="axis in radarAxes"
                :key="`label-${axis.dimension_id}`"
                :x="axis.labelX"
                :y="axis.labelY"
                :text-anchor="axis.textAnchor"
                dominant-baseline="middle"
                class="radar-label"
              >
                {{ axis.name }}
              </text>
            </svg>
          </div>
          <div class="dimension-grid">
            <div
              v-for="dimension in report.dimensions"
              :key="dimension.dimension_id"
              class="dimension-item"
              :class="{ unassessed: !dimension.assessed }"
            >
              <div class="dimension-name">
                <i :style="{ background: dimension.color }" />
                {{ dimension.name }}
              </div>
              <b>{{ dimension.assessed ? dimension.score : '未考察' }}</b>
              <span v-if="dimension.assessed">{{ dimension.question_count }} 道题</span>
              <span v-else>本次未抽到</span>
            </div>
          </div>
        </div>
      </section>

      <section class="insight-card">
        <div>
          <h3>优势</h3>
          <p>{{ report.strengths || '-' }}</p>
        </div>
        <div>
          <h3>不足</h3>
          <p>{{ report.weaknesses || '-' }}</p>
        </div>
        <div>
          <h3>改进建议</h3>
          <p>{{ report.improvement_suggestions || '-' }}</p>
        </div>
        <div>
          <h3>能力提升</h3>
          <p>{{ report.ability_suggestions || '-' }}</p>
        </div>
      </section>

      <section class="review-card">
        <div class="section-head">
          <h2>逐题回顾</h2>
          <span class="muted">共 {{ report.questions.length }} 题</span>
        </div>
        <article v-for="question in report.questions" :key="question.interview_question_id" class="review-row">
          <div class="review-order">{{ question.question_order }}</div>
          <div class="review-main">
            <div class="review-title">{{ question.stem }}</div>
            <div v-if="question.student_answer" class="review-answer">{{ question.student_answer }}</div>
            <div v-if="question.ai_comment" class="review-comment">{{ question.ai_comment }}</div>
          </div>
          <div class="review-score">
            <b>{{ question.score ?? '-' }}</b>
            <span>/ 10</span>
          </div>
        </article>
      </section>

      <div class="report-actions">
        <el-button @click="backToConfig">返回面试首页</el-button>
        <el-button type="primary" @click="backToConfig">再面一次</el-button>
      </div>
    </template>
    </main>
  </div>
</template>

<style scoped>
.interview-shell {
  min-height: 100vh;
  background: var(--ys-bg);
}
.interview-site-bar {
  position: sticky;
  top: 0;
  z-index: 30;
  border-bottom: 1px solid #e9ecf3;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: saturate(180%) blur(12px);
}
.interview-site-inner {
  min-height: 64px;
  display: flex;
  align-items: center;
  gap: 22px;
}
.interview-brand {
  display: flex;
  align-items: center;
  gap: 9px;
  flex: 0 0 auto;
  color: var(--ys-text);
  font-size: 15px;
  font-weight: 800;
  letter-spacing: -0.02em;
}
.interview-brand small {
  display: block;
  color: #b1b7c6;
  font-size: 8px;
  font-weight: 600;
  letter-spacing: 0.12em;
}
.interview-brand-mark {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: linear-gradient(135deg, #eef0ff, #ede9fe);
  color: #6366f1;
  font-size: 16px;
}
.interview-bar-context {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex-wrap: wrap;
  color: #9aa1b2;
  font-size: 11.5px;
}
.interview-bar-context b {
  color: var(--ys-text-2);
  font-size: 13px;
}
.bar-divider {
  color: #d3d7e1;
}
.interview-bar-actions {
  margin-left: auto;
  flex: 0 0 auto;
}
.exit-interview {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 7px 12px;
  border: 1px solid #e7eaf2;
  border-radius: 9px;
  background: #fff;
  color: #7b8296;
  font-size: 12px;
  text-decoration: none;
  cursor: pointer;
}
.exit-interview:hover {
  border-color: #c7d2fe;
  color: var(--ys-primary);
  background: #fafbff;
}
.interview-page {
  padding: 30px 0 40px;
}
.interview-page.session-mode {
  height: calc(100vh - 64px);
  padding: 0 0 14px;
  display: flex;
  flex-direction: column;
}
.interview-chat-layout {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}
.chat-progress {
  height: 4px;
  margin: 10px 0 0;
  overflow: hidden;
  border-radius: 999px;
  background: #e9ecf5;
}
.chat-progress i {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #6366f1, #a78bfa);
  transition: width 0.3s ease;
}
.chat-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 16px 6px 10px;
  scroll-behavior: smooth;
}
.chat-scroll-inner {
  max-width: 880px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.chat-date {
  margin-bottom: 2px;
  color: #b1b7c6;
  font-size: 10px;
  text-align: center;
}
.chat-message {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}
.chat-message.user {
  justify-content: flex-end;
}
.chat-message.system {
  justify-content: center;
}
.chat-avatar {
  width: 32px;
  height: 32px;
  flex: 0 0 32px;
  display: grid;
  place-items: center;
  margin-top: 2px;
  border-radius: 50%;
  background: linear-gradient(135deg, #6366f1, #a78bfa);
  color: #fff;
  font-size: 9px;
  font-weight: 800;
  box-shadow: 0 4px 10px rgba(99, 102, 241, 0.22);
}
.chat-bubble {
  max-width: min(78%, 720px);
  padding: 12px 14px;
  border-radius: 4px 16px 16px 16px;
  font-size: 13px;
  line-height: 1.75;
}
.assistant-bubble {
  border: 1px solid #e9ecf3;
  background: #fff;
  color: var(--ys-text-2);
  box-shadow: 0 3px 12px rgba(31, 45, 61, 0.035);
}
.user-bubble {
  max-width: min(70%, 620px);
  border-radius: 16px 4px 16px 16px;
  background: linear-gradient(135deg, #6366f1, #7c3aed);
  color: #fff;
  white-space: pre-wrap;
}
.chat-meta {
  margin-bottom: 5px;
  color: #9aa1b2;
  font-size: 10px;
}
.chat-text {
  white-space: pre-wrap;
}
.chat-feedback-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 9px;
  padding-top: 8px;
  border-top: 1px solid #f0f2f6;
}
.chat-score {
  color: #6366f1;
  font-size: 12px;
  font-weight: 700;
}
.chat-system {
  padding: 6px 12px;
  border-radius: 999px;
  background: #eef0f6;
  color: #7b8296;
  font-size: 10.5px;
}
.chat-composer {
  flex: 0 0 auto;
  background: var(--ys-bg);
}
.chat-composer-inner {
  max-width: 880px;
  margin: 0 auto;
  padding-top: 10px;
  border-top: 1px solid #e9ecf3;
}
.composer-box {
  padding: 10px 12px;
  border: 1px solid #dfe4ef;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 4px 16px rgba(31, 45, 61, 0.04);
}
.composer-box textarea {
  width: 100%;
  min-height: 52px;
  max-height: 130px;
  padding: 0;
  resize: none;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--ys-text);
  font-family: inherit;
  font-size: 13.5px;
  line-height: 1.65;
}
.composer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 6px;
}
.composer-tools {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.composer-timer {
  padding: 3px 8px;
  border-radius: 999px;
  background: #f2f4f9;
  color: #7b8296;
  font-size: 10.5px;
  font-variant-numeric: tabular-nums;
}
.composer-timer.overdue {
  background: #fff7ed;
  color: #b45309;
}
.composer-hint {
  color: #b1b7c6;
  font-size: 9.5px;
}
.composer-next,
.composer-finish {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 12px 14px;
  border: 1px solid #e9ecf3;
  border-radius: 12px;
  background: #fff;
}
.composer-next span {
  color: #7b8296;
  font-size: 12px;
}
.composer-finish b {
  display: block;
  font-size: 13px;
}
.composer-finish span {
  display: block;
  margin-top: 3px;
  color: #9aa1b2;
  font-size: 10.5px;
}
.composer-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 2px 0;
  color: #b1b7c6;
  font-size: 10px;
}
.early-finish {
  padding: 0;
  border: 0;
  background: transparent;
  color: #9aa1b2;
  font-size: 10.5px;
  cursor: pointer;
}
.early-finish:hover {
  color: #b91c1c;
}
.state-card {
  padding: 40px 24px;
  text-align: center;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
}
.state-card h2 {
  font-size: 20px;
}
.state-card p {
  margin: 8px 0 18px;
  color: var(--ys-muted);
  font-size: 13px;
}
.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 20px;
}
.eyebrow {
  color: var(--ys-primary);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.page-head h1 {
  margin-top: 8px;
  font-size: 30px;
  letter-spacing: -0.03em;
}
.page-head p {
  max-width: 620px;
  margin-top: 8px;
  color: var(--ys-muted);
  font-size: 13px;
  line-height: 1.7;
}
.quota-card {
  flex: 0 0 auto;
  min-width: 150px;
  padding: 14px 18px;
  border-radius: 14px;
  background: var(--ys-primary-soft);
  text-align: right;
}
.quota-card span {
  display: block;
  color: #737b8f;
  font-size: 11px;
}
.quota-card b {
  display: block;
  margin-top: 3px;
  color: var(--ys-primary);
  font-size: 24px;
}
.quota-card small {
  color: #9aa1b2;
  font-size: 11px;
}
.start-card {
  padding: 24px;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
}
.start-form {
  display: grid;
  grid-template-columns: 1.4fr 1fr 1fr;
  gap: 16px;
}
.field label {
  display: block;
  margin-bottom: 7px;
  color: var(--ys-muted);
  font-size: 12px;
}
.start-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px solid #f0f2f6;
}
.start-note {
  color: #9aa1b2;
  font-size: 11.5px;
  line-height: 1.7;
}
.report-card,
.history-card {
  margin-top: 18px;
  padding: 22px 24px;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
}
.report-filters {
  display: flex;
  gap: 9px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.report-list {
  display: grid;
  gap: 8px;
  min-height: 60px;
}
.report-row {
  display: flex;
  align-items: center;
  gap: 16px;
  width: 100%;
  padding: 13px 14px;
  border: 1px solid #eef1f7;
  border-radius: 11px;
  background: #fbfcfe;
  text-align: left;
  cursor: pointer;
}
.report-row:hover {
  border-color: #c7d2fe;
  background: #fff;
}
.report-row-main {
  flex: 1;
  min-width: 0;
}
.report-row-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.report-row-title b {
  color: var(--ys-text);
  font-size: 13px;
}
.report-row-title span {
  margin-left: auto;
  color: #b1b7c6;
  font-size: 10px;
}
.report-row-meta {
  display: flex;
  gap: 12px;
  margin-top: 5px;
  color: #9aa1b2;
  font-size: 10.5px;
}
.report-row-score {
  flex: 0 0 auto;
  color: #9aa1b2;
  font-size: 10px;
}
.report-row-score b {
  color: var(--ys-primary);
  font-size: 24px;
}
.report-row-arrow {
  color: #b1b7c6;
  font-size: 13px;
}
.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}
.section-head h2 {
  font-size: 17px;
}
.section-head p {
  margin-top: 4px;
  color: var(--ys-muted);
  font-size: 12px;
}
.muted {
  color: #9aa1b2;
  font-size: 11.5px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.empty-panel {
  padding: 44px 24px;
  text-align: center;
  border: 1px dashed #dfe4ee;
  border-radius: 16px;
  background: #fff;
}
.empty-icon {
  width: 56px;
  height: 56px;
  display: grid;
  place-items: center;
  margin: 0 auto 12px;
  border-radius: 16px;
  background: var(--ys-primary-soft);
  font-size: 24px;
}
.empty-panel h2 {
  font-size: 18px;
}
.empty-panel p {
  margin-top: 8px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.session-top {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
}
.back-btn {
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
.session-title {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 15px;
}
.session-count {
  margin-left: auto;
  color: var(--ys-muted);
  font-size: 12px;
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
.timer {
  margin-left: auto;
  padding: 3px 9px;
  border-radius: 999px;
  background: #f2f4f9;
  color: #6b7280;
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
}
.timer.overdue {
  background: #fff4ed;
  color: #c2410c;
}
.question-stem {
  margin-top: 16px;
  color: var(--ys-text);
  font-size: 19px;
  line-height: 1.75;
  white-space: pre-wrap;
}
.answer-input {
  width: 100%;
  min-height: 180px;
  margin-top: 22px;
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
.answer-input:focus {
  border-color: #a5b4fc;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.1);
}
.answer-hint {
  margin-top: 7px;
  color: #9aa1b2;
  font-size: 11.5px;
}
.submit-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 22px;
}
.feedback {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px solid #f0f2f6;
}
.feedback-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  color: var(--ys-muted);
  font-size: 12px;
}
.feedback-head b {
  color: var(--ys-primary);
  font-size: 20px;
}
.feedback-comment {
  margin: 10px 0 18px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f8f9fc;
  color: var(--ys-text-2);
  font-size: 12.5px;
  line-height: 1.7;
}
.finish-card {
  max-width: 680px;
  margin: 20px auto;
  padding: 40px 30px;
  text-align: center;
  border: 1px solid #e9ecf3;
  border-radius: 20px;
  background: #fff;
}
.finish-icon {
  font-size: 42px;
}
.finish-card h2 {
  margin-top: 10px;
  font-size: 23px;
}
.finish-card p {
  margin-top: 8px;
  color: var(--ys-muted);
  font-size: 13px;
}
.finish-actions {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-top: 22px;
}
.session-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  margin-top: 18px;
}
.report-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 18px;
}
.report-head h1 {
  margin-top: 8px;
  font-size: 26px;
}
.report-head p {
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.total-score {
  min-width: 110px;
  padding: 12px 18px;
  border-radius: 14px;
  background: var(--ys-primary-soft);
  text-align: center;
}
.total-score b {
  display: block;
  color: var(--ys-primary);
  font-size: 30px;
}
.total-score span {
  color: #737b8f;
  font-size: 11px;
}
.comparison-card,
.dimension-card,
.insight-card,
.review-card {
  margin-top: 16px;
  padding: 22px 24px;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
}
.comparison-summary {
  display: flex;
  gap: 30px;
  padding: 4px 0 14px;
}
.comparison-summary span {
  display: block;
  color: #9aa1b2;
  font-size: 10.5px;
}
.comparison-summary b {
  display: block;
  margin-top: 4px;
  color: var(--ys-text);
  font-size: 22px;
}
.comparison-summary b.up,
.delta-item em.up {
  color: #059669;
}
.comparison-summary b.down,
.delta-item em.down {
  color: #dc2626;
}
.delta-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  padding-top: 14px;
  border-top: 1px solid #f0f2f6;
}
.delta-item {
  display: flex;
  align-items: baseline;
  gap: 7px;
  padding: 9px 11px;
  border-radius: 9px;
  background: #f8f9fc;
  color: #7b8296;
  font-size: 11px;
}
.delta-item b {
  margin-left: auto;
  color: var(--ys-text-2);
  font-size: 13px;
}
.delta-item em {
  color: #9aa1b2;
  font-size: 10px;
  font-style: normal;
}
.dimension-body {
  display: grid;
  grid-template-columns: minmax(260px, 340px) minmax(0, 1fr);
  align-items: center;
  gap: 18px;
}
.radar-wrap {
  width: 100%;
  max-width: 340px;
}
.radar {
  display: block;
  width: 100%;
  height: auto;
}
.radar-label {
  fill: #7b8296;
  font-size: 11px;
  font-weight: 600;
}
.dimension-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.dimension-item {
  padding: 14px;
  border-radius: 11px;
  background: #f8f9fc;
}
.dimension-item.unassessed {
  opacity: 0.62;
}
.dimension-name {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--ys-text-2);
  font-size: 12.5px;
}
.dimension-name i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}
.dimension-item b {
  display: block;
  margin-top: 8px;
  color: var(--ys-text);
  font-size: 24px;
}
.dimension-item span {
  color: #9aa1b2;
  font-size: 11px;
}
.insight-card {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}
.insight-card h3 {
  font-size: 14px;
}
.insight-card p {
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.7;
}
.review-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 0;
  border-bottom: 1px dashed #f0f2f6;
}
.review-row:last-child {
  border-bottom: 0;
}
.review-order {
  width: 26px;
  flex: 0 0 26px;
  color: #9aa1b2;
  font-size: 11px;
  font-weight: 700;
}
.review-main {
  flex: 1;
  min-width: 0;
}
.review-title {
  color: var(--ys-text);
  font-size: 13px;
  line-height: 1.6;
}
.review-answer {
  margin-top: 5px;
  color: #6b7280;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
}
.review-comment {
  margin-top: 5px;
  color: #9aa1b2;
  font-size: 11.5px;
  line-height: 1.6;
}
.review-score {
  flex: 0 0 auto;
  color: #9aa1b2;
  font-size: 11px;
}
.review-score b {
  color: var(--ys-primary);
  font-size: 17px;
}
.report-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}
@media (max-width: 900px) {
  .interview-site-inner {
    min-height: auto;
    flex-wrap: wrap;
    gap: 8px 14px;
    padding: 11px 0;
  }
  .interview-bar-context {
    order: 3;
    width: 100%;
  }
  .interview-page.session-mode {
    height: calc(100vh - 112px);
  }
  .chat-bubble {
    max-width: 85%;
  }
  .start-form {
    grid-template-columns: 1fr;
  }
  .dimension-body {
    grid-template-columns: 1fr;
  }
  .delta-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .radar-wrap {
    justify-self: center;
  }
  .dimension-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .insight-card {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 560px) {
  .interview-page.session-mode {
    height: calc(100vh - 138px);
  }
  .chat-bubble {
    max-width: 88%;
  }
  .chat-avatar {
    width: 28px;
    height: 28px;
    flex-basis: 28px;
  }
  .composer-hint {
    display: none;
  }
  .page-head,
  .report-head,
  .start-actions,
  .session-footer {
    align-items: flex-start;
    flex-direction: column;
  }
  .dimension-grid {
    grid-template-columns: 1fr;
  }
  .question-card {
    padding: 22px 18px;
  }
  .question-stem {
    font-size: 17px;
  }
}
</style>
