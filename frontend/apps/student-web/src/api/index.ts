import {
  createApiClient,
  type AbilityDimension,
  type PageResult,
  type Subject,
} from '@yunshu/shared';

/**
 * 学员端 API 客户端。CSRF Cookie 与后端学员端约定一致。
 * 通过 Vite 代理访问 /api，或设置 VITE_API_BASE_URL 指向后端。
 */
export const studentApi = createApiClient({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '',
  csrfCookieName: 'ys_student_csrf',
});

/** 公开：页面访问上报 */
export function recordPageView(payload: {
  page_path: string;
  page_title?: string;
  referrer?: string;
  visitor_key?: string;
}) {
  return studentApi.post<{ recorded: boolean }>('/api/v1/public/page-views', payload);
}

/** 公开：学科列表 */
export function fetchSubjects() {
  return studentApi.get<Subject[]>('/api/v1/public/subjects');
}

/** 公开：能力维度列表 */
export function fetchDimensions() {
  return studentApi.get<AbilityDimension[]>('/api/v1/public/dimensions');
}

export interface StudentAccount {
  id: string;
  phone_masked: string;
  nickname: string;
  status: string;
  recording_consent_status: string;
  created_at: string | null;
}

export interface StudentAuthResult {
  student: StudentAccount;
  session_expires_at: string | null;
  csrf_token: string | null;
}

export interface StudentProfile {
  id: string;
  phone_masked: string;
  nickname: string;
  status: string;
  recording_consent_status: string;
  recording_consent_updated_at: string | null;
  terms_agreed_at: string | null;
  created_at: string | null;
  last_login_at: string | null;
}

export interface SmsCodePayload {
  phone: string;
  scene: 'register' | 'login' | 'reset_password' | 'bind_phone';
}

export interface SmsCodeResult {
  expires_in: number;
  next_send_after: number;
}

export interface RegisterPayload {
  phone: string;
  sms_code: string;
  password: string;
  nickname?: string;
  terms_agreed: boolean;
  age_confirmed: boolean;
}

export interface LoginPayload {
  phone: string;
  password: string;
}

export function sendSmsCode(payload: SmsCodePayload) {
  return studentApi.post<SmsCodeResult>('/api/v1/public/auth/sms-codes', payload);
}

export function registerStudent(payload: RegisterPayload) {
  return studentApi.post<StudentAuthResult>('/api/v1/public/auth/register', payload);
}

export function loginStudent(payload: LoginPayload) {
  return studentApi.post<StudentAuthResult>('/api/v1/public/auth/login/password', payload);
}

export function loginStudentSms(payload: { phone: string; sms_code: string }) {
  return studentApi.post<StudentAuthResult>('/api/v1/public/auth/login/sms', payload);
}

export function verifyPasswordReset(payload: { phone: string; sms_code: string }) {
  return studentApi.post<{ reset_token: string; expires_at: string }>(
    '/api/v1/public/auth/password-reset/verify',
    payload,
  );
}

export function confirmPasswordReset(payload: { reset_token: string; new_password: string }) {
  return studentApi.post<{ reset: boolean }>(
    '/api/v1/public/auth/password-reset/confirm',
    payload,
  );
}

export interface OAuthBindResult {
  student: StudentAccount;
  session_expires_at: string | null;
  csrf_token: string | null;
  account_action: 'created' | 'bound_existing';
}

export function bindOAuthPhone(payload: {
  bind_ticket: string;
  phone: string;
  sms_code: string;
  password?: string;
  nickname?: string;
  terms_agreed: boolean;
  age_confirmed: boolean;
}) {
  return studentApi.post<OAuthBindResult>('/api/v1/public/auth/oauth/bind-phone', payload);
}

export function fetchStudentSession() {
  return studentApi.get<StudentAuthResult>('/api/v1/student/auth/session');
}

export function logoutStudent() {
  return studentApi.post<{ logged_out: boolean }>('/api/v1/student/auth/logout', {});
}

export function fetchStudentProfile() {
  return studentApi.get<StudentProfile>('/api/v1/student/profile');
}

export function updateStudentProfile(payload: { nickname: string }) {
  return studentApi.patch<StudentProfile>('/api/v1/student/profile', payload);
}

export function changeStudentPassword(payload: { old_password: string; new_password: string }) {
  return studentApi.put<{ password_updated_at: string }>('/api/v1/student/profile/password', payload);
}

export function updateRecordingConsent(status: 'allowed' | 'withdrawn') {
  return studentApi.patch<{
    recording_consent_status: string;
    recording_consent_updated_at: string;
  }>('/api/v1/student/profile/recording-consent', { status });
}

export function requestAccountCancellation(payload: {
  password: string;
  confirmation: string;
}) {
  return studentApi.post<{
    status: string;
    cancel_requested_at: string;
    cancel_effective_at: string;
  }>('/api/v1/student/account/cancellation', payload);
}

export function revokeAccountCancellation(payload: { phone: string; sms_code: string }) {
  return studentApi.post<{
    status: string;
    cancel_requested_at: string | null;
    cancel_effective_at: string | null;
  }>('/api/v1/public/account-cancellation/revoke', payload);
}

export interface HomeStudent {
  id: string;
  nickname: string;
}

export interface HomeStats {
  learning_days: number;
  learned_course_count: number;
  answered_count: number;
  interview_count: number;
  pending_wrong_count: number;
  unread_message_count: number;
}

export interface RecentPractice {
  session_id: string;
  subject_id: string | null;
  subject_name: string | null;
  stage_id: string | null;
  stage_name: string | null;
  score: number;
  max_score: number;
  completed_at: string | null;
}

export interface PracticeTrendPoint {
  date: string;
  answered_count: number;
  correct_count: number;
}

export interface HomeTodo {
  type: string;
  count: number;
  target: string;
}

export interface HotStage {
  subject_id: string | null;
  subject_name: string | null;
  stage_id: string;
  stage_name: string;
  published_question_count: number;
  practiced_question_count: number;
}

export interface StudentHome {
  student: HomeStudent;
  stats: HomeStats;
  recent_practice: RecentPractice | null;
  practice_trend_7d: PracticeTrendPoint[];
  todos: HomeTodo[];
  hot_stages: HotStage[];
  interview_entry: {
    quota_date: string;
    daily_limit: number;
    used: number;
    remaining: number;
  };
}

export function getStudentHome() {
  return studentApi.get<StudentHome>('/api/v1/student/home');
}

export interface LearningSubjectOverview {
  subject: Subject;
  route_count: number;
  course_count: number;
  learned_course_count: number;
  progress_percent: number;
}

export interface LearningRouteSummary {
  id: string;
  subject_id: string;
  subject_name: string | null;
  name: string;
  difficulty: string;
  description: string | null;
  course_count: number;
  learned_course_count: number;
  progress_percent: number;
  created_at: string | null;
}

export interface StudentCourse {
  id: string;
  subject_id: string;
  title: string;
  bilibili_url: string;
  up_name: string | null;
  duration_text: string | null;
  cover_url: string | null;
  description: string | null;
  sort_order: number | null;
  learned: boolean;
  learned_at: string | null;
}

export interface StudentRouteDetail extends LearningRouteSummary {
  courses: StudentCourse[];
}

export interface LearningFootprint {
  footprint_id: string;
  course_id: string;
  clicked_at: string;
}

export interface LearningState {
  course_id: string;
  learned: boolean;
  learned_at: string | null;
}

export function listLearningSubjects() {
  return studentApi.get<LearningSubjectOverview[]>('/api/v1/student/learning/subjects');
}

export function listLearningRoutes(subjectId: string) {
  return studentApi.get<LearningRouteSummary[]>('/api/v1/student/learning/routes', {
    params: { subject_id: subjectId },
  });
}

export function getLearningRoute(routeId: string) {
  return studentApi.get<StudentRouteDetail>(`/api/v1/student/learning/routes/${routeId}`);
}

export function getLearningCourse(courseId: string) {
  return studentApi.get<StudentCourse>(`/api/v1/student/learning/courses/${courseId}`);
}

export function recordCourseFootprint(courseId: string) {
  return studentApi.post<LearningFootprint>(
    `/api/v1/student/learning/courses/${courseId}/footprints`,
    {},
  );
}

export function updateCourseLearningState(courseId: string, learned: boolean) {
  return studentApi.put<LearningState>(
    `/api/v1/student/learning/courses/${courseId}/learning-state`,
    { is_learned: learned },
  );
}

export interface QuestionOption {
  key: string;
  content: string;
}

export interface StudentQuestionSummary {
  id: string;
  question_type: string;
  difficulty: string;
  dimension_id: string | null;
  dimension_name: string | null;
  stem: string;
  full_score: number;
  pass_ratio: number;
  practiced: boolean;
  last_correct: boolean | null;
}

export interface StudentQuestionDetail extends StudentQuestionSummary {
  options: QuestionOption[];
}

export interface QuestionBankSubject {
  subject: Subject;
  published_question_count: number;
  practiced_question_count: number;
  progress_percent: number;
}

export interface QuestionBankStage {
  id: string;
  subject_id: string;
  name: string;
  description: string | null;
  sort_order: number;
  published_question_count: number;
  practiced_question_count: number;
  progress_percent: number;
}

export interface QuestionBankSubjectDetail {
  subject: Subject;
  stages: QuestionBankStage[];
}

export interface PracticeQuestion {
  id: string;
  question_type: string;
  stem: string;
  options: QuestionOption[];
  full_score: number;
  pass_ratio: number;
  difficulty: string;
  dimension_id: string | null;
  dimension_name: string | null;
  question_order: number;
}

export interface PracticeQuota {
  quota_date: string;
  daily_limit: number;
  used: number;
  remaining: number;
}

export interface PracticeAnswerState {
  question_id: string;
  answer: unknown;
  result: PracticeGrade;
}

export interface PracticeStart {
  practice_ticket: string;
  client_session_key: string;
  mode: string;
  subject_id: string | null;
  stage_id: string | null;
  started_at: string;
  expires_at: string;
  start_index: number;
  practiced_count: number;
  stage_question_count: number;
  short_answer_quota: PracticeQuota;
  questions: PracticeQuestion[];
  answers: PracticeAnswerState[];
}

export interface PracticeHitPoint {
  content: string;
  score: number;
  hit: boolean;
}

export interface PracticeGrade {
  question_id: string;
  question_type: string;
  grading_status: string;
  is_correct: boolean | null;
  score: number;
  full_score: number;
  pass_ratio: number;
  correct_answer: unknown;
  analysis: string | null;
  reference_answer: string | null;
  ai_comment: string | null;
  hit_points: PracticeHitPoint[] | null;
  short_answer_grading_id: string | null;
  quota_consumed: boolean;
  quota: PracticeQuota;
  appeal_eligible_until: string | null;
  appeal_submitted: boolean;
}

export interface PracticeQuestionOption {
  key: string;
  content: string;
  correct: boolean;
}

export interface PracticeAppealBrief {
  id: string;
  status: string;
}

export interface PracticeAnswerDetail {
  question_id: string;
  question_order: number;
  question_type: string;
  dimension_id: string | null;
  dimension_name: string | null;
  stem: string | null;
  options: PracticeQuestionOption[];
  correct_answer: unknown;
  analysis: string | null;
  reference_answer: string | null;
  student_answer: unknown;
  is_correct: boolean | null;
  score: number;
  full_score: number;
  pass_ratio: number;
  grading_status: string;
  short_answer_grading_id: string | null;
  ai_comment: string | null;
  hit_points: PracticeHitPoint[];
  answered_at: string | null;
  graded_at: string | null;
  appeal: PracticeAppealBrief | null;
}

export interface PracticeWeakDimension {
  dimension_id: string;
  dimension_name: string | null;
  wrong_count: number;
}

export interface PracticeSessionSummary {
  id: string;
  subject_id: string | null;
  subject_name: string | null;
  stage_id: string | null;
  stage_name: string | null;
  mode: string;
  total_questions: number;
  answered_count: number;
  correct_count: number;
  wrong_count: number;
  ungraded_count: number;
  unanswered_count: number;
  score: number;
  max_score: number;
  started_at: string | null;
  completed_at: string | null;
  duration_seconds: number;
}

export interface PracticeSessionDetail {
  session: PracticeSessionSummary;
  answers: PracticeAnswerDetail[];
  weak_dimensions: PracticeWeakDimension[];
}

export interface PracticeSubmission {
  session: PracticeSessionSummary;
  replayed: boolean;
}

export interface StageQuestionQuery {
  dimension_id?: string;
  page?: number;
  page_size?: number;
}

export function listQuestionBankSubjects() {
  return studentApi.get<QuestionBankSubject[]>('/api/v1/student/question-bank/subjects');
}

export function getQuestionBankSubject(subjectId: string) {
  return studentApi.get<QuestionBankSubjectDetail>(
    `/api/v1/student/question-bank/subjects/${subjectId}`,
  );
}

export function listStageQuestions(stageId: string, params: StageQuestionQuery) {
  return studentApi.get<PageResult<StudentQuestionSummary>>(
    `/api/v1/student/question-bank/stages/${stageId}/questions`,
    { params },
  );
}

export function getQuestionBankQuestion(questionId: string) {
  return studentApi.get<StudentQuestionDetail>(
    `/api/v1/student/question-bank/questions/${questionId}`,
  );
}

export function getPracticeQuota() {
  return studentApi.get<PracticeQuota>('/api/v1/student/practice/quota');
}

export function startPractice(payload: {
  client_session_key: string;
  mode: 'sequence' | 'random' | 'wrong_review' | 'single_wrong';
  stage_id?: string;
  subject_id?: string;
  question_id?: string;
  dimension_id?: string;
}) {
  return studentApi.post<PracticeStart>('/api/v1/student/practice/sessions', payload);
}

export function gradePractice(payload: {
  practice_ticket: string;
  client_session_key: string;
  question_id: string;
  answer: unknown;
}) {
  return studentApi.post<PracticeGrade>('/api/v1/student/practice/answers/grade', payload);
}

export function submitPractice(payload: {
  practice_ticket: string;
  client_session_key: string;
  answers: Array<{
    question_id: string;
    question_order: number;
    answer: unknown;
    short_answer_grading_id?: string | null;
    answered_at?: string | null;
  }>;
  started_at?: string | null;
  completed_at?: string | null;
  duration_seconds?: number;
}) {
  return studentApi.post<PracticeSubmission>('/api/v1/student/practice/submissions', payload);
}

export function listPracticeSessions(params: {
  subject_id?: string;
  stage_id?: string;
  date_from?: string;
  date_to?: string;
  page?: number;
  page_size?: number;
}) {
  return studentApi.get<PageResult<PracticeSessionSummary>>('/api/v1/student/practice/sessions', {
    params,
  });
}

export function getPracticeSession(sessionId: string) {
  return studentApi.get<PracticeSessionDetail>(`/api/v1/student/practice/sessions/${sessionId}`);
}

export function resetStagePracticeRecords(stageId: string) {
  return studentApi.delete<{ stage_id: string; reset_count: number }>(
    `/api/v1/student/practice/stages/${stageId}/records`,
  );
}

export interface WrongQuestion {
  id: string;
  question_id: string;
  question_type: string | null;
  stem: string | null;
  subject_id: string | null;
  subject_name: string | null;
  stage_id: string | null;
  stage_name: string | null;
  dimension_id: string | null;
  dimension_name: string | null;
  status: string;
  error_level: string;
  wrong_count: number;
  consecutive_correct_count: number;
  last_wrong_at: string | null;
  last_correct_at: string | null;
  mastered_at: string | null;
  removed_at: string | null;
  question_available: boolean;
}

export interface WrongQuestionStats {
  pending_review: number;
  mastered: number;
  removed: number;
  error_levels: {
    light: number;
    medium: number;
    heavy: number;
  };
}

export interface WrongQuestionDetail {
  wrong_question: WrongQuestion;
  latest_answer: PracticeAnswerDetail | null;
}

export interface WrongQuestionBatchResult {
  success_count: number;
  failed_count: number;
  failed_items: Array<{ wrong_question_id: string; code: string; message: string }>;
}

export function listWrongQuestions(params: {
  status?: string;
  subject_id?: string;
  dimension_id?: string;
  error_level?: string;
  page?: number;
  page_size?: number;
}) {
  return studentApi.get<PageResult<WrongQuestion>>('/api/v1/student/wrong-questions', { params });
}

export function getWrongQuestionStats() {
  return studentApi.get<WrongQuestionStats>('/api/v1/student/wrong-questions/stats');
}

export function getWrongQuestion(wrongQuestionId: string) {
  return studentApi.get<WrongQuestionDetail>(`/api/v1/student/wrong-questions/${wrongQuestionId}`);
}

export function updateWrongQuestionStatus(
  wrongQuestionId: string,
  status: 'mastered' | 'removed',
) {
  return studentApi.patch<WrongQuestion>(`/api/v1/student/wrong-questions/${wrongQuestionId}`, {
    status,
  });
}

export function batchWrongQuestions(payload: {
  action: 'mark_mastered' | 'remove';
  wrong_question_ids: string[];
}) {
  return studentApi.post<WrongQuestionBatchResult>(
    '/api/v1/student/wrong-questions/batch',
    payload,
  );
}

export interface AppealEligibility {
  eligible: boolean;
  reason: string | null;
  eligible_until: string | null;
  existing_appeal_id: string | null;
}

export interface StudentAppeal {
  id: string;
  short_answer_grading_id: string;
  question_id: string;
  question_stem: string | null;
  reason: string;
  status: string;
  original_score: number;
  original_is_correct: boolean;
  revised_score: number | null;
  revised_is_correct: boolean | null;
  review_comment: string | null;
  reviewed_at: string | null;
  created_at: string | null;
}

export interface AppealQuestion {
  id: string;
  question_type: string;
  stem: string;
  reference_answer: string | null;
  analysis: string | null;
  dimension_id: string | null;
  dimension_name: string | null;
  full_score: number;
  pass_ratio: number;
}

export interface AppealGrading {
  id: string;
  score: number;
  full_score: number;
  pass_ratio: number;
  is_correct: boolean | null;
  grading_status: string;
  ai_comment: string | null;
  hit_points: PracticeHitPoint[];
  graded_at: string | null;
}

export interface AppealDetail {
  appeal: StudentAppeal;
  question: AppealQuestion | null;
  grading: AppealGrading | null;
  practice_answer: PracticeAnswerDetail | null;
}

export function checkAppealEligibility(gradingId: string) {
  return studentApi.get<AppealEligibility>('/api/v1/student/appeals/eligibility', {
    params: { short_answer_grading_id: gradingId },
  });
}

export function createAppeal(payload: { short_answer_grading_id: string; reason: string }) {
  return studentApi.post<StudentAppeal>('/api/v1/student/appeals', payload);
}

export function listAppeals(params: { status?: string; page?: number; page_size?: number }) {
  return studentApi.get<PageResult<StudentAppeal>>('/api/v1/student/appeals', { params });
}

export function getAppeal(appealId: string) {
  return studentApi.get<AppealDetail>(`/api/v1/student/appeals/${appealId}`);
}

export interface StudentMessage {
  id: string;
  message_type: string;
  title: string;
  content: string;
  related_type: string | null;
  related_id: string | null;
  is_read: boolean;
  read_at: string | null;
  created_at: string | null;
}

export function listStudentMessages(params: {
  is_read?: boolean;
  message_type?: string;
  page?: number;
  page_size?: number;
}) {
  return studentApi.get<PageResult<StudentMessage>>('/api/v1/student/messages', { params });
}

export function getUnreadMessageCount() {
  return studentApi.get<{ unread_count: number }>('/api/v1/student/messages/unread-count');
}

export function getStudentMessage(messageId: string) {
  return studentApi.get<StudentMessage>(`/api/v1/student/messages/${messageId}`);
}

export function markMessageRead(messageId: string) {
  return studentApi.patch<{ message_id: string; is_read: boolean; read_at: string | null }>(
    `/api/v1/student/messages/${messageId}/read`,
    {},
  );
}

export function markAllMessagesRead() {
  return studentApi.post<{ updated_count: number }>('/api/v1/student/messages/read-all', {});
}

export interface InterviewSubjectOption {
  id: string;
  name: string;
  description: string | null;
  published_question_count: number;
  difficulties: string[];
}

export interface InterviewQuota {
  quota_date: string;
  daily_limit: number;
  used: number;
  remaining: number;
}

export interface InterviewConfig {
  subjects: InterviewSubjectOption[];
  difficulties: string[];
  question_counts: number[];
  quota: InterviewQuota;
  recording_consent_status: string | null;
}

export interface InterviewSession {
  id: string;
  client_session_key: string;
  subject_id: string;
  subject_name: string | null;
  difficulty: string;
  question_count: number;
  recording_consent: boolean;
  status: string;
  quota_date: string;
  started_at: string | null;
  expires_at: string | null;
  ended_at: string | null;
  total_score: number | null;
  report_id: string | null;
}

export interface InterviewQuestion {
  interview_question_id: string;
  question_order: number;
  stem: string;
  dimension_id: string | null;
  dimension_name: string | null;
  student_answer: string | null;
  answer_source: string | null;
  score: number | null;
  ai_comment: string | null;
  answered_at: string | null;
  graded_at: string | null;
}

export interface InterviewReportDimension {
  dimension_id: string;
  code: string;
  name: string;
  color: string;
  score: number | null;
  question_count: number;
  assessed: boolean;
}

export interface InterviewReportQuestion {
  interview_question_id: string;
  question_order: number;
  stem: string;
  student_answer: string | null;
  score: number | null;
  ai_comment: string | null;
  dimension_id: string | null;
  dimension_name: string | null;
  answered_at: string | null;
}

export interface InterviewHistoryDimensionDelta {
  dimension_id: string;
  previous_score: number | null;
  current_score: number | null;
  delta: number | null;
}

export interface InterviewHistoryComparison {
  previous_report_id: string;
  previous_total_score: number | null;
  score_delta: number | null;
  dimension_deltas: InterviewHistoryDimensionDelta[];
}

export interface InterviewReport {
  id: string;
  interview_session_id: string;
  subject_id: string;
  subject_name: string | null;
  difficulty: string;
  total_score: number;
  dimension_count: number;
  dimensions: InterviewReportDimension[];
  questions: InterviewReportQuestion[];
  strengths: string | null;
  weaknesses: string | null;
  improvement_suggestions: string | null;
  ability_suggestions: string | null;
  generated_at: string | null;
  history_comparison: InterviewHistoryComparison | null;
}

export interface InterviewReportSummary {
  id: string;
  interview_session_id: string;
  subject_id: string;
  subject_name: string | null;
  difficulty: string;
  total_score: number;
  dimension_count: number;
  generated_at: string | null;
  recording_available: boolean;
}

export interface InterviewSessionDetail {
  session: InterviewSession;
  questions: InterviewQuestion[];
  quota: InterviewQuota;
  expired: boolean;
  report: InterviewReport | null;
}

export interface InterviewStart {
  session: InterviewSession;
  questions: InterviewQuestion[];
  quota: InterviewQuota;
  replayed: boolean;
}

export interface InterviewAnswer {
  interview_question_id: string;
  score: number;
  ai_comment: string;
  answered_at: string;
  graded_at: string;
  quota: InterviewQuota;
}

export interface InterviewFinish {
  session: InterviewSession;
  report: InterviewReport | null;
  message: string;
}

export interface InterviewSessionSummary {
  id: string;
  subject_id: string;
  subject_name: string | null;
  difficulty: string;
  question_count: number;
  status: string;
  total_score: number | null;
  started_at: string | null;
  ended_at: string | null;
  report_id: string | null;
}

export function getInterviewConfig() {
  return studentApi.get<InterviewConfig>('/api/v1/student/interview/config');
}

export function startInterview(payload: {
  client_session_key: string;
  subject_id: string;
  difficulty: string;
  question_count: number;
  recording_consent: boolean;
}) {
  return studentApi.post<InterviewStart>('/api/v1/student/interview/sessions', payload);
}

export function getInterviewSession(sessionId: string) {
  return studentApi.get<InterviewSessionDetail>(`/api/v1/student/interview/sessions/${sessionId}`);
}

export function answerInterview(
  sessionId: string,
  payload: { interview_question_id: string; answer: string; answer_source: 'text' },
) {
  return studentApi.post<InterviewAnswer>(
    `/api/v1/student/interview/sessions/${sessionId}/answers`,
    payload,
  );
}

export function finishInterview(sessionId: string) {
  return studentApi.post<InterviewFinish>(
    `/api/v1/student/interview/sessions/${sessionId}/finish`,
    {},
  );
}

export function listInterviewSessions(params: {
  status?: string;
  subject_id?: string;
  date_from?: string;
  date_to?: string;
  page?: number;
  page_size?: number;
}) {
  return studentApi.get<PageResult<InterviewSessionSummary>>('/api/v1/student/interview/sessions', {
    params,
  });
}

export function listInterviewReports(params: {
  subject_id?: string;
  difficulty?: string;
  page?: number;
  page_size?: number;
}) {
  return studentApi.get<PageResult<InterviewReportSummary>>('/api/v1/student/interview/reports', {
    params,
  });
}

export function getInterviewReport(reportId: string) {
  return studentApi.get<InterviewReport>(`/api/v1/student/interview/reports/${reportId}`);
}

export interface AbilityPracticeDimension {
  dimension_id: string;
  code: string;
  name: string;
  color: string;
  score: number | null;
  answered_count: number;
}

export interface AbilityInterviewDimension {
  dimension_id: string;
  code: string;
  name: string;
  color: string;
  score: number | null;
  question_count: number;
}

export interface AbilityCompositeDimension {
  dimension_id: string;
  code: string;
  name: string;
  color: string;
  score: number | null;
}

export interface AbilityWeakestDimension extends AbilityCompositeDimension {
  has_practice: boolean;
  has_interview: boolean;
}

export interface AbilityOverview {
  practice: AbilityPracticeDimension[];
  interview: AbilityInterviewDimension[];
  composite: AbilityCompositeDimension[];
  weakest: AbilityWeakestDimension[];
  data_sufficient: boolean;
}

export interface AbilityRecommendationDimension {
  id: string;
  code: string;
  name: string;
  description: string | null;
  color: string;
}

export interface AbilityRecommendationItem {
  target_type: 'stage' | 'course';
  target_id: string;
  name: string;
  subject_id: string | null;
  subject_name: string | null;
  same_subject: boolean;
  description: string | null;
  cover_url: string | null;
  published_question_count: number | null;
}

export interface AbilityRecommendation {
  dimension: AbilityRecommendationDimension;
  items: AbilityRecommendationItem[];
  general_advice: string;
}

export function getAbilityOverview(subjectId?: string) {
  return studentApi.get<AbilityOverview>('/api/v1/student/ability/overview', {
    params: subjectId ? { subject_id: subjectId } : undefined,
  });
}

export function getAbilityRecommendations(dimensionId: string, subjectId?: string) {
  return studentApi.get<AbilityRecommendation>(
    `/api/v1/student/ability/dimensions/${dimensionId}/recommendations`,
    { params: subjectId ? { subject_id: subjectId } : undefined },
  );
}
