<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import type { AbilityDimension, Subject } from '@yunshu/shared';
import { fetchDimensions, fetchSubjects } from '@/api';
import { useAuthStore } from '@/stores/auth';

const router = useRouter();
const auth = useAuthStore();
const startLabel = computed(() => (auth.isLoggedIn ? '进入学习路线' : '登录开始学习'));
const subjects = ref<Subject[]>([]);
const dimensions = ref<AbilityDimension[]>([]);
const loading = ref(true);
const error = ref<string | null>(null);

const SUBJECT_META: Record<string, { icon: string; color: string }> = {
  '1': { icon: '🤖', color: '#4f46e5' },
  '2': { icon: '🧠', color: '#7c3aed' },
  '3': { icon: '🦾', color: '#0891b2' },
  '4': { icon: '🔧', color: '#059669' },
  '5': { icon: '🧪', color: '#d97706' },
  '6': { icon: '🛠️', color: '#dc2626' },
  '7': { icon: '🎨', color: '#db2777' },
  '8': { icon: '🎬', color: '#0d9488' },
};

const learningSteps = [
  {
    icon: '🧭',
    color: '#4f46e5',
    title: '按路线学',
    desc: '8 个方向、阶段化课程与学习路线，点击课程记录足迹，学完可手动标记。',
  },
  {
    icon: '📝',
    color: '#0891b2',
    title: '逐题练',
    desc: '顺序、随机、错题重练三种模式；提交即时批改，答错自动进入错题本。',
  },
  {
    icon: '🎙️',
    color: '#059669',
    title: 'AI 面试',
    desc: '按方向与难度抽题，覆盖 6 个能力维度；文本作答，结束后生成能力报告。',
  },
];

function metaFor(subject: Subject) {
  return SUBJECT_META[subject.id] ?? { icon: '✨', color: '#4f46e5' };
}

async function load() {
  loading.value = true;
  error.value = null;
  try {
    const [subjectList, dimensionList] = await Promise.all([fetchSubjects(), fetchDimensions()]);
    subjects.value = subjectList;
    dimensions.value = dimensionList;
  } catch (e) {
    error.value = e instanceof Error ? e.message : '平台内容加载失败';
  } finally {
    loading.value = false;
  }
}

function goStart() {
  if (auth.isLoggedIn) {
    void router.push('/learning');
    return;
  }
  void router.push({ name: 'login', query: { redirect: '/learning' } });
}

function goAbility() {
  if (auth.isLoggedIn) {
    void router.push('/ability');
    return;
  }
  void router.push({ name: 'login', query: { redirect: '/ability' } });
}

function goRegister() {
  void router.push({ name: 'register' });
}

onMounted(() => {
  void load();
});
</script>

<template>
  <div class="home">
    <section class="hero">
      <div class="hero-orbit orbit-one" />
      <div class="hero-orbit orbit-two" />
      <div class="container hero-inner">
        <div class="hero-copy">
          <span class="eyebrow">✨ AI 驱动的学习与面试训练平台</span>
          <h1>
            把 AI 学的，<br />
            <em>练成能说的</em>
          </h1>
          <p class="hero-lead">
            8 个 AI 技术方向，系统化题库与学习路线；AI 模拟面试按维度评分，生成可复盘的能力报告。
          </p>
          <div class="hero-actions">
            <button class="btn btn-light" type="button" @click="goStart">{{ startLabel }}</button>
            <a class="btn btn-ghost" href="#subjects">先看看 8 个方向</a>
          </div>
          <div class="hero-points">
            <span>阶段化题库</span>
            <span>系统化路线</span>
            <span>六维能力报告</span>
          </div>
        </div>

        <div class="hero-card">
          <div class="hero-card-head">
            <span>平台能力</span>
            <span class="hero-card-status">持续更新</span>
          </div>
          <div class="hero-mini">
            <div>
              <b>8</b>
              <span>AI 方向</span>
            </div>
            <div>
              <b>6</b>
              <span>能力维度</span>
            </div>
            <div>
              <b>AI</b>
              <span>模拟面试</span>
            </div>
          </div>
          <p class="hero-card-note">
            {{ auth.isLoggedIn ? '已登录，可继续学习、刷题与 AI 面试训练。' : '登录后即可使用题库、学习路线与 AI 面试全部功能。' }}
          </p>
          <div class="hero-card-lines">
            <div class="hero-line">
              <span>学习路线</span>
              <span>课程顺序化</span>
            </div>
            <div class="hero-line">
              <span>刷题练习</span>
              <span>即时批改</span>
            </div>
            <div class="hero-line">
              <span>能力复盘</span>
              <span>六维报告</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section id="subjects" class="section">
      <div class="container">
        <div class="section-head">
          <div>
            <h2>选择你的方向</h2>
            <p>8 个 AI 技术方向，每个方向都有阶段题库与学习路线</p>
          </div>
          <span class="section-count">8 个方向</span>
        </div>

        <el-skeleton v-if="loading" :rows="5" animated />
        <div v-else-if="error" class="load-error">
          <span>{{ error }}</span>
          <el-button size="small" @click="load">重新加载</el-button>
        </div>
        <div v-else class="subject-grid">
          <button
            v-for="subject in subjects"
            :key="subject.id"
            class="subject-card"
            type="button"
            :style="{ '--subject-color': metaFor(subject).color }"
            @click="goStart"
          >
            <span class="subject-icon">{{ metaFor(subject).icon }}</span>
            <span class="subject-name">{{ subject.name }}</span>
            <span class="subject-desc">{{ subject.description || '阶段化题库与学习路线' }}</span>
            <span class="subject-meta">
              <span>阶段题库 · 学习路线</span>
              <span class="subject-arrow">{{ auth.isLoggedIn ? '进入方向 →' : '登录后进入 →' }}</span>
            </span>
          </button>
        </div>
      </div>
    </section>

    <section class="section section-soft">
      <div class="container">
        <div class="section-head">
          <div>
            <h2>怎么练</h2>
            <p>学、练、面、评，形成完整闭环</p>
          </div>
        </div>
        <div class="step-grid">
          <article v-for="step in learningSteps" :key="step.title" class="step-card">
            <span class="step-icon" :style="{ background: `${step.color}14`, color: step.color }">
              {{ step.icon }}
            </span>
            <h3>{{ step.title }}</h3>
            <p>{{ step.desc }}</p>
          </article>
        </div>
      </div>
    </section>

    <section class="section">
      <div class="container">
        <div class="ability-panel">
          <div class="ability-copy">
            <span class="ability-eyebrow">能力评估</span>
            <h2>不只看分数，更看能力结构</h2>
            <p>
              刷题与面试统一使用 6 个能力维度。每次练习、每场面试都会沉淀维度数据，帮助你找到真正的薄弱项。
            </p>
            <button class="text-link" type="button" @click="goAbility">
              {{ auth.isLoggedIn ? '进入能力中心 →' : '登录查看能力中心 →' }}
            </button>
          </div>
          <div class="dimension-list">
            <span
              v-for="dimension in dimensions"
              :key="dimension.id"
              class="dimension-chip"
              :style="{
                background: `${dimension.color}12`,
                color: dimension.color,
                borderColor: `${dimension.color}30`,
              }"
            >
              <i :style="{ background: dimension.color }" />
              {{ dimension.name }}
            </span>
          </div>
        </div>
      </div>
    </section>

    <section class="cta-section">
      <div class="container">
        <div class="cta-banner">
          <div class="cta-copy">
            <span class="cta-eyebrow">现在开始</span>
            <h2>{{ auth.isLoggedIn ? '开启下一次 AI 模拟面试' : '登录后，开启第一次 AI 模拟面试' }}</h2>
            <p>按方向与难度抽题，覆盖 6 个能力维度；结束后生成可复盘的能力报告。</p>
          </div>
          <div class="cta-actions">
            <button class="btn btn-light" type="button" @click="goStart">
              {{ auth.isLoggedIn ? '进入学习路线' : '登录开始' }}
            </button>
            <button v-if="!auth.isLoggedIn" class="btn btn-ghost-light" type="button" @click="goRegister">
              免费注册
            </button>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.home {
  padding-bottom: 8px;
}
.hero {
  position: relative;
  overflow: hidden;
  color: #fff;
  background: linear-gradient(120deg, #1e1b4b 0%, #4338ca 55%, #7c3aed 100%);
}
.hero::after {
  content: '';
  position: absolute;
  right: 8%;
  bottom: -160px;
  width: 320px;
  height: 320px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(103, 232, 249, 0.32), transparent 65%);
  pointer-events: none;
}
.hero-orbit {
  position: absolute;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 50%;
  pointer-events: none;
}
.orbit-one {
  width: 560px;
  height: 560px;
  right: -180px;
  top: -300px;
}
.orbit-two {
  width: 340px;
  height: 340px;
  left: -140px;
  bottom: -190px;
}
.hero-inner {
  position: relative;
  z-index: 1;
  min-height: 470px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 56px;
  padding: 56px 0 62px;
}
.hero-copy {
  max-width: 620px;
}
.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.24);
  background: rgba(255, 255, 255, 0.12);
  font-size: 11.5px;
  font-weight: 650;
  letter-spacing: 0.06em;
}
.hero h1 {
  margin-top: 18px;
  font-size: 42px;
  line-height: 1.18;
  letter-spacing: -0.03em;
}
.hero h1 em {
  font-style: normal;
  background: linear-gradient(90deg, #c7d2fe, #67e8f9);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.hero-lead {
  max-width: 560px;
  margin-top: 16px;
  color: #d7d9f5;
  font-size: 14.5px;
  line-height: 1.8;
}
.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 28px;
}
.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 0;
  cursor: pointer;
  border-radius: 11px;
  padding: 11px 22px;
  font-size: 13.5px;
  font-weight: 650;
  transition: transform 0.16s ease, filter 0.16s ease, background 0.16s ease;
}
.btn:hover {
  transform: translateY(-1px);
}
.btn-light {
  background: #fff;
  color: var(--ys-primary);
  box-shadow: 0 8px 22px rgba(15, 23, 42, 0.18);
}
.btn-ghost {
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.28);
  color: #fff;
}
.btn-ghost:hover {
  background: rgba(255, 255, 255, 0.18);
}
.hero-points {
  display: flex;
  gap: 20px;
  flex-wrap: wrap;
  margin-top: 24px;
  color: #c9cdf0;
  font-size: 12px;
}
.hero-points span::before {
  content: '·';
  margin-right: 7px;
  color: #67e8f9;
}
.hero-card {
  width: 312px;
  flex: 0 0 312px;
  padding: 20px;
  border-radius: 20px;
  border: 1px solid rgba(255, 255, 255, 0.22);
  background: rgba(255, 255, 255, 0.12);
  backdrop-filter: blur(12px);
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.18);
}
.hero-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: #e5e7ff;
  font-size: 12px;
}
.hero-card-status {
  color: #a5f3fc;
  font-size: 11px;
}
.hero-mini {
  display: flex;
  gap: 8px;
  margin-top: 14px;
}
.hero-mini div {
  flex: 1;
  padding: 10px 6px;
  text-align: center;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.1);
}
.hero-mini b {
  display: block;
  font-size: 19px;
  line-height: 1.2;
}
.hero-mini span {
  color: #c9cdf0;
  font-size: 10.5px;
}
.hero-card-note {
  margin-top: 14px;
  color: #c9cdf0;
  font-size: 11.5px;
  line-height: 1.7;
}
.hero-card-lines {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.12);
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.hero-line {
  display: flex;
  justify-content: space-between;
  color: #d7d9f5;
  font-size: 11.5px;
}
.hero-line span:last-child {
  color: #a5f3fc;
}
.section {
  padding: 44px 0 0;
}
.section-soft {
  margin-top: 44px;
  padding: 40px 0;
  background: #fff;
  border-top: 1px solid #eef0f6;
  border-bottom: 1px solid #eef0f6;
}
.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 22px;
}
.section-head h2 {
  font-size: 24px;
  letter-spacing: -0.02em;
}
.section-head p {
  margin-top: 5px;
  color: var(--ys-muted);
  font-size: 13px;
}
.section-count {
  flex: 0 0 auto;
  padding: 4px 11px;
  border-radius: 999px;
  background: var(--ys-primary-soft);
  color: var(--ys-primary);
  font-size: 11.5px;
  font-weight: 600;
}
.load-error {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 8px;
  padding: 16px 18px;
  border: 1px solid #fde2e2;
  border-radius: 12px;
  background: #fff7f7;
  color: var(--ys-red);
  font-size: 13px;
}
.subject-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}
.subject-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 0;
  width: 100%;
  min-height: 184px;
  padding: 18px;
  text-align: left;
  border: 1px solid #e9ecf3;
  border-radius: 15px;
  background: #fff;
  cursor: pointer;
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.03);
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}
.subject-card:hover {
  transform: translateY(-3px);
  border-color: color-mix(in srgb, var(--subject-color) 35%, #e9ecf3);
  box-shadow: 0 10px 26px rgba(31, 45, 61, 0.1);
}
.subject-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: color-mix(in srgb, var(--subject-color) 12%, #fff);
  font-size: 21px;
}
.subject-name {
  margin-top: 13px;
  color: var(--ys-text);
  font-size: 15px;
  font-weight: 700;
  line-height: 1.4;
}
.subject-desc {
  display: -webkit-box;
  margin-top: 6px;
  overflow: hidden;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.6;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.subject-meta {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  padding-top: 14px;
  color: #9aa1b2;
  font-size: 11px;
}
.subject-arrow {
  color: var(--subject-color);
  font-weight: 600;
  white-space: nowrap;
}
.step-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
.step-card {
  padding: 22px;
  border: 1px solid #eef0f5;
  border-radius: 15px;
  background: #fbfcfe;
}
.step-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  font-size: 20px;
}
.step-card h3 {
  margin-top: 14px;
  font-size: 15px;
}
.step-card p {
  margin-top: 7px;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.7;
}
.ability-panel {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 42px;
  padding: 30px 34px;
  border: 1px solid #e9ecf3;
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 6px 24px rgba(31, 45, 61, 0.05);
}
.ability-copy {
  max-width: 520px;
}
.ability-eyebrow,
.cta-eyebrow {
  color: var(--ys-primary);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.ability-copy h2 {
  margin-top: 8px;
  font-size: 22px;
}
.ability-copy p {
  margin-top: 9px;
  color: var(--ys-muted);
  font-size: 13px;
  line-height: 1.8;
}
.text-link {
  margin-top: 14px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--ys-primary);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}
.dimension-list {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
  max-width: 420px;
}
.dimension-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 8px 13px;
  border: 1px solid;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 600;
}
.dimension-chip i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}
.cta-section {
  padding-top: 44px;
}
.cta-banner {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 30px;
  padding: 34px 38px;
  border-radius: 20px;
  color: #fff;
  background: linear-gradient(120deg, #1e1b4b, #4338ca 55%, #7c3aed);
}
.cta-banner::after {
  content: '🤖';
  position: absolute;
  right: 38px;
  bottom: -30px;
  font-size: 140px;
  opacity: 0.12;
  pointer-events: none;
}
.cta-copy {
  position: relative;
  z-index: 1;
  max-width: 620px;
}
.cta-eyebrow {
  color: #a5f3fc;
}
.cta-copy h2 {
  margin-top: 8px;
  font-size: 24px;
}
.cta-copy p {
  margin-top: 8px;
  color: #d7d9f5;
  font-size: 13px;
  line-height: 1.7;
}
.cta-actions {
  position: relative;
  z-index: 1;
  display: flex;
  gap: 10px;
  flex: 0 0 auto;
}
.btn-ghost-light {
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.3);
  color: #fff;
}
.btn-ghost-light:hover {
  background: rgba(255, 255, 255, 0.18);
}
@media (max-width: 1080px) {
  .hero-inner {
    gap: 36px;
  }
  .hero h1 {
    font-size: 36px;
  }
  .hero-card {
    width: 280px;
    flex-basis: 280px;
  }
  .subject-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .ability-panel {
    align-items: flex-start;
    flex-direction: column;
    gap: 20px;
  }
  .dimension-list {
    justify-content: flex-start;
    max-width: none;
  }
}
@media (max-width: 820px) {
  .hero-inner {
    flex-direction: column;
    align-items: flex-start;
    padding: 44px 0 48px;
  }
  .hero-card {
    width: 100%;
    flex-basis: auto;
  }
  .subject-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .step-grid {
    grid-template-columns: 1fr;
  }
  .cta-banner {
    align-items: flex-start;
    flex-direction: column;
  }
  .section-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 8px;
  }
}
@media (max-width: 560px) {
  .hero h1 {
    font-size: 31px;
  }
  .subject-grid {
    grid-template-columns: 1fr;
  }
  .subject-card {
    min-height: 168px;
  }
  .cta-banner {
    padding: 28px 22px;
  }
  .ability-panel {
    padding: 24px 22px;
  }
}
</style>
