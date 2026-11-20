<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { Key, Lock, User } from '@element-plus/icons-vue';
import LoginBackground from '@/components/LoginBackground.vue';
import { fetchCaptcha } from '@/api';
import { useAdminAuthStore } from '@/stores/auth';

const route = useRoute();
const router = useRouter();
const auth = useAdminAuthStore();

const form = reactive({
  username: '',
  password: '',
  captcha: '',
  captchaId: '',
});

const captchaImg = ref('');
const captchaLoading = ref(false);
const loading = ref(false);
const errorMsg = ref('');

function redirectTarget(): string {
  const target = route.query.redirect;
  return typeof target === 'string' && target.startsWith('/') && !target.startsWith('//')
    ? target
    : '/';
}

async function loadCaptcha() {
  captchaLoading.value = true;
  try {
    const data = await fetchCaptcha();
    form.captchaId = data.captcha_id;
    captchaImg.value = data.image_base64;
    form.captcha = '';
  } catch (e) {
    errorMsg.value = e instanceof Error ? e.message : '验证码加载失败';
  } finally {
    captchaLoading.value = false;
  }
}

onMounted(async () => {
  await loadCaptcha();
  await auth.ensureSession();
  if (auth.isLoggedIn) {
    void router.replace(redirectTarget());
  }
});

async function submit() {
  if (loading.value) return;
  errorMsg.value = '';
  if (!form.username.trim() || !form.password || !form.captcha.trim()) {
    errorMsg.value = '请填写账号、密码和验证码';
    return;
  }
  loading.value = true;
  try {
    await auth.login({
      username: form.username.trim(),
      password: form.password,
      captcha_id: form.captchaId,
      captcha: form.captcha.trim(),
    });
    ElMessage.success('登录成功');
    await router.replace(redirectTarget());
  } catch (e) {
    errorMsg.value = e instanceof Error ? e.message : '登录失败';
    await loadCaptcha();
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="login-page">
    <LoginBackground />
    <div class="glow glow-1" />
    <div class="glow glow-2" />

    <div class="login-shell">
      <section class="brand-panel">
        <div class="brand-logo">云</div>
        <h1 class="brand-title">云枢智学</h1>
        <p class="brand-sub">AI 学习 · 刷题 · 模拟面试 · 能力画像</p>

        <ul class="feature-list">
          <li><span class="dot" />8 个 AI 学科 · 系统化学习路线</li>
          <li><span class="dot" />刷题判分 · 错题本 · 能力雷达</li>
          <li><span class="dot" />AI 模拟面试 · 多维能力报告</li>
          <li><span class="dot" />内容审核 · 数据看板 · 运营管理</li>
        </ul>

        <div class="brand-metrics">
          <div class="metric"><strong>8</strong><span>AI 学科</span></div>
          <div class="metric"><strong>6</strong><span>能力维度</span></div>
          <div class="metric"><strong>25</strong><span>权限点</span></div>
        </div>
      </section>

      <section class="login-card">
        <div class="card-head">
          <h2>管理后台登录</h2>
          <p>YUNSHU · ADMIN CONSOLE</p>
        </div>

        <el-form @submit.prevent="submit">
          <el-form-item>
            <el-input
              v-model="form.username"
              size="large"
              placeholder="账号"
              :prefix-icon="User"
              autocomplete="username"
            />
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="form.password"
              type="password"
              size="large"
              show-password
              placeholder="密码"
              :prefix-icon="Lock"
              autocomplete="current-password"
            />
          </el-form-item>
          <el-form-item>
            <div class="captcha-row">
              <el-input
                v-model="form.captcha"
                size="large"
                placeholder="验证码"
                :prefix-icon="Key"
                maxlength="6"
                @keyup.enter="submit"
              />
              <div class="captcha-img" title="点击刷新验证码" @click="loadCaptcha">
                <img v-if="captchaImg && !captchaLoading" :src="captchaImg" alt="验证码" />
                <span v-else>{{ captchaLoading ? '加载中…' : '点击刷新' }}</span>
              </div>
            </div>
          </el-form-item>

          <el-alert
            v-if="errorMsg"
            :title="errorMsg"
            type="error"
            :closable="false"
            show-icon
            class="alert"
          />

          <el-button
            type="primary"
            native-type="submit"
            size="large"
            :loading="loading"
            class="submit-btn"
          >
            登 录
          </el-button>
        </el-form>

        <p class="card-foot">© 2026 云枢智学 · 仅限授权人员访问</p>
      </section>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  position: relative;
  min-height: 100vh;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  background: radial-gradient(circle at 18% 22%, #0d3a63 0%, #071b31 42%, #030b16 100%);
}
.glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(90px);
  pointer-events: none;
}
.glow-1 {
  width: 520px;
  height: 520px;
  left: -140px;
  top: -140px;
  background: #1677ff;
  opacity: 0.4;
}
.glow-2 {
  width: 460px;
  height: 460px;
  right: -150px;
  bottom: -130px;
  background: #00c2ff;
  opacity: 0.24;
}
.login-shell {
  position: relative;
  z-index: 2;
  width: min(1040px, 92vw);
  display: grid;
  grid-template-columns: 1.15fr 0.85fr;
  gap: 56px;
  align-items: center;
}
.brand-panel {
  color: #dbe9ff;
}
.brand-logo {
  width: 56px;
  height: 56px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  font-weight: 700;
  background: linear-gradient(135deg, #1677ff, #69b1ff);
  box-shadow: 0 8px 30px rgba(22, 119, 255, 0.45);
}
.brand-title {
  margin: 20px 0 8px;
  font-size: 40px;
  letter-spacing: 3px;
  background: linear-gradient(90deg, #e6f0ff, #69b1ff);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.brand-sub {
  margin: 0;
  color: #8fb3d9;
  font-size: 15px;
  letter-spacing: 1px;
}
.feature-list {
  list-style: none;
  padding: 0;
  margin: 30px 0 0;
  display: grid;
  gap: 12px;
}
.feature-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #a9c6e6;
  font-size: 14px;
}
.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #4aa8ff;
  box-shadow: 0 0 10px #4aa8ff;
}
.brand-metrics {
  display: flex;
  gap: 44px;
  margin-top: 38px;
}
.metric strong {
  display: block;
  font-size: 26px;
  color: #e6f0ff;
}
.metric span {
  font-size: 12px;
  color: #7f9fbf;
}
.login-card {
  background: rgba(10, 28, 50, 0.72);
  border: 1px solid rgba(105, 177, 255, 0.18);
  border-radius: 18px;
  box-shadow: 0 24px 70px rgba(0, 0, 0, 0.55), inset 0 1px 0 rgba(255, 255, 255, 0.06);
  backdrop-filter: blur(14px);
  padding: 32px 30px;
}
.card-head h2 {
  margin: 0;
  color: #eaf3ff;
  font-size: 22px;
}
.card-head p {
  margin: 6px 0 24px;
  color: #7f9fbf;
  font-size: 12px;
  letter-spacing: 2px;
}
.captcha-row {
  display: flex;
  gap: 10px;
  width: 100%;
}
.captcha-img {
  width: 120px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(105, 177, 255, 0.25);
  color: #7f9fbf;
  font-size: 12px;
  user-select: none;
}
.captcha-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.alert {
  margin-bottom: 14px;
}
.submit-btn {
  width: 100%;
  height: 46px;
  font-size: 15px;
  letter-spacing: 4px;
  border: none;
  background: linear-gradient(90deg, #1677ff, #00a6ff);
  box-shadow: 0 8px 24px rgba(22, 119, 255, 0.4);
}
.card-foot {
  margin: 18px 0 0;
  text-align: center;
  color: #5f7fa0;
  font-size: 12px;
}

/* 深色输入框 */
.login-card :deep(.el-input__wrapper) {
  background: rgba(255, 255, 255, 0.05);
  box-shadow: 0 0 0 1px rgba(105, 177, 255, 0.22) inset;
}
.login-card :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px rgba(105, 177, 255, 0.4) inset;
}
.login-card :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px #409eff inset;
}
.login-card :deep(.el-input__inner) {
  color: #e6f0ff;
}
.login-card :deep(.el-input__inner::placeholder) {
  color: rgba(230, 240, 255, 0.4);
}
.login-card :deep(.el-input__prefix),
.login-card :deep(.el-input__suffix) {
  color: rgba(230, 240, 255, 0.5);
}

@media (max-width: 960px) {
  .login-shell {
    grid-template-columns: 1fr;
    width: min(460px, 92vw);
    gap: 24px;
  }
  .brand-panel {
    text-align: center;
  }
  .brand-logo {
    margin: 0 auto;
  }
  .feature-list,
  .brand-metrics {
    display: none;
  }
}
</style>
