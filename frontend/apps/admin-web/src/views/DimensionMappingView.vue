<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Plus } from '@element-plus/icons-vue';
import PageContainer from '@/components/PageContainer.vue';
import {
  createAdminDimensionMapping,
  deleteAdminDimensionMapping,
  listAdminCourses,
  listAdminDimensionMappings,
  listAdminStages,
  listAdminSubjects,
  listPublicDimensions,
  updateAdminDimensionMappingOrder,
  type CourseAdmin,
  type DimensionMapping,
  type DimensionMappingStatus,
  type DimensionOption,
  type StageAdmin,
  type SubjectAdmin,
} from '@/api';
import { MAPPING_TARGET_LABEL, dictLabel } from '@/utils/format';

const dimensions = ref<DimensionOption[]>([]);
const statuses = ref<DimensionMappingStatus[]>([]);
const items = ref<DimensionMapping[]>([]);
const loading = ref(false);

const filters = reactive({
  dimension_id: '',
  target_type: '' as '' | 'stage' | 'course',
});

const subjects = ref<SubjectAdmin[]>([]);
const dialogVisible = ref(false);
const saving = ref(false);
const targetLoading = ref(false);
const dialogStages = ref<StageAdmin[]>([]);
const dialogCourses = ref<CourseAdmin[]>([]);
const form = reactive({
  dimension_id: '',
  target_type: 'stage' as 'stage' | 'course',
  subject_id: '',
  target_id: '',
  sort_order: undefined as number | undefined,
});

const orderVisible = ref(false);
const orderSaving = ref(false);
const orderTarget = ref<DimensionMapping | null>(null);
const orderValue = ref(0);

const configuredCount = computed(() => statuses.value.filter((item) => item.configured).length);
const currentTargets = computed(() =>
  form.target_type === 'stage' ? dialogStages.value : dialogCourses.value,
);

async function loadDimensions() {
  try {
    dimensions.value = await listPublicDimensions();
  } catch {
    dimensions.value = [];
  }
}

async function loadSubjects() {
  try {
    subjects.value = await listAdminSubjects();
  } catch {
    subjects.value = [];
  }
}

async function load() {
  loading.value = true;
  try {
    const data = await listAdminDimensionMappings({
      dimension_id: filters.dimension_id || undefined,
      target_type: filters.target_type || undefined,
    });
    items.value = data.items;
    statuses.value = data.dimension_status;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载维度映射失败');
  } finally {
    loading.value = false;
  }
}

function selectDimension(dimensionId: string) {
  filters.dimension_id = filters.dimension_id === dimensionId ? '' : dimensionId;
  void load();
}

function resetFilters() {
  filters.dimension_id = '';
  filters.target_type = '';
  void load();
}

async function loadDialogTargets() {
  if (!form.subject_id) {
    dialogStages.value = [];
    dialogCourses.value = [];
    form.target_id = '';
    return;
  }
  targetLoading.value = true;
  try {
    if (form.target_type === 'stage') {
      dialogStages.value = await listAdminStages(form.subject_id);
      form.target_id = dialogStages.value[0]?.id ?? '';
    } else {
      const data = await listAdminCourses({
        subject_id: form.subject_id,
        page: 1,
        page_size: 100,
      });
      dialogCourses.value = data.items;
      form.target_id = dialogCourses.value[0]?.id ?? '';
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载映射目标失败');
    form.target_id = '';
  } finally {
    targetLoading.value = false;
  }
}

async function openCreate() {
  if (dimensions.value.length === 0) {
    await loadDimensions();
  }
  if (subjects.value.length === 0) {
    await loadSubjects();
  }
  Object.assign(form, {
    dimension_id: filters.dimension_id || dimensions.value[0]?.id || '',
    target_type: filters.target_type || 'stage',
    subject_id: subjects.value[0]?.id || '',
    target_id: '',
    sort_order: undefined,
  });
  dialogStages.value = [];
  dialogCourses.value = [];
  dialogVisible.value = true;
  await loadDialogTargets();
}

async function onTargetTypeChange() {
  form.target_id = '';
  await loadDialogTargets();
}

async function onSubjectChange() {
  form.target_id = '';
  await loadDialogTargets();
}

async function submit() {
  if (!form.dimension_id) {
    ElMessage.warning('请选择能力维度');
    return;
  }
  if (!form.subject_id) {
    ElMessage.warning('请选择学科');
    return;
  }
  if (!form.target_id) {
    ElMessage.warning('请选择映射目标');
    return;
  }
  saving.value = true;
  try {
    await createAdminDimensionMapping({
      dimension_id: form.dimension_id,
      target_type: form.target_type,
      target_id: form.target_id,
      sort_order: form.sort_order,
    });
    ElMessage.success('映射已新增');
    dialogVisible.value = false;
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '新增映射失败');
  } finally {
    saving.value = false;
  }
}

function openOrder(mapping: DimensionMapping) {
  orderTarget.value = mapping;
  orderValue.value = mapping.sort_order ?? 0;
  orderVisible.value = true;
}

async function submitOrder() {
  if (!orderTarget.value) return;
  orderSaving.value = true;
  try {
    await updateAdminDimensionMappingOrder(orderTarget.value.id, orderValue.value);
    ElMessage.success('排序已调整');
    orderVisible.value = false;
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '调整排序失败');
  } finally {
    orderSaving.value = false;
  }
}

async function remove(mapping: DimensionMapping) {
  try {
    await ElMessageBox.confirm(
      `确认删除该映射吗？删除后「${mapping.dimension_name ?? ''}」将不再推荐「${mapping.target_name ?? ''}」。`,
      '删除映射',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  try {
    await deleteAdminDimensionMapping(mapping.id);
    ElMessage.success('映射已删除');
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除映射失败');
  }
}

function targetTypeLabel(type: string) {
  return dictLabel(MAPPING_TARGET_LABEL, type);
}

onMounted(() => {
  void loadDimensions();
  void loadSubjects();
  void load();
});
</script>

<template>
  <PageContainer title="维度映射" description="维护能力维度到推荐阶段/课程的映射，供面试报告与能力中心推荐（A10）">
    <template #actions>
      <el-button v-permission="'dimension_mapping.manage'" type="primary" :icon="Plus" @click="openCreate">
        新增映射
      </el-button>
    </template>

    <div class="notice">
      系统不预置映射；未配置的维度只给通用建议，不推荐具体内容。已配置 {{ configuredCount }} / 6 个维度。
    </div>

    <div class="status-grid">
      <button
        v-for="status in statuses"
        :key="status.dimension_id"
        type="button"
        class="status-card"
        :class="{ active: filters.dimension_id === status.dimension_id, configured: status.configured }"
        @click="selectDimension(status.dimension_id)"
      >
        <div class="status-name">{{ status.dimension_name }}</div>
        <div class="status-meta">
          <el-tag :type="status.configured ? 'success' : 'info'" size="small" effect="light">
            {{ status.configured ? '已配置' : '未配置' }}
          </el-tag>
          <span>{{ status.mapping_count }} 条映射</span>
        </div>
      </button>
    </div>

    <el-card shadow="never">
      <div class="filter-row">
        <el-select v-model="filters.dimension_id" placeholder="全部维度" clearable style="width: 180px" @change="load">
          <el-option v-for="dimension in dimensions" :key="dimension.id" :label="dimension.name" :value="dimension.id" />
        </el-select>
        <el-select v-model="filters.target_type" placeholder="全部类型" clearable style="width: 150px" @change="load">
          <el-option label="阶段" value="stage" />
          <el-option label="课程" value="course" />
        </el-select>
        <el-button @click="resetFilters">重置筛选</el-button>
        <span class="muted">共 {{ items.length }} 条映射</span>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="items" stripe>
        <el-table-column label="能力维度" min-width="140">
          <template #default="{ row }">{{ row.dimension_name || '-' }}</template>
        </el-table-column>
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="row.target_type === 'stage' ? 'primary' : 'success'" size="small" effect="light">
              {{ targetTypeLabel(row.target_type) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="推荐目标" min-width="260" show-overflow-tooltip>
          <template #default="{ row }">{{ row.target_name || '目标已删除' }}</template>
        </el-table-column>
        <el-table-column label="学科" min-width="180">
          <template #default="{ row }">{{ row.subject_name || '-' }}</template>
        </el-table-column>
        <el-table-column prop="sort_order" label="排序" width="90" align="center" />
        <el-table-column label="操作" width="180" fixed="right" align="center" header-align="center">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button v-permission="'dimension_mapping.manage'" link type="primary" @click="openOrder(row)">
                调整顺序
              </el-button>
              <el-button v-permission="'dimension_mapping.manage'" link type="danger" @click="remove(row)">
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="尚未配置任何维度映射">
            <el-button v-permission="'dimension_mapping.manage'" type="primary" @click="openCreate">
              新增第一条映射
            </el-button>
          </el-empty>
        </template>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" title="新增维度映射" width="560px">
      <el-form label-width="95px">
        <el-form-item label="能力维度">
          <el-select v-model="form.dimension_id" placeholder="请选择能力维度" style="width: 100%">
            <el-option v-for="dimension in dimensions" :key="dimension.id" :label="dimension.name" :value="dimension.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标类型">
          <el-radio-group v-model="form.target_type" @change="onTargetTypeChange">
            <el-radio value="stage">阶段</el-radio>
            <el-radio value="course">课程</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="所属学科">
          <el-select v-model="form.subject_id" placeholder="请选择学科" style="width: 100%" @change="onSubjectChange">
            <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="form.target_type === 'stage' ? '推荐阶段' : '推荐课程'">
          <el-select
            v-model="form.target_id"
            :placeholder="form.target_type === 'stage' ? '请选择阶段' : '请选择课程'"
            :loading="targetLoading"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="target in currentTargets"
              :key="target.id"
              :label="'name' in target ? target.name : target.title"
              :value="target.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="排序值">
          <el-input-number v-model="form.sort_order" :min="0" :step="1" controls-position="right" />
          <span class="form-hint">留空自动排在末尾</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="orderVisible" title="调整映射顺序" width="420px">
      <div class="order-hint">
        {{ orderTarget?.dimension_name }} → {{ orderTarget?.target_name }}
      </div>
      <el-form label-width="80px">
        <el-form-item label="排序值">
          <el-input-number v-model="orderValue" :min="0" :step="1" controls-position="right" />
        </el-form-item>
      </el-form>
      <div class="form-hint">数值越小越靠前，同一维度内按排序值升序展示。</div>
      <template #footer>
        <el-button @click="orderVisible = false">取消</el-button>
        <el-button type="primary" :loading="orderSaving" @click="submitOrder">保存</el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
.notice {
  margin-bottom: 16px;
  padding: 10px 14px;
  border-radius: 8px;
  background: #f4f8ff;
  border: 1px solid #d9e9ff;
  font-size: 13px;
  color: #4b5b76;
}
.status-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}
.status-card {
  padding: 14px;
  text-align: left;
  border-radius: 10px;
  border: 1px solid #ebeef5;
  background: #fff;
  cursor: pointer;
  transition: border-color 0.18s ease, box-shadow 0.18s ease, transform 0.18s ease;
}
.status-card:hover {
  transform: translateY(-1px);
  border-color: #c6d8f5;
  box-shadow: 0 6px 16px rgba(31, 45, 61, 0.08);
}
.status-card.active {
  border-color: #409eff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.12);
}
.status-name {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.status-meta {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  font-size: 12px;
  color: #909399;
}
.filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.filter-row :deep(.el-button + .el-button) {
  margin-left: 0;
}
.muted {
  margin-left: auto;
  font-size: 12px;
  color: #a8abb2;
}
.row-actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}
.row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
.form-hint {
  margin-left: 10px;
  font-size: 12px;
  color: #909399;
}
.order-hint {
  margin-bottom: 14px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f8fa;
  font-size: 13px;
  color: #303133;
}
@media (max-width: 1280px) {
  .status-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
@media (max-width: 768px) {
  .status-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
