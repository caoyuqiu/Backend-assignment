import type { Router } from 'vue-router';
import { useAdminAuthStore } from '@/stores/auth';

/**
 * 管理端路由守卫：校验后台登录态与路由声明的权限点。
 */
export function setupGuards(router: Router) {
  router.beforeEach(async (to) => {
    if (!to.meta.requiresAuth) {
      return true;
    }
    const auth = useAdminAuthStore();
    await auth.ensureSession();

    if (!auth.isLoggedIn) {
      return { name: 'login', query: { redirect: to.fullPath } };
    }

    const permission = to.meta.permission as string | undefined;
    if (permission && !auth.hasPermission(permission)) {
      // 无权访问目标页时回看板；已在看板则不重复跳转，避免死循环
      return to.name === 'dashboard' ? true : { name: 'dashboard' };
    }
    return true;
  });
}
