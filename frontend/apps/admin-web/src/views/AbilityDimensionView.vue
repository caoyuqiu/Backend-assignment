<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import PageContainer from '@/components/PageContainer.vue';
import {
  listAdminAbilityDimensions,
  updateAdminAbilityDimension,
  type AbilityDimensionAdmin,
  type AbilityDimensionPayload,
} from '@/api';

const dimensions = ref<AbilityDimensionAdmin[]>([]);
const loading = ref(false);

const dialogVisible = ref(false);
const saving = ref(false);
const form = reactive({
  id: '',
  name: '',
  description: '',
  color: '#409eff',
});
const code = ref('');
const sortOrder = ref(0);

async function load() {
  loading.value = true;
  try {
    dimensions.value = await listAdminAbilityDimensions();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载能力维度失败');
  } finally {
    loading.value = false;
  }
}

function openEdit(dimension: AbilityDimensionAdmin) {
  form.id = dimension.id;
  form.name = dimension.name;
  form.description = dimension.description ?? '';
  form.color = dimension.color;
  code.value = dimension.code;
  sortOrder.value = dimension.sort_order;
  dialogVisible.value = true;
}

async function submit() {
  if (!form.name.trim()) {
    ElMessage.warning('请输入维度名称');
    return;
  }
  if (!/^#[0-9a-fA-F]{6}$/.test(form.color)) {
    ElMessage.warning('请选择合法颜色');
    return;
  }
  saving.value = true;
  try {
    const payload: AbilityDimensionPayload = {
      name: form.name.trim(),
      description: form.description.trim() || undefined,
      color: form.color,
    };
    await updateAdminAbilityDimension(form.id, payload);
    ElMessage.success('能力维度已更新');
    dialogVisible.value = false;
    void load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

onMounted(load);
</script>

<template>
  <PageContainer title="能力维度" description="维护全局 6 个能力维度的名称、描述与颜色（A09）">
    <div class="notice">
      能力维度固定 6 个，所有学科共用；不可新增、删除或调整顺序，仅可编辑名称、描述和颜色。
    </div>

    <div v-loading="loading" class="dimension-grid">
      <div
        v-for="dimension in dimensions"
        :key="dimension.id"
        class="dimension-card"
        :style="{ '--accent': dimension.color }"
      >
        <div class="card-head">
          <span class="color-dot" />
          <div class="title-block">
            <div class="name">{{ dimension.name }}</div>
            <div class="code">{{ dimension.code }}</div>
          </div>
          <el-button v-permission="'ability_dimension.manage'" link type="primary" @click="openEdit(dimension)">
            编辑
          </el-button>
        </div>
        <p class="description">{{ dimension.description || '暂无描述' }}</p>
        <div class="stats">
          <div class="stat">
            <strong>{{ dimension.question_count }}</strong>
            <span>刷题标注</span>
          </div>
          <div class="stat">
            <strong>{{ dimension.interview_question_count }}</strong>
            <span>面试题标注</span>
          </div>
          <div class="stat">
            <strong>{{ dimension.sort_order }}</strong>
            <span>固定排序</span>
          </div>
        </div>
      </div>
      <el-empty v-if="!loading && dimensions.length === 0" description="暂无能力维度数据" class="empty" />
    </div>

    <el-dialog v-model="dialogVisible" title="编辑能力维度" width="520px">
      <el-form label-width="90px">
        <el-form-item label="维度编码">
          <el-input :model-value="code" disabled />
        </el-form-item>
        <el-form-item label="维度名称">
          <el-input v-model="form.name" maxlength="50" show-word-limit placeholder="请输入维度名称" />
        </el-form-item>
        <el-form-item label="维度描述">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="请输入维度描述"
          />
        </el-form-item>
        <el-form-item label="维度颜色">
          <div class="color-row">
            <el-color-picker v-model="form.color" />
            <el-input v-model="form.color" style="width: 140px" maxlength="7" />
            <span class="color-preview" :style="{ background: form.color }" />
          </div>
        </el-form-item>
        <el-form-item label="固定排序">
          <el-input :model-value="String(sortOrder)" disabled />
        </el-form-item>
        <div class="form-hint">编码和排序由系统固定，不可修改。</div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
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
.dimension-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  min-height: 120px;
}
.dimension-card {
  position: relative;
  padding: 18px 18px 16px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid #ebeef5;
  border-top: 4px solid var(--accent);
  box-shadow: 0 2px 10px rgba(31, 45, 61, 0.04);
  overflow: hidden;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}
.dimension-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 22px rgba(31, 45, 61, 0.1);
}
.dimension-card::after {
  content: '';
  position: absolute;
  right: -40px;
  top: -40px;
  width: 120px;
  height: 120px;
  border-radius: 50%;
  background: var(--accent);
  opacity: 0.06;
}
.card-head {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}
.color-dot {
  width: 12px;
  height: 12px;
  margin-top: 5px;
  border-radius: 50%;
  background: var(--accent);
  box-shadow: 0 0 0 4px color-mix(in srgb, var(--accent) 14%, transparent);
  flex: 0 0 12px;
}
.title-block {
  flex: 1;
  min-width: 0;
}
.name {
  font-size: 17px;
  font-weight: 600;
  color: #1f2d3d;
}
.code {
  margin-top: 2px;
  font-size: 12px;
  color: #a0a8b8;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}
.description {
  min-height: 42px;
  margin: 14px 0 16px;
  font-size: 13px;
  line-height: 1.6;
  color: #606c80;
}
.stats {
  display: flex;
  gap: 8px;
  padding-top: 14px;
  border-top: 1px dashed #eef0f4;
}
.stat {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.stat strong {
  font-size: 20px;
  color: #1f2d3d;
  font-weight: 650;
}
.stat span {
  font-size: 12px;
  color: #909399;
}
.empty {
  grid-column: 1 / -1;
}
.form-hint {
  padding-left: 90px;
  font-size: 12px;
  color: #909399;
}
.color-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.color-preview {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  border: 1px solid #e4e7ed;
}
@media (max-width: 1280px) {
  .dimension-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 768px) {
  .dimension-grid {
    grid-template-columns: 1fr;
  }
}
</style>
