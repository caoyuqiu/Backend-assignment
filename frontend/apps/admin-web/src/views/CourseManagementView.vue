<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Download, Plus, Upload } from '@element-plus/icons-vue';
import { ApiError } from '@yunshu/shared';
import PageContainer from '@/components/PageContainer.vue';
import {
  createAdminCourse,
  deleteAdminCourse,
  downloadCourseTemplate,
  importAdminCourses,
  listAdminCourses,
  listAdminSubjects,
  updateAdminCourse,
  type CourseAdmin,
  type CourseImportRowError,
  type SubjectAdmin,
} from '@/api';
import { formatDateTime } from '@/utils/format';

const subjects = ref<SubjectAdmin[]>([]);
const rows = ref<CourseAdmin[]>([]);
const total = ref(0);
const loading = ref(false);

const filters = reactive({ subject_id: '', keyword: '' });
const query = reactive({ page: 1, page_size: 20 });

const dialogVisible = ref(false);
const dialogMode = ref<'create' | 'edit'>('create');
const saving = ref(false);
const form = reactive({
  id: '',
  subject_ids: [] as string[],
  title: '',
  bilibili_url: '',
  // 表单不再展示 UP 主，但保留该值用于编辑时回传，避免误清空历史数据
  up_name: '',
  duration_text: '',
  cover_url: '',
  description: '',
});

const fileInput = ref<HTMLInputElement | null>(null);
const importing = ref(false);
const downloading = ref(false);
const importErrorVisible = ref(false);
const importErrors = ref<CourseImportRowError[]>([]);
const importErrorTitle = ref('');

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
    const data = await listAdminCourses({
      subject_id: filters.subject_id || undefined,
      keyword: filters.keyword || undefined,
      page: query.page,
      page_size: query.page_size,
    });
    rows.value = data.items;
    total.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载课程失败');
  } finally {
    loading.value = false;
  }
}

function search() {
  query.page = 1;
  void load();
}

function reset() {
  filters.subject_id = '';
  filters.keyword = '';
  query.page = 1;
  void load();
}

function onSizeChange() {
  query.page = 1;
  void load();
}

function openCreate() {
  dialogMode.value = 'create';
  Object.assign(form, {
    id: '',
    subject_ids: filters.subject_id
      ? [filters.subject_id]
      : subjects.value[0]
        ? [subjects.value[0].id]
        : [],
    title: '',
    bilibili_url: '',
    up_name: '',
    duration_text: '',
    cover_url: '',
    description: '',
  });
  dialogVisible.value = true;
}

function openEdit(row: CourseAdmin) {
  dialogMode.value = 'edit';
  Object.assign(form, {
    id: row.id,
    subject_ids: row.subject_ids?.length
      ? [...row.subject_ids]
      : row.subject_id
        ? [row.subject_id]
        : [],
    title: row.title,
    bilibili_url: row.bilibili_url,
    up_name: row.up_name ?? '',
    duration_text: row.duration_text ?? '',
    cover_url: row.cover_url ?? '',
    description: row.description ?? '',
  });
  dialogVisible.value = true;
}

function isHttpUrl(value: string): boolean {
  try {
    const url = new URL(value);
    return url.protocol === 'http:' || url.protocol === 'https:';
  } catch {
    return false;
  }
}

function subjectTags(row: CourseAdmin): string[] {
  if (row.subject_names?.length) return row.subject_names;
  return row.subject_name ? [row.subject_name] : [];
}

async function submit() {
  if (!form.subject_ids.length) {
    ElMessage.warning('请至少选择一个学科');
    return;
  }
  if (!form.title.trim()) {
    ElMessage.warning('请输入课程标题');
    return;
  }
  if (!isHttpUrl(form.bilibili_url.trim())) {
    ElMessage.warning('请输入合法的 B 站 http/https 链接');
    return;
  }
  if (form.cover_url.trim() && !isHttpUrl(form.cover_url.trim())) {
    ElMessage.warning('封面地址需为合法的 http/https 链接');
    return;
  }
  saving.value = true;
  try {
    const payload = {
      subject_ids: form.subject_ids,
      title: form.title.trim(),
      bilibili_url: form.bilibili_url.trim(),
      up_name: form.up_name.trim() || undefined,
      duration_text: form.duration_text.trim() || undefined,
      cover_url: form.cover_url.trim() || undefined,
      description: form.description.trim() || undefined,
    };
    const result =
      dialogMode.value === 'create'
        ? await createAdminCourse(payload)
        : await updateAdminCourse(form.id, payload);
    if (result.warnings?.length) {
      ElMessage.warning(result.warnings.join('；'));
    } else {
      ElMessage.success('保存成功');
    }
    dialogVisible.value = false;
    await load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

async function removeCourse(row: CourseAdmin) {
  try {
    await ElMessageBox.confirm(
      `确定删除课程「${row.title}」吗？删除后将从路线与推荐中移除。`,
      '删除课程',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  try {
    const result = await deleteAdminCourse(row.id);
    ElMessage.success(
      `已删除；受影响路线 ${result.affected_route_count} 条，清理维度映射 ${result.cleaned_mapping_count} 条`,
    );
    await load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败');
  }
}

function triggerImport() {
  fileInput.value?.click();
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = '';
  if (!file) return;
  importing.value = true;
  try {
    const result = await importAdminCourses(file);
    ElMessage.success(`导入成功 ${result.success_count} 条`);
    await load();
  } catch (e) {
    if (e instanceof ApiError) {
      const details = e.details as
        | { errors?: CourseImportRowError[]; failure_count?: number }
        | undefined;
      if (details?.errors?.length) {
        importErrors.value = details.errors;
        importErrorTitle.value = `共 ${details.failure_count ?? details.errors.length} 行有误，整批未导入`;
        importErrorVisible.value = true;
      } else {
        ElMessage.error(e.message);
      }
    } else {
      ElMessage.error(e instanceof Error ? e.message : '导入失败');
    }
  } finally {
    importing.value = false;
  }
}

async function downloadTemplate() {
  downloading.value = true;
  try {
    const response = await downloadCourseTemplate();
    const url = URL.createObjectURL(response.data);
    const link = document.createElement('a');
    link.href = url;
    link.download = '课程导入模板.xlsx';
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '模板下载失败');
  } finally {
    downloading.value = false;
  }
}

onMounted(() => {
  void loadSubjects();
  void load();
});
</script>

<template>
  <PageContainer title="课程库" description="维护 B 站课程外链，供学习路线引用（A04）">
    <template #actions>
      <el-button
        v-permission="'course.import'"
        :icon="Download"
        :loading="downloading"
        @click="downloadTemplate"
      >
        下载模板
      </el-button>
      <el-button
        v-permission="'course.import'"
        :icon="Upload"
        :loading="importing"
        @click="triggerImport"
      >
        导入 Excel
      </el-button>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增课程</el-button>
    </template>

    <input ref="fileInput" type="file" accept=".xlsx" class="hidden-file" @change="onFileChange" />

    <el-card shadow="never">
      <div class="filter-row">
        <el-select v-model="filters.subject_id" placeholder="全部学科" clearable style="width: 200px">
          <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
        </el-select>
        <el-input
          v-model="filters.keyword"
          placeholder="课程标题"
          clearable
          style="width: 220px"
          @keyup.enter="search"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="muted">共 {{ total }} 门课程</span>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="封面" width="96">
          <template #default="{ row }">
            <div class="cover">
              <img v-if="row.cover_url" :src="row.cover_url" alt="" referrerpolicy="no-referrer" />
              <span v-else>无封面</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="课程标题" min-width="320" show-overflow-tooltip>
          <template #default="{ row }">
            <a
              class="course-link"
              :href="row.bilibili_url"
              target="_blank"
              rel="noopener noreferrer"
            >
              {{ row.title }}
            </a>
          </template>
        </el-table-column>
        <el-table-column label="学科" min-width="220">
          <template #default="{ row }">
            <el-tag
              v-for="name in subjectTags(row)"
              :key="name"
              size="small"
              effect="plain"
              class="subject-tag"
            >
              {{ name }}
            </el-tag>
            <span v-if="subjectTags(row).length === 0">-</span>
          </template>
        </el-table-column>
        <el-table-column label="时长" width="120">
          <template #default="{ row }">{{ row.duration_text || '-' }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right" align="center" header-align="center">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="removeCourse(row)">删除</el-button>
              <a class="bili-link" :href="row.bilibili_url" target="_blank" rel="noopener noreferrer">
                B 站
              </a>
            </div>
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

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增课程' : '编辑课程'"
      width="640px"
    >
      <el-form label-width="90px">
        <el-form-item label="所属学科">
          <el-select
            v-model="form.subject_ids"
            multiple
            collapse-tags
            collapse-tags-tooltip
            filterable
            placeholder="可多选学科"
            style="width: 100%"
          >
            <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
          </el-select>
          <div class="form-hint">第一个选中的学科作为主学科</div>
        </el-form-item>
        <el-form-item label="课程标题">
          <el-input v-model="form.title" maxlength="200" show-word-limit placeholder="请输入课程标题" />
        </el-form-item>
        <el-form-item label="B 站链接">
          <el-input v-model="form.bilibili_url" placeholder="https://www.bilibili.com/video/BV..." />
        </el-form-item>
        <el-form-item label="时长">
          <el-input v-model="form.duration_text" placeholder="如：4 小时 53 分" />
        </el-form-item>
        <el-form-item label="封面地址">
          <el-input v-model="form.cover_url" placeholder="https://...（选填）" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importErrorVisible" title="导入失败" width="560px">
      <el-alert :title="importErrorTitle" type="error" :closable="false" show-icon class="mb" />
      <el-table :data="importErrors" size="small" max-height="320">
        <el-table-column prop="row" label="行号" width="80" align="center" />
        <el-table-column prop="message" label="错误原因" />
      </el-table>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
.hidden-file {
  display: none;
}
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
.subject-tag {
  margin-right: 6px;
  margin-bottom: 2px;
}
.form-hint {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}
.cover {
  width: 72px;
  height: 44px;
  border-radius: 6px;
  overflow: hidden;
  background: #f5f7fa;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
  font-size: 12px;
}
.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.course-link {
  color: #1f2329;
  text-decoration: none;
}
.course-link:hover {
  color: #1677ff;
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
.bili-link {
  color: #409eff;
  font-size: 13px;
  text-decoration: none;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.mb {
  margin-bottom: 12px;
}
</style>
