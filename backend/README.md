# 云枢智学 · 后端工程

基于 **Java 17 + Spring Boot 3 + MyBatis-Plus + MySQL 8 / Redis 7 / MinIO** 的后端服务。

项目覆盖学员端与管理端完整业务闭环：账号认证、学习路线、题库、刷题、错题、AI 面试、面试报告、能力中心、消息、申诉、后台内容管理、学员管理、批改复核与数据看板。

> AI 面试与简答评分当前使用**本地模拟评分**，不接入大模型；本地短信验证码固定为 `123456`。

---

## 1. 技术栈

| 项 | 选择 | 说明 |
|---|---|---|
| 语言 / 框架 | Java 17 + Spring Boot 3.3 | 事务、参数校验、定时任务、统一异常处理 |
| ORM | MyBatis-Plus 3.5 | 常规 CRUD + 复杂查询自定义 SQL |
| 数据库 | MySQL 8.0（宿主机 3307） | 表结构见 `scripts/sql/schema.sql` |
| 缓存 / 会话 | Redis 7 | 学员端 / 管理端双 Cookie 会话、验证码、练习票据、OAuth 状态 |
| 对象存储 | MinIO | 录音 / 导出文件预留能力 |
| 认证 | 自定义 Interceptor + Redis 会话 + CSRF 双提交 | 不引入 Spring Security 自动配置 |
| Excel | EasyExcel | 课程 / 题库 / 面试题导入、学员导出 |
| 定时任务 | Spring Scheduling | 注销冷静期到期数据清理 |

---

## 2. 已完成模块

### 2.1 管理端

| 编号 | 模块 | 状态 |
|---|---|---|
| A01 | 后台账号、角色、权限、登录 | 已完成 |
| A02 | 数据看板 | 已完成 |
| A03 | 学科与阶段 | 已完成 |
| A04 | 课程库与 Excel 导入 | 已完成 |
| A05 | 刷题题库、审核、导入 | 已完成 |
| A06 | 面试题库、审核、导入 | 已完成 |
| A07 | 知识库 | 按确认范围隐藏，未开发 |
| A08 | 学习路线与课程编排 | 已完成 |
| A09 | 能力维度 | 已完成 |
| A10 | 维度映射 | 已完成 |
| A11 | 学员管理、学习/练习/面试记录、导出申请 | 已完成 |
| A12 | 简答申诉复核与改分回写 | 已完成 |
| A13 | 操作日志 | 已完成 |

### 2.2 学员端

| 编号 | 模块 | 状态 |
|---|---|---|
| C01 | 注册、密码登录、短信登录、找回密码、OAuth 登录框架、退出、会话 | 已完成 |
| C02 | 登录首页聚合、页面 PV 上报 | 已完成 |
| C03 | 学习路线、课程、足迹、已学标记 | 已完成 |
| C04 | 题库中心、阶段题目、题目详情、维度筛选 | 已完成 |
| C05 | 顺序 / 随机 / 错题 / 单题练习、逐题判分、交卷、历史、结果、简答额度 | 已完成 |
| C06 | 错题本、错误等级、掌握 / 移除、批量操作、错题重练 | 已完成 |
| C07 | AI 面试配置、抽题、文本作答、本地评分、计时、结束、会话历史 | 已完成 |
| C08 | 面试报告详情、报告列表、同方向同难度历史对比 | 已完成；录音回放暂缓 |
| C09 | 能力中心、刷题 / 面试 / 综合雷达、薄弱项推荐 | 已完成 |
| C10 | 个人资料、修改密码、录音授权、注销与撤销注销 | 已完成 |
| C11 | 消息列表、未读数、详情、已读、全部已读 | 已完成 |
| C12 | 简答申诉创建、资格校验、列表、详情 | 已完成 |

### 2.3 当前明确未纳入

- 大模型评分 / AI 点评
- 语音识别、录音上传、录音回放
- A07 知识库
- 真实微信 / QQ / GitHub OAuth 凭证接入（当前为本地模拟授权）

---

## 3. 目录结构

```text
backend/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/yunshu/zhixue/
    │   ├── YunshuZhixueApplication.java
    │   ├── common/                 # 统一响应、异常、常量、请求追踪
    │   ├── config/                 # MyBatis-Plus、Redis、MinIO、后台账号初始化
    │   ├── security/               # 会话、CSRF、权限拦截
    │   └── module/
    │       ├── publicapi/          # 公开学科 / 维度接口
    │       ├── student/            # 学员端 C01—C12
    │       └── admin/              # 管理端 A01—A13
    └── resources/
        ├── application.yml
        ├── application-dev.yml
        └── logback-spring.xml
```

---

## 4. 环境要求

| 工具 | 版本 |
|---|---|
| JDK | 17+ |
| Maven | 3.9+ |
| Docker Desktop | 支持 Docker Compose v2 |
| Node.js | 20+（仅前端 / 一键脚本使用） |
| corepack / pnpm | 前端与根目录脚本使用 |

端口占用：

| 服务 | 地址 |
|---|---|
| 后端 | `http://localhost:8080` |
| MySQL | `127.0.0.1:3307` |
| Redis | `127.0.0.1:6379` |
| MinIO API | `http://127.0.0.1:9000` |
| MinIO Console | `http://127.0.0.1:9001` |
| 学员端 | `http://localhost:5173` |
| 管理端 | `http://localhost:5174` |

---

## 5. 启动

### 5.1 准备 `.env`

在项目根目录：

```bash
cp .env.example .env
```

Windows PowerShell：

```powershell
Copy-Item .env.example .env
```

编辑 `.env`，至少确认以下配置：

```text
MYSQL_ROOT_PASSWORD
MYSQL_PASSWORD
REDIS_PASSWORD
MINIO_ROOT_USER
MINIO_ROOT_PASSWORD
SMS_FIXED_CODE=123456
```

`.env` 已被 `.gitignore` 忽略，不要提交到代码仓库。

### 5.2 一键启动（推荐）

项目根目录：

```bash
node scripts/dev/dev.mjs start
node scripts/dev/dev.mjs status
node scripts/dev/dev.mjs stop
```

脚本会启动：

- MySQL / Redis / MinIO
- 后端 jar
- 学员端 Vite
- 管理端 Vite

日志目录：`logs/dev/`。

### 5.3 手动启动后端

```bash
# 项目根目录
set -a
source .env
set +a

cd backend
mvn -q -DskipTests package
java -jar target/yunshu-zhixue-backend.jar
```

> 如果项目路径包含中文，建议使用 `java -jar` 方式启动；`mvn spring-boot:run`
> 在部分 Windows 环境下可能因 classpath 编码问题启动失败。

健康检查：

```bash
curl http://localhost:8080/actuator/health
```

公开接口连通性：

```bash
curl http://localhost:8080/api/v1/public/subjects
curl http://localhost:8080/api/v1/public/dimensions
```

### 5.4 只启动依赖服务

```bash
docker compose up -d
docker compose ps
```

---

## 6. 数据库初始化

### 6.1 全新数据库

`docker-compose.yml` 首次创建 MySQL 数据卷时会自动执行：

```text
scripts/sql/schema.sql
```

该脚本包含：

- 全部表结构
- 8 个固定学科
- 6 个能力维度
- 3 个内置角色
- 25 个权限点
- 角色权限映射

如需手动导入：

```bash
set -a
source .env
set +a

docker exec -i yunshu-mysql mysql \
  -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE" \
  < scripts/sql/schema.sql
```

导入干净演示业务数据：

```bash
docker exec -i yunshu-mysql mysql \
  -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE" \
  < scripts/sql/demo_seed.sql
```

`demo_seed.sql` 只包含内容数据，不包含学员账号、练习记录、面试报告等个人数据。

### 6.2 已有数据库升级

历史开发库可执行：

```text
scripts/sql/migration_c09_ability.sql
scripts/sql/migration_c05_c06_c12.sql
```

> 全新数据库直接使用最新版 `schema.sql`，无需重复执行迁移脚本。

### 6.3 内容数据说明

`schema.sql` 只包含基础字典数据。完整演示内容推荐直接导入：

```text
scripts/sql/demo_seed.sql
```

该脚本包含：

- 阶段
- 课程
- 课程学科关系
- 学习路线与路线课程
- 刷题题目、选项、采分点
- 面试题目
- 维度映射

不包含学员账号、练习记录、面试报告等个人数据。

如果需要在管理端重新维护内容，也可以使用 `scripts/import/` 中的课程、题库、面试题 Excel 作为导入模板，先创建阶段和路线后再导入。

### 6.4 初始化后台账号

当 `admin_users` 表为空时，后端启动会自动创建默认超级管理员：

```text
用户名：admin
密码：Admin@123456
```

可通过环境变量覆盖：

```text
ADMIN_BOOTSTRAP_USERNAME
ADMIN_BOOTSTRAP_PASSWORD
```

首次登录后请立即修改密码。

---

## 7. 认证与权限

### 7.1 会话

| 端 | Cookie | TTL |
|---|---|---|
| 学员端 | `ys_student_session` | 7 天 |
| 管理端 | `ys_admin_session` | 8 小时 |

CSRF：

- 学员端 Cookie：`ys_student_csrf`
- 管理端 Cookie：`ys_admin_csrf`
- 写请求必须携带请求头：`X-CSRF-Token`
- CSRF 采用 Cookie / Header 双提交校验

### 7.2 后台权限

管理端接口通过 `@RequirePermission(PermissionCode.XXX)` 声明权限点，权限在拦截器中校验，不依赖前端菜单隐藏。

### 7.3 本地验证码

本地开发短信验证码固定为：

```text
123456
```

由 `SMS_FIXED_CODE` 配置控制。生产环境必须替换为真实短信服务。

### 7.4 OAuth

当前第三方登录为本地模拟授权：

```text
OAUTH_MOCK_ENABLED=true
STUDENT_WEB_BASE_URL=http://localhost:5173
BACKEND_BASE_URL=http://localhost:8080
```

已实现完整 state、callback、绑定手机号、已有账号绑定、新账号创建流程。
接入真实微信 / QQ / GitHub 时，需要替换 `StudentOAuthService` 中的 provider 适配实现并配置平台凭证。

OAuth 前端绑定页：

```text
http://localhost:5173/oauth/bind
```

---

## 8. 主要接口模块

### 8.1 公开接口

```text
GET  /api/v1/public/subjects
GET  /api/v1/public/dimensions
POST /api/v1/public/page-views
POST /api/v1/public/auth/sms-codes
POST /api/v1/public/auth/register
POST /api/v1/public/auth/login/password
POST /api/v1/public/auth/login/sms
POST /api/v1/public/auth/password-reset/verify
POST /api/v1/public/auth/password-reset/confirm
GET  /api/v1/public/auth/oauth/{provider}/authorize
GET  /api/v1/public/auth/oauth/{provider}/callback
POST /api/v1/public/auth/oauth/bind-phone
POST /api/v1/public/account-cancellation/revoke
```

### 8.2 学员端

```text
GET    /api/v1/student/auth/session
POST   /api/v1/student/auth/logout
GET    /api/v1/student/home

GET    /api/v1/student/learning/subjects
GET    /api/v1/student/learning/routes
GET    /api/v1/student/learning/routes/{routeId}
GET    /api/v1/student/learning/courses/{courseId}
POST   /api/v1/student/learning/courses/{courseId}/footprints
PUT    /api/v1/student/learning/courses/{courseId}/learning-state

GET    /api/v1/student/question-bank/subjects
GET    /api/v1/student/question-bank/subjects/{subjectId}
GET    /api/v1/student/question-bank/stages/{stageId}/questions
GET    /api/v1/student/question-bank/questions/{questionId}

GET    /api/v1/student/practice/quota
POST   /api/v1/student/practice/sessions
POST   /api/v1/student/practice/answers/grade
POST   /api/v1/student/practice/submissions
GET    /api/v1/student/practice/sessions
GET    /api/v1/student/practice/sessions/{sessionId}
DELETE /api/v1/student/practice/stages/{stageId}/records

GET    /api/v1/student/wrong-questions
GET    /api/v1/student/wrong-questions/stats
GET    /api/v1/student/wrong-questions/{wrongQuestionId}
PATCH  /api/v1/student/wrong-questions/{wrongQuestionId}
POST   /api/v1/student/wrong-questions/batch

GET    /api/v1/student/interview/config
POST   /api/v1/student/interview/sessions
GET    /api/v1/student/interview/sessions
GET    /api/v1/student/interview/sessions/{sessionId}
POST   /api/v1/student/interview/sessions/{sessionId}/answers
POST   /api/v1/student/interview/sessions/{sessionId}/finish
GET    /api/v1/student/interview/reports
GET    /api/v1/student/interview/reports/{reportId}

GET    /api/v1/student/ability/overview
GET    /api/v1/student/ability/dimensions/{dimensionId}/recommendations

GET    /api/v1/student/messages
GET    /api/v1/student/messages/unread-count
GET    /api/v1/student/messages/{messageId}
PATCH  /api/v1/student/messages/{messageId}/read
POST   /api/v1/student/messages/read-all

POST   /api/v1/student/appeals
GET    /api/v1/student/appeals
GET    /api/v1/student/appeals/eligibility
GET    /api/v1/student/appeals/{appealId}

GET    /api/v1/student/profile
PATCH  /api/v1/student/profile
PUT    /api/v1/student/profile/password
PATCH  /api/v1/student/profile/recording-consent
POST   /api/v1/student/account/cancellation
```

### 8.3 管理端

```text
/api/v1/admin/auth/*
/api/v1/admin/dashboard/overview
/api/v1/admin/subjects/*
/api/v1/admin/stages/*
/api/v1/admin/courses/*
/api/v1/admin/questions/*
/api/v1/admin/interview-questions/*
/api/v1/admin/learning-routes/*
/api/v1/admin/ability-dimensions
/api/v1/admin/dimension-mappings/*
/api/v1/admin/students/*
/api/v1/admin/student-exports/*
/api/v1/admin/appeals/*
/api/v1/admin/operation-logs/*
/api/v1/admin/admin-users/*
/api/v1/admin/roles/*
/api/v1/admin/permissions
```

完整契约见：

- [API 接口设计](../docs/design/04.API接口设计.md)
- [数据库设计](../docs/design/03.数据库设计.md)
- [功能模块梳理](../docs/design/01.功能模块梳理.md)
- [总体架构](../docs/design/02.总体架构.md)

---

## 9. 关键业务规则

- 学员端 / 管理端身份与会话完全隔离。
- 管理端接口服务端校验权限，前端菜单隐藏不作为安全边界。
- 简答每日额度：50 题；额度耗尽可保存答案，但不判分、不进错题本、不计入能力统计。
- 错题错误等级：累计答错 1 次轻度、2 次中度、3 次及以上重度。
- 错题连续答对 3 次自动标记已掌握；已掌握或移除后再次答错恢复待复习。
- 面试额度：每学员每日 5 次；开始面试即计数。
- 面试会话有效期 7 天，过期作废。
- 面试维度分：单题 0—10 分，维度分 = 平均题分 ×10；总分 = 有数据维度平均。
- 能力中心刷题分取全部有效作答；面试取最近一次报告；缺失维度不参与、不按 0 分处理。
- 每日额度与统计按 `Asia/Shanghai` 业务日期计算。
- 注销申请进入 30 天冷静期，立即失效全部会话；到期后每日 03:00 定时清理个人数据。
- 注销撤销使用手机号 + `login` 场景短信验证码，不需要登录态。

---

## 10. 数据库迁移与清理

- `schema.sql`：全新数据库初始化。
- `migration_c09_ability.sql`：能力中心逐次作答明细与维度映射测试数据。
- `migration_c05_c06_c12.sql`：作答明细幂等字段与申诉回写关联。
- 注销数据清理任务：`StudentAccountSecurityService.cleanupExpiredCancellations()`，每天 03:00 执行。

---

## 11. 测试与验收

接口测试集合：

- [Postman 集合](../docs/postman/云枢智学后端.postman_collection.json)
- [Postman 使用说明](../docs/postman/README.md)

空数据库启动验证：

- 空库启动验证记录：见《云枢智学-项目文档》/03-验收记录/空库启动验证记录.md

当前已完成手工全链路验收，覆盖：

- 注册、密码登录、短信登录、找回密码
- 修改密码、录音授权、注销与撤销注销
- 首页、页面 PV、学习路线、已学标记
- 刷题、简答判分、交卷、练习历史、结果详情
- 错题收录、错题重练、单题重练
- 简答申诉、管理端复核、分数回写
- AI 面试、报告列表、报告详情、历史对比
- 能力中心、维度推荐
- 消息、已读、全部已读
- 管理端数据看板

当前仓库**尚未包含自动化测试用例**。如作业要求自动化测试，建议优先补：

- 后端接口集成测试
- 登录 / 权限 / CSRF 测试
- 刷题判分与申诉回写测试
- 面试报告与能力聚合测试
- 注销清理任务测试

---

## 12. 已知限制

- AI 面试与简答评分使用本地模拟算法，不调用大模型。
- 短信验证码为本地固定值 `123456`，未接入真实短信服务商。
- OAuth 为本地模拟授权，真实微信 / QQ / GitHub 需补充平台凭证与适配实现。
- A07 知识库未开发，入口已隐藏。
- 录音、语音识别、录音回放未开发。
- `schema.sql` 不包含阶段、课程、题库、面试题等业务内容数据，需要额外导入。
- 当前没有生产部署 Dockerfile、Nginx 配置与 CI 流水线。

---

## 13. 常见问题

### 13.1 后端启动失败：数据库连接失败

检查：

```bash
docker compose ps
```

确认 MySQL 已启动，且 `.env` 与 `application-dev.yml` 中的账号密码一致。

### 13.2 修改 `schema.sql` 后没有生效

`schema.sql` 只在 MySQL 数据卷首次创建时自动执行。已有数据卷需要手动导入，或：

```bash
docker compose down -v
docker compose up -d
```

> `down -v` 会删除全部本地数据库数据，谨慎使用。

### 13.3 8080 / 5173 / 5174 / 3307 端口被占用

```bash
node scripts/dev/dev.mjs status
node scripts/dev/dev.mjs stop
```

或检查并结束占用端口的进程。

### 13.4 项目路径包含中文导致启动异常

优先使用：

```bash
java -jar target/yunshu-zhixue-backend.jar
```

### 13.5 浏览器写请求返回 CSRF 错误

确认：

- 先完成登录并拿到会话 Cookie
- 写请求携带 `X-CSRF-Token`
- Header 与 Cookie 中 CSRF Token 一致

---

## 14. 安全约定

- 不提交 `.env`、日志、构建产物、真实学员数据。
- 密码只存 BCrypt 哈希。
- 不向前端返回 SQL、堆栈、内部路径、密钥等敏感信息。
- 生产环境必须关闭固定验证码并接入真实短信服务。
- 生产环境必须修改默认后台密码并配置 HTTPS。
