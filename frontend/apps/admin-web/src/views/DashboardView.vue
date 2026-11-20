<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { ElMessage } from 'element-plus';
import PageContainer from '@/components/PageContainer.vue';
import {
  getDashboardOverview,
  type DashboardOverview,
  type DashboardTrendPoint,
} from '@/api';

const loading = ref(false);
const error = ref<string | null>(null);
const overview = ref<DashboardOverview | null>(null);
const range = ref<[string, string] | null>(defaultRange());

function defaultRange(): [string, string] {
  const end = new Date();
  const start = new Date();
  start.setDate(start.getDate() - 6);
  const format = (date: Date) => {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  };
  return [format(start), format(end)];
}

function formatRate(value: number | null) {
  return value == null ? '—' : `${Number(value).toFixed(1)}%`;
}

function formatScore(value: number | null) {
  return value == null ? '—' : Number(value).toFixed(1);
}

function formatDateTime(value: string | null) {
  if (!value) return '-';
  return new Date(value).toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-');
}

function seriesMax(series: DashboardTrendPoint[] | undefined) {
  return Math.max(1, ...(series ?? []).map((item) => item.value));
}

function barHeight(item: DashboardTrendPoint, series: DashboardTrendPoint[] | undefined) {
  return `${Math.max(3, (item.value * 100) / seriesMax(series))}%`;
}

function shortDate(date: string) {
  return date.slice(5).replace('-', '/');
}

async function load() {
  loading.value = true;
  error.value = null;
  try {
    overview.value = await getDashboardOverview({
      date_from: range.value?.[0],
      date_to: range.value?.[1],
    });
  } catch (e) {
    error.value = e instanceof Error ? e.message : '看板数据加载失败';
    ElMessage.error(error.value);
  } finally {
    loading.value = false;
  }
}

const topKpis = computed(() => {
  const data = overview.value;
  if (!data) return [];
  return [
    {
      label: '新增注册',
      value: data.user_metrics.registration_count,
      hint: `${data.period.date_from} 至 ${data.period.date_to}`,
      tone: 'indigo',
    },
    {
      label: '日活学员',
      value: data.user_metrics.dau,
      hint: '当日登录或有学习行为去重',
      tone: 'cyan',
    },
    {
      label: '次日留存',
      value: formatRate(data.user_metrics.next_day_retention_rate),
      hint: '注册当天为基准',
      tone: 'violet',
    },
    {
      label: '页面访问',
      value: data.learning_metrics.page_views,
      hint: '学员端 PV',
      tone: 'amber',
    },
  ];
});

onMounted(load);
</script>

<template>
  <PageContainer title="数据看板" description="平台用户、学习、刷题、面试四类运营指标总览">
    <template #actions>
      <el-date-picker
        v-model="range"
        type="daterange"
        value-format="YYYY-MM-DD"
        range-separator="至"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        :clearable="false"
        style="width: 260px"
        @change="load"
      />
      <el-button :loading="loading" @click="load">刷新</el-button>
    </template>

    <div v-if="loading" class="dashboard-loading">
      <el-skeleton :rows="10" animated />
    </div>

    <div v-else-if="error" class="load-error">
      <span>{{ error }}</span>
      <el-button size="small" @click="load">重新加载</el-button>
    </div>

    <template v-else-if="overview">
      <div class="kpi-grid">
        <div v-for="kpi in topKpis" :key="kpi.label" class="kpi-card" :class="kpi.tone">
          <span>{{ kpi.label }}</span>
          <b>{{ kpi.value }}</b>
          <em>{{ kpi.hint }}</em>
        </div>
      </div>

      <div class="summary-grid">
        <section class="panel">
          <div class="panel-head">
            <h2>学习概览</h2>
            <span>周期内</span>
          </div>
          <div class="mini-stats">
            <div><b>{{ overview.learning_metrics.learned_mark_count }}</b><span>已学标记</span></div>
            <div><b>{{ overview.learning_metrics.distinct_learned_course_count }}</b><span>去重课程</span></div>
            <div><b>{{ overview.pending_review.total }}</b><span>待审核总量</span></div>
          </div>
        </section>
        <section class="panel">
          <div class="panel-head">
            <h2>刷题概览</h2>
            <span>周期内</span>
          </div>
          <div class="mini-stats">
            <div><b>{{ overview.practice_metrics.answered_count }}</b><span>已作答题数</span></div>
            <div><b>{{ formatRate(overview.practice_metrics.correct_rate) }}</b><span>正确率</span></div>
            <div><b>{{ overview.practice_metrics.wrong_distribution.by_subject.length }}</b><span>涉及学科</span></div>
          </div>
        </section>
        <section class="panel">
          <div class="panel-head">
            <h2>面试概览</h2>
            <span>周期内</span>
          </div>
          <div class="mini-stats">
            <div><b>{{ overview.interview_metrics.completed_session_count }}</b><span>完成场次</span></div>
            <div><b>{{ formatScore(overview.interview_metrics.average_score) }}</b><span>平均分</span></div>
            <div><b>{{ overview.user_metrics.seven_day_retention_rate == null ? '—' : `${overview.user_metrics.seven_day_retention_rate}%` }}</b><span>7 日留存</span></div>
          </div>
        </section>
      </div>

      <div class="charts-grid">
        <section class="panel trend-panel">
          <div class="panel-head">
            <h2>趋势</h2>
            <span>按自然日</span>
          </div>
          <div class="trend-blocks">
            <div class="trend-block">
              <div class="trend-label"><span>页面访问</span><b>{{ overview.trends.visits_7d.reduce((s, i) => s + i.value, 0) }}</b></div>
              <div class="mini-chart">
                <div v-for="item in overview.trends.visits_7d" :key="item.date" class="mini-bar-wrap">
                  <div class="mini-bar visits" :style="{ height: barHeight(item, overview.trends.visits_7d) }" :title="`${item.date}: ${item.value}`" />
                </div>
              </div>
              <div class="axis-row">
                <span v-for="item in overview.trends.visits_7d" :key="item.date">{{ shortDate(item.date) }}</span>
              </div>
            </div>
            <div class="trend-block">
              <div class="trend-label"><span>新增注册</span><b>{{ overview.trends.registrations_7d.reduce((s, i) => s + i.value, 0) }}</b></div>
              <div class="mini-chart">
                <div v-for="item in overview.trends.registrations_7d" :key="item.date" class="mini-bar-wrap">
                  <div class="mini-bar register" :style="{ height: barHeight(item, overview.trends.registrations_7d) }" :title="`${item.date}: ${item.value}`" />
                </div>
              </div>
              <div class="axis-row">
                <span v-for="item in overview.trends.registrations_7d" :key="item.date">{{ shortDate(item.date) }}</span>
              </div>
            </div>
            <div class="trend-block">
              <div class="trend-label"><span>刷题作答</span><b>{{ overview.trends.practice_7d.reduce((s, i) => s + i.value, 0) }}</b></div>
              <div class="mini-chart">
                <div v-for="item in overview.trends.practice_7d" :key="item.date" class="mini-bar-wrap">
                  <div class="mini-bar practice" :style="{ height: barHeight(item, overview.trends.practice_7d) }" :title="`${item.date}: ${item.value}`" />
                </div>
              </div>
              <div class="axis-row">
                <span v-for="item in overview.trends.practice_7d" :key="item.date">{{ shortDate(item.date) }}</span>
              </div>
            </div>
            <div class="trend-block">
              <div class="trend-label"><span>完成面试</span><b>{{ overview.trends.interviews_7d.reduce((s, i) => s + i.value, 0) }}</b></div>
              <div class="mini-chart">
                <div v-for="item in overview.trends.interviews_7d" :key="item.date" class="mini-bar-wrap">
                  <div class="mini-bar interview" :style="{ height: barHeight(item, overview.trends.interviews_7d) }" :title="`${item.date}: ${item.value}`" />
                </div>
              </div>
              <div class="axis-row">
                <span v-for="item in overview.trends.interviews_7d" :key="item.date">{{ shortDate(item.date) }}</span>
              </div>
            </div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <h2>待审核</h2>
            <span>实时</span>
          </div>
          <div class="pending-list">
            <div><span>刷题题目</span><b>{{ overview.pending_review.question_count }}</b></div>
            <div><span>面试题目</span><b>{{ overview.pending_review.interview_question_count }}</b></div>
            <div><span>简答申诉</span><b>{{ overview.pending_review.appeal_count }}</b></div>
          </div>
          <router-link to="/content/questions" class="panel-link">去处理题目 →</router-link>
        </section>
      </div>

      <div class="distribution-grid">
        <section class="panel">
          <div class="panel-head">
            <h2>错题分布</h2>
            <span>按学科 / 维度</span>
          </div>
          <div class="dist-columns">
            <div>
              <h3>按学科</h3>
              <div v-if="overview.practice_metrics.wrong_distribution.by_subject.length" class="bar-list">
                <div v-for="item in overview.practice_metrics.wrong_distribution.by_subject" :key="item.subject_id" class="bar-row">
                  <span>{{ item.subject_name }}</span>
                  <div class="bar-track"><i :style="{ width: `${Math.min(100, (item.wrong_count * 100) / Math.max(1, overview.practice_metrics.wrong_distribution.by_subject[0].wrong_count))}%` }" /></div>
                  <b>{{ item.wrong_count }}</b>
                </div>
              </div>
              <el-empty v-else description="暂无错题数据" :image-size="54" />
            </div>
            <div>
              <h3>按能力维度</h3>
              <div v-if="overview.practice_metrics.wrong_distribution.by_dimension.length" class="bar-list">
                <div v-for="item in overview.practice_metrics.wrong_distribution.by_dimension" :key="item.dimension_id" class="bar-row">
                  <span>{{ item.dimension_name }}</span>
                  <div class="bar-track"><i class="violet" :style="{ width: `${Math.min(100, (item.wrong_count * 100) / Math.max(1, overview.practice_metrics.wrong_distribution.by_dimension[0].wrong_count))}%` }" /></div>
                  <b>{{ item.wrong_count }}</b>
                </div>
              </div>
              <el-empty v-else description="暂无错题数据" :image-size="54" />
            </div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <h2>活跃学科分布</h2>
            <span>近 30 天</span>
          </div>
          <div v-if="overview.student_distribution.items.length" class="distribution-list">
            <div v-for="item in overview.student_distribution.items" :key="item.subject_id" class="distribution-item">
              <div class="distribution-head">
                <span>{{ item.subject_name }}</span>
                <b>{{ item.student_count }} 人 · {{ formatRate(item.percent) }}</b>
              </div>
              <div class="distribution-track">
                <i :style="{ width: `${Math.min(100, item.percent ?? 0)}%` }" />
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无活跃学科数据" :image-size="54" />
        </section>
      </div>

      <div class="lower-grid">
        <section class="panel">
          <div class="panel-head">
            <h2>面试维度均分</h2>
            <span>周期内已完成面试</span>
          </div>
          <div v-if="overview.interview_metrics.dimension_averages.length" class="dimension-list">
            <div v-for="item in overview.interview_metrics.dimension_averages" :key="item.dimension_id" class="dimension-row">
              <span>{{ item.dimension_name }}</span>
              <div class="dimension-track">
                <i :style="{ width: `${Math.min(100, item.average_score ?? 0)}%` }" />
              </div>
              <b>{{ formatScore(item.average_score) }}</b>
              <em>{{ item.assessed_count }} 份报告</em>
            </div>
          </div>
          <el-empty v-else description="暂无面试维度数据" :image-size="54" />
        </section>

        <section class="panel">
          <div class="panel-head">
            <h2>最新操作</h2>
            <router-link to="/audit/operation-logs" class="panel-link">全部日志 →</router-link>
          </div>
          <div v-if="overview.recent_operations.length" class="operation-list">
            <div v-for="item in overview.recent_operations" :key="item.id" class="operation-row">
              <div class="operation-avatar">{{ (item.admin_display_name || item.admin_username || 'A').slice(0, 1) }}</div>
              <div class="operation-main">
                <div>
                  <b>{{ item.admin_display_name || item.admin_username || '未知账号' }}</b>
                  <span>{{ item.action_type }}</span>
                </div>
                <em>{{ item.object_type || '-' }} · {{ formatDateTime(item.created_at) }}</em>
              </div>
              <el-tag size="small" :type="item.result === 'success' ? 'success' : 'danger'" effect="plain">
                {{ item.result === 'success' ? '成功' : item.result }}
              </el-tag>
            </div>
          </div>
          <el-empty v-else description="暂无操作日志" :image-size="54" />
        </section>
      </div>
    </template>
  </PageContainer>
</template>

<style scoped>
.dashboard-loading {
  padding: 20px;
  border: 1px solid #e9ecf3;
  border-radius: 14px;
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
  color: #b42318;
  font-size: 13px;
}
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 14px;
}
.kpi-card {
  position: relative;
  overflow: hidden;
  padding: 18px 20px;
  border: 1px solid #e9ecf3;
  border-radius: 15px;
  background: #fff;
}
.kpi-card::after {
  content: '';
  position: absolute;
  right: -22px;
  top: -32px;
  width: 92px;
  height: 92px;
  border-radius: 50%;
  background: rgba(99, 102, 241, 0.08);
}
.kpi-card.cyan::after { background: rgba(8, 145, 178, 0.1); }
.kpi-card.violet::after { background: rgba(139, 92, 246, 0.1); }
.kpi-card.amber::after { background: rgba(217, 119, 6, 0.1); }
.kpi-card > span {
  color: #7b8296;
  font-size: 11.5px;
}
.kpi-card > b {
  display: block;
  margin-top: 8px;
  color: var(--ys-text);
  font-size: 30px;
  line-height: 1;
}
.kpi-card > em {
  display: block;
  margin-top: 6px;
  color: #b1b7c6;
  font-size: 10.5px;
  font-style: normal;
}
.summary-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 14px;
}
.panel {
  padding: 18px 20px;
  border: 1px solid #e9ecf3;
  border-radius: 15px;
  background: #fff;
}
.panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}
.panel-head h2 {
  font-size: 15px;
}
.panel-head > span {
  color: #9aa1b2;
  font-size: 10.5px;
}
.panel-link {
  color: var(--ys-primary);
  font-size: 11px;
  text-decoration: none;
}
.mini-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}
.mini-stats > div {
  padding: 11px 12px;
  border-radius: 10px;
  background: #f8f9fc;
}
.mini-stats b {
  display: block;
  color: var(--ys-text);
  font-size: 21px;
  line-height: 1;
}
.mini-stats span {
  display: block;
  margin-top: 5px;
  color: #9aa1b2;
  font-size: 10px;
}
.charts-grid {
  display: grid;
  grid-template-columns: minmax(0, 2.2fr) minmax(220px, 0.8fr);
  gap: 14px;
  margin-bottom: 14px;
}
.trend-blocks {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px 22px;
}
.trend-block {
  min-width: 0;
}
.trend-label {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  color: #7b8296;
  font-size: 10.5px;
}
.trend-label b {
  color: var(--ys-text-2);
  font-size: 13px;
}
.mini-chart {
  height: 76px;
  display: flex;
  align-items: flex-end;
  gap: 5px;
  margin-top: 8px;
  padding-top: 4px;
}
.mini-bar-wrap {
  flex: 1;
  height: 100%;
  display: flex;
  align-items: flex-end;
}
.mini-bar {
  width: 100%;
  min-height: 3px;
  border-radius: 4px 4px 1px 1px;
  background: linear-gradient(180deg, #818cf8, #6366f1);
}
.mini-bar.register { background: linear-gradient(180deg, #22d3ee, #0891b2); }
.mini-bar.practice { background: linear-gradient(180deg, #a78bfa, #7c3aed); }
.mini-bar.interview { background: linear-gradient(180deg, #fbbf24, #d97706); }
.axis-row {
  display: flex;
  gap: 5px;
  margin-top: 5px;
}
.axis-row span {
  flex: 1;
  color: #b1b7c6;
  font-size: 8.5px;
  text-align: center;
}
.pending-list {
  display: grid;
  gap: 8px;
}
.pending-list > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 11px 12px;
  border-radius: 9px;
  background: #f8f9fc;
  color: #7b8296;
  font-size: 11.5px;
}
.pending-list b {
  color: #d97706;
  font-size: 18px;
}
.distribution-grid,
.lower-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 14px;
}
.dist-columns {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}
.dist-columns h3 {
  margin-bottom: 10px;
  color: #7b8296;
  font-size: 11px;
  font-weight: 600;
}
.bar-list {
  display: grid;
  gap: 9px;
}
.bar-row {
  display: grid;
  grid-template-columns: 86px minmax(0, 1fr) 42px;
  align-items: center;
  gap: 8px;
  color: #7b8296;
  font-size: 10.5px;
}
.bar-row > span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.bar-row b {
  color: var(--ys-text-2);
  font-size: 11px;
  text-align: right;
}
.bar-track {
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: #f0f2f8;
}
.bar-track i {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: #0891b2;
}
.bar-track i.violet {
  background: #8b5cf6;
}
.distribution-list {
  display: grid;
  gap: 12px;
}
.distribution-head {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  color: #7b8296;
  font-size: 10.5px;
}
.distribution-head b {
  color: var(--ys-text-2);
  font-weight: 600;
}
.distribution-track {
  height: 6px;
  margin-top: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: #f0f2f8;
}
.distribution-track i {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #6366f1, #a78bfa);
}
.dimension-list {
  display: grid;
  gap: 11px;
}
.dimension-row {
  display: grid;
  grid-template-columns: 80px minmax(0, 1fr) 46px 65px;
  align-items: center;
  gap: 8px;
  color: #7b8296;
  font-size: 10.5px;
}
.dimension-row b {
  color: var(--ys-primary);
  font-size: 11px;
  text-align: right;
}
.dimension-row em {
  color: #b1b7c6;
  font-size: 9.5px;
  font-style: normal;
  text-align: right;
}
.dimension-track {
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: #f0f2f8;
}
.dimension-track i {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #0891b2, #22d3ee);
}
.operation-list {
  display: grid;
  gap: 9px;
}
.operation-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 0;
  border-bottom: 1px dashed #f0f2f6;
}
.operation-row:last-child {
  border-bottom: 0;
}
.operation-avatar {
  width: 28px;
  height: 28px;
  flex: 0 0 28px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: var(--ys-primary-soft);
  color: var(--ys-primary);
  font-size: 11px;
  font-weight: 700;
}
.operation-main {
  flex: 1;
  min-width: 0;
}
.operation-main > div {
  display: flex;
  gap: 7px;
  align-items: baseline;
}
.operation-main b {
  color: var(--ys-text-2);
  font-size: 11px;
}
.operation-main span {
  color: #9aa1b2;
  font-size: 9.5px;
}
.operation-main em {
  display: block;
  margin-top: 2px;
  color: #b1b7c6;
  font-size: 9.5px;
  font-style: normal;
}
@media (max-width: 1100px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .summary-grid {
    grid-template-columns: 1fr;
  }
  .charts-grid,
  .distribution-grid,
  .lower-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 700px) {
  .kpi-grid,
  .trend-blocks,
  .dist-columns {
    grid-template-columns: 1fr;
  }
}
</style>
