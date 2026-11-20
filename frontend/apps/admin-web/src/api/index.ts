import { createApiClient, type PageResult } from '@yunshu/shared';

/**
 * 管理端 API 客户端。CSRF Cookie 与后端管理端约定一致。
 */
export const adminApi = createApiClient({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '',
  csrfCookieName: 'ys_admin_csrf',
});

/* ============================ 认证 ============================ */

export interface AdminInfo {
  id: string;
  username: string;
  display_name: string;
  role_id: string;
  role_code: string;
  role_name: string;
}

export interface AdminSession {
  admin: AdminInfo;
  permissions: string[];
  session_expires_at: string | null;
  csrf_token: string | null;
}

export interface AdminLoginPayload {
  username: string;
  password: string;
  captcha_id: string;
  captcha: string;
}

export interface Captcha {
  captcha_id: string;
  image_base64: string;
  expires_in: number;
}

export function fetchCaptcha() {
  return adminApi.get<Captcha>('/api/v1/admin/auth/captcha');
}

export function adminLogin(payload: AdminLoginPayload) {
  return adminApi.post<AdminSession>('/api/v1/admin/auth/login', payload);
}

export function fetchAdminSession() {
  return adminApi.get<AdminSession>('/api/v1/admin/auth/session');
}

export function adminLogout() {
  return adminApi.post<{ logged_out: boolean }>('/api/v1/admin/auth/logout');
}

/* ============================ 学员管理 ============================ */

export interface StudentSummary {
  id: string;
  phone_masked: string;
  nickname: string;
  status: string;
  created_at: string | null;
  last_login_at: string | null;
  learning_days: number;
  answered_count: number;
  interview_count: number;
}

export interface StudentInfo {
  id: string;
  phone_masked: string;
  nickname: string;
  status: string;
  recording_consent_status: string;
  created_at: string | null;
  last_login_at: string | null;
  disabled_at: string | null;
  disabled_reason: string | null;
  cancel_requested_at: string | null;
  cancel_effective_at: string | null;
}

export interface StudentStats {
  learning_days: number;
  learned_course_count: number;
  answered_count: number;
  interview_count: number;
  wrong_question_count: number;
}

export interface PracticeSessionBrief {
  id: string;
  subject_id: string | null;
  subject_name: string | null;
  stage_id: string | null;
  stage_name: string | null;
  total_questions: number;
  answered_count: number;
  correct_count: number;
  wrong_count: number;
  score: number;
  max_score: number;
  completed_at: string | null;
}

export interface InterviewSessionBrief {
  id: string;
  subject_id: string | null;
  subject_name: string | null;
  difficulty: string;
  question_count: number;
  status: string;
  total_score: number | null;
  started_at: string | null;
  ended_at: string | null;
}

export interface FootprintBrief {
  id: string;
  course_id: string | null;
  course_title: string | null;
  subject_id: string | null;
  subject_name: string | null;
  clicked_at: string | null;
  course_deleted: boolean;
}

export interface PracticedQuestionBrief {
  question_id: string;
  question_type: string | null;
  stem: string | null;
  subject_id: string | null;
  subject_name: string | null;
  stage_id: string | null;
  stage_name: string | null;
  practice_count: number;
  last_is_correct: boolean | null;
  last_practiced_at: string | null;
}

export interface StudentDetail {
  student: StudentInfo;
  stats: StudentStats;
  recent_practice_sessions: PracticeSessionBrief[];
  recent_practiced_questions: PracticedQuestionBrief[];
  recent_interview_sessions: InterviewSessionBrief[];
  recent_footprints: FootprintBrief[];
}

export interface StudentListQuery {
  keyword?: string;
  status?: string;
  page?: number;
  page_size?: number;
}

export function listStudents(params: StudentListQuery) {
  return adminApi.get<PageResult<StudentSummary>>('/api/v1/admin/students', { params });
}

export function getStudent(id: string) {
  return adminApi.get<StudentDetail>(`/api/v1/admin/students/${id}`);
}

export function updateStudentStatus(id: string, payload: { status: string; disabled_reason?: string }) {
  return adminApi.patch<StudentSummary>(`/api/v1/admin/students/${id}/status`, payload);
}

export interface StudentRecordQuery {
  subject_id?: string;
  status?: string;
  date_from?: string;
  date_to?: string;
  page?: number;
  page_size?: number;
}

export function listStudentFootprints(id: string, params: { page?: number; page_size?: number }) {
  return adminApi.get<PageResult<FootprintBrief>>(
    `/api/v1/admin/students/${id}/learning-footprints`,
    { params },
  );
}

export function listStudentPracticeSessions(id: string, params: StudentRecordQuery) {
  return adminApi.get<PageResult<PracticeSessionBrief>>(
    `/api/v1/admin/students/${id}/practice-sessions`,
    { params },
  );
}

export function listStudentInterviewSessions(id: string, params: StudentRecordQuery) {
  return adminApi.get<PageResult<InterviewSessionBrief>>(
    `/api/v1/admin/students/${id}/interview-sessions`,
    { params },
  );
}

export function listStudentPracticedQuestions(id: string, params: { page?: number; page_size?: number }) {
  return adminApi.get<PageResult<PracticedQuestionBrief>>(
    `/api/v1/admin/students/${id}/practiced-questions`,
    { params },
  );
}

export interface StudentExportRequest {
  id: string;
  export_type: 'masked' | 'plaintext';
  status: 'pending' | 'approved' | 'rejected' | 'expired';
  requested_by: string;
  requested_by_name: string | null;
  approved_by: string | null;
  approved_by_name: string | null;
  purpose: string | null;
  field_scope: string[];
  file_expires_at: string | null;
  download_count: number;
  last_downloaded_at: string | null;
  approved_at: string | null;
  created_at: string | null;
}

export interface StudentExportQuery {
  export_type?: 'masked' | 'plaintext';
  status?: 'pending' | 'approved' | 'rejected' | 'expired';
  page?: number;
  page_size?: number;
}

export interface PlaintextExportPayload {
  filters?: { keyword?: string; status?: string };
  purpose: string;
  field_scope?: string[];
}

export function createMaskedStudentExport(filters: { keyword?: string; status?: string }) {
  return adminApi.post<StudentExportRequest>('/api/v1/admin/student-exports/masked', { filters });
}

export function applyPlaintextStudentExport(payload: PlaintextExportPayload) {
  return adminApi.post<StudentExportRequest>('/api/v1/admin/student-exports/plaintext', payload);
}

export function listStudentExports(params: StudentExportQuery) {
  return adminApi.get<PageResult<StudentExportRequest>>('/api/v1/admin/student-exports', { params });
}

export function getStudentExport(id: string) {
  return adminApi.get<StudentExportRequest>(`/api/v1/admin/student-exports/${id}`);
}

export function approveStudentExport(
  id: string,
  payload: { decision: 'approved' | 'rejected'; comment?: string },
) {
  return adminApi.post<StudentExportRequest>(`/api/v1/admin/student-exports/${id}/approve`, payload);
}

export function downloadStudentExport(id: string) {
  return adminApi.http.get<Blob>(`/api/v1/admin/student-exports/${id}/download`, {
    responseType: 'blob',
  });
}

/* ============================ 后台账号 ============================ */

export interface AdminUser {
  id: string;
  username: string;
  display_name: string;
  role_id: string;
  role_code: string;
  role_name: string;
  status: string;
  failed_login_attempts: number;
  locked_until: string | null;
  last_login_at: string | null;
  created_at: string | null;
}

export interface AdminUserListQuery {
  keyword?: string;
  status?: string;
  role_id?: string;
  page?: number;
  page_size?: number;
}

export interface AdminUserCreatePayload {
  username: string;
  display_name: string;
  role_id: string;
  password: string;
}

export interface AdminUserUpdatePayload {
  display_name: string;
  role_id: string;
}

export function listAdminUsers(params: AdminUserListQuery) {
  return adminApi.get<PageResult<AdminUser>>('/api/v1/admin/admin-users', { params });
}

export function createAdminUser(payload: AdminUserCreatePayload) {
  return adminApi.post<AdminUser>('/api/v1/admin/admin-users', payload);
}

export function updateAdminUser(id: string, payload: AdminUserUpdatePayload) {
  return adminApi.put<AdminUser>(`/api/v1/admin/admin-users/${id}`, payload);
}

export function updateAdminUserStatus(id: string, status: string) {
  return adminApi.patch<AdminUser>(`/api/v1/admin/admin-users/${id}/status`, { status });
}

export function resetAdminUserPassword(id: string, newPassword: string) {
  return adminApi.put<{ password_updated_at: string }>(`/api/v1/admin/admin-users/${id}/password`, {
    new_password: newPassword,
  });
}

/* ============================ 角色权限 ============================ */

export interface Permission {
  id: string;
  code: string;
  name: string;
  description: string | null;
  sort_order: number;
}

export interface Role {
  id: string;
  code: string;
  name: string;
  description: string | null;
  is_system: number;
  permissions: Permission[];
}

export function listRoles() {
  return adminApi.get<Role[]>('/api/v1/admin/roles');
}

export function listPermissions() {
  return adminApi.get<Permission[]>('/api/v1/admin/permissions');
}

export function updateRolePermissions(id: string, permissionCodes: string[]) {
  return adminApi.put<Role>(`/api/v1/admin/roles/${id}/permissions`, {
    permission_codes: permissionCodes,
  });
}

/* ============================ 操作日志 ============================ */

export interface OperationLog {
  id: string;
  admin_user_id: string | null;
  admin_username: string | null;
  admin_display_name: string | null;
  admin_role_code: string;
  action_type: string;
  object_type: string;
  object_id: string | null;
  result: string;
  ip: string | null;
  detail: Record<string, unknown> | null;
  created_at: string | null;
}

export interface OperationLogQuery {
  admin_user_id?: string;
  action_type?: string;
  object_type?: string;
  object_id?: string;
  result?: string;
  date_from?: string;
  date_to?: string;
  page?: number;
  page_size?: number;
}

export function listOperationLogs(params: OperationLogQuery) {
  return adminApi.get<PageResult<OperationLog>>('/api/v1/admin/operation-logs', { params });
}

export function getOperationLog(id: string) {
  return adminApi.get<OperationLog>(`/api/v1/admin/operation-logs/${id}`);
}

/* ============================ 学科与阶段 ============================ */

export interface SubjectAdmin {
  id: string;
  name: string;
  description: string | null;
  sort_order: number;
  stage_count: number;
  published_question_count: number;
  published_interview_question_count: number;
}

export interface StageAdmin {
  id: string;
  subject_id: string;
  name: string;
  description: string | null;
  sort_order: number;
  published_question_count: number;
}

export interface SubjectUpdatePayload {
  description?: string;
  sort_order: number;
}

export interface StagePayload {
  name: string;
  description?: string;
  sort_order?: number;
}

export function listAdminSubjects() {
  return adminApi.get<SubjectAdmin[]>('/api/v1/admin/subjects');
}

export function updateAdminSubject(id: string, payload: SubjectUpdatePayload) {
  return adminApi.put<SubjectAdmin>(`/api/v1/admin/subjects/${id}`, payload);
}

export function reorderAdminSubjects(subjectIds: string[]) {
  return adminApi.put<SubjectAdmin[]>('/api/v1/admin/subjects/order', {
    subject_ids: subjectIds,
  });
}

export function listAdminStages(subjectId: string) {
  return adminApi.get<StageAdmin[]>(`/api/v1/admin/subjects/${subjectId}/stages`);
}

export function createAdminStage(subjectId: string, payload: StagePayload) {
  return adminApi.post<StageAdmin>(`/api/v1/admin/subjects/${subjectId}/stages`, payload);
}

export function updateAdminStage(stageId: string, payload: StagePayload) {
  return adminApi.put<StageAdmin>(`/api/v1/admin/stages/${stageId}`, payload);
}

export function deleteAdminStage(stageId: string) {
  return adminApi.delete<{ deleted: boolean; references: Record<string, number> }>(
    `/api/v1/admin/stages/${stageId}`,
  );
}

export function reorderAdminStages(subjectId: string, stageIds: string[]) {
  return adminApi.put<StageAdmin[]>(`/api/v1/admin/subjects/${subjectId}/stages/order`, {
    stage_ids: stageIds,
  });
}

/* ============================ 课程库 ============================ */

export interface CourseAdmin {
  id: string;
  subject_id: string;
  subject_name: string | null;
  subject_ids: string[];
  subject_names: string[];
  title: string;
  bilibili_url: string;
  up_name: string | null;
  duration_text: string | null;
  cover_url: string | null;
  description: string | null;
  created_by: string | null;
  created_at: string | null;
  updated_at: string | null;
  route_reference_count: number;
  warnings: string[];
}

export interface CoursePayload {
  subject_ids: string[];
  title: string;
  bilibili_url: string;
  up_name?: string;
  duration_text?: string;
  cover_url?: string;
  description?: string;
}

export interface CourseImportRowError {
  row: number;
  message: string;
}

export interface CourseImportResult {
  total_rows: number;
  success_count: number;
  failure_count: number;
  errors: CourseImportRowError[];
  created_course_ids: string[];
}

export interface CourseListQuery {
  subject_id?: string;
  keyword?: string;
  page?: number;
  page_size?: number;
}

export function listAdminCourses(params: CourseListQuery) {
  return adminApi.get<PageResult<CourseAdmin>>('/api/v1/admin/courses', { params });
}

export function getAdminCourse(id: string) {
  return adminApi.get<CourseAdmin>(`/api/v1/admin/courses/${id}`);
}

export function createAdminCourse(payload: CoursePayload) {
  return adminApi.post<CourseAdmin>('/api/v1/admin/courses', payload);
}

export function updateAdminCourse(id: string, payload: CoursePayload) {
  return adminApi.put<CourseAdmin>(`/api/v1/admin/courses/${id}`, payload);
}

export function deleteAdminCourse(id: string) {
  return adminApi.delete<{
    deleted: boolean;
    affected_route_count: number;
    cleaned_mapping_count: number;
  }>(`/api/v1/admin/courses/${id}`);
}

export function importAdminCourses(file: File) {
  const formData = new FormData();
  formData.append('file', file);
  return adminApi.post<CourseImportResult>('/api/v1/admin/courses/import', formData);
}

export function downloadCourseTemplate() {
  return adminApi.http.get<Blob>('/api/v1/admin/courses/import-template', {
    responseType: 'blob',
  });
}

/* ============================ 学习路线 ============================ */

export interface RouteCourseAdmin {
  id: string;
  title: string;
  bilibili_url: string;
  up_name: string | null;
  duration_text: string | null;
  cover_url: string | null;
  subject_ids: string[];
  subject_names: string[];
  sort_order: number;
}

export interface LearningRouteAdmin {
  id: string;
  subject_id: string;
  subject_name: string | null;
  name: string;
  difficulty: string;
  description: string | null;
  course_count: number;
  created_at: string | null;
  updated_at: string | null;
  courses: RouteCourseAdmin[];
}

export interface LearningRoutePayload {
  subject_id?: string;
  name: string;
  difficulty: string;
  description?: string;
}

export interface LearningRouteListQuery {
  subject_id?: string;
  keyword?: string;
  page?: number;
  page_size?: number;
}

export function listAdminRoutes(params: LearningRouteListQuery) {
  return adminApi.get<PageResult<LearningRouteAdmin>>('/api/v1/admin/learning-routes', { params });
}

export function getAdminRoute(id: string) {
  return adminApi.get<LearningRouteAdmin>(`/api/v1/admin/learning-routes/${id}`);
}

export function createAdminRoute(payload: LearningRoutePayload) {
  return adminApi.post<LearningRouteAdmin>('/api/v1/admin/learning-routes', payload);
}

export function updateAdminRoute(id: string, payload: LearningRoutePayload) {
  return adminApi.put<LearningRouteAdmin>(`/api/v1/admin/learning-routes/${id}`, payload);
}

export function deleteAdminRoute(id: string) {
  return adminApi.delete<{ deleted: boolean }>(`/api/v1/admin/learning-routes/${id}`);
}

export function setAdminRouteCourses(id: string, courseIds: string[]) {
  return adminApi.put<LearningRouteAdmin>(`/api/v1/admin/learning-routes/${id}/courses`, {
    course_ids: courseIds,
  });
}

/* ============================ 刷题题库 ============================ */

export interface DimensionOption {
  id: string;
  code: string;
  name: string;
  description: string | null;
  color: string;
  sort_order: number;
}

export interface QuestionOption {
  id: string;
  option_key: string;
  content: string;
  is_correct: boolean;
  sort_order: number;
}

export interface QuestionScoringPoint {
  id: string;
  content: string;
  score: number;
  sort_order: number;
}

export interface QuestionSummary {
  id: string;
  stage_id: string;
  subject_id: string;
  subject_name: string | null;
  stage_name: string | null;
  question_type: string;
  difficulty: string;
  dimension_id: string;
  dimension_name: string | null;
  stem: string;
  status: string;
  created_at: string | null;
  updated_at: string | null;
}

export interface QuestionDetail extends QuestionSummary {
  analysis: string | null;
  reference_answer: string | null;
  full_score: number;
  pass_ratio: number;
  options: QuestionOption[];
  scoring_points: QuestionScoringPoint[];
  review_remark: string | null;
  created_by: string | null;
  reviewed_by: string | null;
  reviewed_at: string | null;
  published_at: string | null;
}

export interface QuestionOptionPayload {
  option_key?: string;
  content: string;
  is_correct: boolean;
  sort_order?: number;
}

export interface QuestionScoringPointPayload {
  content: string;
  score: number;
  sort_order?: number;
}

export interface QuestionPayload {
  stage_id: string;
  question_type: string;
  difficulty: string;
  dimension_id: string;
  stem: string;
  analysis?: string;
  reference_answer?: string;
  full_score: number;
  pass_ratio: number;
  options?: QuestionOptionPayload[];
  scoring_points?: QuestionScoringPointPayload[];
}

export interface QuestionImportRowError {
  row: number;
  message: string;
}

export interface QuestionImportResult {
  total_rows: number;
  success_count: number;
  failure_count: number;
  errors: QuestionImportRowError[];
  created_question_ids: string[];
}

export interface QuestionListQuery {
  status?: string;
  subject_id?: string;
  stage_id?: string;
  dimension_id?: string;
  question_type?: string;
  difficulty?: string;
  keyword?: string;
  page?: number;
  page_size?: number;
}

export interface SubjectOption {
  id: string;
  name: string;
  description: string | null;
  sort_order: number;
}

export function listPublicDimensions() {
  return adminApi.get<DimensionOption[]>('/api/v1/public/dimensions');
}

export function listPublicSubjects() {
  return adminApi.get<SubjectOption[]>('/api/v1/public/subjects');
}

export function listAdminQuestions(params: QuestionListQuery) {
  return adminApi.get<PageResult<QuestionSummary>>('/api/v1/admin/questions', { params });
}

export function getAdminQuestion(id: string) {
  return adminApi.get<QuestionDetail>(`/api/v1/admin/questions/${id}`);
}

export function createAdminQuestion(payload: QuestionPayload) {
  return adminApi.post<QuestionDetail>('/api/v1/admin/questions', payload);
}

export function updateAdminQuestion(id: string, payload: QuestionPayload) {
  return adminApi.put<QuestionDetail>(`/api/v1/admin/questions/${id}`, payload);
}

export function reviewAdminQuestion(id: string, payload: { decision: string; remark?: string }) {
  return adminApi.post<QuestionDetail>(`/api/v1/admin/questions/${id}/review`, payload);
}

export function offlineAdminQuestion(id: string, remark?: string) {
  return adminApi.post<QuestionDetail>(`/api/v1/admin/questions/${id}/offline`, { remark });
}

export function resubmitAdminQuestion(id: string) {
  return adminApi.post<QuestionDetail>(`/api/v1/admin/questions/${id}/resubmit`, {});
}

export function importAdminQuestions(file: File) {
  const formData = new FormData();
  formData.append('file', file);
  return adminApi.post<QuestionImportResult>('/api/v1/admin/questions/import', formData);
}

export function downloadQuestionTemplate() {
  return adminApi.http.get<Blob>('/api/v1/admin/questions/import-template', {
    responseType: 'blob',
  });
}

export interface InterviewQuestion {
  id: string;
  subject_id: string;
  subject_name: string | null;
  difficulty: string;
  dimension_id: string;
  dimension_name: string | null;
  stem: string;
  reference_points: string | null;
  status: string;
  source_type: string;
  source_draft_id: string | null;
  review_remark: string | null;
  created_by: string | null;
  reviewed_by: string | null;
  reviewed_at: string | null;
  published_at: string | null;
  created_at: string | null;
  updated_at: string | null;
}

export interface InterviewQuestionPayload {
  subject_id: string;
  difficulty: string;
  dimension_id: string;
  stem: string;
  reference_points?: string;
}

export interface InterviewQuestionListQuery {
  status?: string;
  subject_id?: string;
  difficulty?: string;
  dimension_id?: string;
  keyword?: string;
  page?: number;
  page_size?: number;
}

export interface InterviewQuestionImportResult {
  total_rows: number;
  success_count: number;
  failure_count: number;
  errors: QuestionImportRowError[];
  created_interview_question_ids: string[];
}

export function listAdminInterviewQuestions(params: InterviewQuestionListQuery) {
  return adminApi.get<PageResult<InterviewQuestion>>('/api/v1/admin/interview-questions', { params });
}

export function getAdminInterviewQuestion(id: string) {
  return adminApi.get<InterviewQuestion>(`/api/v1/admin/interview-questions/${id}`);
}

export function createAdminInterviewQuestion(payload: InterviewQuestionPayload) {
  return adminApi.post<InterviewQuestion>('/api/v1/admin/interview-questions', payload);
}

export function updateAdminInterviewQuestion(id: string, payload: InterviewQuestionPayload) {
  return adminApi.put<InterviewQuestion>(`/api/v1/admin/interview-questions/${id}`, payload);
}

export function reviewAdminInterviewQuestion(
  id: string,
  payload: { decision: string; remark?: string },
) {
  return adminApi.post<InterviewQuestion>(`/api/v1/admin/interview-questions/${id}/review`, payload);
}

export function offlineAdminInterviewQuestion(id: string, remark?: string) {
  return adminApi.post<InterviewQuestion>(`/api/v1/admin/interview-questions/${id}/offline`, { remark });
}

export function resubmitAdminInterviewQuestion(id: string) {
  return adminApi.post<InterviewQuestion>(`/api/v1/admin/interview-questions/${id}/resubmit`, {});
}

export function importAdminInterviewQuestions(file: File) {
  const formData = new FormData();
  formData.append('file', file);
  return adminApi.post<InterviewQuestionImportResult>('/api/v1/admin/interview-questions/import', formData);
}

export function downloadInterviewQuestionTemplate() {
  return adminApi.http.get<Blob>('/api/v1/admin/interview-questions/import-template', {
    responseType: 'blob',
  });
}

export interface AbilityDimensionAdmin {
  id: string;
  code: string;
  name: string;
  description: string | null;
  color: string;
  sort_order: number;
  question_count: number;
  interview_question_count: number;
}

export interface AbilityDimensionPayload {
  name: string;
  description?: string;
  color: string;
}

export function listAdminAbilityDimensions() {
  return adminApi.get<AbilityDimensionAdmin[]>('/api/v1/admin/ability-dimensions');
}

export function updateAdminAbilityDimension(id: string, payload: AbilityDimensionPayload) {
  return adminApi.put<AbilityDimensionAdmin>(`/api/v1/admin/ability-dimensions/${id}`, payload);
}

export interface DimensionMapping {
  id: string;
  dimension_id: string;
  dimension_name: string | null;
  target_type: 'stage' | 'course';
  target_id: string;
  target_name: string | null;
  subject_id: string | null;
  subject_name: string | null;
  sort_order: number;
}

export interface DimensionMappingStatus {
  dimension_id: string;
  dimension_name: string;
  configured: boolean;
  mapping_count: number;
}

export interface DimensionMappingList {
  items: DimensionMapping[];
  dimension_status: DimensionMappingStatus[];
}

export interface DimensionMappingPayload {
  dimension_id: string;
  target_type: 'stage' | 'course';
  target_id: string;
  sort_order?: number;
}

export interface DimensionMappingQuery {
  dimension_id?: string;
  target_type?: 'stage' | 'course';
}

export function listAdminDimensionMappings(params?: DimensionMappingQuery) {
  return adminApi.get<DimensionMappingList>('/api/v1/admin/dimension-mappings', { params });
}

export function createAdminDimensionMapping(payload: DimensionMappingPayload) {
  return adminApi.post<DimensionMapping>('/api/v1/admin/dimension-mappings', payload);
}

export function updateAdminDimensionMappingOrder(id: string, sortOrder: number) {
  return adminApi.put<DimensionMapping>(`/api/v1/admin/dimension-mappings/${id}`, {
    sort_order: sortOrder,
  });
}

export function deleteAdminDimensionMapping(id: string) {
  return adminApi.delete<{ deleted: boolean }>(`/api/v1/admin/dimension-mappings/${id}`);
}

export interface AppealAdminSummary {
  id: string;
  student_id: string;
  student_nickname: string | null;
  question_id: string;
  question_stem: string | null;
  original_score: number;
  original_is_correct: boolean;
  status: string;
  created_at: string | null;
}

export interface Appeal {
  id: string;
  student_id: string;
  short_answer_grading_id: string;
  question_id: string;
  reason: string;
  status: string;
  original_score: number;
  original_is_correct: boolean;
  revised_score: number | null;
  revised_is_correct: boolean | null;
  reviewer_id: string | null;
  review_comment: string | null;
  reviewed_at: string | null;
  created_at: string | null;
  updated_at: string | null;
}

export interface AppealStudent {
  id: string;
  nickname: string;
  phone_masked: string;
}

export interface SnapshotOption {
  key: string;
  content: string;
  correct: boolean | null;
}

export interface QuestionSnapshot {
  question_id: string;
  question_type: string | null;
  dimension_id: string | null;
  dimension_name: string | null;
  stem: string | null;
  options: SnapshotOption[];
  correct_answer: unknown;
  analysis: string | null;
  reference_answer: string | null;
  full_score: number | null;
  pass_ratio: number | null;
}

export interface AppealPracticeAnswer {
  id: string;
  practice_session_id: string | null;
  student_answer: unknown;
  is_correct: boolean | null;
  score: number;
  grading_status: string;
  ai_comment: string | null;
  hit_points: unknown;
  answered_at: string | null;
  graded_at: string | null;
}

export interface AppealGrading {
  id: string;
  score: number;
  full_score: number;
  pass_ratio: number;
  is_correct: boolean;
  ai_comment: string | null;
  hit_points: unknown;
  graded_at: string | null;
  created_at: string | null;
}

export interface AppealScoringPoint {
  content: string;
  score: number;
  hit: boolean | null;
}

export interface AppealDetail {
  appeal: Appeal;
  student: AppealStudent | null;
  question_snapshot: QuestionSnapshot;
  practice_answer: AppealPracticeAnswer | null;
  grading: AppealGrading;
  scoring_points: AppealScoringPoint[];
}

export interface AppealListQuery {
  status?: string;
  subject_id?: string;
  keyword?: string;
  date_from?: string;
  date_to?: string;
  page?: number;
  page_size?: number;
}

export interface AppealReviewPayload {
  decision: 'approved' | 'rejected';
  revised_score?: number;
  revised_is_correct?: boolean;
  review_comment: string;
}

export function listAdminAppeals(params: AppealListQuery) {
  return adminApi.get<PageResult<AppealAdminSummary>>('/api/v1/admin/appeals', { params });
}

export function getAdminAppeal(id: string) {
  return adminApi.get<AppealDetail>(`/api/v1/admin/appeals/${id}`);
}

export function reviewAdminAppeal(id: string, payload: AppealReviewPayload) {
  return adminApi.post<Appeal>(`/api/v1/admin/appeals/${id}/review`, payload);
}

/* ============================ 数据看板 ============================ */

export interface DashboardTrendPoint {
  date: string;
  value: number;
}

export interface DashboardOverview {
  period: { date_from: string; date_to: string };
  user_metrics: {
    registration_count: number;
    dau: number;
    next_day_retention_rate: number | null;
    seven_day_retention_rate: number | null;
  };
  learning_metrics: {
    page_views: number;
    learned_mark_count: number;
    distinct_learned_course_count: number;
  };
  practice_metrics: {
    answered_count: number;
    correct_rate: number | null;
    wrong_distribution: {
      by_subject: Array<{ subject_id: string; subject_name: string; wrong_count: number }>;
      by_dimension: Array<{ dimension_id: string; dimension_name: string; wrong_count: number }>;
    };
  };
  interview_metrics: {
    completed_session_count: number;
    average_score: number;
    dimension_averages: Array<{
      dimension_id: string;
      dimension_name: string;
      average_score: number;
      assessed_count: number;
    }>;
  };
  trends: {
    visits_7d: DashboardTrendPoint[];
    registrations_7d: DashboardTrendPoint[];
    practice_7d: DashboardTrendPoint[];
    interviews_7d: DashboardTrendPoint[];
  };
  student_distribution: {
    basis: string;
    items: Array<{
      subject_id: string;
      subject_name: string;
      student_count: number;
      percent: number | null;
    }>;
  };
  pending_review: {
    question_count: number;
    interview_question_count: number;
    appeal_count: number;
    total: number;
  };
  recent_operations: Array<{
    id: string;
    admin_username: string | null;
    admin_display_name: string | null;
    action_type: string;
    object_type: string | null;
    object_id: string | null;
    result: string;
    created_at: string | null;
  }>;
}

export function getDashboardOverview(params?: { date_from?: string; date_to?: string }) {
  return adminApi.get<DashboardOverview>('/api/v1/admin/dashboard/overview', { params });
}
