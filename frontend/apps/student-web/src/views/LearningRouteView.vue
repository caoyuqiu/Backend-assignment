<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import {
  getLearningRoute,
  listLearningRoutes,
  listLearningSubjects,
  recordCourseFootprint,
  updateCourseLearningState,
  type LearningSubjectOverview,
  type StudentCourse,
  type StudentRouteDetail,
} from '@/api';
import PageContainer from '@/components/PageContainer.vue';
import WorkspaceShell from '@/components/WorkspaceShell.vue';

const DIFFICULTY_LABEL: Record<string, string> = {
  easy: '简单',
  medium: '中等',
  hard: '困难',
};

const subjects = ref<LearningSubjectOverview[]>([]);
const activeSubjectId = ref('');
const routes = ref<StudentRouteDetail[]>([]);
const loadingSubjects = ref(false);
const loadingRoutes = ref(false);
const error = ref<string | null>(null);
const savingCourseId = ref('');

const activeSubject = computed(
  () => subjects.value.find((item) => item.subject.id === activeSubjectId.value) ?? null,
);
const totalLearned = computed(() => activeSubject.value?.learned_course_count ?? 0);

function difficultyLabel(value: string) {
  return DIFFICULTY_LABEL[value] ?? value;
}

async function loadSubjects() {
  loadingSubjects.value = true;
  error.value = null;
  try {
    subjects.value = await listLearningSubjects();
    const current = subjects.value.find((item) => item.subject.id === activeSubjectId.value);
    if (!current) {
      const firstWithRoutes = subjects.value.find((item) => item.route_count > 0);
      activeSubjectId.value = firstWithRoutes?.subject.id ?? subjects.value[0]?.subject.id ?? '';
    }
    if (activeSubjectId.value) {
      await loadRoutes(activeSubjectId.value);
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : '学习路线加载失败';
  } finally {
    loadingSubjects.value = false;
  }
}

async function loadRoutes(subjectId: string) {
  loadingRoutes.value = true;
  error.value = null;
  try {
    const summaries = await listLearningRoutes(subjectId);
    routes.value = await Promise.all(summaries.map((route) => getLearningRoute(route.id)));
  } catch (e) {
    error.value = e instanceof Error ? e.message : '学习路线加载失败';
    routes.value = [];
  } finally {
    loadingRoutes.value = false;
  }
}

async function selectSubject(subjectId: string) {
  if (activeSubjectId.value === subjectId) return;
  activeSubjectId.value = subjectId;
  routes.value = [];
  await loadRoutes(subjectId);
}

function recomputeRoute(route: StudentRouteDetail) {
  const learned = route.courses.filter((course) => course.learned).length;
  route.learned_course_count = learned;
  route.course_count = route.courses.length;
  route.progress_percent = route.courses.length
    ? Math.round((learned * 100) / route.courses.length)
    : 0;
}

function applyCourseState(courseId: string, learned: boolean, learnedAt: string | null) {
  routes.value.forEach((route) => {
    let changed = false;
    route.courses.forEach((course) => {
      if (course.id === courseId) {
        course.learned = learned;
        course.learned_at = learnedAt;
        changed = true;
      }
    });
    if (changed) {
      recomputeRoute(route);
    }
  });
}

async function toggleLearned(course: StudentCourse) {
  const target = !course.learned;
  try {
    await ElMessageBox.confirm(
      target
        ? '确认已完成该课程视频吗？标记后会计入学习天数，之后也可以取消。'
        : '取消已学标记后，路线完成度会同步回退。',
      target ? '标记已学' : '取消已学',
      {
        type: 'warning',
        confirmButtonText: target ? '标记已学' : '取消标记',
        cancelButtonText: '取消',
      },
    );
  } catch {
    return;
  }
  savingCourseId.value = course.id;
  try {
    const result = await updateCourseLearningState(course.id, target);
    const stateChanged = course.learned !== result.learned;
    applyCourseState(course.id, result.learned, result.learned_at);
    if (stateChanged && activeSubject.value) {
      activeSubject.value.learned_course_count = Math.max(
        0,
        activeSubject.value.learned_course_count + (result.learned ? 1 : -1),
      );
      activeSubject.value.progress_percent = activeSubject.value.course_count
        ? Math.round((activeSubject.value.learned_course_count * 100) / activeSubject.value.course_count)
        : 0;
    }
    ElMessage.success(result.learned ? '已标记为已学' : '已取消已学标记');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '操作失败');
  } finally {
    savingCourseId.value = '';
  }
}

function goLearn(course: StudentCourse) {
  if (!course.bilibili_url) {
    ElMessage.warning('该课程暂未配置视频链接');
    return;
  }
  window.open(course.bilibili_url, '_blank', 'noopener,noreferrer');
  void recordCourseFootprint(course.id).catch(() => {
    ElMessage.warning('学习足迹记录失败，但不影响继续观看');
  });
}

function onCoverError(event: Event) {
  const image = event.target as HTMLImageElement;
  image.style.display = 'none';
}

onMounted(() => {
  void loadSubjects();
});
</script>

<template>
  <WorkspaceShell
    module="学习路线"
    eyebrow="LEARNING ROUTES"
    :context="activeSubject?.subject.name ?? '按学科查看学习路线'"
  >
  <PageContainer title="学习路线" description="按学科查看路线与课程，记录学习足迹并标记已学">
    <template #default>
      <div class="learning-page">
        <div class="subject-bar">
          <button
            v-for="item in subjects"
            :key="item.subject.id"
            type="button"
            class="subject-chip"
            :class="{ active: item.subject.id === activeSubjectId }"
            @click="selectSubject(item.subject.id)"
          >
            <span class="subject-name">{{ item.subject.name }}</span>
            <span class="subject-meta">
              {{ item.route_count ? `${item.route_count} 条路线` : '暂无路线' }}
              <template v-if="item.route_count"> · 已学 {{ item.learned_course_count }} 门</template>
            </span>
          </button>
        </div>

        <div v-if="loadingSubjects || loadingRoutes" class="loading-box">
          <el-skeleton :rows="6" animated />
        </div>

        <div v-else-if="error" class="load-error">
          <span>{{ error }}</span>
          <el-button size="small" @click="loadSubjects">重新加载</el-button>
        </div>

        <template v-else>
          <div class="summary-row">
            <div class="summary-copy">
              <span class="summary-eyebrow">当前方向</span>
              <h2>{{ activeSubject?.subject.name || '-' }}</h2>
              <p>{{ activeSubject?.subject.description || '按路线顺序学习课程，学完手动标记已学。' }}</p>
            </div>
            <div class="summary-stats">
              <div class="summary-stat">
                <b>{{ activeSubject?.course_count ?? 0 }}</b>
                <span>路线课程</span>
              </div>
              <div class="summary-stat">
                <b>{{ totalLearned }}</b>
                <span>已学课程</span>
              </div>
              <div class="summary-stat">
                <b>{{ activeSubject?.progress_percent ?? 0 }}%</b>
                <span>完成度</span>
              </div>
            </div>
          </div>

          <div v-if="routes.length === 0" class="empty-panel">
            <div class="empty-icon">🧭</div>
            <h3>该学科暂无学习路线</h3>
            <p>可以切换到其他有路线的学科，或先到题库中心按阶段练习。</p>
            <router-link to="/question-bank">
              <el-button type="primary" plain>去题库中心</el-button>
            </router-link>
          </div>

          <section v-for="route in routes" :key="route.id" class="route-card">
            <header class="route-head">
              <div class="route-title-wrap">
                <div class="route-title-row">
                  <h2>{{ route.name }}</h2>
                  <el-tag size="small" effect="plain">{{ difficultyLabel(route.difficulty) }}</el-tag>
                </div>
                <p>{{ route.description || '按顺序完成路线课程，逐步建立完整知识体系。' }}</p>
              </div>
              <div class="route-progress">
                <b>{{ route.progress_percent }}%</b>
                <span>已学 {{ route.learned_course_count }} / {{ route.course_count }} 门</span>
              </div>
            </header>
            <div class="progress-track">
              <div class="progress-fill" :style="{ width: `${route.progress_percent}%` }" />
            </div>

            <div v-if="route.courses.length" class="course-list">
              <article
                v-for="(course, index) in route.courses"
                :key="course.id"
                class="course-row"
                :class="{ learned: course.learned }"
              >
                <div class="course-order">{{ String(index + 1).padStart(2, '0') }}</div>
                <div class="course-cover">
                  <span class="cover-fallback">▶</span>
                  <img
                    v-if="course.cover_url"
                    :src="course.cover_url"
                    :alt="course.title"
                    loading="lazy"
                    @error="onCoverError"
                  />
                  <span v-if="course.learned" class="cover-badge">✓</span>
                </div>
                <div class="course-main">
                  <div class="course-title-row">
                    <h3>{{ course.title }}</h3>
                    <el-tag v-if="course.learned" size="small" type="success" effect="light">已学</el-tag>
                  </div>
                  <div class="course-meta">
                    <span>{{ course.up_name || 'UP 主未填写' }}</span>
                    <span v-if="course.duration_text">· {{ course.duration_text }}</span>
                    <span v-if="course.learned_at" class="learned-time">
                      · 标记于 {{ new Date(course.learned_at).toLocaleDateString('zh-CN') }}
                    </span>
                  </div>
                </div>
                <div class="course-actions">
                  <el-button size="small" @click="goLearn(course)">去学习</el-button>
                  <el-button
                    size="small"
                    :type="course.learned ? 'success' : 'primary'"
                    plain
                    :loading="savingCourseId === course.id"
                    @click="toggleLearned(course)"
                  >
                    {{ course.learned ? '已学 ✓' : '标记已学' }}
                  </el-button>
                </div>
              </article>
            </div>
            <div v-else class="route-empty">该路线暂未配置课程</div>
          </section>

          <div class="learning-note">
            学习足迹只记录你点击课程的时间，不计入学习天数；「已学」由你手动标记，标记前请确认已完成课程视频，
            取消标记后路线完成度会同步回退。
          </div>
        </template>
      </div>
    </template>
  </PageContainer>
  </WorkspaceShell>
</template>

<style scoped>
.learning-page {
  padding-bottom: 10px;
}
.subject-bar {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 20px;
}
.subject-chip {
  min-width: 0;
  text-align: left;
  padding: 10px 14px;
  border: 1px solid #e7eaf2;
  border-radius: 12px;
  background: #fff;
  cursor: pointer;
  transition: border-color 0.16s ease, background 0.16s ease, box-shadow 0.16s ease;
}
.subject-chip:hover {
  border-color: #c7d2fe;
  box-shadow: 0 4px 12px rgba(79, 70, 229, 0.08);
}
.subject-chip.active {
  background: var(--ys-primary-soft);
  border-color: #c7d2fe;
}
.subject-name {
  display: block;
  color: var(--ys-text);
  font-size: 13px;
  font-weight: 650;
  white-space: nowrap;
}
.subject-meta {
  display: block;
  margin-top: 3px;
  color: #9aa1b2;
  font-size: 11px;
  white-space: nowrap;
}
.subject-chip.active .subject-name {
  color: var(--ys-primary);
}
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
.summary-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  padding: 22px 24px;
  border: 1px solid #e9ecf3;
  border-radius: 16px;
  background: #fff;
}
.summary-copy {
  min-width: 0;
}
.summary-eyebrow {
  color: var(--ys-primary);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
}
.summary-copy h2 {
  margin-top: 6px;
  font-size: 22px;
}
.summary-copy p {
  max-width: 640px;
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.7;
}
.summary-stats {
  display: flex;
  gap: 10px;
  flex: 0 0 auto;
}
.summary-stat {
  min-width: 84px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8f9fc;
  text-align: center;
}
.summary-stat b {
  display: block;
  font-size: 19px;
  color: var(--ys-text);
}
.summary-stat span {
  color: #9aa1b2;
  font-size: 11px;
}
.route-card {
  margin-top: 18px;
  padding: 22px 24px 18px;
  border: 1px solid #e9ecf3;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 2px 10px rgba(31, 45, 61, 0.03);
}
.route-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.route-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.route-title-row h2 {
  font-size: 18px;
}
.route-head p {
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.7;
}
.route-progress {
  flex: 0 0 auto;
  text-align: right;
}
.route-progress b {
  display: block;
  color: var(--ys-primary);
  font-size: 22px;
}
.route-progress span {
  color: #9aa1b2;
  font-size: 11px;
}
.progress-track {
  height: 7px;
  margin: 14px 0 4px;
  overflow: hidden;
  border-radius: 999px;
  background: #eef0f7;
}
.progress-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #6366f1, #a78bfa);
  transition: width 0.3s ease;
}
.course-list {
  margin-top: 12px;
}
.course-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 13px 0;
  border-bottom: 1px dashed #edf0f5;
}
.course-row:last-child {
  border-bottom: 0;
}
.course-order {
  width: 26px;
  flex: 0 0 26px;
  color: #b0b6c5;
  font-size: 11px;
  font-weight: 700;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}
.course-cover {
  position: relative;
  width: 92px;
  height: 58px;
  flex: 0 0 92px;
  overflow: hidden;
  border-radius: 9px;
  background: linear-gradient(135deg, #e0e7ff, #ede9fe);
}
.course-cover img {
  position: relative;
  z-index: 1;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.cover-fallback {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  color: #8b93a7;
  font-size: 16px;
}
.cover-badge {
  position: absolute;
  z-index: 2;
  right: 5px;
  bottom: 5px;
  width: 18px;
  height: 18px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: #059669;
  color: #fff;
  font-size: 10px;
}
.course-main {
  flex: 1;
  min-width: 0;
}
.course-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.course-title-row h3 {
  overflow: hidden;
  color: var(--ys-text);
  font-size: 13.5px;
  font-weight: 600;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.course-meta {
  margin-top: 4px;
  color: #9aa1b2;
  font-size: 11.5px;
}
.learned-time {
  color: #059669;
}
.course-actions {
  display: flex;
  gap: 8px;
  flex: 0 0 auto;
}
.course-row.learned .course-title-row h3 {
  color: #6b7280;
}
.route-empty {
  padding: 28px;
  text-align: center;
  color: #9aa1b2;
  font-size: 12.5px;
}
.empty-panel {
  margin-top: 18px;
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
.empty-panel h3 {
  font-size: 17px;
}
.empty-panel p {
  margin: 7px auto 16px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.learning-note {
  margin-top: 18px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #f7f8fc;
  color: #8b93a7;
  font-size: 11.5px;
  line-height: 1.7;
}
@media (max-width: 1100px) {
  .subject-bar {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
@media (max-width: 820px) {
  .subject-bar {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .summary-row {
    align-items: flex-start;
    flex-direction: column;
  }
  .summary-stats {
    width: 100%;
  }
  .summary-stat {
    flex: 1;
  }
  .route-head {
    flex-direction: column;
    gap: 8px;
  }
  .route-progress {
    text-align: left;
  }
  .course-row {
    align-items: flex-start;
    flex-wrap: wrap;
  }
  .course-actions {
    width: 100%;
    padding-left: 132px;
  }
}
@media (max-width: 560px) {
  .course-cover {
    width: 74px;
    height: 48px;
    flex-basis: 74px;
  }
  .course-actions {
    padding-left: 0;
  }
  .route-card {
    padding: 18px;
  }
}
</style>
