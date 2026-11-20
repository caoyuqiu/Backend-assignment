/**
 * 与后端《04.API接口设计.md》契约一致的通用类型定义。
 * 字段统一 snake_case；BIGINT 主键以 string 表达；时间以 UTC ISO 8601 字符串表达。
 */

export interface ApiResult<T = unknown> {
  code: string;
  message: string;
  data: T;
  request_id: string;
  details?: unknown;
}

export interface PageResult<T> {
  items: T[];
  page: number;
  page_size: number;
  total: number;
  total_pages: number;
  has_next: boolean;
}

export interface FieldError {
  field: string;
  code: string;
  message: string;
}

/** 通用枚举（与数据库 CHECK 约束一致） */
export type QuestionType = 'single_choice' | 'multiple_choice' | 'true_false' | 'short_answer';
export type Difficulty = 'easy' | 'medium' | 'hard';
export type QuestionStatus = 'pending_review' | 'published' | 'rejected' | 'offline';
export type PracticeMode = 'sequence' | 'random' | 'wrong_review' | 'single_wrong';
export type StudentStatus = 'active' | 'disabled' | 'cancelling';
export type MessageType = 'appeal_result' | 'interview_report' | 'system';

/** 学科（对应 Subject DTO） */
export interface Subject {
  id: string;
  name: string;
  description: string | null;
  sort_order: number;
  created_at?: string;
}

/** 能力维度（对应公开维度列表） */
export interface AbilityDimension {
  id: string;
  code: string;
  name: string;
  description: string | null;
  color: string;
  sort_order: number;
}

/** 分页查询参数 */
export interface PageQuery {
  page?: number;
  page_size?: number;
  keyword?: string;
}
