<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Download, Plus, Upload } from '@element-plus/icons-vue';
import { ApiError } from '@yunshu/shared';
import PageContainer from '@/components/PageContainer.vue';
import {
  createAdminQuestion,
  downloadQuestionTemplate,
  getAdminQuestion,
  importAdminQuestions,
  listAdminQuestions,
  listAdminStages,
  listAdminSubjects,
  listPublicDimensions,
  offlineAdminQuestion,
  resubmitAdminQuestion,
  reviewAdminQuestion,
  updateAdminQuestion,
  type DimensionOption,
  type QuestionDetail,
  type QuestionImportRowError,
  type QuestionOptionPayload,
  type QuestionPayload,
  type QuestionScoringPointPayload,
  type QuestionSummary,
  type StageAdmin,
  type SubjectAdmin,
} from '@/api';
import {
  DIFFICULTY_LABEL,
  QUESTION_STATUS_LABEL,
  QUESTION_TYPE_LABEL,
  dictLabel,
  formatDateTime,
} from '@/utils/format';

interface FormOption {
  content: string;
  is_correct: boolean;
}

interface FormScoringPoint {
  content: string;
  score: number;
}

const subjects = ref<SubjectAdmin[]>([]);
const filterStages = ref<StageAdmin[]>([]);
const dimensions = ref<DimensionOption[]>([]);
const rows = ref<QuestionSummary[]>([]);
const total = ref(0);
const loading = ref(false);

const filters = reactive({
  status: '',
  subject_id: '',
  stage_id: '',
  dimension_id: '',
  question_type: '',
  difficulty: '',
  keyword: '',
});
const query = reactive({ page: 1, page_size: 20 });

const dialogVisible = ref(false);
const dialogMode = ref<'create' | 'edit'>('create');
const dialogLoading = ref(false);
const saving = ref(false);
const formSubjectId = ref('');
const formStages = ref<StageAdmin[]>([]);
const form = reactive({
  id: '',
  stage_id: '',
  question_type: 'single_choice',
  difficulty: 'easy',
  dimension_id: '',
  stem: '',
  analysis: '',
  reference_answer: '',
  full_score: 10,
  pass_ratio: 60,
  options: [] as FormOption[],
  scoring_points: [] as FormScoringPoint[],
});

const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<QuestionDetail | null>(null);

const reviewVisible = ref(false);
const reviewTarget = ref<QuestionSummary | null>(null);
const reviewForm = reactive({ decision: 'approved', remark: '' });
const reviewSaving = ref(false);

const fileInput = ref<HTMLInputElement | null>(null);
const importing = ref(false);
const downloading = ref(false);
const importErrorVisible = ref(false);
const importErrors = ref<QuestionImportRowError[]>([]);
const importErrorTitle = ref('');

const isShortAnswer = computed(() => form.question_type === 'short_answer');
const isObjective = computed(() => form.question_type !== 'short_answer');

function emptyOptions(count = 4): FormOption[] {
  return Array.from({ length: count }, () => ({ content: '', is_correct: false }));
}

async function loadSubjects() {
  try {
    subjects.value = await listAdminSubjects();
  } catch {
    subjects.value = [];
  }
}

async function loadDimensions() {
  try {
    dimensions.value = await listPublicDimensions();
  } catch {
    dimensions.value = [];
  }
}

async function loadFilterStages(subjectId: string) {
  if (!subjectId) {
    filterStages.value = [];
    return;
  }
  try {
    filterStages.value = await listAdminStages(subjectId);
  } catch {
    filterStages.value = [];
  }
}

async function onFilterSubjectChange(value: string) {
  filters.stage_id = '';
  await loadFilterStages(value);
}

async function load() {
  loading.value = true;
  try {
    const data = await listAdminQuestions({
      status: filters.status || undefined,
      subject_id: filters.subject_id || undefined,
      stage_id: filters.stage_id || undefined,
      dimension_id: filters.dimension_id || undefined,
      question_type: filters.question_type || undefined,
      difficulty: filters.difficulty || undefined,
      keyword: filters.keyword || undefined,
      page: query.page,
      page_size: query.page_size,
    });
    rows.value = data.items;
    total.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载题目失败');
  } finally {
    loading.value = false;
  }
}

function search() {
  query.page = 1;
  void load();
}

function reset() {
  Object.assign(filters, {
    status: '',
    subject_id: '',
    stage_id: '',
    dimension_id: '',
    question_type: '',
    difficulty: '',
    keyword: '',
  });
  filterStages.value = [];
  query.page = 1;
  void load();
}

function onSizeChange() {
  query.page = 1;
  void load();
}

async function loadFormStages(subjectId: string) {
  if (!subjectId) {
    formStages.value = [];
    return;
  }
  try {
    formStages.value = await listAdminStages(subjectId);
  } catch {
    formStages.value = [];
  }
}

async function onFormSubjectChange(value: string) {
  form.stage_id = '';
  await loadFormStages(value);
  if (formStages.value.length > 0) {
    form.stage_id = formStages.value[0].id;
  }
}

function resetForm() {
  Object.assign(form, {
    id: '',
    stage_id: '',
    question_type: 'single_choice',
    difficulty: 'easy',
    dimension_id: '',
    stem: '',
    analysis: '',
    reference_answer: '',
    full_score: 10,
    pass_ratio: 60,
    options: emptyOptions(),
    scoring_points: [],
  });
  formSubjectId.value = '';
}

async function openCreate() {
  dialogMode.value = 'create';
  resetForm();
  const subjectId = filters.subject_id || subjects.value[0]?.id || '';
  formSubjectId.value = subjectId;
  await loadFormStages(subjectId);
  form.stage_id = formStages.value[0]?.id || '';
  form.dimension_id = filters.dimension_id || dimensions.value[0]?.id || '';
  dialogVisible.value = true;
}

async function openEdit(row: QuestionSummary) {
  dialogMode.value = 'edit';
  dialogVisible.value = true;
  dialogLoading.value = true;
  try {
    const data = await getAdminQuestion(row.id);
    formSubjectId.value = data.subject_id;
    await loadFormStages(data.subject_id);
    Object.assign(form, {
      id: data.id,
      stage_id: data.stage_id,
      question_type: data.question_type,
      difficulty: data.difficulty,
      dimension_id: data.dimension_id,
      stem: data.stem,
      analysis: data.analysis ?? '',
      reference_answer: data.reference_answer ?? '',
      full_score: data.full_score,
      pass_ratio: data.pass_ratio,
      options: data.options.map((option) => ({
        content: option.content,
        is_correct: option.is_correct,
      })),
      scoring_points: data.scoring_points.map((point) => ({
        content: point.content,
        score: point.score,
      })),
    });
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载题目详情失败');
    dialogVisible.value = false;
  } finally {
    dialogLoading.value = false;
  }
}

function onTypeChange() {
  if (form.question_type === 'short_answer') {
    form.options = [];
    if (form.scoring_points.length === 0) {
      form.scoring_points = [{ content: '参考要点', score: 10 }];
    }
    recalcFullScore();
    return;
  }
  if (form.question_type === 'true_false') {
    form.options = [
      { content: '正确', is_correct: true },
      { content: '错误', is_correct: false },
    ];
  } else if (form.options.length < 2) {
    form.options = emptyOptions();
  }
  if (form.question_type === 'single_choice') {
    let found = false;
    for (const option of form.options) {
      if (option.is_correct) {
        if (found) {
          option.is_correct = false;
        } else {
          found = true;
        }
      }
    }
  }
  form.scoring_points = [];
  form.full_score = 10;
}

function onOptionCorrectChange(index: number) {
  if (form.question_type === 'multiple_choice') {
    return;
  }
  if (form.options[index]?.is_correct) {
    form.options.forEach((option, i) => {
      if (i !== index) {
        option.is_correct = false;
      }
    });
  }
}

function addOption() {
  if (form.options.length < 6) {
    form.options.push({ content: '', is_correct: false });
  }
}

function removeOption(index: number) {
  if (form.options.length > 2) {
    form.options.splice(index, 1);
  }
}

function addScoringPoint() {
  form.scoring_points.push({ content: '', score: 1 });
  recalcFullScore();
}

function removeScoringPoint(index: number) {
  if (form.scoring_points.length > 1) {
    form.scoring_points.splice(index, 1);
    recalcFullScore();
  }
}

function recalcFullScore() {
  const sum = form.scoring_points.reduce((acc, point) => acc + (Number(point.score) || 0), 0);
  form.full_score = Math.round(sum * 100) / 100;
}

async function submit() {
  if (!formSubjectId.value) {
    ElMessage.warning('请选择所属学科');
    return;
  }
  if (!form.stage_id) {
    ElMessage.warning('请选择所属阶段');
    return;
  }
  if (!form.dimension_id) {
    ElMessage.warning('请选择能力维度');
    return;
  }
  if (!form.stem.trim()) {
    ElMessage.warning('请输入题干');
    return;
  }

  const type = form.question_type;
  let options: QuestionOptionPayload[] | undefined;
  let scoringPoints: QuestionScoringPointPayload[] | undefined;
  let fullScore = form.full_score;

  if (type === 'short_answer') {
    if (!form.reference_answer.trim()) {
      ElMessage.warning('简答题必须填写参考答案');
      return;
    }
    const points = form.scoring_points.filter(
      (point) => point.content.trim() && Number(point.score) > 0,
    );
    if (points.length === 0) {
      ElMessage.warning('请至少填写一个有效采分点');
      return;
    }
    const sum = points.reduce((acc, point) => acc + Number(point.score), 0);
    fullScore = Math.round(sum * 100) / 100;
    scoringPoints = points.map((point, index) => ({
      content: point.content.trim(),
      score: Number(point.score),
      sort_order: index + 1,
    }));
  } else {
    const optionList = form.options.filter((option) => option.content.trim());
    if (optionList.length < 2) {
      ElMessage.warning('至少需要 2 个选项');
      return;
    }
    const correctCount = optionList.filter((option) => option.is_correct).length;
    if ((type === 'single_choice' || type === 'true_false') && correctCount !== 1) {
      ElMessage.warning('单选题 / 判断题必须恰好 1 个正确选项');
      return;
    }
    if (type === 'multiple_choice' && correctCount < 1) {
      ElMessage.warning('多选题至少需要 1 个正确选项');
      return;
    }
    if (type === 'true_false' && optionList.length !== 2) {
      ElMessage.warning('判断题必须恰好 2 个选项');
      return;
    }
    options = optionList.map((option, index) => ({
      option_key: String.fromCharCode(65 + index),
      content: option.content.trim(),
      is_correct: option.is_correct,
      sort_order: index + 1,
    }));
    scoringPoints = [];
    fullScore = form.full_score;
  }

  const payload: QuestionPayload = {
    stage_id: form.stage_id,
    question_type: type,
    difficulty: form.difficulty,
    dimension_id: form.dimension_id,
    stem: form.stem.trim(),
    analysis: form.analysis.trim() || undefined,
    reference_answer: form.reference_answer.trim() || undefined,
    full_score: fullScore,
    pass_ratio: form.pass_ratio,
    options,
    scoring_points: scoringPoints,
  };

  saving.value = true;
  try {
    if (dialogMode.value === 'create') {
      await createAdminQuestion(payload);
    } else {
      await updateAdminQuestion(form.id, payload);
    }
    ElMessage.success('保存成功');
    dialogVisible.value = false;
    await load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

async function openDetail(row: QuestionSummary) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getAdminQuestion(row.id);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载题目详情失败');
  } finally {
    detailLoading.value = false;
  }
}

function openReview(row: QuestionSummary) {
  reviewTarget.value = row;
  reviewForm.decision = 'approved';
  reviewForm.remark = '';
  reviewVisible.value = true;
}

async function submitReview() {
  if (!reviewTarget.value) return;
  if (reviewForm.decision === 'rejected' && !reviewForm.remark.trim()) {
    ElMessage.warning('驳回时必须填写原因');
    return;
  }
  reviewSaving.value = true;
  try {
    await reviewAdminQuestion(reviewTarget.value.id, {
      decision: reviewForm.decision,
      remark: reviewForm.remark.trim() || undefined,
    });
    ElMessage.success('审核完成');
    reviewVisible.value = false;
    await load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '审核失败');
  } finally {
    reviewSaving.value = false;
  }
}

async function offline(row: QuestionSummary) {
  try {
    const { value } = await ElMessageBox.prompt('请输入下架原因（选填）', '下架题目', {
      confirmButtonText: '确认下架',
      cancelButtonText: '取消',
      inputPlaceholder: '选填',
    });
    await offlineAdminQuestion(row.id, value || undefined);
    ElMessage.success('已下架');
    await load();
  } catch (e) {
    if (e === 'cancel' || e === 'close') return;
    ElMessage.error(e instanceof Error ? e.message : '下架失败');
  }
}

async function resubmit(row: QuestionSummary) {
  try {
    await ElMessageBox.confirm('确定重新提交该题目吗？提交后进入待审核。', '重新提交', {
      type: 'warning',
    });
    await resubmitAdminQuestion(row.id);
    ElMessage.success('已重新提交');
    await load();
  } catch (e) {
    if (e === 'cancel' || e === 'close') return;
    ElMessage.error(e instanceof Error ? e.message : '重新提交失败');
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
    const result = await importAdminQuestions(file);
    ElMessage.success(`导入成功 ${result.success_count} 条`);
    await load();
  } catch (e) {
    if (e instanceof ApiError) {
      const details = e.details as
        | { errors?: QuestionImportRowError[]; failure_count?: number }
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
    const response = await downloadQuestionTemplate();
    const url = URL.createObjectURL(response.data);
    const link = document.createElement('a');
    link.href = url;
    link.download = '题目导入模板.xlsx';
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

function statusTagType(status: string): 'success' | 'warning' | 'danger' | 'info' {
  if (status === 'published') return 'success';
  if (status === 'pending_review') return 'warning';
  if (status === 'rejected') return 'danger';
  return 'info';
}

onMounted(() => {
  void loadSubjects();
  void loadDimensions();
  void load();
});
</script>

<template>
  <PageContainer title="刷题题库" description="维护刷题题目、选项与采分点，并完成审核上下架（A05）">
    <template #actions>
      <el-button v-permission="'question.edit'" :icon="Download" :loading="downloading" @click="downloadTemplate">
        下载模板
      </el-button>
      <el-button v-permission="'question.edit'" :icon="Upload" :loading="importing" @click="triggerImport">
        导入 Excel
      </el-button>
      <el-button v-permission="'question.edit'" type="primary" :icon="Plus" @click="openCreate">
        新增题目
      </el-button>
    </template>

    <input ref="fileInput" type="file" accept=".xlsx" class="hidden-file" @change="onFileChange" />

    <el-card shadow="never">
      <div class="filter-panel">
        <div class="filter-grid">
          <el-select v-model="filters.status" placeholder="全部状态" clearable>
            <el-option label="待审核" value="pending_review" />
            <el-option label="已上架" value="published" />
            <el-option label="已驳回" value="rejected" />
            <el-option label="已下架" value="offline" />
          </el-select>
          <el-select v-model="filters.subject_id" placeholder="全部学科" clearable @change="onFilterSubjectChange">
            <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
          </el-select>
          <el-select v-model="filters.stage_id" placeholder="全部阶段" clearable :disabled="!filters.subject_id">
            <el-option v-for="stage in filterStages" :key="stage.id" :label="stage.name" :value="stage.id" />
          </el-select>
          <el-select v-model="filters.dimension_id" placeholder="全部维度" clearable>
            <el-option v-for="dimension in dimensions" :key="dimension.id" :label="dimension.name" :value="dimension.id" />
          </el-select>
          <el-select v-model="filters.question_type" placeholder="全部题型" clearable>
            <el-option label="单选" value="single_choice" />
            <el-option label="多选" value="multiple_choice" />
            <el-option label="判断" value="true_false" />
            <el-option label="简答" value="short_answer" />
          </el-select>
          <el-select v-model="filters.difficulty" placeholder="全部难度" clearable>
            <el-option label="简单" value="easy" />
            <el-option label="中等" value="medium" />
            <el-option label="困难" value="hard" />
          </el-select>
        </div>
        <div class="filter-actions">
          <el-input
            v-model="filters.keyword"
            class="filter-keyword"
            placeholder="题干关键词"
            clearable
            @keyup.enter="search"
          />
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
          <span class="muted">共 {{ total }} 道题目</span>
        </div>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="题干" min-width="320" show-overflow-tooltip>
          <template #default="{ row }">{{ row.stem }}</template>
        </el-table-column>
        <el-table-column prop="subject_name" label="学科" min-width="140" />
        <el-table-column prop="stage_name" label="阶段" min-width="140" />
        <el-table-column label="题型" width="90">
          <template #default="{ row }">{{ dictLabel(QUESTION_TYPE_LABEL, row.question_type) }}</template>
        </el-table-column>
        <el-table-column label="难度" width="80">
          <template #default="{ row }">{{ dictLabel(DIFFICULTY_LABEL, row.difficulty) }}</template>
        </el-table-column>
        <el-table-column prop="dimension_name" label="维度" width="110" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="light">
              {{ dictLabel(QUESTION_STATUS_LABEL, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right" align="center" header-align="center">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button link type="primary" @click="openDetail(row)">查看</el-button>
              <el-button
                v-if="row.status !== 'published'"
                v-permission="'question.edit'"
                link
                type="primary"
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-if="row.status === 'pending_review'"
                v-permission="'question.review'"
                link
                type="warning"
                @click="openReview(row)"
              >
                审核
              </el-button>
              <el-button
                v-if="row.status === 'published'"
                v-permission="'question.review'"
                link
                type="danger"
                @click="offline(row)"
              >
                下架
              </el-button>
              <el-button
                v-if="row.status === 'rejected' || row.status === 'offline'"
                v-permission="'question.edit'"
                link
                type="success"
                @click="resubmit(row)"
              >
                重新提交
              </el-button>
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
      :title="dialogMode === 'create' ? '新增题目' : '编辑题目'"
      width="780px"
      top="5vh"
    >
      <div v-loading="dialogLoading" class="dialog-scroll">
        <el-form label-width="100px">
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="所属学科">
                <el-select v-model="formSubjectId" placeholder="请选择学科" style="width: 100%" @change="onFormSubjectChange">
                  <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="所属阶段">
                <el-select v-model="form.stage_id" placeholder="请选择阶段" style="width: 100%">
                  <el-option v-for="stage in formStages" :key="stage.id" :label="stage.name" :value="stage.id" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="8">
              <el-form-item label="题型">
                <el-select v-model="form.question_type" style="width: 100%" @change="onTypeChange">
                  <el-option label="单选" value="single_choice" />
                  <el-option label="多选" value="multiple_choice" />
                  <el-option label="判断" value="true_false" />
                  <el-option label="简答" value="short_answer" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="难度">
                <el-select v-model="form.difficulty" style="width: 100%">
                  <el-option label="简单" value="easy" />
                  <el-option label="中等" value="medium" />
                  <el-option label="困难" value="hard" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="能力维度">
                <el-select v-model="form.dimension_id" placeholder="请选择维度" style="width: 100%">
                  <el-option v-for="dimension in dimensions" :key="dimension.id" :label="dimension.name" :value="dimension.id" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="题干">
            <el-input v-model="form.stem" type="textarea" :rows="3" placeholder="请输入题干" />
          </el-form-item>

          <div v-if="isObjective" class="section">
            <div class="section-title">选项</div>
            <div v-for="(option, index) in form.options" :key="index" class="option-row">
              <span class="option-key">{{ String.fromCharCode(65 + index) }}</span>
              <el-input v-model="option.content" placeholder="选项内容" />
              <el-checkbox v-model="option.is_correct" @change="onOptionCorrectChange(index)">正确</el-checkbox>
              <el-button link type="danger" :disabled="form.options.length <= 2" @click="removeOption(index)">
                删除
              </el-button>
            </div>
            <el-button v-if="form.options.length < 6" link type="primary" @click="addOption">
              + 添加选项
            </el-button>
          </div>

          <div v-if="isShortAnswer" class="section">
            <div class="section-title">采分点</div>
            <div v-for="(point, index) in form.scoring_points" :key="index" class="scoring-row">
              <el-input v-model="point.content" placeholder="采分点内容" />
              <el-input-number
                v-model="point.score"
                :min="0.01"
                :precision="2"
                :step="1"
                style="width: 140px"
                @change="recalcFullScore"
              />
              <el-button
                link
                type="danger"
                :disabled="form.scoring_points.length <= 1"
                @click="removeScoringPoint(index)"
              >
                删除
              </el-button>
            </div>
            <el-button link type="primary" @click="addScoringPoint">+ 添加采分点</el-button>
            <div class="form-hint">简答满分自动等于采分点分值之和</div>
          </div>

          <el-form-item label="参考答案">
            <el-input v-model="form.reference_answer" type="textarea" :rows="3" :placeholder="isShortAnswer ? '简答题必填' : '选填'" />
          </el-form-item>
          <el-form-item label="解析">
            <el-input v-model="form.analysis" type="textarea" :rows="3" placeholder="选填" />
          </el-form-item>
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="满分">
                <el-input-number v-model="form.full_score" :min="0.01" :precision="2" :disabled="isShortAnswer" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="及格线(%)">
                <el-input-number v-model="form.pass_ratio" :min="0" :max="100" :precision="2" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="题目详情" width="720px" top="6vh">
      <div v-loading="detailLoading" class="dialog-scroll">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="学科">{{ detail.subject_name }}</el-descriptions-item>
            <el-descriptions-item label="阶段">{{ detail.stage_name }}</el-descriptions-item>
            <el-descriptions-item label="题型">{{ dictLabel(QUESTION_TYPE_LABEL, detail.question_type) }}</el-descriptions-item>
            <el-descriptions-item label="难度">{{ dictLabel(DIFFICULTY_LABEL, detail.difficulty) }}</el-descriptions-item>
            <el-descriptions-item label="能力维度">{{ detail.dimension_name }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="statusTagType(detail.status)" effect="light">
                {{ dictLabel(QUESTION_STATUS_LABEL, detail.status) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(detail.created_at) }}</el-descriptions-item>
            <el-descriptions-item label="审核时间">{{ formatDateTime(detail.reviewed_at) }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.review_remark" label="审核意见" :span="2">
              {{ detail.review_remark }}
            </el-descriptions-item>
          </el-descriptions>
          <div class="detail-block">
            <div class="section-title">题干</div>
            <div class="detail-text">{{ detail.stem }}</div>
          </div>
          <div v-if="detail.options.length" class="detail-block">
            <div class="section-title">选项</div>
            <div v-for="option in detail.options" :key="option.id" class="detail-option">
              <span class="option-key">{{ option.option_key }}</span>
              <span class="detail-option-content">{{ option.content }}</span>
              <el-tag v-if="option.is_correct" size="small" type="success">正确</el-tag>
            </div>
          </div>
          <div v-if="detail.scoring_points.length" class="detail-block">
            <div class="section-title">采分点</div>
            <div v-for="point in detail.scoring_points" :key="point.id" class="detail-point">
              <span>{{ point.content }}</span>
              <span class="point-score">{{ point.score }} 分</span>
            </div>
          </div>
          <div v-if="detail.reference_answer" class="detail-block">
            <div class="section-title">参考答案</div>
            <div class="detail-text">{{ detail.reference_answer }}</div>
          </div>
          <div v-if="detail.analysis" class="detail-block">
            <div class="section-title">解析</div>
            <div class="detail-text">{{ detail.analysis }}</div>
          </div>
        </template>
        <el-empty v-else description="暂无数据" />
      </div>
    </el-dialog>

    <el-dialog v-model="reviewVisible" title="审核题目" width="460px">
      <el-radio-group v-model="reviewForm.decision">
        <el-radio value="approved">通过并上架</el-radio>
        <el-radio value="rejected">驳回</el-radio>
      </el-radio-group>
      <el-input
        v-model="reviewForm.remark"
        type="textarea"
        :rows="3"
        class="review-remark"
        :placeholder="reviewForm.decision === 'rejected' ? '驳回原因（必填）' : '审核意见（选填）'"
      />
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="reviewSaving" @click="submitReview">提交审核</el-button>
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
.filter-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.filter-grid {
  display: grid;
  grid-template-columns: 0.85fr 1.4fr 1.15fr 1fr 0.9fr 0.9fr;
  gap: 10px;
}
.filter-grid :deep(.el-select) {
  width: 100%;
}
.filter-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.filter-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
.filter-keyword {
  width: 280px;
}
.muted {
  margin-left: auto;
  font-size: 12px;
  color: #a8abb2;
}
@media (max-width: 1280px) {
  .filter-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
@media (max-width: 768px) {
  .filter-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .filter-actions {
    flex-wrap: wrap;
  }
  .filter-keyword {
    width: 100%;
  }
  .muted {
    margin-left: 0;
  }
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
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
.dialog-scroll {
  max-height: 66vh;
  overflow-y: auto;
  padding-right: 8px;
}
.section {
  margin-bottom: 18px;
}
.section-title {
  margin: 8px 0 8px;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  padding-left: 8px;
  border-left: 3px solid #409eff;
}
.option-row,
.scoring-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.option-key {
  width: 26px;
  height: 26px;
  flex: 0 0 26px;
  border-radius: 7px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #1677ff;
  background: #e8f3ff;
}
.form-hint {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
}
.detail-block {
  margin-top: 16px;
}
.detail-text {
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f8fa;
  font-size: 13px;
  color: #303133;
  line-height: 1.7;
  white-space: pre-wrap;
}
.detail-option,
.detail-point {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 12px;
  margin-bottom: 6px;
  border-radius: 8px;
  border: 1px solid #ebeef5;
  background: #fff;
  font-size: 13px;
  color: #303133;
}
.detail-option-content {
  flex: 1;
  min-width: 0;
}
.point-score {
  margin-left: auto;
  color: #1677ff;
  font-weight: 600;
}
.review-remark {
  margin-top: 14px;
}
.mb {
  margin-bottom: 12px;
}
</style>
