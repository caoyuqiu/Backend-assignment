import axios, {
  type AxiosInstance,
  type AxiosRequestConfig,
  type AxiosError,
} from 'axios';
import type { ApiResult } from '../types/api';
import { getCookie } from '../utils/cookie';
import { ApiError, extractErrorBody, friendlyMessage } from './errors';

export interface ApiClientOptions {
  /** 后端基础地址，例如 http://127.0.0.1:8080 */
  baseURL: string;
  /** 本端 CSRF Cookie 名（学员端 / 管理端不同） */
  csrfCookieName: string;
  /** 会话过期后的统一回调（各应用自行实现跳登录） */
  onUnauthorized?: () => void;
}

const WRITE_METHODS = new Set(['post', 'put', 'patch', 'delete']);

export type ApiClient = ReturnType<typeof createApiClient>;

/**
 * 创建带统一约定的 axios 客户端：
 * - 自动携带 Cookie（withCredentials）
 * - 写请求自动附加 X-CSRF-Token（双提交）
 * - 响应解包为 ApiResult；HTTP 错误或业务 code 非 OK 时抛 ApiError
 */
export function createApiClient(options: ApiClientOptions) {
  const http: AxiosInstance = axios.create({
    baseURL: options.baseURL,
    withCredentials: true,
    timeout: 20000,
  });

  http.interceptors.request.use((config) => {
    const method = (config.method ?? 'get').toLowerCase();
    if (WRITE_METHODS.has(method)) {
      const token = getCookie(options.csrfCookieName);
      if (token) {
        config.headers.set('X-CSRF-Token', token);
      }
    }
    return config;
  });

  http.interceptors.response.use(
    (response) => response,
    (error: AxiosError) => {
      const body = extractErrorBody(error);
      const status = error.response?.status ?? 0;
      const code = body?.code ?? 'NETWORK_ERROR';
      const message = friendlyMessage(
        code,
        body?.message ?? error.message ?? '网络异常，请稍后重试',
      );
      if (status === 401) {
        options.onUnauthorized?.();
      }
      return Promise.reject(new ApiError(message, code, status, {
        details: body?.details,
        requestId: body?.request_id,
      }));
    },
  );

  return {
    http,
    /** 发起请求并解包为业务数据；code 非 OK 或 HTTP 错误时抛 ApiError */
    async request<T>(config: AxiosRequestConfig): Promise<T> {
      const response = await http.request<ApiResult<T>>(config);
      const body = response.data;
      if (body.code === 'OK') {
        return body.data;
      }
      throw new ApiError(
        friendlyMessage(body.code, body.message),
        body.code,
        response.status,
        { details: body.details, requestId: body.request_id },
      );
    },
    get<T>(url: string, config?: AxiosRequestConfig) {
      return this.request<T>({ ...config, method: 'get', url });
    },
    post<T>(url: string, data?: unknown, config?: AxiosRequestConfig) {
      return this.request<T>({ ...config, method: 'post', url, data });
    },
    put<T>(url: string, data?: unknown, config?: AxiosRequestConfig) {
      return this.request<T>({ ...config, method: 'put', url, data });
    },
    patch<T>(url: string, data?: unknown, config?: AxiosRequestConfig) {
      return this.request<T>({ ...config, method: 'patch', url, data });
    },
    delete<T>(url: string, config?: AxiosRequestConfig) {
      return this.request<T>({ ...config, method: 'delete', url });
    },
  };
}
