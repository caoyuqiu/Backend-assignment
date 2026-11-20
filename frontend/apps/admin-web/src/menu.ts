/**
 * 管理端菜单配置，按《02.总体架构.md》3.4 节导航分组整理。
 * permission 为所需权限点编码；无权限的菜单不展示，服务端仍会二次校验。
 * icon 为 @element-plus/icons-vue 的组件名，由 AdminLayout 的图标注册表解析。
 */
export interface MenuItem {
  path: string;
  title: string;
  icon: string;
  permission?: string;
  /** 仅隐藏侧边栏入口，路由与模块设计仍保留 */
  hidden?: boolean;
}

export interface MenuGroup {
  title: string;
  icon: string;
  items: MenuItem[];
}

export const menuGroups: MenuGroup[] = [
  {
    title: '数据',
    icon: 'Odometer',
    items: [{ path: '', title: '数据看板', icon: 'DataBoard', permission: 'dashboard.view' }],
  },
  {
    title: '内容',
    icon: 'FolderOpened',
    items: [
      { path: 'content/subjects', title: '学科与阶段', icon: 'Grid', permission: 'subject.manage' },
      { path: 'content/courses', title: '课程库', icon: 'VideoPlay', permission: 'course.manage' },
      { path: 'content/questions', title: '刷题题库', icon: 'Notebook', permission: 'question.view' },
      {
        path: 'content/interview-questions',
        title: '面试题库',
        icon: 'ChatDotSquare',
        permission: 'interview_question.view',
      },
      {
        path: 'content/knowledge-bases',
        title: '知识库',
        icon: 'Files',
        permission: 'knowledge_base.manage',
        // A07 暂未开发，先隐藏入口；恢复时改为 false 或删除该字段
        hidden: true,
      },
      {
        path: 'content/learning-routes',
        title: '学习路线',
        icon: 'Guide',
        permission: 'learning_route.manage',
      },
    ],
  },
  {
    title: '评价',
    icon: 'TrendCharts',
    items: [
      {
        path: 'evaluation/dimensions',
        title: '能力维度',
        icon: 'PieChart',
        permission: 'ability_dimension.manage',
      },
      {
        path: 'evaluation/dimension-mappings',
        title: '维度映射',
        icon: 'Connection',
        permission: 'dimension_mapping.manage',
      },
      { path: 'evaluation/appeals', title: '批改复核', icon: 'Stamp', permission: 'appeal.review' },
    ],
  },
  {
    title: '用户',
    icon: 'UserFilled',
    items: [
      { path: 'users/students', title: '学员管理', icon: 'User', permission: 'student.view' },
      {
        path: 'users/admin-users',
        title: '后台账号',
        icon: 'Avatar',
        permission: 'admin_user.manage',
      },
      {
        path: 'users/roles',
        title: '角色权限',
        icon: 'Key',
        permission: 'role_permission.manage',
      },
    ],
  },
  {
    title: '审计',
    icon: 'Tickets',
    items: [
      { path: 'audit/operation-logs', title: '操作日志', icon: 'Memo', permission: 'operation_log.view' },
    ],
  },
];

/** 扁平菜单项，附带所属分组，用于生成路由与面包屑 */
export const allMenuItems = menuGroups.flatMap((group) =>
  group.items.map((item) => ({ ...item, group: group.title })),
);
