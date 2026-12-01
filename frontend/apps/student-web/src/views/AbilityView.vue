<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { ElMessage } from 'element-plus';
import {
  getAbilityOverview,
  getAbilityRecommendations,
  type AbilityOverview,
  type AbilityRecommendation,
} from '@/api';
import WorkspaceShell from '@/components/WorkspaceShell.vue';

type SourceKey = 'composite' | 'practice' | 'interview';

interface SourceDimension {
  dimension_id: string;
  code: string;
  name: string;
  color: string;
  score: number | null;
  count: number;
  countLabel: string;
}

const SOURCES: Array<{
  key: SourceKey;
  label: string;
  title: string;
  description: string;
  color: string;
  fill: string;
}> = [
  {
    key: 'composite',
    label: '综合能力',
    title: '刷题与面试的综合画像',
    description: '取刷题与面试两个来源的可用维度简单平均，没有数据的来源不参与计算。',
    color: '#6366f1',
    fill: 'rgba(99, 102, 241, 0.16)',
  },
  {
    key: 'practice',
    label: '刷题表现',
    title: '每一次作答沉淀的能力',
    description: '按全部有效刷题作答统计，题目得分折算为百分制后取维度平均。',
    color: '#0891b2',
    fill: 'rgba(8, 145, 178, 0.15)',
  },
  {
    key: 'interview',
    label: '面试表现',
    title: '最近一场面试的能力快照',
    description: '取最近一次已生成报告的面试，未考察维度不参与统计。',
    color: '#8b5cf6',
    fill: 'rgba(139, 92, 246, 0.15)',
  },
];

const RADAR_CENTER_X = 150;
const RADAR_CENTER_Y = 132;
const RADAR_RADIUS = 88;

const overview = ref<AbilityOverview | null>(null);
const loading = ref(false);
const error = ref<string | null>(null);
const activeSource = ref<SourceKey>('composite');

const drawerVisible = ref(false);
const drawerLoading = ref(false);
const recommendation = ref<AbilityRecommendation | null>(null);
const recommendationError = ref<string | null>(null);

const sourceMeta = computed(() => SOURCES.find((item) => item.key === activeSource.value) ?? SOURCES[0]);

const sourceDimensions = computed<SourceDimension[]>(() => {
  const data = overview.value;
  if (!data) return [];
  if (activeSource.value === 'practice') {
    return data.practice.map((item) => ({
      dimension_id: item.dimension_id,
      code: item.code,
      name: item.name,
      color: item.color,
      score: item.score,
      count: item.answered_count,
      countLabel: '次作答',
    }));
  }
  if (activeSource.value === 'interview') {
    return data.interview.map((item) => ({
      dimension_id: item.dimension_id,
      code: item.code,
      name: item.name,
      color: item.color,
      score: item.score,
      count: item.question_count,
      countLabel: '道题',
    }));
  }
  return data.composite.map((item) => ({
    dimension_id: item.dimension_id,
    code: item.code,
    name: item.name,
    color: item.color,
    score: item.score,
    count: 0,
    countLabel: '',
  }));
});

const assessedCount = computed(() =>
  overview.value?.composite.filter((item) => item.score != null).length ?? 0,
);
const practiceAttempts = computed(() =>
  overview.value?.practice.reduce((sum, item) => sum + item.answered_count, 0) ?? 0,
);
const interviewQuestions = computed(() =>
  overview.value?.interview.reduce((sum, item) => sum + item.question_count, 0) ?? 0,
);
const weakestTop = computed(() => overview.value?.weakest.slice(0, 3) ?? []);

const averageScore = computed(() => {
  const scores = sourceDimensions.value
    .map((item) => item.score)
    .filter((score): score is number => score != null);
  if (!scores.length) return null;
  return scores.reduce((sum, score) => sum + score, 0) / scores.length;
});

const radarAxes = computed(() =>
  sourceDimensions.value.map((dimension, index) => {
    const angle = -Math.PI / 2
      + (index * 2 * Math.PI) / Math.max(1, sourceDimensions.value.length);
    const value = dimension.score == null
      ? 0
      : Math.min(1, Math.max(0, dimension.score / 100));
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
  }),
);
const radarGridPolygons = computed(() =>
  [0.25, 0.5, 0.75, 1].map((level) =>
    sourceDimensions.value
      .map((_, index) => {
        const angle = -Math.PI / 2
          + (index * 2 * Math.PI) / Math.max(1, sourceDimensions.value.length);
        return `${RADAR_CENTER_X + Math.cos(angle) * RADAR_RADIUS * level},`
          + `${RADAR_CENTER_Y + Math.sin(angle) * RADAR_RADIUS * level}`;
      })
      .join(' '),
  ),
);
const radarPolygon = computed(() =>
  radarAxes.value.map((axis) => `${axis.pointX},${axis.pointY}`).join(' '),
);

function formatScore(score: number | null | undefined) {
  if (score == null) return '—';
  const value = Number(score);
  return Number.isInteger(value) ? String(value) : value.toFixed(1);
}

function practiceScore(dimensionId: string) {
  return overview.value?.practice.find((item) => item.dimension_id === dimensionId)?.score ?? null;
}

function interviewScore(dimensionId: string) {
  return overview.value?.interview.find((item) => item.dimension_id === dimensionId)?.score ?? null;
}

function practiceCount(dimensionId: string) {
  return overview.value?.practice.find((item) => item.dimension_id === dimensionId)?.answered_count ?? 0;
}

function interviewCount(dimensionId: string) {
  return overview.value?.interview.find((item) => item.dimension_id === dimensionId)?.question_count ?? 0;
}

async function load() {
  loading.value = true;
  error.value = null;
  try {
    overview.value = await getAbilityOverview();
  } catch (e) {
    error.value = e instanceof Error ? e.message : '能力数据加载失败';
  } finally {
    loading.value = false;
  }
}

async function openRecommendations(dimensionId: string) {
  drawerVisible.value = true;
  drawerLoading.value = true;
  recommendationError.value = null;
  recommendation.value = null;
  try {
    recommendation.value = await getAbilityRecommendations(dimensionId);
  } catch (e) {
    recommendationError.value = e instanceof Error ? e.message : '推荐内容加载失败';
    ElMessage.error(recommendationError.value);
  } finally {
    drawerLoading.value = false;
  }
}

onMounted(() => {
  void load();
});
</script>

<template>
  <WorkspaceShell module="能力中心" eyebrow="ABILITY CENTER" context="六维能力画像">
  <div class="ability-page">
    <div v-if="loading" class="state-card">
      <el-skeleton :rows="8" animated />
    </div>

    <div v-else-if="error" class="state-card">
      <h2>能力数据加载失败</h2>
      <p>{{ error }}</p>
      <el-button type="primary" @click="load">重新加载</el-button>
    </div>

    <template v-else-if="overview">
      <header class="ability-head">
        <div class="head-copy">
          <span class="eyebrow">能力画像</span>
          <h1>看见能力结构，找到下一步</h1>
          <p>刷题与 AI 面试统一沉淀到 6 个能力维度，缺失数据不按 0 分处理。</p>
        </div>
        <div class="summary-strip">
          <div>
            <b>{{ assessedCount }}<small>/ 6</small></b>
            <span>维度有数据</span>
          </div>
          <div>
            <b>{{ practiceAttempts }}</b>
            <span>次刷题作答</span>
          </div>
          <div>
            <b>{{ interviewQuestions }}</b>
            <span>道面试题</span>
          </div>
        </div>
      </header>

      <template v-if="overview.data_sufficient">
        <section class="radar-card">
          <div class="radar-copy">
            <div class="source-tabs">
              <button
                v-for="source in SOURCES"
                :key="source.key"
                type="button"
                class="source-tab"
                :class="{ active: activeSource === source.key }"
                @click="activeSource = source.key"
              >
                {{ source.label }}
              </button>
            </div>
            <h2>{{ sourceMeta.title }}</h2>
            <p>{{ sourceMeta.description }}</p>
            <p v-if="averageScore === null" class="source-empty">
              该来源暂无有效数据，可切换到其他来源，或先完成一次刷题 / AI 面试。
            </p>
            <div class="score-block">
              <b :style="{ color: sourceMeta.color }">{{ formatScore(averageScore) }}</b>
              <span>平均分</span>
            </div>
            <div class="legend">
              <span
                v-for="dimension in sourceDimensions"
                :key="dimension.dimension_id"
                class="legend-item"
              >
                <i :style="{ background: dimension.color }" />
                {{ dimension.name }}
                <b>{{ formatScore(dimension.score) }}</b>
              </span>
            </div>
          </div>
          <div class="radar-wrap">
            <svg class="radar" viewBox="0 0 300 264" role="img" aria-label="能力维度雷达图">
              <polygon
                v-for="(points, index) in radarGridPolygons"
                :key="`grid-${index}`"
                :points="points"
                fill="none"
                stroke="#e6e9f2"
                stroke-width="1"
              />
              <line
                v-for="axis in radarAxes"
                :key="`axis-${axis.code}`"
                :x1="RADAR_CENTER_X"
                :y1="RADAR_CENTER_Y"
                :x2="axis.axisX"
                :y2="axis.axisY"
                stroke="#e6e9f2"
                stroke-width="1"
              />
              <polygon
                :points="radarPolygon"
                :fill="sourceMeta.fill"
                :stroke="sourceMeta.color"
                stroke-width="2"
                stroke-linejoin="round"
              />
              <circle
                v-for="axis in radarAxes"
                :key="`point-${axis.code}`"
                :cx="axis.pointX"
                :cy="axis.pointY"
                r="3.5"
                :fill="axis.color"
                stroke="#fff"
                stroke-width="1.5"
              />
              <text
                v-for="axis in radarAxes"
                :key="`label-${axis.code}`"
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
        </section>

        <section class="dimension-section">
          <div class="section-head">
            <div>
              <h2>六维明细</h2>
              <p>同一维度对比刷题与面试两种来源；显示“—”表示该来源暂无数据。</p>
            </div>
          </div>
          <div class="dimension-grid">
            <article
              v-for="dimension in overview.composite"
              :key="dimension.dimension_id"
              class="dimension-card"
            >
              <div class="dimension-head">
                <span class="dimension-name">
                  <i :style="{ background: dimension.color }" />
                  {{ dimension.name }}
                </span>
                <el-tag v-if="dimension.score == null" size="small" effect="plain" type="info">
                  暂无数据
                </el-tag>
              </div>
              <div class="dimension-score">
                <b>{{ formatScore(dimension.score) }}</b>
                <span>综合</span>
              </div>
              <div class="score-bar">
                <i
                  :style="{
                    width: `${Math.max(0, Math.min(100, dimension.score ?? 0))}%`,
                    background: dimension.color,
                  }"
                />
              </div>
              <div class="source-row">
                <span>刷题</span>
                <b>{{ formatScore(practiceScore(dimension.dimension_id)) }}</b>
                <em>{{ practiceCount(dimension.dimension_id) }} 次作答</em>
              </div>
              <div class="source-row">
                <span>面试</span>
                <b>{{ formatScore(interviewScore(dimension.dimension_id)) }}</b>
                <em>{{ interviewCount(dimension.dimension_id) }} 道题</em>
              </div>
              <button class="card-link" type="button" @click="openRecommendations(dimension.dimension_id)">
                查看补强建议 →
              </button>
            </article>
          </div>
        </section>

        <section v-if="weakestTop.length" class="weakest-section">
          <div class="section-head">
            <div>
              <h2>优先补强</h2>
              <p>按综合分升序，只展示有数据的维度；推荐内容来自管理端 A10 维度映射。</p>
            </div>
            <span class="muted">共 {{ overview.weakest.length }} 个有数据维度</span>
          </div>
          <div class="weakest-grid">
            <article
              v-for="(dimension, index) in weakestTop"
              :key="dimension.dimension_id"
              class="weakest-card"
            >
              <div class="weakest-top">
                <span class="rank" :class="`rank-${index + 1}`">0{{ index + 1 }}</span>
                <span class="weakest-score" :style="{ color: dimension.color }">
                  {{ formatScore(dimension.score) }}
                </span>
              </div>
              <h3>{{ dimension.name }}</h3>
              <div class="weakest-tags">
                <el-tag v-if="dimension.has_practice" size="small" effect="plain">刷题</el-tag>
                <el-tag v-if="dimension.has_interview" size="small" effect="plain" type="success">
                  面试
                </el-tag>
                <span v-if="!dimension.has_practice || !dimension.has_interview" class="source-tip">
                  {{ dimension.has_practice ? '缺少面试数据' : '缺少刷题数据' }}
                </span>
              </div>
              <button
                class="recommend-btn"
                type="button"
                @click="openRecommendations(dimension.dimension_id)"
              >
                查看推荐内容
              </button>
            </article>
          </div>
        </section>
      </template>

      <div v-else class="empty-panel">
        <div class="empty-icon">🧭</div>
        <span class="eyebrow">DATA NEEDED</span>
        <h2>暂无足够数据</h2>
        <p>完成一次刷题或 AI 面试后，这里会自动生成你的六维能力画像与补强建议。</p>
        <div class="empty-actions">
          <router-link to="/question-bank">
            <el-button type="primary">去题库练习</el-button>
          </router-link>
          <router-link to="/interview">
            <el-button>开始 AI 面试</el-button>
          </router-link>
        </div>
      </div>
    </template>

    <el-drawer
      v-model="drawerVisible"
      size="min(460px, 92vw)"
      title="补强建议"
      class="recommend-drawer"
    >
      <div v-if="drawerLoading" class="drawer-loading">
        <el-skeleton :rows="7" animated />
      </div>
      <div v-else-if="recommendationError" class="drawer-error">
        <p>{{ recommendationError }}</p>
      </div>
      <template v-else-if="recommendation">
        <div class="drawer-head">
          <span class="eyebrow">维度推荐</span>
          <h2>
            <i :style="{ background: recommendation.dimension.color }" />
            {{ recommendation.dimension.name }}
          </h2>
          <p>{{ recommendation.general_advice }}</p>
        </div>
        <div v-if="recommendation.items.length" class="recommend-list">
          <article
            v-for="item in recommendation.items"
            :key="`${item.target_type}-${item.target_id}`"
            class="recommend-item"
          >
            <div class="item-top">
              <el-tag size="small" effect="plain" :type="item.target_type === 'stage' ? 'primary' : 'success'">
                {{ item.target_type === 'stage' ? '阶段' : '课程' }}
              </el-tag>
              <span v-if="item.subject_name" class="item-subject">{{ item.subject_name }}</span>
              <el-tag v-if="item.same_subject" size="small" type="warning" effect="plain">
                同学科
              </el-tag>
            </div>
            <h3>{{ item.name }}</h3>
            <p v-if="item.description" class="item-desc">{{ item.description }}</p>
            <div class="item-meta">
              <span v-if="item.published_question_count">
                {{ item.published_question_count }} 道已上架题目
              </span>
              <span v-else>课程内容</span>
            </div>
          </article>
        </div>
        <div v-else class="drawer-empty">
          <div class="empty-icon small">🗂️</div>
          <h3>暂无推荐内容</h3>
          <p>该维度尚未配置阶段或课程映射，可先通过题库中同维度题目进行练习。</p>
          <router-link to="/question-bank" @click="drawerVisible = false">
            <el-button type="primary" plain>去题库练习</el-button>
          </router-link>
        </div>
      </template>
    </el-drawer>
  </div>
  </WorkspaceShell>
</template>

<style scoped>
.ability-page {
  padding: 32px 0 12px;
}
.state-card {
  padding: 40px 24px;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
  text-align: center;
}
.state-card h2 {
  font-size: 20px;
}
.state-card p {
  margin: 8px 0 18px;
  color: var(--ys-muted);
  font-size: 13px;
}
.ability-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 26px;
  margin-bottom: 18px;
}
.eyebrow {
  color: var(--ys-primary);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.head-copy h1 {
  margin-top: 8px;
  font-size: 30px;
  letter-spacing: -0.03em;
}
.head-copy p {
  max-width: 620px;
  margin-top: 8px;
  color: var(--ys-muted);
  font-size: 13px;
  line-height: 1.7;
}
.summary-strip {
  display: flex;
  gap: 8px;
  flex: 0 0 auto;
}
.summary-strip > div {
  min-width: 92px;
  padding: 11px 14px;
  border: 1px solid #eceff6;
  border-radius: 12px;
  background: #fff;
  text-align: right;
}
.summary-strip b {
  display: block;
  color: var(--ys-text);
  font-size: 22px;
  line-height: 1.1;
}
.summary-strip b small {
  color: #b1b7c6;
  font-size: 11px;
  font-weight: 500;
}
.summary-strip span {
  display: block;
  margin-top: 4px;
  color: #9aa1b2;
  font-size: 10.5px;
}
.radar-card {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(280px, 360px);
  gap: 26px;
  align-items: center;
  padding: 24px 28px;
  border: 1px solid #e9ecf3;
  border-radius: 20px;
  background: #fff;
  box-shadow: 0 6px 22px rgba(31, 45, 61, 0.04);
}
.source-tabs {
  display: inline-flex;
  gap: 4px;
  padding: 3px;
  border-radius: 10px;
  background: #f4f6fb;
}
.source-tab {
  padding: 7px 13px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: #7b8296;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.18s ease;
}
.source-tab:hover {
  color: var(--ys-text);
}
.source-tab.active {
  background: #fff;
  color: var(--ys-primary);
  font-weight: 700;
  box-shadow: 0 2px 7px rgba(31, 45, 61, 0.08);
}
.radar-copy h2 {
  margin-top: 18px;
  font-size: 20px;
  letter-spacing: -0.02em;
}
.radar-copy > p {
  max-width: 460px;
  margin-top: 7px;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.7;
}
.radar-copy .source-empty {
  margin-top: 8px;
  color: #b45309;
  font-size: 11.5px;
}
.score-block {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 18px;
}
.score-block b {
  font-size: 38px;
  line-height: 1;
}
.score-block span {
  color: #9aa1b2;
  font-size: 11.5px;
}
.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 14px;
  margin-top: 18px;
}
.legend-item {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #7b8296;
  font-size: 11.5px;
}
.legend-item i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}
.legend-item b {
  color: var(--ys-text-2);
  font-size: 11.5px;
}
.radar-wrap {
  width: 100%;
  max-width: 350px;
  justify-self: end;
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
.dimension-section,
.weakest-section {
  margin-top: 18px;
  padding: 22px 24px;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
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
.dimension-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.dimension-card {
  padding: 16px;
  border: 1px solid #eef1f7;
  border-radius: 13px;
  background: #fbfcfe;
}
.dimension-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.dimension-name {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--ys-text-2);
  font-size: 12.5px;
  font-weight: 600;
}
.dimension-name i {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}
.dimension-score {
  display: flex;
  align-items: baseline;
  gap: 7px;
  margin-top: 12px;
}
.dimension-score b {
  color: var(--ys-text);
  font-size: 27px;
  line-height: 1;
}
.dimension-score span {
  color: #9aa1b2;
  font-size: 10.5px;
}
.score-bar {
  height: 5px;
  margin: 10px 0 12px;
  overflow: hidden;
  border-radius: 999px;
  background: #edf0f6;
}
.score-bar i {
  display: block;
  height: 100%;
  border-radius: inherit;
  transition: width 0.25s ease;
}
.source-row {
  display: flex;
  align-items: baseline;
  gap: 7px;
  padding-top: 6px;
  color: #9aa1b2;
  font-size: 11px;
}
.source-row b {
  color: var(--ys-text-2);
  font-size: 12px;
}
.source-row em {
  margin-left: auto;
  color: #b1b7c6;
  font-style: normal;
  font-size: 10px;
}
.card-link {
  margin-top: 12px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--ys-primary);
  font-size: 11.5px;
  cursor: pointer;
}
.card-link:hover {
  text-decoration: underline;
}
.weakest-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.weakest-card {
  padding: 16px;
  border: 1px solid #eef1f7;
  border-radius: 13px;
  background: linear-gradient(180deg, #fbfcff, #fff);
}
.weakest-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}
.rank {
  color: #c4cad7;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.04em;
}
.rank-1 {
  color: #f59e0b;
}
.rank-2 {
  color: #94a3b8;
}
.rank-3 {
  color: #c084fc;
}
.weakest-score {
  font-size: 25px;
  font-weight: 700;
  line-height: 1;
}
.weakest-card h3 {
  margin-top: 12px;
  font-size: 14px;
}
.weakest-tags {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 9px;
  min-height: 24px;
}
.source-tip {
  color: #b1b7c6;
  font-size: 10.5px;
}
.recommend-btn {
  width: 100%;
  margin-top: 14px;
  padding: 8px 10px;
  border: 1px solid #dfe4ef;
  border-radius: 8px;
  background: #fff;
  color: var(--ys-text-2);
  font-size: 11.5px;
  cursor: pointer;
  transition: all 0.18s ease;
}
.recommend-btn:hover {
  border-color: #c7d2fe;
  color: var(--ys-primary);
}
.empty-panel {
  max-width: 720px;
  margin: 10px auto 0;
  padding: 44px 32px;
  text-align: center;
  border: 1px dashed #dfe4ee;
  border-radius: 18px;
  background: #fff;
}
.empty-icon {
  width: 58px;
  height: 58px;
  display: grid;
  place-items: center;
  margin: 0 auto 12px;
  border-radius: 16px;
  background: var(--ys-primary-soft);
  font-size: 26px;
}
.empty-icon.small {
  width: 44px;
  height: 44px;
  font-size: 20px;
}
.empty-panel h2,
.drawer-empty h3 {
  margin-top: 7px;
  font-size: 19px;
}
.empty-panel p,
.drawer-empty p {
  max-width: 480px;
  margin: 8px auto 0;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.7;
}
.empty-actions {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-top: 20px;
}
.drawer-loading,
.drawer-error {
  padding: 24px 4px;
}
.drawer-error {
  color: #b42318;
  font-size: 12.5px;
}
.drawer-head {
  padding: 4px 4px 18px;
  border-bottom: 1px solid #f0f2f6;
}
.drawer-head h2 {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  font-size: 21px;
}
.drawer-head h2 i {
  width: 9px;
  height: 9px;
  border-radius: 50%;
}
.drawer-head p {
  margin-top: 9px;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.75;
}
.recommend-list {
  display: grid;
  gap: 10px;
  margin-top: 16px;
}
.recommend-item {
  padding: 14px;
  border: 1px solid #eef1f7;
  border-radius: 12px;
  background: #fbfcfe;
}
.item-top {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
}
.item-subject {
  color: #9aa1b2;
  font-size: 10.5px;
}
.recommend-item h3 {
  margin-top: 9px;
  color: var(--ys-text);
  font-size: 13.5px;
  line-height: 1.5;
}
.item-desc {
  display: -webkit-box;
  overflow: hidden;
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 11.5px;
  line-height: 1.65;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}
.item-meta {
  margin-top: 8px;
  color: #b1b7c6;
  font-size: 10.5px;
}
.drawer-empty {
  padding: 40px 18px;
  text-align: center;
}
.drawer-empty .el-button {
  margin-top: 16px;
}
@media (max-width: 1050px) {
  .radar-card {
    grid-template-columns: 1fr;
  }
  .radar-wrap {
    justify-self: center;
  }
}
@media (max-width: 900px) {
  .ability-head {
    align-items: flex-start;
    flex-direction: column;
  }
  .dimension-grid,
  .weakest-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 620px) {
  .summary-strip {
    width: 100%;
  }
  .summary-strip > div {
    flex: 1;
    min-width: 0;
  }
  .dimension-grid,
  .weakest-grid {
    grid-template-columns: 1fr;
  }
  .head-copy h1 {
    font-size: 25px;
  }
  .radar-card,
  .dimension-section,
  .weakest-section {
    padding: 18px;
  }
  .empty-panel {
    padding: 34px 20px;
  }
}
</style>
