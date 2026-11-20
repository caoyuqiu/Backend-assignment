import type { Directive } from 'vue';
import { useAdminAuthStore } from '@/stores/auth';

/**
 * v-permission 指令：元素在缺少指定权限点时从 DOM 移除。
 * 仅作体验优化，服务端仍必须二次校验。
 *
 * 用法：<el-button v-permission="'student.export_masked'">导出</el-button>
 */
export const permissionDirective: Directive<HTMLElement, string> = {
  mounted(el, binding) {
    const auth = useAdminAuthStore();
    if (binding.value && !auth.hasPermission(binding.value)) {
      el.parentNode?.removeChild(el);
    }
  },
};
