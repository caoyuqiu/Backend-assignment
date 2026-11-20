<script setup lang="ts">
import { onUnmounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import {
  confirmPasswordReset,
  loginStudentSms,
  revokeAccountCancellation,
  sendSmsCode,
  verifyPasswordReset,
} from '@/api';
import { useAuthStore } from '@/stores/auth';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const form = reactive({
  phone: '',
  password: '',
});
const submitting = ref(false);
const loginMode = ref<'password' | 'sms'>('password');
const smsForm = reactive({ phone: '', sms_code: '' });
const smsSending = ref(false);
const smsCountdown = ref(0);
let smsTimer: number | null = null;

const resetVisible = ref(false);
const resetStep = ref<1 | 2>(1);
const resetSaving = ref(false);
const resetCodeSending = ref(false);
const resetCountdown = ref(0);
let resetTimer: number | null = null;
const resetForm = reactive({
  phone: '',
  sms_code: '',
  reset_token: '',
  new_password: '',
  confirm_password: '',
});

const revokeVisible = ref(false);
const revokeSaving = ref(false);
const codeSending = ref(false);
const codeCountdown = ref(0);
let countdownTimer: number | null = null;
const revokeForm = reactive({ phone: '', sms_code: '' });

async function submit() {
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  if (!form.password) {
    ElMessage.warning('请输入密码');
    return;
  }
  submitting.value = true;
  try {
    await auth.login({ phone: form.phone, password: form.password });
    ElMessage.success('登录成功');
    const redirect =
      typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
        ? route.query.redirect
        : '/';
    void router.push(redirect);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '登录失败');
  } finally {
    submitting.value = false;
  }
}

async function sendLoginSms() {
  if (smsSending.value || smsCountdown.value > 0) return;
  if (!/^1[3-9]\d{9}$/.test(smsForm.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  smsSending.value = true;
  try {
    await sendSmsCode({ phone: smsForm.phone, scene: 'login' });
    ElMessage.success('验证码已发送');
    smsCountdown.value = 60;
    smsTimer = window.setInterval(() => {
      smsCountdown.value -= 1;
      if (smsCountdown.value <= 0 && smsTimer !== null) {
        window.clearInterval(smsTimer);
        smsTimer = null;
      }
    }, 1000);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '验证码发送失败');
  } finally {
    smsSending.value = false;
  }
}

async function submitSms() {
  if (!/^1[3-9]\d{9}$/.test(smsForm.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  if (!smsForm.sms_code.trim()) {
    ElMessage.warning('请输入短信验证码');
    return;
  }
  submitting.value = true;
  try {
    const data = await loginStudentSms({
      phone: smsForm.phone,
      sms_code: smsForm.sms_code.trim(),
    });
    auth.student = data.student;
    auth.loaded = true;
    ElMessage.success('登录成功');
    const redirect =
      typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
        ? route.query.redirect
        : '/';
    void router.push(redirect);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '登录失败');
  } finally {
    submitting.value = false;
  }
}

function openReset() {
  resetStep.value = 1;
  resetForm.phone = form.phone;
  resetForm.sms_code = '';
  resetForm.reset_token = '';
  resetForm.new_password = '';
  resetForm.confirm_password = '';
  resetVisible.value = true;
}

async function sendResetCode() {
  if (resetCodeSending.value || resetCountdown.value > 0) return;
  if (!/^1[3-9]\d{9}$/.test(resetForm.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  resetCodeSending.value = true;
  try {
    await sendSmsCode({ phone: resetForm.phone, scene: 'reset_password' });
    ElMessage.success('验证码已发送');
    resetCountdown.value = 60;
    resetTimer = window.setInterval(() => {
      resetCountdown.value -= 1;
      if (resetCountdown.value <= 0 && resetTimer !== null) {
        window.clearInterval(resetTimer);
        resetTimer = null;
      }
    }, 1000);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '验证码发送失败');
  } finally {
    resetCodeSending.value = false;
  }
}

async function verifyReset() {
  if (!/^1[3-9]\d{9}$/.test(resetForm.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  if (!resetForm.sms_code.trim()) {
    ElMessage.warning('请输入短信验证码');
    return;
  }
  resetSaving.value = true;
  try {
    const data = await verifyPasswordReset({
      phone: resetForm.phone,
      sms_code: resetForm.sms_code.trim(),
    });
    resetForm.reset_token = data.reset_token;
    resetStep.value = 2;
    ElMessage.success('手机号验证通过，请设置新密码');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '验证失败');
  } finally {
    resetSaving.value = false;
  }
}

async function confirmReset() {
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(resetForm.new_password)) {
    ElMessage.warning('新密码需为 8—32 位，且同时包含字母和数字');
    return;
  }
  if (resetForm.new_password !== resetForm.confirm_password) {
    ElMessage.warning('两次输入的新密码不一致');
    return;
  }
  resetSaving.value = true;
  try {
    await confirmPasswordReset({
      reset_token: resetForm.reset_token,
      new_password: resetForm.new_password,
    });
    resetVisible.value = false;
    ElMessage.success('密码已重置，请使用新密码登录');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '重置密码失败');
  } finally {
    resetSaving.value = false;
  }
}

function oauthLogin(provider: 'wechat' | 'qq' | 'github') {
  let mockAccount = localStorage.getItem('ys_oauth_mock_account');
  if (!mockAccount) {
    mockAccount = crypto.randomUUID();
    localStorage.setItem('ys_oauth_mock_account', mockAccount);
  }
  window.location.href = `/api/v1/public/auth/oauth/${provider}/authorize?redirect=/&mock_account=${mockAccount}`;
}

function openRevoke() {
  revokeForm.phone = form.phone;
  revokeForm.sms_code = '';
  revokeVisible.value = true;
}

async function sendRevokeCode() {
  if (codeSending.value || codeCountdown.value > 0) return;
  if (!/^1[3-9]\d{9}$/.test(revokeForm.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  codeSending.value = true;
  try {
    await sendSmsCode({ phone: revokeForm.phone, scene: 'login' });
    ElMessage.success('验证码已发送');
    codeCountdown.value = 60;
    countdownTimer = window.setInterval(() => {
      codeCountdown.value -= 1;
      if (codeCountdown.value <= 0 && countdownTimer !== null) {
        window.clearInterval(countdownTimer);
        countdownTimer = null;
      }
    }, 1000);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '验证码发送失败');
  } finally {
    codeSending.value = false;
  }
}

async function submitRevoke() {
  if (!/^1[3-9]\d{9}$/.test(revokeForm.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  if (!revokeForm.sms_code.trim()) {
    ElMessage.warning('请输入短信验证码');
    return;
  }
  revokeSaving.value = true;
  try {
    await revokeAccountCancellation({
      phone: revokeForm.phone,
      sms_code: revokeForm.sms_code.trim(),
    });
    revokeVisible.value = false;
    ElMessage.success('注销已撤销，请使用密码重新登录');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '撤销注销失败');
  } finally {
    revokeSaving.value = false;
  }
}

onUnmounted(() => {
  if (countdownTimer !== null) window.clearInterval(countdownTimer);
  if (smsTimer !== null) window.clearInterval(smsTimer);
  if (resetTimer !== null) window.clearInterval(resetTimer);
});
</script>

<template>
  <div class="login-page">
    <div class="login-orbit orbit-one" />
    <div class="login-orbit orbit-two" />

    <div class="login-shell">
      <section class="login-intro">
        <router-link class="brand" to="/">
          <span class="brand-mark">☁</span>
          <span class="brand-copy">
            云枢智学
            <small>YUNSHU AI LEARNING</small>
          </span>
        </router-link>
        <span class="eyebrow">AI 驱动的学习与面试训练平台</span>
        <h1>把 AI 学的，<br /><em>练成能说的</em></h1>
        <p>
          8 个 AI 技术方向、阶段化题库与学习路线。登录后即可刷题、模拟面试，并查看六维能力报告。
        </p>
        <div class="intro-points">
          <span>阶段化题库</span>
          <span>系统化路线</span>
          <span>AI 能力报告</span>
        </div>
      </section>

      <section class="login-card">
        <div class="card-head">
          <h2>登录云枢智学</h2>
          <p>{{ loginMode === 'password' ? '使用手机号和密码继续学习' : '使用手机号和短信验证码登录' }}</p>
        </div>
        <div class="login-tabs">
          <button
            type="button"
            class="login-tab"
            :class="{ active: loginMode === 'password' }"
            @click="loginMode = 'password'"
          >
            密码登录
          </button>
          <button
            type="button"
            class="login-tab"
            :class="{ active: loginMode === 'sms' }"
            @click="loginMode = 'sms'"
          >
            验证码登录
          </button>
        </div>

        <el-form v-if="loginMode === 'password'" label-position="top" @submit.prevent="submit">
          <el-form-item label="手机号">
            <el-input v-model="form.phone" size="large" maxlength="11" placeholder="请输入手机号" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              type="password"
              size="large"
              show-password
              placeholder="请输入密码"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-button
            type="primary"
            native-type="submit"
            size="large"
            class="submit-btn"
            :loading="submitting"
          >
            登录
          </el-button>
        </el-form>

        <el-form v-else label-position="top" @submit.prevent="submitSms">
          <el-form-item label="手机号">
            <el-input v-model="smsForm.phone" size="large" maxlength="11" placeholder="请输入手机号" />
          </el-form-item>
          <el-form-item label="短信验证码">
            <div class="code-row">
              <el-input v-model="smsForm.sms_code" size="large" maxlength="6" placeholder="请输入验证码" />
              <el-button :loading="smsSending" :disabled="smsCountdown > 0" @click="sendLoginSms">
                {{ smsCountdown > 0 ? `${smsCountdown}s` : '获取验证码' }}
              </el-button>
            </div>
          </el-form-item>
          <el-button
            type="primary"
            native-type="submit"
            size="large"
            class="submit-btn"
            :loading="submitting"
          >
            登录
          </el-button>
        </el-form>

        <div class="links">
          <span>还没有账号？</span>
          <router-link :to="{ name: 'register', query: route.query }">立即注册</router-link>
          <span class="divider">·</span>
          <button type="button" class="link-button" @click="openReset">找回密码</button>
          <span class="divider">·</span>
          <button type="button" class="link-button" @click="openRevoke">撤销注销</button>
        </div>

        <div class="oauth-divider"><span>第三方登录</span></div>
        <div class="oauth-buttons">
          <button type="button" class="oauth-btn" @click="oauthLogin('github')">GitHub</button>
          <button type="button" class="oauth-btn" @click="oauthLogin('wechat')">微信</button>
          <button type="button" class="oauth-btn" @click="oauthLogin('qq')">QQ</button>
        </div>
        <div class="links bottom-links">
          <router-link to="/">返回首页</router-link>
        </div>
      </section>
    </div>

    <el-dialog v-model="revokeVisible" title="撤销注销申请" width="440px">
      <p class="revoke-copy">
        账号需处于注销冷静期内。验证通过后将恢复为正常状态，不会自动登录。
      </p>
      <el-form label-position="top">
        <el-form-item label="手机号">
          <el-input v-model="revokeForm.phone" maxlength="11" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="短信验证码">
          <div class="code-row">
            <el-input v-model="revokeForm.sms_code" maxlength="6" placeholder="请输入验证码" />
            <el-button :loading="codeSending" :disabled="codeCountdown > 0" @click="sendRevokeCode">
              {{ codeCountdown > 0 ? `${codeCountdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="revokeVisible = false">取消</el-button>
        <el-button type="primary" :loading="revokeSaving" @click="submitRevoke">
          确认撤销
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetVisible" :title="resetStep === 1 ? '找回密码 · 验证手机号' : '找回密码 · 设置新密码'" width="440px">
      <el-form v-if="resetStep === 1" label-position="top">
        <el-form-item label="手机号">
          <el-input v-model="resetForm.phone" maxlength="11" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="短信验证码">
          <div class="code-row">
            <el-input v-model="resetForm.sms_code" maxlength="6" placeholder="请输入验证码" />
            <el-button :loading="resetCodeSending" :disabled="resetCountdown > 0" @click="sendResetCode">
              {{ resetCountdown > 0 ? `${resetCountdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>
      </el-form>
      <el-form v-else label-position="top">
        <el-form-item label="新密码">
          <el-input v-model="resetForm.new_password" type="password" show-password />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="resetForm.confirm_password" type="password" show-password />
        </el-form-item>
        <div class="dialog-hint">密码需为 8—32 位，且同时包含字母和数字。</div>
      </el-form>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="resetSaving"
          @click="resetStep === 1 ? verifyReset() : confirmReset()"
        >
          {{ resetStep === 1 ? '下一步' : '重置密码' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.login-page {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  padding: 32px;
  background: linear-gradient(120deg, #1e1b4b 0%, #4338ca 55%, #7c3aed 100%);
}
.login-page::after {
  content: '';
  position: absolute;
  right: 8%;
  bottom: -180px;
  width: 360px;
  height: 360px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(103, 232, 249, 0.3), transparent 65%);
}
.login-orbit {
  position: absolute;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 50%;
  pointer-events: none;
}
.orbit-one {
  width: 620px;
  height: 620px;
  right: -220px;
  top: -320px;
}
.orbit-two {
  width: 380px;
  height: 380px;
  left: -160px;
  bottom: -220px;
}
.login-shell {
  position: relative;
  z-index: 1;
  width: min(1040px, 100%);
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) 400px;
  gap: 64px;
  align-items: center;
}
.login-intro {
  color: #fff;
}
.brand {
  display: flex;
  width: fit-content;
  align-items: center;
  gap: 10px;
  font-size: 18px;
  font-weight: 800;
  letter-spacing: -0.02em;
}
.brand-mark {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.24);
  font-size: 18px;
}
.brand-copy small {
  display: block;
  margin-top: -3px;
  color: #c9cdf0;
  font-size: 9px;
  font-weight: 500;
  letter-spacing: 0.12em;
}
.eyebrow {
  display: inline-flex;
  margin-top: 38px;
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.24);
  background: rgba(255, 255, 255, 0.12);
  font-size: 11.5px;
  font-weight: 650;
  letter-spacing: 0.06em;
}
.login-intro h1 {
  margin-top: 16px;
  font-size: 40px;
  line-height: 1.18;
  letter-spacing: -0.03em;
}
.login-intro h1 em {
  font-style: normal;
  background: linear-gradient(90deg, #c7d2fe, #67e8f9);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.login-intro p {
  max-width: 520px;
  margin-top: 16px;
  color: #d7d9f5;
  font-size: 14px;
  line-height: 1.8;
}
.intro-points {
  display: flex;
  gap: 20px;
  flex-wrap: wrap;
  margin-top: 22px;
  color: #c9cdf0;
  font-size: 12px;
}
.intro-points span::before {
  content: '·';
  margin-right: 7px;
  color: #67e8f9;
}
.login-card {
  padding: 30px 28px 26px;
  border-radius: 20px;
  background: #fff;
  box-shadow: 0 30px 70px rgba(15, 23, 42, 0.28);
}
.card-head h2 {
  font-size: 22px;
  letter-spacing: -0.02em;
}
.card-head p {
  margin-top: 5px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.login-card :deep(.el-form) {
  margin-top: 20px;
}
.submit-btn {
  width: 100%;
  margin-top: 4px;
  background: linear-gradient(135deg, var(--ys-primary), var(--ys-primary-2));
  border: 0;
}
.login-tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 18px;
  padding: 3px;
  border-radius: 9px;
  background: #f2f4f9;
}
.login-tab {
  flex: 1;
  padding: 8px 10px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: #7b8296;
  font-size: 12px;
  cursor: pointer;
}
.login-tab.active {
  background: #fff;
  color: var(--ys-primary);
  font-weight: 700;
  box-shadow: 0 2px 7px rgba(31, 45, 61, 0.08);
}
.links {
  margin-top: 16px;
  text-align: center;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.oauth-divider {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 18px 0 12px;
  color: #b1b7c6;
  font-size: 10.5px;
}
.oauth-divider::before,
.oauth-divider::after {
  content: '';
  flex: 1;
  height: 1px;
  background: #eef1f7;
}
.oauth-buttons {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.oauth-btn {
  padding: 9px 8px;
  border: 1px solid #e7eaf2;
  border-radius: 9px;
  background: #fff;
  color: var(--ys-text-2);
  font-size: 11.5px;
  cursor: pointer;
}
.oauth-btn:hover {
  border-color: #c7d2fe;
  color: var(--ys-primary);
}
.bottom-links {
  margin-top: 12px;
}
.links a {
  margin-left: 4px;
  color: var(--ys-primary);
  font-weight: 600;
}
.divider {
  margin: 0 6px;
  color: #d0d3dc;
}
.link-button {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--ys-primary);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}
.revoke-copy {
  margin-bottom: 14px;
  color: var(--ys-muted);
  font-size: 12.5px;
  line-height: 1.7;
}
.code-row {
  display: flex;
  gap: 8px;
  width: 100%;
}
@media (max-width: 900px) {
  .login-page {
    padding: 24px 16px;
  }
  .login-shell {
    grid-template-columns: 1fr;
    gap: 28px;
  }
  .login-intro h1 {
    font-size: 32px;
  }
  .login-intro p {
    font-size: 13px;
  }
  .eyebrow {
    margin-top: 24px;
  }
  .login-card {
    max-width: 460px;
    width: 100%;
    margin: 0 auto;
  }
}
</style>
