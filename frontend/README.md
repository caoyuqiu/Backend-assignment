# 云枢智学 · 前端工程

**pnpm monorepo**：学员端、管理端两个独立应用 + 一个共享包。

## 结构

```
frontend/
├── apps/
│   ├── student-web/   # 学员端（端口 5173）
│   └── admin-web/     # 管理端（端口 5174）
├── packages/
│   └── shared/        # @yunshu/shared：axios 客户端、统一类型、错误映射、Cookie 工具
├── pnpm-workspace.yaml
└── tsconfig.base.json
```

## 技术栈

| 项 | 选择 |
|---|---|
| 框架 | Vue 3 + TypeScript |
| 构建 | Vite 5 |
| UI | Element Plus |
| 路由 | Vue Router 4 |
| 状态 | Pinia |
| 请求 | axios（封装于 `@yunshu/shared`） |
| 包管理 | pnpm workspaces |

## 安装与运行

本机若未安装全局 pnpm，可直接用 Node 自带的 corepack 调用（推荐）：

```bash
cd frontend
corepack pnpm install

# 学员端 → http://localhost:5173
corepack pnpm dev:student

# 管理端 → http://localhost:5174
corepack pnpm dev:admin
```

> 若已安装 pnpm，把上面的 `corepack pnpm` 换成 `pnpm` 即可。
> 想一劳永逸地使用 `pnpm`：以管理员身份执行 `corepack enable`（需写入 Node 安装目录）。
> 访问时请用 `http://localhost:5173`，本机 Vite 绑定的是 IPv6 的 localhost，`127.0.0.1` 可能连不上。

两个应用均在 `vite.config.ts` 中把 `/api`、`/actuator` 代理到后端 `http://127.0.0.1:8080`，
因此本地开发同源、Cookie 可正常携带。

## 已搭建的基础能力

- **统一请求客户端** `@yunshu/shared`：自动 `withCredentials`、写请求自动附加 `X-CSRF-Token`（双提交）、
  统一解包 `ApiResult`、把 HTTP/业务错误映射为 `ApiError`、401 统一回调。
- **双端独立身份**：学员端使用 `ys_student_session` / `ys_student_csrf`，管理端使用
  `ys_admin_session` / `ys_admin_csrf`，互不共享。
- **路由守卫**：`meta.requiresAuth` 控制登录态；管理端另有 `meta.permission` 权限点校验。
- **权限驱动菜单**：`admin-web/src/menu.ts` 按《02.总体架构.md》导航分组配置，按权限点过滤。
- **`v-permission` 指令**：按权限点移除 DOM（仅体验优化，服务端仍二次校验）。
- **参考页面**：学员端首页已接通 `GET /api/v1/public/subjects` 与 `/dimensions`，可验证全链路。

## 约定

- 浮点/分数用 number；时间用后端返回的 ISO 8601 UTC 字符串；ID 一律 string。
- API 调用统一走 `studentApi` / `adminApi`，不在组件里直接使用 axios。
- 新增学员端页面：在 `apps/student-web/src/views` 建页面，并在 `router/index.ts` 增加路由
  （需要登录的加 `meta: { requiresAuth: true }`）。
- 新增管理端模块：在 `apps/admin-web/src/menu.ts` 增加菜单项（带 `permission`），路由会自动生成。

## 常见问题

- **pnpm build 报 `Cannot find module @rollup/rollup-win32-x64-msvc`**：这是 npm 镜像里
  `rollup` 与平台原生包版本不一致导致的（可选依赖 bug）。根 `package.json` 已通过
  `pnpm.overrides` 将 `rollup` 锁定为 `4.68.3`，与 Windows x64 原生包对齐；执行
  `pnpm install` 后即可正常构建。若镜像源不同请按实际可用版本调整该 override。
- **构建提示 chunk 大于 500 kB**：当前 Element Plus 为全量引入，属预期。后续可按需引入
  （`unplugin-vue-components` + `unplugin-auto-import`）或配置 `manualChunks` 优化。

