<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { getUnreadMessageCount } from '@/api';
import { useAuthStore } from '@/stores/auth';

const auth = useAuthStore();
const route = useRoute();
const router = useRouter();
const mobileOpen = ref(false);
const unreadCount = ref(0);

const navItems = [
  { path: '/', title: '首页' },
  { path: '/learning', title: '学习路线' },
  { path: '/question-bank', title: '题库中心' },
  { path: '/interview', title: 'AI 面试' },
  { path: '/ability', title: '能力中心' },
];

const initial = computed(() => {
  const name = auth.student?.nickname?.trim();
  if (name) return name.slice(0, 1).toUpperCase();
  return String(auth.student?.id ?? 'U').slice(0, 1).toUpperCase();
});

async function refreshUnread() {
  if (!auth.isLoggedIn) {
    unreadCount.value = 0;
    return;
  }
  try {
    const result = await getUnreadMessageCount();
    unreadCount.value = result.unread_count;
  } catch {
    unreadCount.value = 0;
  }
}

onMounted(async () => {
  await auth.ensureSession();
  await refreshUnread();
  window.addEventListener('ys:messages-read', refreshUnread);
});

onUnmounted(() => {
  window.removeEventListener('ys:messages-read', refreshUnread);
});

watch(
  () => route.path,
  () => {
    mobileOpen.value = false;
    void refreshUnread();
  },
);

watch(
  () => auth.isLoggedIn,
  () => {
    void refreshUnread();
  },
);

function isActive(path: string) {
  return path === '/' ? route.path === '/' : route.path.startsWith(path);
}

function goLogin() {
  void router.push({ name: 'login', query: { redirect: route.fullPath } });
}

function goRegister() {
  void router.push({ name: 'register', query: { redirect: route.fullPath } });
}

async function onUserCommand(command: string) {
  if (command === 'logout') {
    await auth.logout();
    ElMessage.success('已退出登录');
    void router.push({ name: 'home' });
    return;
  }
  const pathMap: Record<string, string> = {
    profile: '/profile',
    messages: '/messages',
    interviews: '/interview',
  };
  const path = pathMap[command];
  if (path) {
    void router.push(path);
  }
}
</script>

<template>
  <div class="layout">
    <header class="topbar">
      <div class="container topbar-inner">
        <router-link class="brand" to="/">
          <span class="brand-mark">☁</span>
          <span class="brand-copy">
            云枢智学
            <small>YUNSHU AI LEARNING</small>
          </span>
        </router-link>

        <nav v-if="auth.isLoggedIn" class="nav" :class="{ open: mobileOpen }">
          <router-link
            v-for="item in navItems"
            :key="item.path"
            :to="item.path"
            :class="{ active: isActive(item.path) }"
          >
            {{ item.title }}
          </router-link>
          <div class="nav-mobile-extra">
            <router-link to="/messages">消息中心</router-link>
            <router-link to="/profile">个人中心</router-link>
          </div>
        </nav>

        <div class="topbar-right">
          <router-link v-if="auth.isLoggedIn" to="/messages" class="icon-link" title="消息中心">
            🔔
            <span v-if="unreadCount > 0" class="icon-badge">
              {{ unreadCount > 99 ? '99+' : unreadCount }}
            </span>
          </router-link>
          <template v-if="auth.isLoggedIn">
            <el-dropdown trigger="click" @command="onUserCommand">
              <button class="avatar" type="button" title="账号菜单">{{ initial }}</button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item disabled>
                    {{ auth.student?.nickname ?? auth.student?.id }}
                  </el-dropdown-item>
                  <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                  <el-dropdown-item command="interviews">我的面试</el-dropdown-item>
                  <el-dropdown-item command="messages">消息中心</el-dropdown-item>
                  <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <button class="login-link" type="button" @click="goLogin">登录</button>
            <button class="register-link" type="button" @click="goRegister">免费注册</button>
          </template>
          <button
            v-if="auth.isLoggedIn"
            class="menu-toggle"
            type="button"
            :aria-expanded="mobileOpen"
            aria-label="打开菜单"
            @click="mobileOpen = !mobileOpen"
          >
            {{ mobileOpen ? '×' : '☰' }}
          </button>
        </div>
      </div>
    </header>

    <main class="main">
      <router-view />
    </main>

    <footer class="footer">
      <div class="container footer-inner">
        <div>
          <div class="footer-brand">
            <span class="brand-mark brand-mark-small">☁</span>
            <span>云枢智学</span>
          </div>
          <div class="footer-tagline">AI 驱动的学习与面试训练平台</div>
        </div>
        <div class="footer-links">
          <router-link to="/">首页</router-link>
          <router-link to="/question-bank">题库中心</router-link>
          <router-link to="/interview">AI 面试</router-link>
          <router-link to="/ability">能力中心</router-link>
        </div>
      </div>
      <div class="container footer-copy">
        云枢智学 · 学、练、面、评一体化训练平台
      </div>
    </footer>
  </div>
</template>

<style scoped>
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--ys-bg);
}
.topbar {
  position: sticky;
  top: 0;
  z-index: 50;
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: saturate(180%) blur(14px);
  border-bottom: 1px solid var(--ys-line);
}
.topbar-inner {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 28px;
}
.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  font-weight: 800;
  font-size: 17px;
  letter-spacing: -0.02em;
  white-space: nowrap;
}
.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  font-size: 17px;
  color: #fff;
  background: linear-gradient(135deg, var(--ys-primary), var(--ys-primary-2));
  box-shadow: 0 6px 14px rgba(79, 70, 229, 0.28);
}
.brand-copy small {
  display: block;
  margin-top: -3px;
  color: var(--ys-muted);
  font-size: 9px;
  font-weight: 500;
  letter-spacing: 0.12em;
}
.nav {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
}
.nav a {
  padding: 8px 13px;
  border-radius: 9px;
  color: var(--ys-text-2);
  font-size: 13.5px;
  font-weight: 550;
  white-space: nowrap;
  transition: background 0.16s ease, color 0.16s ease;
}
.nav a:hover {
  background: #f0f2f8;
  color: var(--ys-text);
}
.nav a.active {
  background: var(--ys-primary-soft);
  color: var(--ys-primary);
  font-weight: 650;
}
.nav-mobile-extra {
  display: none;
}
.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-left: auto;
}
.icon-link {
  position: relative;
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  font-size: 16px;
  color: var(--ys-text-2);
}
.icon-link:hover {
  background: #f0f2f8;
}
.icon-badge {
  position: absolute;
  top: -1px;
  right: -3px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  display: grid;
  place-items: center;
  border: 2px solid #fff;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 9px;
  font-weight: 700;
  line-height: 1;
}
.avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  border: 2px solid #fff;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #818cf8, #a78bfa);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  box-shadow: 0 0 0 1px var(--ys-line);
}
.login-link,
.register-link {
  border: 0;
  cursor: pointer;
  border-radius: 9px;
  padding: 7px 14px;
  font-size: 13px;
  font-weight: 600;
  transition: background 0.16s ease, color 0.16s ease;
}
.login-link {
  background: transparent;
  color: var(--ys-text-2);
}
.login-link:hover {
  background: #f0f2f8;
}
.register-link {
  color: #fff;
  background: linear-gradient(135deg, var(--ys-primary), var(--ys-primary-2));
  box-shadow: 0 4px 12px rgba(79, 70, 229, 0.22);
}
.register-link:hover {
  filter: brightness(1.05);
}
.menu-toggle {
  display: none;
  width: 34px;
  height: 34px;
  border: 1px solid var(--ys-line);
  border-radius: 9px;
  background: #fff;
  color: var(--ys-text-2);
  font-size: 16px;
  cursor: pointer;
}
.main {
  flex: 1;
}
.footer {
  margin-top: 56px;
  border-top: 1px solid var(--ys-line);
  background: #fff;
  padding: 28px 0 22px;
}
.footer-inner {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}
.footer-brand {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 14px;
  font-weight: 700;
}
.brand-mark-small {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  font-size: 13px;
  box-shadow: none;
}
.footer-tagline {
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 12px;
}
.footer-links {
  display: flex;
  gap: 24px;
  color: var(--ys-muted);
  font-size: 12.5px;
  flex-wrap: wrap;
}
.footer-links a:hover {
  color: var(--ys-primary);
}
.footer-copy {
  margin-top: 22px;
  padding-top: 16px;
  border-top: 1px solid #f1f2f6;
  color: #a0a6b5;
  font-size: 11.5px;
}
@media (max-width: 900px) {
  .nav {
    display: none;
  }
  .nav.open {
    display: flex;
    flex-direction: column;
    align-items: stretch;
    position: absolute;
    top: 64px;
    left: 0;
    right: 0;
    padding: 10px 16px 14px;
    background: #fff;
    border-bottom: 1px solid var(--ys-line);
    box-shadow: 0 16px 30px rgba(16, 24, 40, 0.08);
    gap: 2px;
    flex: none;
  }
  .nav.open a {
    padding: 10px 12px;
  }
  .nav-mobile-extra {
    display: flex;
    flex-direction: column;
    gap: 2px;
    margin-top: 6px;
    padding-top: 6px;
    border-top: 1px solid #f1f2f6;
  }
  .menu-toggle {
    display: grid;
    place-items: center;
  }
  .topbar-inner {
    gap: 14px;
  }
}
@media (max-width: 560px) {
  .brand-copy small {
    display: none;
  }
  .register-link {
    display: none;
  }
}
</style>
