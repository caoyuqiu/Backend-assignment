import { defineStore } from 'pinia';
import {
  fetchStudentSession,
  loginStudent,
  logoutStudent,
  registerStudent,
  type LoginPayload,
  type RegisterPayload,
  type StudentAccount,
} from '../api';

export const useAuthStore = defineStore('studentAuth', {
  state: () => ({
    student: null as StudentAccount | null,
    loaded: false,
  }),
  getters: {
    isLoggedIn: (state) => state.student !== null,
  },
  actions: {
    /** 拉取当前会话；未登录（401）时置空，不抛错 */
    async ensureSession(force = false) {
      if (this.loaded && !force) return;
      try {
        const data = await fetchStudentSession();
        this.student = data.student;
      } catch {
        this.student = null;
      } finally {
        this.loaded = true;
      }
    },
    async login(payload: LoginPayload) {
      const data = await loginStudent(payload);
      this.student = data.student;
      this.loaded = true;
      return data;
    },
    async register(payload: RegisterPayload) {
      const data = await registerStudent(payload);
      this.student = data.student;
      this.loaded = true;
      return data;
    },
    async logout() {
      try {
        await logoutStudent();
      } catch {
        // 退出接口异常时仍清理本地状态
      }
      this.reset();
    },
    reset() {
      this.student = null;
      this.loaded = false;
    },
  },
});
