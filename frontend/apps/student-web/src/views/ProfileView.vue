<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import PageContainer from '@/components/PageContainer.vue';
import {
  changeStudentPassword,
  fetchStudentProfile,
  requestAccountCancellation,
  updateRecordingConsent,
  updateStudentProfile,
  type StudentProfile,
} from '@/api';
import { useAuthStore } from '@/stores/auth';

const router = useRouter();
const auth = useAuthStore();
const profile = ref<StudentProfile | null>(null);
const loading = ref(false);
const error = ref<string | null>(null);

const dialogVisible = ref(false);
const saving = ref(false);
const form = reactive({ nickname: '' });

const passwordVisible = ref(false);
const passwordSaving = ref(false);
const passwordForm = reactive({ old_password: '', new_password: '', confirm_password: '' });
const consentSaving = ref(false);
const cancelVisible = ref(false);
const cancelSaving = ref(false);
const cancelForm = reactive({ password: '', confirmation: '' });

const initial = computed(() => {
  const name = profile.value?.nickname?.trim();
  if (name) return name.slice(0, 1).toUpperCase();
  return String(profile.value?.id ?? 'U').slice(0, 1).toUpperCase();
});
const statusLabel = computed(() => {
  const status = profile.value?.status;
  if (status === 'active') return '正常';
  if (status === 'disabled') return '已禁用';
  if (status === 'cancelling') return '注销中';
  return status ?? '-';
});
const statusTagType = computed(() => {
  const status = profile.value?.status;
  if (status === 'active') return 'success';
  if (status === 'disabled') return 'danger';
  return 'warning';
});

function formatDateTime(value?: string | null) {
  if (!value) return '-';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '-';
  return date
    .toLocaleString('zh-CN', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    })
    .replace(/\//g, '-');
}

async function load() {
  loading.value = true;
  error.value = null;
  try {
    profile.value = await fetchStudentProfile();
  } catch (e) {
    error.value = e instanceof Error ? e.message : '资料加载失败';
  } finally {
    loading.value = false;
  }
}

function openEdit() {
  if (!profile.value) return;
  form.nickname = profile.value.nickname;
  dialogVisible.value = true;
}

async function save() {
  const nickname = form.nickname.trim();
  if (!nickname) {
    ElMessage.warning('请输入昵称');
    return;
  }
  if (nickname.length > 50) {
    ElMessage.warning('昵称不能超过 50 字');
    return;
  }
  saving.value = true;
  try {
    profile.value = await updateStudentProfile({ nickname });
    if (auth.student) {
      auth.student.nickname = nickname;
    }
    ElMessage.success('个人资料已更新');
    dialogVisible.value = false;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

function openPasswordDialog() {
  passwordForm.old_password = '';
  passwordForm.new_password = '';
  passwordForm.confirm_password = '';
  passwordVisible.value = true;
}

async function savePassword() {
  if (!passwordForm.old_password) {
    ElMessage.warning('请输入原密码');
    return;
  }
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(passwordForm.new_password)) {
    ElMessage.warning('新密码需为 8—32 位，且同时包含字母和数字');
    return;
  }
  if (passwordForm.new_password !== passwordForm.confirm_password) {
    ElMessage.warning('两次输入的新密码不一致');
    return;
  }
  passwordSaving.value = true;
  try {
    await changeStudentPassword({
      old_password: passwordForm.old_password,
      new_password: passwordForm.new_password,
    });
    passwordVisible.value = false;
    ElMessage.success('密码已修改，其他设备上的会话已失效');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '修改密码失败');
  } finally {
    passwordSaving.value = false;
  }
}

async function toggleRecordingConsent() {
  if (!profile.value || consentSaving.value) return;
  const next = profile.value.recording_consent_status === 'allowed' ? 'withdrawn' : 'allowed';
  try {
    await ElMessageBox.confirm(
      next === 'withdrawn'
        ? '撤回后仅关闭后续录音与语音能力，已有录音（如有）仍保留至到期。是否继续？'
        : '重新允许平台在后续 AI 面试中录音。是否继续？',
      next === 'withdrawn' ? '撤回录音授权' : '恢复录音授权',
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  consentSaving.value = true;
  try {
    const result = await updateRecordingConsent(next);
    profile.value.recording_consent_status = result.recording_consent_status;
    profile.value.recording_consent_updated_at = result.recording_consent_updated_at;
    ElMessage.success(next === 'withdrawn' ? '已撤回录音授权' : '已恢复录音授权');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '更新录音授权失败');
  } finally {
    consentSaving.value = false;
  }
}

function openCancelDialog() {
  cancelForm.password = '';
  cancelForm.confirmation = '';
  cancelVisible.value = true;
}

async function submitCancellation() {
  if (!cancelForm.password) {
    ElMessage.warning('请输入密码');
    return;
  }
  if (cancelForm.confirmation !== 'CANCEL') {
    ElMessage.warning('请输入 CANCEL 确认注销');
    return;
  }
  try {
    await ElMessageBox.confirm(
      '注销申请提交后账号将立即退出登录，进入 30 天冷静期。冷静期结束后将彻底删除全部个人数据，且无法恢复。',
      '确认申请注销',
      { type: 'error', confirmButtonText: '确认注销', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  cancelSaving.value = true;
  try {
    await requestAccountCancellation({
      password: cancelForm.password,
      confirmation: cancelForm.confirmation,
    });
    cancelVisible.value = false;
    auth.reset();
    ElMessage.success('注销申请已提交，30 天内可使用手机号撤销');
    void router.push('/login');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '申请注销失败');
  } finally {
    cancelSaving.value = false;
  }
}

async function logout() {
  await auth.logout();
  ElMessage.success('已退出登录');
  void router.push('/');
}

onMounted(load);
</script>

<template>
  <PageContainer title="个人中心" description="查看和维护你的账号资料">
    <el-skeleton v-if="loading" :rows="6" animated />

    <div v-else-if="error" class="load-error">
      <span>{{ error }}</span>
      <el-button size="small" @click="load">重新加载</el-button>
    </div>

    <template v-else-if="profile">
      <section class="profile-hero">
        <div class="avatar-wrap">
          <div class="avatar">{{ initial }}</div>
        </div>
        <div class="profile-main">
          <div class="name-row">
            <h1>{{ profile.nickname }}</h1>
            <el-tag :type="statusTagType" effect="light" size="small">{{ statusLabel }}</el-tag>
          </div>
          <div class="meta-row">
            <span>{{ profile.phone_masked }}</span>
            <span class="dot">·</span>
            <span>录音授权：{{ profile.recording_consent_status === 'allowed' ? '允许' : '已撤回' }}</span>
          </div>
        </div>
        <el-button type="primary" plain @click="openEdit">编辑资料</el-button>
      </section>

      <div class="content-grid">
        <section class="info-card">
          <div class="card-head">
            <h2>账号信息</h2>
            <span>账户基础资料</span>
          </div>
          <dl class="info-list">
            <div class="info-row">
              <dt>昵称</dt>
              <dd>{{ profile.nickname }}</dd>
            </div>
            <div class="info-row">
              <dt>手机号</dt>
              <dd>{{ profile.phone_masked }}</dd>
            </div>
            <div class="info-row">
              <dt>账号状态</dt>
              <dd>
                <el-tag :type="statusTagType" effect="light" size="small">{{ statusLabel }}</el-tag>
              </dd>
            </div>
            <div class="info-row">
              <dt>录音授权</dt>
              <dd>{{ profile.recording_consent_status === 'allowed' ? '允许' : '已撤回' }}</dd>
            </div>
          </dl>
        </section>

        <section class="info-card">
          <div class="card-head">
            <h2>时间记录</h2>
            <span>账号与登录时间</span>
          </div>
          <dl class="info-list">
            <div class="info-row">
              <dt>注册时间</dt>
              <dd>{{ formatDateTime(profile.created_at) }}</dd>
            </div>
            <div class="info-row">
              <dt>最近登录</dt>
              <dd>{{ formatDateTime(profile.last_login_at) }}</dd>
            </div>
            <div class="info-row">
              <dt>协议同意时间</dt>
              <dd>{{ formatDateTime(profile.terms_agreed_at) }}</dd>
            </div>
            <div class="info-row">
              <dt>录音授权更新时间</dt>
              <dd>{{ formatDateTime(profile.recording_consent_updated_at) }}</dd>
            </div>
          </dl>
        </section>
      </div>

      <section class="security-grid">
        <div class="info-card">
          <div class="card-head">
            <h2>安全设置</h2>
            <span>修改登录密码</span>
          </div>
          <p class="security-copy">修改密码后，其他设备上的登录会话将自动失效。</p>
          <el-button @click="openPasswordDialog">修改密码</el-button>
        </div>

        <div class="info-card">
          <div class="card-head">
            <h2>录音授权</h2>
            <span>隐私设置</span>
          </div>
          <div class="consent-row">
            <el-tag :type="profile.recording_consent_status === 'allowed' ? 'success' : 'info'" effect="light">
              {{ profile.recording_consent_status === 'allowed' ? '已允许' : '已撤回' }}
            </el-tag>
            <span>{{ formatDateTime(profile.recording_consent_updated_at) }}</span>
          </div>
          <p class="security-copy">撤回只关闭后续录音与语音能力，已有录音保留至到期。</p>
          <el-button :loading="consentSaving" @click="toggleRecordingConsent">
            {{ profile.recording_consent_status === 'allowed' ? '撤回授权' : '恢复授权' }}
          </el-button>
        </div>

        <div class="info-card danger-card">
          <div class="card-head">
            <h2>注销账号</h2>
            <span>不可恢复</span>
          </div>
          <p class="security-copy">提交后进入 30 天冷静期，期满将彻底删除全部个人数据。</p>
          <el-button type="danger" plain @click="openCancelDialog">申请注销</el-button>
        </div>
      </section>

      <section class="action-card">
        <div>
          <h3>账号操作</h3>
          <p>退出后需要重新登录才能继续使用题库、学习路线与 AI 面试。</p>
        </div>
        <el-button @click="logout">退出登录</el-button>
      </section>
    </template>

    <el-dialog v-model="dialogVisible" title="编辑个人资料" width="480px">
      <el-form label-position="top">
        <el-form-item label="昵称">
          <el-input
            v-model="form.nickname"
            maxlength="50"
            show-word-limit
            placeholder="请输入昵称"
            @keyup.enter="save"
          />
        </el-form-item>
        <div class="dialog-hint">手机号由注册时确定，暂不支持在个人中心修改。</div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="passwordVisible" title="修改密码" width="460px">
      <el-form label-position="top">
        <el-form-item label="原密码">
          <el-input v-model="passwordForm.old_password" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="passwordForm.new_password" type="password" show-password />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="passwordForm.confirm_password" type="password" show-password />
        </el-form-item>
        <div class="dialog-hint">新密码需为 8—32 位，且同时包含字母和数字。</div>
      </el-form>
      <template #footer>
        <el-button @click="passwordVisible = false">取消</el-button>
        <el-button type="primary" :loading="passwordSaving" @click="savePassword">
          确认修改
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="cancelVisible" title="申请注销账号" width="480px">
      <el-alert
        title="注销后 30 天内可撤销，期满将彻底删除全部个人数据且无法恢复"
        type="error"
        :closable="false"
        show-icon
      />
      <el-form label-position="top" class="cancel-form">
        <el-form-item label="登录密码">
          <el-input v-model="cancelForm.password" type="password" show-password />
        </el-form-item>
        <el-form-item label="输入 CANCEL 确认">
          <el-input v-model="cancelForm.confirmation" placeholder="CANCEL" />
        </el-form-item>
        <div class="dialog-hint">如需撤销注销，可在登录页使用“撤销注销”并验证手机号。</div>
      </el-form>
      <template #footer>
        <el-button @click="cancelVisible = false">取消</el-button>
        <el-button type="danger" :loading="cancelSaving" @click="submitCancellation">
          提交注销申请
        </el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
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
.profile-hero {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 24px 26px;
  border-radius: 18px;
  background: linear-gradient(120deg, #1e1b4b, #4338ca 60%, #7c3aed);
  color: #fff;
  box-shadow: 0 14px 34px rgba(67, 56, 202, 0.18);
}
.avatar {
  width: 64px;
  height: 64px;
  display: grid;
  place-items: center;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.26);
  font-size: 25px;
  font-weight: 700;
}
.profile-main {
  flex: 1;
  min-width: 0;
}
.name-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.name-row h1 {
  font-size: 24px;
  letter-spacing: -0.02em;
}
.meta-row {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 8px;
  color: #d7d9f5;
  font-size: 12.5px;
}
.dot {
  color: #a5b4fc;
}
.profile-hero :deep(.el-button) {
  background: rgba(255, 255, 255, 0.12);
  border-color: rgba(255, 255, 255, 0.32);
  color: #fff;
}
.profile-hero :deep(.el-button:hover) {
  background: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.45);
  color: #fff;
}
.content-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  margin-top: 18px;
}
.security-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-top: 18px;
}
.security-copy {
  min-height: 42px;
  margin: 14px 0;
  color: var(--ys-muted);
  font-size: 12px;
  line-height: 1.7;
}
.consent-row {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-top: 14px;
}
.consent-row span {
  color: #9aa1b2;
  font-size: 10.5px;
}
.danger-card {
  border-color: #fde2e2;
  background: #fffafa;
}
.cancel-form {
  margin-top: 18px;
}
.info-card {
  padding: 22px 24px;
  border: 1px solid #e9ecf3;
  border-radius: 16px;
  background: #fff;
}
.card-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid #f0f2f6;
}
.card-head h2 {
  font-size: 16px;
}
.card-head span {
  color: #9aa1b2;
  font-size: 11.5px;
}
.info-list {
  margin: 0;
}
.info-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 12px 0;
  border-bottom: 1px dashed #f0f2f6;
}
.info-row:last-child {
  border-bottom: 0;
  padding-bottom: 0;
}
.info-row dt {
  color: var(--ys-muted);
  font-size: 12.5px;
}
.info-row dd {
  margin: 0;
  color: var(--ys-text);
  font-size: 13px;
  text-align: right;
}
.action-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin-top: 18px;
  padding: 20px 24px;
  border: 1px solid #e9ecf3;
  border-radius: 16px;
  background: #fff;
}
.action-card h3 {
  font-size: 15px;
}
.action-card p {
  margin-top: 5px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.dialog-hint {
  color: #9aa1b2;
  font-size: 12px;
  line-height: 1.6;
}
@media (max-width: 820px) {
  .content-grid,
  .security-grid {
    grid-template-columns: 1fr;
  }
  .profile-hero {
    align-items: flex-start;
    flex-wrap: wrap;
  }
  .profile-hero :deep(.el-button) {
    margin-left: 82px;
  }
}
@media (max-width: 560px) {
  .profile-hero {
    padding: 20px;
  }
  .profile-hero :deep(.el-button) {
    margin-left: 0;
  }
  .action-card {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
