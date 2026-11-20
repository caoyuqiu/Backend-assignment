<script setup lang="ts">
import { onUnmounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { sendSmsCode } from '@/api';
import { useAuthStore } from '@/stores/auth';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const form = reactive({
  phone: '',
  smsCode: '',
  password: '',
  confirmPassword: '',
  nickname: '',
  termsAgreed: false,
  ageConfirmed: false,
});
const sending = ref(false);
const submitting = ref(false);
const countdown = ref(0);
let timer: ReturnType<typeof setInterval> | null = null;

function startCountdown(seconds: number) {
  countdown.value = seconds;
  if (timer) clearInterval(timer);
  timer = setInterval(() => {
    countdown.value -= 1;
    if (countdown.value <= 0 && timer) {
      clearInterval(timer);
      timer = null;
    }
  }, 1000);
}

async function sendCode() {
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  sending.value = true;
  try {
    const result = await sendSmsCode({ phone: form.phone, scene: 'register' });
    startCountdown(result.next_send_after || 60);
    ElMessage.success('验证码已发送，本地开发验证码为 123456');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '验证码发送失败');
  } finally {
    sending.value = false;
  }
}

function validate() {
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return false;
  }
  if (!form.smsCode.trim()) {
    ElMessage.warning('请输入短信验证码');
    return false;
  }
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(form.password)) {
    ElMessage.warning('密码需为 8—32 位，且至少包含字母和数字');
    return false;
  }
  if (form.password !== form.confirmPassword) {
    ElMessage.warning('两次输入的密码不一致');
    return false;
  }
  if (!form.termsAgreed) {
    ElMessage.warning('请先同意用户协议与隐私政策');
    return false;
  }
  if (!form.ageConfirmed) {
    ElMessage.warning('请确认已满 18 岁');
    return false;
  }
  return true;
}

async function submit() {
  if (!validate()) return;
  submitting.value = true;
  try {
    await auth.register({
      phone: form.phone,
      sms_code: form.smsCode.trim(),
      password: form.password,
      nickname: form.nickname.trim() || undefined,
      terms_agreed: form.termsAgreed,
      age_confirmed: form.ageConfirmed,
    });
    ElMessage.success('注册成功，已为你登录');
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
      ? route.query.redirect
      : '/';
    void router.push(redirect);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '注册失败');
  } finally {
    submitting.value = false;
  }
}

onUnmounted(() => {
  if (timer) clearInterval(timer);
});
</script>

<template>
  <div class="register-page">
    <div class="register-orbit orbit-one" />
    <div class="register-orbit orbit-two" />

    <router-link class="brand" to="/">
      <span class="brand-mark">☁</span>
      <span class="brand-copy">
        云枢智学
        <small>YUNSHU AI LEARNING</small>
      </span>
    </router-link>

    <div class="register-card">
      <div class="card-head">
        <h1>创建你的账号</h1>
        <p>注册即学员，开始刷题、学习路线与 AI 面试训练</p>
      </div>

      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="手机号">
          <el-input v-model="form.phone" size="large" maxlength="11" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="短信验证码">
          <div class="code-row">
            <el-input
              v-model="form.smsCode"
              size="large"
              maxlength="6"
              placeholder="请输入验证码"
            />
            <el-button
              class="code-btn"
              size="large"
              :disabled="countdown > 0"
              :loading="sending"
              @click="sendCode"
            >
              {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
            </el-button>
          </div>
          <div class="field-hint">本地开发验证码：123456</div>
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="form.password"
            type="password"
            size="large"
            show-password
            placeholder="8—32 位，至少包含字母和数字"
          />
        </el-form-item>
        <el-form-item label="确认密码">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            size="large"
            show-password
            placeholder="请再次输入密码"
          />
        </el-form-item>
        <el-form-item label="昵称（选填）">
          <el-input v-model="form.nickname" size="large" maxlength="50" placeholder="不填则默认使用“学员+手机号后四位”" />
        </el-form-item>

        <div class="agreements">
          <el-checkbox v-model="form.termsAgreed">
            我已阅读并同意《用户协议》和《隐私政策》
          </el-checkbox>
          <el-checkbox v-model="form.ageConfirmed">我已满 18 岁</el-checkbox>
        </div>

        <el-button type="primary" native-type="submit" size="large" class="submit-btn" :loading="submitting">
          注册并登录
        </el-button>
      </el-form>

      <div class="links">
        已有账号？
        <router-link :to="{ name: 'login', query: route.query }">返回登录</router-link>
      </div>
    </div>
  </div>
</template>

<style scoped>
.register-page {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 78px 24px 40px;
  overflow: hidden;
  background: linear-gradient(120deg, #1e1b4b 0%, #4338ca 55%, #7c3aed 100%);
}
.register-page::after {
  content: '';
  position: absolute;
  right: 8%;
  bottom: -180px;
  width: 360px;
  height: 360px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(103, 232, 249, 0.3), transparent 65%);
}
.register-orbit {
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
.brand {
  position: absolute;
  top: 28px;
  left: 50%;
  transform: translateX(-50%);
  display: flex;
  align-items: center;
  gap: 10px;
  color: #fff;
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
.register-card {
  position: relative;
  z-index: 1;
  width: min(480px, 100%);
  padding: 30px 30px 26px;
  border-radius: 20px;
  background: #fff;
  box-shadow: 0 30px 70px rgba(15, 23, 42, 0.28);
}
.card-head h1 {
  font-size: 24px;
  letter-spacing: -0.02em;
}
.card-head p {
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.register-card :deep(.el-form) {
  margin-top: 20px;
}
.code-row {
  display: flex;
  gap: 10px;
  width: 100%;
}
.code-row :deep(.el-input) {
  flex: 1;
}
.code-btn {
  flex: 0 0 116px;
}
.field-hint {
  margin-top: 5px;
  color: #9aa1b2;
  font-size: 11.5px;
}
.agreements {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 6px 0 18px;
}
.agreements :deep(.el-checkbox) {
  height: auto;
  white-space: normal;
  line-height: 1.5;
}
.agreements :deep(.el-checkbox__label) {
  font-size: 12px;
  color: var(--ys-muted);
}
.submit-btn {
  width: 100%;
  background: linear-gradient(135deg, var(--ys-primary), var(--ys-primary-2));
  border: 0;
}
.links {
  margin-top: 16px;
  text-align: center;
  color: var(--ys-muted);
  font-size: 12.5px;
}
.links a {
  color: var(--ys-primary);
  font-weight: 600;
}
@media (max-width: 560px) {
  .register-page {
    padding: 86px 16px 28px;
  }
  .register-card {
    padding: 24px 20px 22px;
  }
  .brand {
    top: 22px;
  }
}
</style>
