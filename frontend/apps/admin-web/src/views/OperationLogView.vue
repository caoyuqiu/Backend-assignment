<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import PageContainer from '@/components/PageContainer.vue';
import { getOperationLog, listOperationLogs, type OperationLog } from '@/api';
import { RESULT_LABEL, ROLE_LABEL, dictLabel, formatDateTime } from '@/utils/format';

const loading = ref(false);
const rows = ref<OperationLog[]>([]);
const total = ref(0);

const filters = reactive({ action_type: '', object_type: '', result: '' });
const dateRange = ref<[string, string] | null>(null);
const query = reactive({ page: 1, page_size: 20 });

const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<OperationLog | null>(null);
const detailJson = computed(() =>
  detail.value?.detail ? JSON.stringify(detail.value.detail, null, 2) : '无',
);

async function load() {
  loading.value = true;
  try {
    const data = await listOperationLogs({
      action_type: filters.action_type || undefined,
      object_type: filters.object_type || undefined,
      result: filters.result || undefined,
      date_from: dateRange.value?.[0],
      date_to: dateRange.value?.[1],
      page: query.page,
      page_size: query.page_size,
    });
    rows.value = data.items;
    total.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载操作日志失败');
  } finally {
    loading.value = false;
  }
}

function search() {
  query.page = 1;
  void load();
}

function reset() {
  filters.action_type = '';
  filters.object_type = '';
  filters.result = '';
  dateRange.value = null;
  query.page = 1;
  void load();
}

function onSizeChange() {
  query.page = 1;
  void load();
}

async function openDetail(id: string) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getOperationLog(id);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载日志详情失败');
  } finally {
    detailLoading.value = false;
  }
}

function resultTagType(result: string): 'success' | 'danger' {
  return result === 'success' ? 'success' : 'danger';
}

onMounted(() => {
  void load();
});
</script>

<template>
  <PageContainer title="操作日志" description="后台关键操作审计，保留 180 天（A13）">
    <el-card shadow="never">
      <div class="filter-row">
        <el-input
          v-model="filters.action_type"
          placeholder="操作类型，如 admin.login"
          clearable
          style="width: 210px"
          @keyup.enter="search"
        />
        <el-input
          v-model="filters.object_type"
          placeholder="对象类型，如 student"
          clearable
          style="width: 180px"
          @keyup.enter="search"
        />
        <el-select v-model="filters.result" placeholder="全部结果" clearable style="width: 130px">
          <el-option label="成功" value="success" />
          <el-option label="失败" value="failure" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 260px"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column label="操作人" min-width="130">
          <template #default="{ row }">
            <div>{{ row.admin_display_name || row.admin_username || '-' }}</div>
            <div v-if="row.admin_username" class="sub-text">{{ row.admin_username }}</div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="110">
          <template #default="{ row }">{{ dictLabel(ROLE_LABEL, row.admin_role_code) }}</template>
        </el-table-column>
        <el-table-column prop="action_type" label="操作类型" min-width="160" />
        <el-table-column label="对象" min-width="150">
          <template #default="{ row }">
            {{ row.object_type }}<span v-if="row.object_id"> / {{ row.object_id }}</span>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag :type="resultTagType(row.result)" effect="light">
              {{ dictLabel(RESULT_LABEL, row.result) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="ip" label="IP" width="130" />
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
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
          @current-change="load"
          @size-change="onSizeChange"
        />
      </div>
    </el-card>

    <el-dialog v-model="detailVisible" title="操作日志详情" width="640px">
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="操作人">
              {{ detail.admin_display_name || detail.admin_username || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="角色">
              {{ dictLabel(ROLE_LABEL, detail.admin_role_code) }}
            </el-descriptions-item>
            <el-descriptions-item label="操作类型">{{ detail.action_type }}</el-descriptions-item>
            <el-descriptions-item label="对象">
              {{ detail.object_type }}<span v-if="detail.object_id"> / {{ detail.object_id }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="结果">
              {{ dictLabel(RESULT_LABEL, detail.result) }}
            </el-descriptions-item>
            <el-descriptions-item label="IP">{{ detail.ip ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="时间" :span="2">
              {{ formatDateTime(detail.created_at) }}
            </el-descriptions-item>
          </el-descriptions>
          <h4 class="json-title">详情</h4>
          <pre class="json-block">{{ detailJson }}</pre>
        </template>
        <el-empty v-else description="暂无数据" />
      </div>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.sub-text {
  font-size: 12px;
  color: #909399;
}
.json-title {
  margin: 16px 0 8px;
  font-size: 14px;
  color: #303133;
}
.json-block {
  margin: 0;
  padding: 12px;
  max-height: 320px;
  overflow: auto;
  border-radius: 8px;
  background: #f5f7fa;
  color: #303133;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
