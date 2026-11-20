import type { Component } from 'vue';
import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';
import AdminLayout from '@/layouts/AdminLayout.vue';
import LoginView from '@/views/LoginView.vue';
import DashboardView from '@/views/DashboardView.vue';
import StudentListView from '@/views/StudentListView.vue';
import AdminUserListView from '@/views/AdminUserListView.vue';
import RolePermissionView from '@/views/RolePermissionView.vue';
import OperationLogView from '@/views/OperationLogView.vue';
import SubjectStageView from '@/views/SubjectStageView.vue';
import CourseManagementView from '@/views/CourseManagementView.vue';
import LearningRouteView from '@/views/LearningRouteView.vue';
import QuestionBankView from '@/views/QuestionBankView.vue';
import InterviewQuestionView from '@/views/InterviewQuestionView.vue';
import AbilityDimensionView from '@/views/AbilityDimensionView.vue';
import DimensionMappingView from '@/views/DimensionMappingView.vue';
import AppealReviewView from '@/views/AppealReviewView.vue';
import PlaceholderView from '@/views/PlaceholderView.vue';
import NotFoundView from '@/views/NotFoundView.vue';
import { allMenuItems } from '@/menu';

/** 已实现的业务页面；其余菜单暂用占位页。 */
const componentMap: Record<string, Component> = {
  'content/subjects': SubjectStageView,
  'content/courses': CourseManagementView,
  'content/learning-routes': LearningRouteView,
  'content/questions': QuestionBankView,
  'content/interview-questions': InterviewQuestionView,
  'evaluation/dimensions': AbilityDimensionView,
  'evaluation/dimension-mappings': DimensionMappingView,
  'evaluation/appeals': AppealReviewView,
  'users/students': StudentListView,
  'users/admin-users': AdminUserListView,
  'users/roles': RolePermissionView,
  'audit/operation-logs': OperationLogView,
};

const children: RouteRecordRaw[] = allMenuItems.map((item) => ({
  path: item.path,
  name: item.path === '' ? 'dashboard' : `admin-${item.path.replace(/\//g, '-')}`,
  component: item.path === '' ? DashboardView : componentMap[item.path] ?? PlaceholderView,
  meta: { title: item.title, group: item.group, permission: item.permission, requiresAuth: true },
}));

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: LoginView },
    {
      path: '/',
      component: AdminLayout,
      meta: { requiresAuth: true },
      children,
    },
    { path: '/:pathMatch(.*)*', name: 'not-found', component: NotFoundView },
  ],
});
