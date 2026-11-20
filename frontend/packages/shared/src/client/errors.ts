import type { AxiosError } from 'axios';
import type { ApiResult, FieldError } from '../types/api';

/** 前端抛出的统一 API 错误 */
export class ApiError extends Error {
  code: string;
  status: number;
  details?: unknown;
  requestId?: string;
  fieldErrors?: FieldError[];

  constructor(message: string, code: string, status: number, opts?: {
    details?: unknown;
    requestId?: string;
  }) {
    super(message);
    this.name = 'ApiError';
    this.code = code;
    this.status = status;
    this.details = opts?.details;
    this.requestId = opts?.requestId;
  }
}

/** 常见错误码 -> 展示文案（未收录时直接展示服务端 message） */
const ERROR_MESSAGE_MAP: Record<string, string> = {
  VALIDATION_ERROR: '请求参数校验失败',
  UNAUTHENTICATED: '请先登录',
  SESSION_EXPIRED: '登录已过期，请重新登录',
  FORBIDDEN: '没有操作权限',
  CSRF_INVALID: '请求校验失败，请刷新后重试',
  RATE_LIMITED: '操作过于频繁，请稍后再试',
  AUTH_ACCOUNT_LOCKED: '账号已锁定，请稍后再试',
  AUTH_ACCOUNT_DISABLED: '账号已禁用',
  AUTH_INVALID_CREDENTIALS: '账号或密码错误',
  ADMIN_ACCOUNT_LOCKED: '账号已锁定，请稍后再试',
  ADMIN_ACCOUNT_DISABLED: '后台账号已停用',
  AUTH_CAPTCHA_INVALID: '验证码错误',
  AUTH_CAPTCHA_EXPIRED: '验证码已过期，请刷新',
  INTERVIEW_DAILY_QUOTA_EXHAUSTED: '当日面试次数已用完',
  FILE_TOO_LARGE: '文件超过大小限制',
  INTERNAL_ERROR: '服务异常，请稍后再试',
};

/** 将错误码转换为对用户友好的文案 */
export function friendlyMessage(code: string, fallback: string): string {
  return ERROR_MESSAGE_MAP[code] ?? fallback;
}

/** 从 axios 错误中提取后端统一错误体（若存在） */
export function extractErrorBody(error: AxiosError): ApiResult | null {
  const data = error.response?.data as ApiResult | undefined;
  if (data && typeof data === 'object' && 'code' in data) {
    return data;
  }
  return null;
}
