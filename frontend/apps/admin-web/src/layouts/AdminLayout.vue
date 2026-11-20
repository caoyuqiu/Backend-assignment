<script setup lang="ts">
import { computed, ref, type Component } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import {
  ArrowDown,
  Avatar,
  ChatDotSquare,
  Connection,
  DataBoard,
  Expand,
  Files,
  Fold,
  FolderOpened,
  Grid,
  Guide,
  HomeFilled,
  Key,
  Memo,
  Notebook,
  Odometer,
  PieChart,
  Stamp,
  SwitchButton,
  Tickets,
  TrendCharts,
  User,
  UserFilled,
  VideoPlay,
} from '@element-plus/icons-vue';
import { menuGroups } from '@/menu';
import { useAdminAuthStore } from '@/stores/auth';

const auth = useAdminAuthStore();
const route = useRoute();
const router = useRouter();

/** 侧边栏是否折叠 */
const collapsed = ref(false);

/** 图标注册表：把菜单配置里的字符串解析为组件 */
const iconMap: Record<string, Component> = {
  Odometer,
  DataBoard,
  FolderOpened,
  Grid,
  VideoPlay,
  Notebook,
  ChatDotSquare,
  Files,
  Guide,
  TrendCharts,
  PieChart,
  Connection,
  Stamp,
  UserFilled,
  User,
  Avatar,
  Key,
  Tickets,
  Memo,
};

/** 默认展开全部菜单分组，保证当前页可见 */
const openedGroups = menuGroups.map((group) => group.title);

const pageTitle = computed(() => String(route.meta.title ?? ''));
const groupTitle = computed(() => String(route.meta.group ?? ''));

const ROLE_LABELS: Record<string, string> = {
  super_admin: '超级管理员',
  content_reviewer: '内容审核',
  operator: '运营人员',
};
const roleLabel = computed(() => {
  const code = auth.admin?.role_code;
  return code ? (ROLE_LABELS[code] ?? code) : '';
});
const userInitial = computed(() => (auth.admin?.display_name ?? 'A').trim().slice(0, 1).toUpperCase());

/** 按权限点过滤菜单：无权限的菜单不展示（服务端仍会二次校验） */
const visibleGroups = computed(() =>
  menuGroups
    .map((group) => ({
      ...group,
      items: group.items.filter(
        (item) => !item.hidden && (!item.permission || auth.hasPermission(item.permission ?? '')),
      ),
    }))
    .filter((group) => group.items.length > 0),
);

function indexOf(path: string) {
  return path === '' ? '/' : `/${path}`;
}

function onCommand(command: string) {
  if (command === 'logout') {
    void logout();
  }
}

async function logout() {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', { type: 'warning' });
  } catch {
    return;
  }
  await auth.logout();
  ElMessage.success('已退出登录');
  void router.push({ name: 'login' });
}
</script>

<template>
  <el-container class="admin">
    <el-aside :width="collapsed ? '64px' : '220px'" class="aside">
      <div class="brand" :class="{ collapsed }">
        <span class="logo">云</span>
        <span v-show="!collapsed" class="brand-text">云枢智学 · 管理端</span>
      </div>

      <el-menu
        :default-active="route.path"
        :default-openeds="openedGroups"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        class="menu"
      >
        <el-sub-menu v-for="group in visibleGroups" :key="group.title" :index="group.title">
          <template #title>
            <el-icon><component :is="iconMap[group.icon]" /></el-icon>
            <span>{{ group.title }}</span>
          </template>
          <el-menu-item v-for="item in group.items" :key="item.path" :index="indexOf(item.path)">
            <el-icon><component :is="iconMap[item.icon]" /></el-icon>
            <template #title>{{ item.title }}</template>
          </el-menu-item>
        </el-sub-menu>
      </el-menu>
    </el-aside>

    <el-container class="body">
      <el-header class="header">
        <div class="header-left">
          <el-button text class="collapse-btn" @click="collapsed = !collapsed">
            <el-icon :size="18">
              <component :is="collapsed ? Expand : Fold" />
            </el-icon>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/' }">
              <span class="crumb-home"><el-icon><HomeFilled /></el-icon> 首页</span>
            </el-breadcrumb-item>
            <el-breadcrumb-item v-if="groupTitle">{{ groupTitle }}</el-breadcrumb-item>
            <el-breadcrumb-item>{{ pageTitle }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <el-dropdown trigger="click" @command="onCommand">
            <span class="user-trigger">
              <el-avatar :size="30" class="avatar">{{ userInitial }}</el-avatar>
              <span class="user-name">{{ auth.admin?.display_name ?? '未登录' }}</span>
              <el-tag v-if="roleLabel" size="small" type="info" effect="plain">{{ roleLabel }}</el-tag>
              <el-icon class="arrow"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>

      <el-footer height="40px" class="footer">云枢智学 · 管理后台 © 2026</el-footer>
    </el-container>
  </el-container>
</template>

<style scoped>
.admin {
  height: 100vh;
}
.aside {
  background: #001529;
  transition: width 0.2s ease;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.brand {
  flex: 0 0 56px;
  height: 56px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  color: #fff;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  background: #002140;
}
.brand.collapsed {
  justify-content: center;
  padding: 0;
}
.logo {
  flex: 0 0 30px;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  font-weight: 700;
  background: linear-gradient(135deg, #1677ff, #69b1ff);
}
.brand-text {
  font-size: 15px;
}
.menu {
  flex: 1;
  width: 100%;
  overflow-y: auto;
  border-right: none;
  background: #001529;
}
:deep(.el-menu) {
  background: #001529;
  border-right: none;
}
:deep(.el-sub-menu__title),
:deep(.el-menu-item) {
  color: #b7c0cd;
}
:deep(.el-sub-menu__title:hover),
:deep(.el-menu-item:hover) {
  background: #0b2a4a;
  color: #fff;
}
:deep(.el-menu-item.is-active) {
  background: #1677ff;
  color: #fff;
}
:deep(.el-sub-menu .el-menu) {
  background: #000c17;
}

.body {
  min-width: 0;
}
.header {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  box-shadow: 0 1px 4px rgba(0, 21, 41, 0.06);
  z-index: 5;
}
.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}
.collapse-btn {
  color: #606266;
}
.crumb-home {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.header-right {
  display: flex;
  align-items: center;
}
.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: #303133;
  outline: none;
}
.avatar {
  background: #1677ff;
  color: #fff;
  font-size: 13px;
}
.user-name {
  font-size: 14px;
}
.arrow {
  color: #909399;
  font-size: 12px;
}
.main {
  flex: 1;
  padding: 16px;
  overflow: auto;
  background: #f0f2f5;
}
.footer {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: #909399;
  background: #f0f2f5;
  border-top: 1px solid #ebeef5;
}
</style>
