# 本地开发服务脚本

用于一键启动云枢智学的本地开发环境：

- MySQL / Redis / MinIO（Docker Compose）
- 后端 Spring Boot（8080）
- 学员端 Vite（5173）
- 管理端 Vite（5174）

## 前置条件

1. Windows 已安装 **Node.js 18+**，并可在命令行执行 `node`。
2. 已安装 **Docker Desktop** 并处于运行状态。
3. 已安装 **JDK 17+** 和 **Maven**，`java`、`mvn` 可用于命令行。
4. 项目根目录存在 `.env`（从 `.env.example` 复制并填写密码）。

## 使用方式

### 方式一：双击（推荐）

| 文件 | 作用 |
|---|---|
| `scripts/dev/start-dev.bat` | 启动全部服务 |
| `scripts/dev/stop-dev.bat` | 停止由脚本启动的后端与前端 |
| `scripts/dev/restart-dev.bat` | 停止后重新启动 |
| `scripts/dev/status-dev.bat` | 查看 8080 / 5173 / 5174 端口状态 |

启动成功后：

- 学员端：http://localhost:5173/
- 管理端：http://localhost:5174/
- 后端：http://localhost:8080

### 方式二：命令行

在项目根目录执行：

```bash
node scripts/dev/dev.mjs start
node scripts/dev/dev.mjs stop
node scripts/dev/dev.mjs restart
node scripts/dev/dev.mjs status
```

## 脚本做了什么

`start` 会依次：

1. 检查 `.env`、Java、Node/corepack；
2. 检查 Docker 并执行 `docker compose up -d`；
3. 如果后端源码比 jar 新，自动执行 `mvn -DskipTests package`；
4. 启动后端、学员端、管理端后写入 PID 记录；
5. 等待 8080 / 5173 / 5174 可访问后输出地址。

## 日志

启动日志位于：

```text
logs/dev/backend.log
logs/dev/student-web.log
logs/dev/admin-web.log
logs/dev/*.error.log
```

如果启动失败，脚本会自动打印对应日志的最后部分。

## 注意事项

- `stop` 只停止由本脚本启动的后端和前端进程，**不会停止 Docker 容器**。
- 如果端口 8080 / 5173 / 5174 已被其他程序占用，`start` 会直接报错，请先关闭占用程序。
- 使用 `localhost` 访问，不要使用 `127.0.0.1`；Vite 默认绑定 IPv6 的 localhost。
- 关闭启动窗口不会停止服务；需要停止时运行 `stop-dev.bat`。
