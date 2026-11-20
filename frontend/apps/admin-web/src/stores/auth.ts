import { defineStore } from 'pinia';
import {
  adminLogin,
  adminLogout,
  fetchAdminSession,
  type AdminInfo,
  type AdminLoginPayload,
} from '@/api';

export const useAdminAuthStore = defineStore('adminAuth', {
  state: () => ({
    admin: null as AdminInfo | null,
    permissions: [] as string[],
    loaded: false,
  }),
  getters: {
    isLoggedIn: (state) => state.admin !== null,
    /** 超级管理员固定拥有全部权限点（与后端规则一致） */
    hasPermission: (state) => (code: string) =>
      state.admin?.role_code === 'super_admin' || state.permissions.includes(code),
  },
  actions: {
    /** 拉取当前会话；未登录时清空，不抛错 */
    async ensureSession(force = false) {
      if (this.loaded && !force) return;
      try {
        const data = await fetchAdminSession();
        this.admin = data.admin;
        this.permissions = data.permissions ?? [];
      } catch {
        this.admin = null;
        this.permissions = [];
      } finally {
        this.loaded = true;
      }
    },
    async login(payload: AdminLoginPayload) {
      const data = await adminLogin(payload);
      this.admin = data.admin;
      this.permissions = data.permissions ?? [];
      this.loaded = true;
    },
    async logout() {
      try {
        await adminLogout();
      } catch {
        // 退出接口异常时仍清理本地状态，避免卡在已登录态
      }
      this.reset();
    },
    reset() {
      this.admin = null;
      this.permissions = [];
      this.loaded = false;
    },
  },
});
