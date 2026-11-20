/** 常用展示格式化与字典。 */

export function formatDateTime(value?: string | null): string {
  if (!value) return '-';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '-';
  return date
    .toLocaleString('zh-CN', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    })
    .replace(/\//g, '-');
}

export function dictLabel(map: Record<string, string>, code?: string | null): string {
  if (!code) return '-';
  return map[code] ?? code;
}

export const STUDENT_STATUS_LABEL: Record<string, string> = {
  active: '正常',
  disabled: '已禁用',
  cancelling: '注销中',
};

export const ADMIN_STATUS_LABEL: Record<string, string> = {
  active: '启用',
  disabled: '停用',
};

export const ROLE_LABEL: Record<string, string> = {
  super_admin: '超级管理员',
  content_reviewer: '内容审核',
  operator: '运营人员',
};

export const RESULT_LABEL: Record<string, string> = {
  success: '成功',
  failure: '失败',
};

export const DIFFICULTY_LABEL: Record<string, string> = {
  easy: '简单',
  medium: '中等',
  hard: '困难',
};

export const SESSION_STATUS_LABEL: Record<string, string> = {
  in_progress: '进行中',
  completed: '已完成',
  voided: '已作废',
};

export const QUESTION_TYPE_LABEL: Record<string, string> = {
  single_choice: '单选',
  multiple_choice: '多选',
  true_false: '判断',
  short_answer: '简答',
};

export const QUESTION_STATUS_LABEL: Record<string, string> = {
  pending_review: '待审核',
  published: '已上架',
  rejected: '已驳回',
  offline: '已下架',
};

export const INTERVIEW_SOURCE_LABEL: Record<string, string> = {
  manual: '手动录入',
  knowledge_base: '知识库导入',
};

export const APPEAL_STATUS_LABEL: Record<string, string> = {
  pending: '待复核',
  approved: '已通过',
  rejected: '已驳回',
};

export const MAPPING_TARGET_LABEL: Record<string, string> = {
  stage: '阶段',
  course: '课程',
};

export const EXPORT_TYPE_LABEL: Record<string, string> = {
  masked: '脱敏导出',
  plaintext: '明文导出',
};

export const EXPORT_STATUS_LABEL: Record<string, string> = {
  pending: '待审批',
  approved: '已通过',
  rejected: '已驳回',
  expired: '已过期',
};

export const EXPORT_FIELD_LABEL: Record<string, string> = {
  nickname: '昵称',
  phone: '手机号',
  created_at: '注册时间',
  learning_days: '学习天数',
  answered_count: '刷题数',
  interview_count: '面试数',
};
