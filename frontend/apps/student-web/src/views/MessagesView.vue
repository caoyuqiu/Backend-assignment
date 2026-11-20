<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import {
  getAppeal,
  getStudentMessage,
  listAppeals,
  listStudentMessages,
  markAllMessagesRead,
  markMessageRead,
  type AppealDetail,
  type StudentAppeal,
  type StudentMessage,
} from '@/api';

const MESSAGE_TYPE_LABEL: Record<string, string> = {
  interview_report: '面试报告',
  appeal_result: '申诉结果',
  system: '系统通知',
};
const MESSAGE_TYPE_TAG: Record<string, 'primary' | 'success' | 'info'> = {
  interview_report: 'success',
  appeal_result: 'primary',
  system: 'info',
};
const APPEAL_STATUS_LABEL: Record<string, string> = {
  pending: '待复核',
  approved: '已通过',
  rejected: '未通过',
};
const APPEAL_STATUS_TAG: Record<string, 'warning' | 'success' | 'danger'> = {
  pending: 'warning',
  approved: 'success',
  rejected: 'danger',
};

const router = useRouter();
const activeTab = ref<'messages' | 'appeals'>('messages');

const messages = ref<StudentMessage[]>([]);
const messageTotal = ref(0);
const messageLoading = ref(false);
const messageQuery = reactive({
  read: '' as '' | 'false' | 'true',
  message_type: '',
  page: 1,
  page_size: 8,
});

const appeals = ref<StudentAppeal[]>([]);
const appealTotal = ref(0);
const appealLoading = ref(false);
const appealQuery = reactive({ status: '', page: 1, page_size: 8 });

const detailVisible = ref(false);
const detailLoading = ref(false);
const currentMessage = ref<StudentMessage | null>(null);
const appealDetailVisible = ref(false);
const appealDetailLoading = ref(false);
const currentAppeal = ref<AppealDetail | null>(null);

const unreadVisible = computed(() => messages.value.filter((item) => !item.is_read).length);

function messageTypeLabel(type: string) {
  return MESSAGE_TYPE_LABEL[type] ?? type;
}

function messageTypeTag(type: string) {
  return MESSAGE_TYPE_TAG[type] ?? 'info';
}

function appealStatusLabel(status: string) {
  return APPEAL_STATUS_LABEL[status] ?? status;
}

function appealStatusTag(status: string) {
  return APPEAL_STATUS_TAG[status] ?? 'warning';
}

function formatDateTime(value: string | null) {
  if (!value) return '-';
  return new Date(value).toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-');
}

async function loadMessages() {
  messageLoading.value = true;
  try {
    const result = await listStudentMessages({
      is_read: messageQuery.read === '' ? undefined : messageQuery.read === 'true',
      message_type: messageQuery.message_type || undefined,
      page: messageQuery.page,
      page_size: messageQuery.page_size,
    });
    messages.value = result.items;
    messageTotal.value = result.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '消息加载失败');
  } finally {
    messageLoading.value = false;
  }
}

async function loadAppeals() {
  appealLoading.value = true;
  try {
    const result = await listAppeals({
      status: appealQuery.status || undefined,
      page: appealQuery.page,
      page_size: appealQuery.page_size,
    });
    appeals.value = result.items;
    appealTotal.value = result.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '申诉记录加载失败');
  } finally {
    appealLoading.value = false;
  }
}

async function openMessage(message: StudentMessage) {
  detailVisible.value = true;
  detailLoading.value = true;
  currentMessage.value = message;
  try {
    currentMessage.value = await getStudentMessage(message.id);
    if (!message.is_read) {
      await markMessageRead(message.id);
      message.is_read = true;
      message.read_at = currentMessage.value.read_at;
      window.dispatchEvent(new Event('ys:messages-read'));
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '消息详情加载失败');
  } finally {
    detailLoading.value = false;
  }
}

async function readAll() {
  try {
    const result = await markAllMessagesRead();
    ElMessage.success(result.updated_count > 0
      ? `已将 ${result.updated_count} 条消息标记为已读`
      : '没有未读消息');
    window.dispatchEvent(new Event('ys:messages-read'));
    await loadMessages();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '操作失败');
  }
}

function openRelated(message: StudentMessage) {
  detailVisible.value = false;
  if (message.related_type === 'interview_report') {
    void router.push('/interview');
    return;
  }
  if (message.related_type === 'appeal') {
    activeTab.value = 'appeals';
    void loadAppeals();
  }
}

async function openAppeal(appeal: StudentAppeal) {
  appealDetailVisible.value = true;
  appealDetailLoading.value = true;
  currentAppeal.value = null;
  try {
    currentAppeal.value = await getAppeal(appeal.id);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '申诉详情加载失败');
  } finally {
    appealDetailLoading.value = false;
  }
}

function switchTab(tab: 'messages' | 'appeals') {
  activeTab.value = tab;
  if (tab === 'messages' && !messages.value.length) {
    void loadMessages();
  }
  if (tab === 'appeals' && !appeals.value.length) {
    void loadAppeals();
  }
}

onMounted(() => {
  void loadMessages();
});
</script>

<template>
  <div class="container message-page">
    <div class="message-head">
      <div>
        <span class="eyebrow">消息与反馈</span>
        <h1>关键结果，不错过</h1>
        <p>面试报告、申诉复核与系统通知集中在这里。</p>
      </div>
      <el-button v-if="activeTab === 'messages'" @click="readAll">全部标记已读</el-button>
    </div>

    <div class="page-tabs">
      <button
        type="button"
        class="page-tab"
        :class="{ active: activeTab === 'messages' }"
        @click="switchTab('messages')"
      >
        消息中心
        <span v-if="unreadVisible">{{ unreadVisible }}</span>
      </button>
      <button
        type="button"
        class="page-tab"
        :class="{ active: activeTab === 'appeals' }"
        @click="switchTab('appeals')"
      >
        我的申诉
      </button>
    </div>

    <template v-if="activeTab === 'messages'">
      <div class="filter-row">
        <el-radio-group v-model="messageQuery.read" @change="() => { messageQuery.page = 1; loadMessages(); }">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="false">未读</el-radio-button>
          <el-radio-button value="true">已读</el-radio-button>
        </el-radio-group>
        <el-select
          v-model="messageQuery.message_type"
          placeholder="全部类型"
          clearable
          style="width: 150px"
          @change="() => { messageQuery.page = 1; loadMessages(); }"
        >
          <el-option label="面试报告" value="interview_report" />
          <el-option label="申诉结果" value="appeal_result" />
          <el-option label="系统通知" value="system" />
        </el-select>
      </div>

      <div v-loading="messageLoading" class="message-list">
        <button
          v-for="message in messages"
          :key="message.id"
          type="button"
          class="message-card"
          :class="{ unread: !message.is_read }"
          @click="openMessage(message)"
        >
          <span class="unread-dot" v-if="!message.is_read" />
          <div class="message-icon">{{ message.message_type === 'interview_report' ? '🎙️' : message.message_type === 'appeal_result' ? '📝' : '🔔' }}</div>
          <div class="message-main">
            <div class="message-title-row">
              <el-tag :type="messageTypeTag(message.message_type)" size="small" effect="plain">
                {{ messageTypeLabel(message.message_type) }}
              </el-tag>
              <h3>{{ message.title }}</h3>
              <span class="message-time">{{ formatDateTime(message.created_at) }}</span>
            </div>
            <p>{{ message.content }}</p>
          </div>
        </button>
        <el-empty v-if="!messageLoading && !messages.length" description="暂无消息" />
      </div>

      <div class="pager">
        <el-pagination
          v-model:current-page="messageQuery.page"
          v-model:page-size="messageQuery.page_size"
          :total="messageTotal"
          :page-sizes="[8, 16, 30]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadMessages"
          @size-change="() => { messageQuery.page = 1; loadMessages(); }"
        />
      </div>
    </template>

    <template v-else>
      <div class="filter-row">
        <el-radio-group v-model="appealQuery.status" @change="() => { appealQuery.page = 1; loadAppeals(); }">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="pending">待复核</el-radio-button>
          <el-radio-button value="approved">已通过</el-radio-button>
          <el-radio-button value="rejected">未通过</el-radio-button>
        </el-radio-group>
      </div>

      <div v-loading="appealLoading" class="appeal-list">
        <button
          v-for="appeal in appeals"
          :key="appeal.id"
          type="button"
          class="appeal-card"
          @click="openAppeal(appeal)"
        >
          <div class="appeal-top">
            <el-tag :type="appealStatusTag(appeal.status)" size="small" effect="light">
              {{ appealStatusLabel(appeal.status) }}
            </el-tag>
            <span class="appeal-time">{{ formatDateTime(appeal.created_at) }}</span>
          </div>
          <h3>{{ appeal.question_stem || '题目已删除' }}</h3>
          <p>{{ appeal.reason }}</p>
          <div class="appeal-foot">
            <span>原分 {{ appeal.original_score }}</span>
            <span v-if="appeal.revised_score != null">复核后 {{ appeal.revised_score }}</span>
            <span v-if="appeal.reviewed_at">复核于 {{ formatDateTime(appeal.reviewed_at) }}</span>
          </div>
        </button>
        <el-empty v-if="!appealLoading && !appeals.length" description="暂无申诉记录" />
      </div>

      <div class="pager">
        <el-pagination
          v-model:current-page="appealQuery.page"
          v-model:page-size="appealQuery.page_size"
          :total="appealTotal"
          :page-sizes="[8, 16, 30]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadAppeals"
          @size-change="() => { appealQuery.page = 1; loadAppeals(); }"
        />
      </div>
    </template>

    <el-dialog v-model="detailVisible" title="消息详情" width="560px">
      <div v-if="detailLoading" class="dialog-loading">
        <el-skeleton :rows="4" animated />
      </div>
      <template v-else-if="currentMessage">
        <div class="message-detail-head">
          <el-tag :type="messageTypeTag(currentMessage.message_type)" size="small" effect="plain">
            {{ messageTypeLabel(currentMessage.message_type) }}
          </el-tag>
          <span>{{ formatDateTime(currentMessage.created_at) }}</span>
        </div>
        <h2>{{ currentMessage.title }}</h2>
        <p class="message-detail-content">{{ currentMessage.content }}</p>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button
          v-if="currentMessage?.related_type"
          type="primary"
          @click="openRelated(currentMessage)"
        >
          查看相关内容
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="appealDetailVisible" title="申诉详情" width="680px">
      <div v-if="appealDetailLoading" class="dialog-loading">
        <el-skeleton :rows="6" animated />
      </div>
      <template v-else-if="currentAppeal?.appeal">
        <div class="appeal-detail-head">
          <el-tag :type="appealStatusTag(currentAppeal.appeal.status)" effect="light">
            {{ appealStatusLabel(currentAppeal.appeal.status) }}
          </el-tag>
          <span>提交于 {{ formatDateTime(currentAppeal.appeal.created_at) }}</span>
        </div>
        <h3 class="appeal-detail-stem">
          {{ currentAppeal.question?.stem || currentAppeal.appeal.question_stem || '题目已删除' }}
        </h3>
        <div class="detail-block">
          <div class="detail-label">申诉理由</div>
          <p>{{ currentAppeal.appeal.reason }}</p>
        </div>
        <div v-if="currentAppeal.grading" class="score-compare">
          <div>
            <span>原分</span>
            <b>{{ currentAppeal.appeal.original_score }}</b>
          </div>
          <div v-if="currentAppeal.appeal.revised_score != null">
            <span>复核后</span>
            <b>{{ currentAppeal.appeal.revised_score }}</b>
          </div>
        </div>
        <div v-if="currentAppeal.question?.reference_answer" class="detail-block">
          <div class="detail-label">参考答案</div>
          <p>{{ currentAppeal.question.reference_answer }}</p>
        </div>
        <div v-if="currentAppeal.appeal.review_comment" class="detail-block review-block">
          <div class="detail-label">复核意见</div>
          <p>{{ currentAppeal.appeal.review_comment }}</p>
        </div>
      </template>
      <template #footer>
        <el-button @click="appealDetailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.message-page {
  padding: 32px 0 12px;
}
.message-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 16px;
}
.eyebrow {
  color: var(--ys-primary);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.message-head h1 {
  margin-top: 8px;
  font-size: 30px;
  letter-spacing: -0.03em;
}
.message-head p {
  margin-top: 7px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.page-tabs {
  display: flex;
  gap: 20px;
  margin-bottom: 14px;
  border-bottom: 1px solid #eef1f7;
}
.page-tab {
  padding: 6px 0 11px;
  border: 0;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: #7b8296;
  font-size: 13px;
  cursor: pointer;
}
.page-tab span {
  display: inline-block;
  min-width: 17px;
  margin-left: 5px;
  padding: 1px 5px;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 9.5px;
  text-align: center;
}
.page-tab.active {
  border-bottom-color: var(--ys-primary);
  color: var(--ys-primary);
  font-weight: 700;
}
.filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.message-list,
.appeal-list {
  display: grid;
  gap: 10px;
  min-height: 80px;
}
.message-card {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: 13px;
  width: 100%;
  padding: 16px 18px;
  border: 1px solid #e9ecf3;
  border-radius: 14px;
  background: #fff;
  text-align: left;
  cursor: pointer;
  transition: all 0.18s ease;
}
.message-card:hover {
  border-color: #c7d2fe;
  box-shadow: 0 6px 18px rgba(31, 45, 61, 0.05);
}
.message-card.unread {
  background: #fbfbff;
}
.unread-dot {
  position: absolute;
  top: 15px;
  right: 15px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #ef4444;
}
.message-icon {
  width: 36px;
  height: 36px;
  flex: 0 0 36px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--ys-primary-soft);
  font-size: 16px;
}
.message-main {
  flex: 1;
  min-width: 0;
}
.message-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding-right: 16px;
}
.message-title-row h3 {
  font-size: 13.5px;
}
.message-time {
  margin-left: auto;
  color: #b1b7c6;
  font-size: 10.5px;
}
.message-main p {
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 12px;
  line-height: 1.65;
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}
.appeal-card {
  width: 100%;
  padding: 15px 17px;
  border: 1px solid #e9ecf3;
  border-radius: 13px;
  background: #fff;
  text-align: left;
  cursor: pointer;
}
.appeal-card:hover {
  border-color: #c7d2fe;
}
.appeal-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.appeal-time {
  color: #b1b7c6;
  font-size: 10.5px;
}
.appeal-card h3 {
  margin-top: 9px;
  color: var(--ys-text);
  font-size: 13px;
  line-height: 1.5;
}
.appeal-card p {
  margin-top: 5px;
  color: var(--ys-muted);
  font-size: 11.5px;
  line-height: 1.6;
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}
.appeal-foot {
  display: flex;
  gap: 14px;
  margin-top: 9px;
  color: #9aa1b2;
  font-size: 10.5px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.dialog-loading {
  padding: 15px 0;
}
.message-detail-head,
.appeal-detail-head {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #9aa1b2;
  font-size: 11px;
}
.message-detail-head + h2 {
  margin-top: 12px;
  font-size: 19px;
}
.message-detail-content {
  margin-top: 12px;
  color: var(--ys-text-2);
  font-size: 13px;
  line-height: 1.8;
  white-space: pre-wrap;
}
.appeal-detail-stem {
  margin-top: 14px;
  color: var(--ys-text);
  font-size: 15px;
  line-height: 1.7;
}
.detail-block {
  margin-top: 15px;
}
.detail-label {
  color: #9aa1b2;
  font-size: 10.5px;
}
.detail-block p {
  margin-top: 5px;
  color: var(--ys-text-2);
  font-size: 12.5px;
  line-height: 1.75;
  white-space: pre-wrap;
}
.score-compare {
  display: flex;
  gap: 24px;
  margin-top: 16px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #f8f9fc;
}
.score-compare span {
  display: block;
  color: #9aa1b2;
  font-size: 10.5px;
}
.score-compare b {
  display: block;
  margin-top: 3px;
  color: var(--ys-primary);
  font-size: 20px;
}
.review-block {
  padding: 12px 14px;
  border-radius: 10px;
  background: #f0fdf4;
}
@media (max-width: 620px) {
  .message-head {
    align-items: flex-start;
    flex-direction: column;
  }
  .message-time {
    width: 100%;
    margin-left: 0;
  }
}
</style>
