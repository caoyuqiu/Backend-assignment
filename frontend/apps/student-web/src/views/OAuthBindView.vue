<script setup lang="ts">
import { onUnmounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { bindOAuthPhone, sendSmsCode } from '@/api';
import { useAuthStore } from '@/stores/auth';

const PROVIDER_LABEL: Record<string, string> = {
  github: 'GitHub',
  wechat: '微信',
  qq: 'QQ',
};

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();
const provider = String(route.query.provider ?? 'github');
const ticket = String(route.query.ticket ?? '');
const submitting = ref(false);
const codeSending = ref(false);
const countdown = ref(0);
let timer: number | null = null;

const form = reactive({
  phone: '',
  sms_code: '',
  password: '',
  nickname: '',
  terms_agreed: false,
  age_confirmed: false,
});

async function sendCode() {
  if (codeSending.value || countdown.value > 0) return;
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  codeSending.value = true;
  try {
    await sendSmsCode({ phone: form.phone, scene: 'bind_phone' });
    ElMessage.success('验证码已发送');
    countdown.value = 60;
    timer = window.setInterval(() => {
      countdown.value -= 1;
      if (countdown.value <= 0 && timer !== null) {
        window.clearInterval(timer);
        timer = null;
      }
    }, 1000);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '验证码发送失败');
  } finally {
    codeSending.value = false;
  }
}

async function submit() {
  if (!ticket) {
    ElMessage.error('绑定凭证缺失，请重新发起第三方登录');
    return;
  }
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    ElMessage.warning('请输入正确的手机号');
    return;
  }
  if (!form.sms_code.trim()) {
    ElMessage.warning('请输入短信验证码');
    return;
  }
  if (!form.terms_agreed || !form.age_confirmed) {
    ElMessage.warning('请同意协议并确认已满 18 岁');
    return;
  }
  submitting.value = true;
  try {
    await bindOAuthPhone({
      bind_ticket: ticket,
      phone: form.phone,
      sms_code: form.sms_code.trim(),
      password: form.password || undefined,
      nickname: form.nickname || undefined,
      terms_agreed: form.terms_agreed,
      age_confirmed: form.age_confirmed,
    });
    await auth.ensureSession(true);
    ElMessage.success('绑定成功');
    void router.push('/');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '绑定手机号失败');
  } finally {
    submitting.value = false;
  }
}

onUnmounted(() => {
  if (timer !== null) window.clearInterval(timer);
});
</script>

<template>
  <div class="oauth-page">
    <div class="oauth-card">
      <router-link class="brand" to="/">
        <span class="brand-mark">☁</span>
        <span>云枢智学</span>
      </router-link>
      <span class="eyebrow">第三方首次登录</span>
      <h1>绑定手机号</h1>
      <p class="copy">
        你正在使用 {{ PROVIDER_LABEL[provider] ?? provider }} 登录。首次登录需要绑定手机号；
        手机号已注册时直接绑定已有账号。
      </p>

      <el-form label-position="top">
        <el-form-item label="手机号">
          <el-input v-model="form.phone" maxlength="11" size="large" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="短信验证码">
          <div class="code-row">
            <el-input v-model="form.sms_code" maxlength="6" size="large" placeholder="请输入验证码" />
            <el-button :loading="codeSending" :disabled="countdown > 0" @click="sendCode">
              {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>
        <el-form-item label="昵称（可选）">
          <el-input v-model="form.nickname" maxlength="50" placeholder="新账号可设置昵称" />
        </el-form-item>
        <el-form-item label="密码（新账号必填）">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="8—32 位，包含字母和数字"
          />
        </el-form-item>
      </el-form>

      <el-checkbox v-model="form.terms_agreed">我已阅读并同意用户协议与隐私政策</el-checkbox>
      <el-checkbox v-model="form.age_confirmed">我已确认年满 18 岁</el-checkbox>

      <el-button
        type="primary"
        size="large"
        class="submit-btn"
        :loading="submitting"
        @click="submit"
      >
        绑定并登录
      </el-button>
      <router-link to="/login" class="back-link">返回登录</router-link>
    </div>
  </div>
</template>

<style scoped>
.oauth-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 32px 16px;
  background: linear-gradient(120deg, #1e1b4b 0%, #4338ca 55%, #7c3aed 100%);
}
.oauth-card {
  width: min(460px, 100%);
  padding: 30px;
  border-radius: 20px;
  background: #fff;
  box-shadow: 0 20px 60px rgba(15, 23, 42, 0.25);
}
.brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--ys-text);
  font-size: 15px;
  font-weight: 800;
  text-decoration: none;
}
.brand-mark {
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 9px;
  background: var(--ys-primary-soft);
  color: var(--ys-primary);
}
.eyebrow {
  display: block;
  margin-top: 20px;
  color: var(--ys-primary);
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
}
.oauth-card h1 {
  margin-top: 7px;
  font-size: 26px;
}
.copy {
  margin: 8px 0 18px;
  color: var(--ys-muted);
  font-size: 12px;
  line-height: 1.7;
}
.code-row {
  display: flex;
  gap: 8px;
  width: 100%;
}
.submit-btn {
  width: 100%;
  margin-top: 16px;
}
.back-link {
  display: block;
  margin-top: 14px;
  color: var(--ys-primary);
  font-size: 12px;
  text-align: center;
  text-decoration: none;
}
</style>
