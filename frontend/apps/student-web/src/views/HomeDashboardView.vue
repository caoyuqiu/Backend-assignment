<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { getStudentHome, type StudentHome } from '@/api';

const home = ref<StudentHome | null>(null);
const loading = ref(false);
const error = ref<string | null>(null);

const trendMax = computed(() =>
  Math.max(1, ...(home.value?.practice_trend_7d.map((item) => item.answered_count) ?? [0])),
);
const dateLabel = (date: string) => date.slice(5);

async function load() {
  loading.value = true;
  error.value = null;
  try {
    home.value = await getStudentHome();
  } catch (e) {
    error.value = e instanceof Error ? e.message : '首页数据加载失败';
    ElMessage.error(error.value);
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  void load();
});
</script>

<template>
  <div class="container home-dash">
    <div v-if="loading" class="state-card">
      <el-skeleton :rows="8" animated />
    </div>

    <div v-else-if="error" class="state-card">
      <h2>首页加载失败</h2>
      <p>{{ error }}</p>
      <el-button type="primary" @click="load">重新加载</el-button>
    </div>

    <template v-else-if="home">
      <header class="dash-head">
        <div>
          <span class="eyebrow">学习概览</span>
          <h1>你好，{{ home.student.nickname }}</h1>
          <p>把今天的学习、练习和面试安排起来。</p>
        </div>
        <div class="head-actions">
          <router-link to="/question-bank">
            <el-button type="primary">继续刷题</el-button>
          </router-link>
          <router-link to="/interview">
            <el-button>开始面试</el-button>
          </router-link>
        </div>
      </header>

      <section class="stats-grid">
        <div class="stat-card">
          <span>学习天数</span>
          <b>{{ home.stats.learning_days }}</b>
          <em>刷题 / 面试 / 已学</em>
        </div>
        <div class="stat-card">
          <span>已学课程</span>
          <b>{{ home.stats.learned_course_count }}</b>
          <em>门课程</em>
        </div>
        <div class="stat-card">
          <span>累计作答</span>
          <b>{{ home.stats.answered_count }}</b>
          <em>道题</em>
        </div>
        <div class="stat-card">
          <span>完成面试</span>
          <b>{{ home.stats.interview_count }}</b>
          <em>场</em>
        </div>
        <div class="stat-card warn">
          <span>待复习错题</span>
          <b>{{ home.stats.pending_wrong_count }}</b>
          <em>道</em>
        </div>
        <div class="stat-card warn">
          <span>未读消息</span>
          <b>{{ home.stats.unread_message_count }}</b>
          <em>条</em>
        </div>
      </section>

      <div class="main-grid">
        <section class="panel recent-panel">
          <div class="panel-head">
            <div>
              <h2>继续练习</h2>
              <p>最近一次已交卷练习</p>
            </div>
            <router-link to="/practice-history" class="text-link">练习记录 →</router-link>
          </div>
          <template v-if="home.recent_practice">
            <div class="recent-main">
              <div>
                <span class="recent-subject">{{ home.recent_practice.subject_name || '综合练习' }}</span>
                <h3>{{ home.recent_practice.stage_name || '阶段练习' }}</h3>
              </div>
              <div class="recent-score">
                <b>{{ Number(home.recent_practice.score).toFixed(1) }}</b>
                <span>/ {{ Number(home.recent_practice.max_score).toFixed(1) }} 分</span>
              </div>
            </div>
            <div class="recent-meta">
              {{ home.recent_practice.completed_at
                ? new Date(home.recent_practice.completed_at).toLocaleString('zh-CN', { hour12: false })
                : '-' }}
            </div>
            <router-link to="/practice-history">
              <el-button type="primary" plain>查看本次结果</el-button>
            </router-link>
          </template>
          <div v-else class="empty-copy">
            <div class="empty-icon">📝</div>
            <h3>还没有练习记录</h3>
            <p>从题库选择学科和阶段，完成一次练习后会在这里显示结果。</p>
            <router-link to="/question-bank">
              <el-button type="primary">去题库练习</el-button>
            </router-link>
          </div>
        </section>

        <section class="panel interview-panel">
          <div class="panel-head">
            <div>
              <h2>AI 面试</h2>
              <p>今日面试额度</p>
            </div>
            <router-link to="/interview" class="text-link">进入面试 →</router-link>
          </div>
          <div class="quota-ring">
            <b>{{ home.interview_entry.remaining }}</b>
            <span>/ {{ home.interview_entry.daily_limit }} 次</span>
          </div>
          <div class="quota-note">
            今日已使用 {{ home.interview_entry.used }} 次，结束面试后生成六维能力报告。
          </div>
          <router-link to="/interview">
            <el-button type="primary" plain>开始一场面试</el-button>
          </router-link>
        </section>
      </div>

      <div class="lower-grid">
        <section class="panel trend-panel">
          <div class="panel-head">
            <div>
              <h2>近 7 天练习</h2>
              <p>按作答次数统计</p>
            </div>
            <span class="panel-total">
              共 {{ home.practice_trend_7d.reduce((sum, item) => sum + item.answered_count, 0) }} 次
            </span>
          </div>
          <div class="trend-chart">
            <div v-for="item in home.practice_trend_7d" :key="item.date" class="trend-column">
              <div class="trend-bar-wrap">
                <div
                  class="trend-bar"
                  :style="{ height: `${Math.max(4, (item.answered_count * 100) / trendMax)}%` }"
                  :title="`${item.answered_count} 次作答，答对 ${item.correct_count} 次`"
                />
              </div>
              <span>{{ dateLabel(item.date) }}</span>
              <b>{{ item.answered_count }}</b>
            </div>
          </div>
        </section>

        <section class="panel todo-panel">
          <div class="panel-head">
            <div>
              <h2>待办</h2>
              <p>需要你关注的事项</p>
            </div>
          </div>
          <div v-if="home.todos.length" class="todo-list">
            <router-link
              v-for="todo in home.todos"
              :key="todo.type"
              :to="todo.target"
              class="todo-item"
            >
              <span class="todo-icon">{{ todo.type === 'pending_wrong' ? '📕' : '🔔' }}</span>
              <span class="todo-name">
                {{ todo.type === 'pending_wrong' ? '待复习错题' : '未读消息' }}
              </span>
              <b>{{ todo.count }}</b>
              <span class="todo-arrow">→</span>
            </router-link>
          </div>
          <div v-else class="empty-todo">暂无待办，保持节奏。</div>
        </section>
      </div>

      <section class="panel hot-panel">
        <div class="panel-head">
          <div>
            <h2>热门阶段</h2>
            <p>近 30 天练习人数较多的阶段</p>
          </div>
          <router-link to="/question-bank" class="text-link">全部题库 →</router-link>
        </div>
        <div v-if="home.hot_stages.length" class="hot-grid">
          <router-link
            v-for="stage in home.hot_stages"
            :key="stage.stage_id"
            to="/question-bank"
            class="hot-card"
          >
            <span class="hot-subject">{{ stage.subject_name || '综合' }}</span>
            <h3>{{ stage.stage_name }}</h3>
            <div class="hot-meta">
              <span>{{ stage.published_question_count }} 道已上架</span>
              <span>你已练 {{ stage.practiced_question_count }} 题</span>
            </div>
            <div class="hot-track">
              <div
                class="hot-fill"
                :style="{
                  width: `${stage.published_question_count
                    ? Math.min(100, (stage.practiced_question_count * 100) / stage.published_question_count)
                    : 0}%`,
                }"
              />
            </div>
          </router-link>
        </div>
        <el-empty v-else description="近 30 天暂无热门阶段数据" :image-size="70" />
      </section>
    </template>
  </div>
</template>

<style scoped>
.home-dash {
  padding: 32px 0 12px;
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
.dash-head {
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
.dash-head h1 {
  margin-top: 8px;
  font-size: 30px;
  letter-spacing: -0.03em;
}
.dash-head p {
  margin-top: 7px;
  color: var(--ys-muted);
  font-size: 13px;
}
.head-actions {
  display: flex;
  gap: 9px;
  flex: 0 0 auto;
}
.stats-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 16px;
}
.stat-card {
  padding: 14px 15px;
  border: 1px solid #e9ecf3;
  border-radius: 13px;
  background: #fff;
}
.stat-card span {
  color: #7b8296;
  font-size: 11px;
}
.stat-card b {
  display: block;
  margin-top: 5px;
  color: var(--ys-text);
  font-size: 24px;
  line-height: 1;
}
.stat-card em {
  display: block;
  margin-top: 4px;
  color: #b1b7c6;
  font-size: 10px;
  font-style: normal;
}
.stat-card.warn b {
  color: #d97706;
}
.main-grid,
.lower-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.7fr) minmax(250px, 1fr);
  gap: 14px;
  margin-bottom: 14px;
}
.lower-grid {
  grid-template-columns: minmax(0, 1.7fr) minmax(250px, 1fr);
}
.panel {
  padding: 20px 22px;
  border: 1px solid #e9ecf3;
  border-radius: 17px;
  background: #fff;
}
.panel-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 15px;
}
.panel-head h2 {
  font-size: 16px;
}
.panel-head p {
  margin-top: 3px;
  color: #9aa1b2;
  font-size: 11px;
}
.text-link {
  color: var(--ys-primary);
  font-size: 11.5px;
  text-decoration: none;
}
.panel-total {
  color: #9aa1b2;
  font-size: 11px;
}
.recent-main {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}
.recent-subject {
  color: #9aa1b2;
  font-size: 10.5px;
}
.recent-main h3 {
  margin-top: 5px;
  font-size: 18px;
}
.recent-score b {
  color: var(--ys-primary);
  font-size: 28px;
}
.recent-score span {
  color: #9aa1b2;
  font-size: 11px;
}
.recent-meta {
  margin: 10px 0 14px;
  color: #9aa1b2;
  font-size: 10.5px;
}
.empty-copy {
  padding: 8px 0 2px;
}
.empty-copy .empty-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: var(--ys-primary-soft);
  font-size: 19px;
}
.empty-copy h3 {
  margin-top: 10px;
  font-size: 15px;
}
.empty-copy p {
  max-width: 400px;
  margin: 6px 0 13px;
  color: var(--ys-muted);
  font-size: 11.5px;
  line-height: 1.7;
}
.quota-ring {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 4px;
  margin: 6px 0 8px;
}
.quota-ring b {
  color: var(--ys-primary);
  font-size: 42px;
  line-height: 1;
}
.quota-ring span {
  color: #9aa1b2;
  font-size: 11px;
}
.quota-note {
  margin-bottom: 14px;
  color: var(--ys-muted);
  font-size: 11px;
  line-height: 1.6;
  text-align: center;
}
.interview-panel {
  text-align: center;
}
.interview-panel .panel-head {
  text-align: left;
}
.trend-chart {
  height: 150px;
  display: flex;
  align-items: flex-end;
  gap: 9px;
  padding-top: 8px;
}
.trend-column {
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
  gap: 5px;
}
.trend-bar-wrap {
  width: 100%;
  height: 100px;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}
.trend-bar {
  width: min(26px, 70%);
  min-height: 4px;
  border-radius: 5px 5px 2px 2px;
  background: linear-gradient(180deg, #818cf8, #6366f1);
  transition: height 0.3s ease;
}
.trend-column span {
  color: #9aa1b2;
  font-size: 9.5px;
}
.trend-column b {
  color: #7b8296;
  font-size: 10px;
}
.todo-list {
  display: grid;
  gap: 8px;
}
.todo-item {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 11px 12px;
  border: 1px solid #eef1f7;
  border-radius: 10px;
  background: #fbfcfe;
  color: var(--ys-text-2);
  text-decoration: none;
  font-size: 12px;
}
.todo-item:hover {
  border-color: #c7d2fe;
}
.todo-icon {
  font-size: 14px;
}
.todo-item b {
  margin-left: auto;
  color: #d97706;
  font-size: 15px;
}
.todo-arrow {
  color: #b1b7c6;
}
.empty-todo {
  padding: 22px 0;
  color: #9aa1b2;
  font-size: 12px;
  text-align: center;
}
.hot-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 11px;
}
.hot-card {
  padding: 14px;
  border: 1px solid #eef1f7;
  border-radius: 12px;
  background: #fbfcfe;
  text-decoration: none;
}
.hot-card:hover {
  border-color: #c7d2fe;
}
.hot-subject {
  color: var(--ys-primary);
  font-size: 10px;
  font-weight: 600;
}
.hot-card h3 {
  margin-top: 5px;
  color: var(--ys-text);
  font-size: 13px;
}
.hot-meta {
  display: flex;
  gap: 9px;
  flex-wrap: wrap;
  margin-top: 7px;
  color: #9aa1b2;
  font-size: 10px;
}
.hot-track {
  height: 4px;
  margin-top: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: #edf0f6;
}
.hot-fill {
  height: 100%;
  border-radius: inherit;
  background: #6366f1;
}
@media (max-width: 1100px) {
  .stats-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .hot-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 800px) {
  .main-grid,
  .lower-grid {
    grid-template-columns: 1fr;
  }
  .dash-head {
    align-items: flex-start;
    flex-direction: column;
  }
}
@media (max-width: 560px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .hot-grid {
    grid-template-columns: 1fr;
  }
  .panel {
    padding: 17px;
  }
  .dash-head h1 {
    font-size: 25px;
  }
}
</style>
