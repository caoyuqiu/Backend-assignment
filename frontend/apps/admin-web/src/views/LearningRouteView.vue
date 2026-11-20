<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Plus } from '@element-plus/icons-vue';
import PageContainer from '@/components/PageContainer.vue';
import {
  createAdminRoute,
  deleteAdminRoute,
  getAdminRoute,
  listAdminCourses,
  listAdminRoutes,
  listAdminSubjects,
  setAdminRouteCourses,
  updateAdminRoute,
  type CourseAdmin,
  type LearningRouteAdmin,
  type RouteCourseAdmin,
  type SubjectAdmin,
} from '@/api';
import { DIFFICULTY_LABEL, dictLabel, formatDateTime } from '@/utils/format';

const subjects = ref<SubjectAdmin[]>([]);
const routes = ref<LearningRouteAdmin[]>([]);
const total = ref(0);
const loading = ref(false);

const filters = reactive({ subject_id: '', keyword: '' });
const query = reactive({ page: 1, page_size: 20 });

const routeDialogVisible = ref(false);
const routeDialogMode = ref<'create' | 'edit'>('create');
const saving = ref(false);
const routeForm = reactive({
  id: '',
  subject_id: '',
  name: '',
  difficulty: 'medium',
  description: '',
});

const drawerVisible = ref(false);
const currentRoute = ref<LearningRouteAdmin | null>(null);
const allCourses = ref<CourseAdmin[]>([]);
const selectedCourses = ref<RouteCourseAdmin[]>([]);
const courseSearch = ref('');
const availableLoading = ref(false);
const drawerSaving = ref(false);

const availableCourses = computed(() =>
  allCourses.value.filter(
    (course) => !selectedCourses.value.some((selected) => selected.id === course.id),
  ),
);

const filteredAvailable = computed(() => {
  const keyword = courseSearch.value.trim().toLowerCase();
  if (!keyword) return availableCourses.value;
  return availableCourses.value.filter((course) =>
    course.title.toLowerCase().includes(keyword),
  );
});

async function loadSubjects() {
  try {
    subjects.value = await listAdminSubjects();
  } catch {
    subjects.value = [];
  }
}

async function loadRoutes() {
  loading.value = true;
  try {
    const data = await listAdminRoutes({
      subject_id: filters.subject_id || undefined,
      keyword: filters.keyword || undefined,
      page: query.page,
      page_size: query.page_size,
    });
    routes.value = data.items;
    total.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载学习路线失败');
  } finally {
    loading.value = false;
  }
}

function search() {
  query.page = 1;
  void loadRoutes();
}

function reset() {
  filters.subject_id = '';
  filters.keyword = '';
  query.page = 1;
  void loadRoutes();
}

function onSizeChange() {
  query.page = 1;
  void loadRoutes();
}

function openCreate() {
  routeDialogMode.value = 'create';
  Object.assign(routeForm, {
    id: '',
    subject_id: filters.subject_id || subjects.value[0]?.id || '',
    name: '',
    difficulty: 'medium',
    description: '',
  });
  routeDialogVisible.value = true;
}

function openEdit(route: LearningRouteAdmin) {
  routeDialogMode.value = 'edit';
  Object.assign(routeForm, {
    id: route.id,
    subject_id: route.subject_id,
    name: route.name,
    difficulty: route.difficulty,
    description: route.description ?? '',
  });
  routeDialogVisible.value = true;
}

async function submitRoute() {
  if (routeDialogMode.value === 'create' && !routeForm.subject_id) {
    ElMessage.warning('请选择所属学科');
    return;
  }
  if (!routeForm.name.trim()) {
    ElMessage.warning('请输入路线名称');
    return;
  }
  if (!routeForm.difficulty) {
    ElMessage.warning('请选择难度');
    return;
  }
  saving.value = true;
  try {
    const base = {
      name: routeForm.name.trim(),
      difficulty: routeForm.difficulty,
      description: routeForm.description.trim() || undefined,
    };
    if (routeDialogMode.value === 'create') {
      await createAdminRoute({ ...base, subject_id: routeForm.subject_id });
    } else {
      await updateAdminRoute(routeForm.id, base);
    }
    ElMessage.success('保存成功');
    routeDialogVisible.value = false;
    await loadRoutes();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

async function deleteRoute(route: LearningRouteAdmin) {
  try {
    await ElMessageBox.confirm(
      `确定删除路线「${route.name}」吗？删除后学员端不再展示。`,
      '删除路线',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  try {
    await deleteAdminRoute(route.id);
    ElMessage.success('路线已删除');
    await loadRoutes();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败');
  }
}

async function openOrchestrate(route: LearningRouteAdmin) {
  drawerVisible.value = true;
  currentRoute.value = route;
  selectedCourses.value = [];
  allCourses.value = [];
  courseSearch.value = '';
  availableLoading.value = true;
  try {
    const [detail, coursePage] = await Promise.all([
      getAdminRoute(route.id),
      listAdminCourses({ subject_id: route.subject_id, page: 1, page_size: 100 }),
    ]);
    currentRoute.value = detail;
    selectedCourses.value = [...detail.courses];
    allCourses.value = coursePage.items;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载路线课程失败');
    drawerVisible.value = false;
  } finally {
    availableLoading.value = false;
  }
}

function addCourse(course: CourseAdmin) {
  if (selectedCourses.value.some((item) => item.id === course.id)) return;
  selectedCourses.value.push({
    id: course.id,
    title: course.title,
    bilibili_url: course.bilibili_url,
    up_name: course.up_name,
    duration_text: course.duration_text,
    cover_url: course.cover_url,
    subject_ids: course.subject_ids,
    subject_names: course.subject_names,
    sort_order: selectedCourses.value.length + 1,
  });
}

function removeSelected(index: number) {
  selectedCourses.value.splice(index, 1);
}

function moveSelected(index: number, delta: number) {
  const target = index + delta;
  if (target < 0 || target >= selectedCourses.value.length) return;
  const list = selectedCourses.value;
  [list[index], list[target]] = [list[target], list[index]];
}

async function saveCourses() {
  if (!currentRoute.value) return;
  drawerSaving.value = true;
  try {
    await setAdminRouteCourses(currentRoute.value.id, selectedCourses.value.map((course) => course.id));
    ElMessage.success('课程编排已保存');
    drawerVisible.value = false;
    await loadRoutes();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    drawerSaving.value = false;
  }
}

function difficultyTagType(difficulty: string): 'success' | 'warning' | 'danger' {
  if (difficulty === 'easy') return 'success';
  if (difficulty === 'hard') return 'danger';
  return 'warning';
}

onMounted(() => {
  void loadSubjects();
  void loadRoutes();
});
</script>

<template>
  <PageContainer title="学习路线" description="按学科编排课程顺序，供学员端学习（A08）">
    <template #actions>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建路线</el-button>
    </template>

    <el-card shadow="never">
      <div class="filter-row">
        <el-select v-model="filters.subject_id" placeholder="全部学科" clearable style="width: 200px">
          <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
        </el-select>
        <el-input
          v-model="filters.keyword"
          placeholder="路线名称"
          clearable
          style="width: 220px"
          @keyup.enter="search"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="muted">共 {{ total }} 条路线</span>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="routes" stripe>
        <el-table-column prop="name" label="路线名称" min-width="180" />
        <el-table-column prop="subject_name" label="学科" min-width="150" />
        <el-table-column label="难度" width="90">
          <template #default="{ row }">
            <el-tag :type="difficultyTagType(row.difficulty)" effect="light">
              {{ dictLabel(DIFFICULTY_LABEL, row.difficulty) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="course_count" label="课程数" width="90" align="center" />
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.updated_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openOrchestrate(row)">编排课程</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="deleteRoute(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.page_size"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadRoutes"
          @size-change="onSizeChange"
        />
      </div>
    </el-card>

    <el-dialog
      v-model="routeDialogVisible"
      :title="routeDialogMode === 'create' ? '新建学习路线' : '编辑学习路线'"
      width="520px"
    >
      <el-form label-width="90px">
        <el-form-item label="所属学科">
          <el-select
            v-model="routeForm.subject_id"
            :disabled="routeDialogMode === 'edit'"
            placeholder="请选择学科"
            style="width: 100%"
          >
            <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
          </el-select>
          <div v-if="routeDialogMode === 'edit'" class="form-hint">所属学科不可变更</div>
        </el-form-item>
        <el-form-item label="路线名称">
          <el-input v-model="routeForm.name" maxlength="100" show-word-limit placeholder="请输入路线名称" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="routeForm.difficulty" style="width: 100%">
            <el-option label="简单" value="easy" />
            <el-option label="中等" value="medium" />
            <el-option label="困难" value="hard" />
          </el-select>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="routeForm.description" type="textarea" :rows="3" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="routeDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRoute">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer
      v-model="drawerVisible"
      :title="`编排课程 · ${currentRoute?.name ?? ''}`"
      size="920px"
    >
      <div v-loading="availableLoading" class="orchestrate">
        <div class="panel">
          <div class="panel-head">
            <span>可选课程（{{ currentRoute?.subject_name ?? '' }}）</span>
            <el-input
              v-model="courseSearch"
              placeholder="搜索课程"
              clearable
              size="small"
              style="width: 180px"
            />
          </div>
          <div class="course-list">
            <div v-for="course in filteredAvailable" :key="course.id" class="course-item">
              <div class="course-main">
                <div class="course-title">{{ course.title }}</div>
                <div class="course-meta">
                  <span>{{ course.duration_text || '暂无时长' }}</span>
                  <el-tag
                    v-for="name in course.subject_names"
                    :key="name"
                    size="small"
                    effect="plain"
                    class="subject-tag"
                  >
                    {{ name }}
                  </el-tag>
                </div>
              </div>
              <el-button size="small" type="primary" plain @click="addCourse(course)">添加</el-button>
            </div>
            <el-empty v-if="filteredAvailable.length === 0" description="没有可添加的课程" />
          </div>
        </div>

        <div class="panel">
          <div class="panel-head">
            <span>已选课程（{{ selectedCourses.length }}）</span>
          </div>
          <div class="course-list">
            <div v-for="(course, index) in selectedCourses" :key="course.id" class="course-item selected">
              <span class="order">{{ index + 1 }}</span>
              <div class="course-main">
                <div class="course-title">{{ course.title }}</div>
                <div class="course-meta">
                  <span>{{ course.duration_text || '暂无时长' }}</span>
                </div>
              </div>
              <div class="ops">
                <el-button link :disabled="index === 0" @click="moveSelected(index, -1)">上移</el-button>
                <el-button
                  link
                  :disabled="index === selectedCourses.length - 1"
                  @click="moveSelected(index, 1)"
                >
                  下移
                </el-button>
                <el-button link type="danger" @click="removeSelected(index)">移除</el-button>
              </div>
            </div>
            <el-empty v-if="selectedCourses.length === 0" description="还没有选择课程" />
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="drawerSaving" @click="saveCourses">保存编排</el-button>
      </template>
    </el-drawer>
  </PageContainer>
</template>

<style scoped>
.filter-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
.muted {
  margin-left: auto;
  font-size: 12px;
  color: #a8abb2;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.form-hint {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}
.orchestrate {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  height: 100%;
}
.panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
  border: 1px solid #f0f2f5;
  border-radius: 12px;
  background: #fafbfc;
  padding: 12px;
}
.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
  font-weight: 600;
  color: #1f2329;
  font-size: 14px;
}
.course-list {
  flex: 1;
  overflow-y: auto;
  max-height: 58vh;
}
.course-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  margin-bottom: 8px;
  border-radius: 10px;
  border: 1px solid #ebeef5;
  background: #fff;
}
.course-item.selected {
  border-color: #b3d8ff;
  background: #f5faff;
}
.course-main {
  flex: 1;
  min-width: 0;
}
.course-title {
  font-size: 13px;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.course-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}
.subject-tag {
  margin-left: 2px;
}
.order {
  width: 24px;
  height: 24px;
  flex: 0 0 24px;
  border-radius: 7px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #1677ff;
  background: #e8f3ff;
}
.ops {
  display: flex;
  flex-shrink: 0;
}
@media (max-width: 1024px) {
  .orchestrate {
    grid-template-columns: 1fr;
  }
  .course-list {
    max-height: 32vh;
  }
}
</style>
