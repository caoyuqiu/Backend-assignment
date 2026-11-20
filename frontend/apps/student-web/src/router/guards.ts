import type { Router } from 'vue-router';
import { useAuthStore } from '@/stores/auth';

/**
 * 全局路由守卫：需要登录的页面先解析会话，未登录跳转登录页并带回跳地址。
 */
export function setupGuards(router: Router) {
  router.beforeEach(async (to) => {
    if (!to.meta.requiresAuth) {
      return true;
    }
    const auth = useAuthStore();
    await auth.ensureSession();
    if (!auth.isLoggedIn) {
      return { name: 'login', query: { redirect: to.fullPath } };
    }
    return true;
  });
}
