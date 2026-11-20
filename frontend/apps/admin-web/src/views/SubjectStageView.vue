<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { ArrowDown, ArrowUp } from '@element-plus/icons-vue';
import PageContainer from '@/components/PageContainer.vue';
import {
  createAdminStage,
  deleteAdminStage,
  listAdminStages,
  listAdminSubjects,
  reorderAdminStages,
  reorderAdminSubjects,
  updateAdminStage,
  updateAdminSubject,
  type StageAdmin,
  type SubjectAdmin,
} from '@/api';

const subjects = ref<SubjectAdmin[]>([]);
const currentId = ref('');
const stages = ref<StageAdmin[]>([]);
const loading = ref(false);
const stageLoading = ref(false);

const subjectDialogVisible = ref(false);
const subjectSaving = ref(false);
const subjectForm = reactive({
  id: '',
  name: '',
  description: '',
  sort_order: 1,
});

const stageDialogVisible = ref(false);
const stageMode = ref<'create' | 'edit'>('create');
const stageSaving = ref(false);
const stageForm = reactive({
  id: '',
  name: '',
  description: '',
  sort_order: 1,
});

const currentSubject = computed(
  () => subjects.value.find((subject) => subject.id === currentId.value) ?? null,
);
const currentIndex = computed(
  () => subjects.value.findIndex((subject) => subject.id === currentId.value),
);

async function loadSubjects() {
  loading.value = true;
  try {
    subjects.value = await listAdminSubjects();
    if (!subjects.value.some((subject) => subject.id === currentId.value)) {
      currentId.value = subjects.value[0]?.id ?? '';
    }
    await loadStages();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载学科失败');
  } finally {
    loading.value = false;
  }
}

async function loadStages() {
  if (!currentId.value) {
    stages.value = [];
    return;
  }
  stageLoading.value = true;
  try {
    stages.value = await listAdminStages(currentId.value);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载阶段失败');
  } finally {
    stageLoading.value = false;
  }
}

function selectSubject(subject: SubjectAdmin) {
  if (subject.id === currentId.value) return;
  currentId.value = subject.id;
  void loadStages();
}

async function moveSubject(delta: number) {
  const index = currentIndex.value;
  const target = index + delta;
  if (index < 0 || target < 0 || target >= subjects.value.length) return;
  const ids = subjects.value.map((subject) => subject.id);
  [ids[index], ids[target]] = [ids[target], ids[index]];
  try {
    await reorderAdminSubjects(ids);
    await loadSubjects();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '调整排序失败');
  }
}

function openSubjectEdit() {
  if (!currentSubject.value) return;
  Object.assign(subjectForm, {
    id: currentSubject.value.id,
    name: currentSubject.value.name,
    description: currentSubject.value.description ?? '',
    sort_order: currentSubject.value.sort_order,
  });
  subjectDialogVisible.value = true;
}

async function saveSubject() {
  if (!subjectForm.id) return;
  subjectSaving.value = true;
  try {
    await updateAdminSubject(subjectForm.id, {
      description: subjectForm.description || undefined,
      sort_order: subjectForm.sort_order,
    });
    ElMessage.success('学科已更新');
    subjectDialogVisible.value = false;
    await loadSubjects();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    subjectSaving.value = false;
  }
}

function openStageCreate() {
  if (!currentSubject.value) return;
  stageMode.value = 'create';
  const nextSort = stages.value.length
    ? Math.max(...stages.value.map((stage) => stage.sort_order)) + 1
    : 1;
  Object.assign(stageForm, {
    id: '',
    name: '',
    description: '',
    sort_order: nextSort,
  });
  stageDialogVisible.value = true;
}

function openStageEdit(stage: StageAdmin) {
  stageMode.value = 'edit';
  Object.assign(stageForm, {
    id: stage.id,
    name: stage.name,
    description: stage.description ?? '',
    sort_order: stage.sort_order,
  });
  stageDialogVisible.value = true;
}

async function saveStage() {
  if (!stageForm.name.trim()) {
    ElMessage.warning('请输入阶段名称');
    return;
  }
  stageSaving.value = true;
  try {
    const payload = {
      name: stageForm.name.trim(),
      description: stageForm.description || undefined,
      sort_order: stageForm.sort_order,
    };
    if (stageMode.value === 'create') {
      await createAdminStage(currentId.value, payload);
    } else {
      await updateAdminStage(stageForm.id, payload);
    }
    ElMessage.success('阶段已保存');
    stageDialogVisible.value = false;
    await loadSubjects();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    stageSaving.value = false;
  }
}

async function removeStage(stage: StageAdmin) {
  try {
    await ElMessageBox.confirm(`确定删除阶段「${stage.name}」吗？`, '删除阶段', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    });
  } catch {
    return;
  }
  try {
    await deleteAdminStage(stage.id);
    ElMessage.success('阶段已删除');
    await loadSubjects();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败');
  }
}

async function moveStage(delta: number, index: number) {
  const target = index + delta;
  if (target < 0 || target >= stages.value.length) return;
  const ids = stages.value.map((stage) => stage.id);
  [ids[index], ids[target]] = [ids[target], ids[index]];
  try {
    await reorderAdminStages(currentId.value, ids);
    await loadStages();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '调整排序失败');
  }
}

onMounted(() => {
  void loadSubjects();
});
</script>

<template>
  <PageContainer title="学科与阶段" description="维护 8 个固定学科与阶段结构（A03）">
    <div v-loading="loading" class="subject-page">
      <div class="subject-tabs">
        <button
          v-for="(subject, index) in subjects"
          :key="subject.id"
          type="button"
          class="subject-tab"
          :class="{ active: subject.id === currentId }"
          @click="selectSubject(subject)"
        >
          <span class="tab-index">{{ String(index + 1).padStart(2, '0') }}</span>
          <span class="tab-name">{{ subject.name }}</span>
          <span class="tab-count">{{ subject.stage_count }}</span>
        </button>
      </div>

      <el-card shadow="never" class="stage-card">
        <div class="stage-head">
          <div class="stage-heading">
            <div class="stage-title-row">
              <h3>{{ currentSubject?.name ?? '学科' }}</h3>
              <el-tag size="small" type="info" effect="plain">固定学科</el-tag>
            </div>
            <p class="stage-desc">{{ currentSubject?.description || '暂无简介' }}</p>
            <div class="subject-stats">
              <span class="stat-chip">阶段 <b>{{ currentSubject?.stage_count ?? 0 }}</b></span>
              <span class="stat-chip">
                已上架题目 <b>{{ currentSubject?.published_question_count ?? 0 }}</b>
              </span>
              <span class="stat-chip">
                已上架面试题 <b>{{ currentSubject?.published_interview_question_count ?? 0 }}</b>
              </span>
            </div>
          </div>
          <div class="stage-actions">
            <el-button
              :disabled="currentIndex <= 0"
              title="上移学科"
              @click="moveSubject(-1)"
            >
              <el-icon><ArrowUp /></el-icon>
            </el-button>
            <el-button
              :disabled="currentIndex >= subjects.length - 1"
              title="下移学科"
              @click="moveSubject(1)"
            >
              <el-icon><ArrowDown /></el-icon>
            </el-button>
            <el-button @click="openSubjectEdit">编辑学科</el-button>
            <el-button type="primary" @click="openStageCreate">新增阶段</el-button>
          </div>
        </div>

        <el-table
          v-loading="stageLoading"
          :data="stages"
          stripe
          empty-text="该学科暂无阶段，点击右上角「新增阶段」"
        >
          <el-table-column label="排序" width="70" align="center">
            <template #default="{ row }">{{ row.sort_order }}</template>
          </el-table-column>
          <el-table-column prop="name" label="阶段名称" min-width="160" />
          <el-table-column label="说明" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">{{ row.description || '-' }}</template>
          </el-table-column>
          <el-table-column prop="published_question_count" label="已上架题目" width="110" align="center" />
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row, $index }">
              <el-button link type="primary" @click="openStageEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="removeStage(row)">删除</el-button>
              <el-button link :disabled="$index === 0" @click="moveStage(-1, $index)">上移</el-button>
              <el-button
                link
                :disabled="$index === stages.length - 1"
                @click="moveStage(1, $index)"
              >
                下移
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </div>

    <el-dialog v-model="subjectDialogVisible" title="编辑学科" width="460px">
      <el-form label-width="80px">
        <el-form-item label="学科名称">
          <el-input v-model="subjectForm.name" disabled />
        </el-form-item>
        <el-form-item label="简介">
          <el-input
            v-model="subjectForm.description"
            type="textarea"
            :rows="4"
            placeholder="请输入学科简介"
          />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="subjectForm.sort_order" :min="1" :max="subjects.length" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="subjectDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="subjectSaving" @click="saveSubject">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="stageDialogVisible"
      :title="stageMode === 'create' ? '新增阶段' : '编辑阶段'"
      width="460px"
    >
      <el-form label-width="80px">
        <el-form-item label="阶段名称">
          <el-input v-model="stageForm.name" placeholder="1—100 个字符" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="stageForm.description" type="textarea" :rows="3" placeholder="选填" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="stageForm.sort_order" :min="1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="stageDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="stageSaving" @click="saveStage">保存</el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
.subject-page {
  max-width: 1100px;
  margin: 0 auto;
}
.subject-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 16px;
}
.subject-tab {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-radius: 10px;
  border: 1px solid #ebeef5;
  background: #fff;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.16s ease;
}
.subject-tab:hover {
  border-color: #b3d8ff;
  box-shadow: 0 4px 12px rgba(22, 119, 255, 0.08);
}
.subject-tab.active {
  border-color: #1677ff;
  background: linear-gradient(135deg, #1677ff, #409eff);
  box-shadow: 0 6px 16px rgba(22, 119, 255, 0.26);
}
.tab-index {
  width: 24px;
  height: 24px;
  border-radius: 7px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  font-weight: 700;
  color: #1677ff;
  background: #e8f3ff;
}
.subject-tab.active .tab-index {
  color: #fff;
  background: rgba(255, 255, 255, 0.22);
}
.tab-name {
  font-size: 13px;
  color: #303133;
  white-space: nowrap;
}
.subject-tab.active .tab-name {
  color: #fff;
  font-weight: 600;
}
.tab-count {
  font-size: 11px;
  color: #909399;
  background: #f0f2f5;
  border-radius: 10px;
  padding: 1px 7px;
}
.subject-tab.active .tab-count {
  color: #fff;
  background: rgba(255, 255, 255, 0.22);
}
.stage-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 16px;
  margin-bottom: 8px;
  border-bottom: 1px solid #f0f2f5;
}
.stage-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.stage-title-row h3 {
  margin: 0;
  font-size: 17px;
  color: #1f2329;
}
.stage-desc {
  margin: 6px 0 0;
  font-size: 13px;
  color: #909399;
}
.subject-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}
.stat-chip {
  padding: 2px 10px;
  border-radius: 999px;
  background: #f5f7fa;
  font-size: 12px;
  color: #606266;
}
.stat-chip b {
  color: #1677ff;
  margin-left: 2px;
}
.stage-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}
@media (max-width: 1024px) {
  .stage-head {
    flex-direction: column;
  }
}
</style>
