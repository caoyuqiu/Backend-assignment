import { createRouter, createWebHistory } from 'vue-router';
import { recordPageView } from '@/api';
import StudentLayout from '@/layouts/StudentLayout.vue';
import HomeEntryView from '@/views/HomeEntryView.vue';
import LoginView from '@/views/LoginView.vue';
import RegisterView from '@/views/RegisterView.vue';
import OAuthBindView from '@/views/OAuthBindView.vue';
import ProfileView from '@/views/ProfileView.vue';
import LearningRouteView from '@/views/LearningRouteView.vue';
import QuestionBankView from '@/views/QuestionBankView.vue';
import WrongBookView from '@/views/WrongBookView.vue';
import PracticeHistoryView from '@/views/PracticeHistoryView.vue';
import PracticeView from '@/views/PracticeView.vue';
import InterviewView from '@/views/InterviewView.vue';
import AbilityView from '@/views/AbilityView.vue';
import MessagesView from '@/views/MessagesView.vue';
import NotFoundView from '@/views/NotFoundView.vue';

/**
 * 学员端路由。首页、登录、注册为公开页面；业务页面要求登录。
 */
export const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { title: '登录' },
    },
    {
      path: '/register',
      name: 'register',
      component: RegisterView,
      meta: { title: '注册' },
    },
    {
      path: '/oauth/bind',
      name: 'oauth-bind',
      component: OAuthBindView,
      meta: { title: '绑定手机号' },
    },
    {
      path: '/',
      component: StudentLayout,
      children: [
        {
          path: '',
          name: 'home',
          component: HomeEntryView,
          meta: { title: '首页' },
        },
        {
          path: 'learning',
          name: 'learning',
          component: LearningRouteView,
          meta: {
            title: '学习路线',
            description: '按学科查看学习路线、课程顺序与学习进度（C03）。',
            requiresAuth: true,
          },
        },
        {
          path: 'question-bank',
          name: 'question-bank',
          component: QuestionBankView,
          meta: {
            title: '题库中心',
            description: '按学科与阶段浏览题库、开始刷题、复习错题（C04 / C05 / C06）。',
            requiresAuth: true,
          },
        },
        {
          path: 'wrong-questions',
          name: 'wrong-questions',
          component: WrongBookView,
          meta: {
            title: '错题本',
            description: '复习错题、查看错误等级并进入错题重练（C06）。',
            requiresAuth: true,
          },
        },
        {
          path: 'practice-history',
          name: 'practice-history',
          component: PracticeHistoryView,
          meta: {
            title: '练习记录',
            description: '查看已交卷练习的结果、错题与薄弱维度（C05）。',
            requiresAuth: true,
          },
        },
        {
          path: 'question-bank/practice/:stageId',
          name: 'practice',
          component: PracticeView,
          meta: {
            title: '刷题练习',
            description: '逐题作答并即时判分（C05）。',
            requiresAuth: true,
          },
        },
        {
          path: 'interview',
          name: 'interview',
          component: InterviewView,
          meta: {
            title: 'AI 面试',
            description: '按方向与难度进行 AI 模拟面试，查看历史面试与能力报告（C07）。',
            requiresAuth: true,
          },
        },
        {
          path: 'ability',
          name: 'ability',
          component: AbilityView,
          meta: {
            title: '能力中心',
            description: '查看刷题、面试与综合六维雷达、薄弱项与推荐内容（C09）。',
            requiresAuth: true,
          },
        },
        {
          path: 'messages',
          name: 'messages',
          component: MessagesView,
          meta: {
            title: '消息中心',
            description: '查看面试报告、申诉结果与系统通知（C11 / C12）。',
            requiresAuth: true,
          },
        },
        {
          path: 'profile',
          name: 'profile',
          component: ProfileView,
          meta: {
            title: '个人中心',
            description: '查看并维护个人资料（C10）。',
            requiresAuth: true,
          },
        },
      ],
    },
    { path: '/:pathMatch(.*)*', name: 'not-found', component: NotFoundView },
  ],
});

router.afterEach((to) => {
  const title = typeof to.meta.title === 'string' ? to.meta.title : '';
  document.title = title ? `${title} · 云枢智学` : '云枢智学';
  if (to.name === 'not-found') return;
  let visitorKey = localStorage.getItem('ys_visitor_key');
  if (!visitorKey) {
    visitorKey = crypto.randomUUID();
    localStorage.setItem('ys_visitor_key', visitorKey);
  }
  void recordPageView({
    page_path: to.path,
    page_title: title || undefined,
    visitor_key: visitorKey,
  }).catch(() => undefined);
});
