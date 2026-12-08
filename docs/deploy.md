# 本地依赖服务（Docker Compose）

用于一键启动云枢智学开发环境依赖：

- MySQL 8.0：业务数据库
- Redis 7.4：验证码、会话、缓存
- MinIO：面试录音、导出文件对象存储

## 文件说明

| 文件 | 说明 |
|---|---|
| `../docker-compose.yml` | 服务编排文件 |
| `../.env` | 本地实际使用的密码与端口，已被 `.gitignore` 忽略 |
| `../.env.example` | 环境变量模板，不要填入真实密码后提交 |
| `../scripts/sql/schema.sql` | 首次启动 MySQL 时自动执行的建库、建表、固定数据脚本 |

## 启动

在项目根目录执行：

```bash
docker compose up -d
```

查看状态：

```bash
docker compose ps
```

查看日志：

```bash
docker compose logs -f mysql
docker compose logs -f redis
docker compose logs -f minio
docker compose logs -f minio-init
```

停止服务（保留数据）：

```bash
docker compose down
```

停止并删除数据卷（会清空 MySQL、Redis、MinIO 数据，谨慎使用）：

```bash
docker compose down -v
```

## 默认端口

| 服务 | 宿主机地址 | 说明 |
|---|---|---|
| MySQL | `127.0.0.1:3307` | 宿主机已有 MySQL 占用 3306，因此映射到 3307 |
| Redis | `127.0.0.1:6379` | 如本机 Redis 启动，可在 `.env` 改 `REDIS_PORT` |
| MinIO API | `http://127.0.0.1:9000` | 应用上传/下载/预签名地址 |
| MinIO Console | `http://127.0.0.1:9001` | 浏览器管理界面 |

> 默认只绑定 `127.0.0.1`，局域网其他设备无法直接访问。如需开放，修改 `docker-compose.yml` 中的端口绑定地址。

## 账号与密码

所有密码在项目根目录 `.env` 中：

- MySQL root：`MYSQL_ROOT_PASSWORD`
- MySQL 应用账号：`MYSQL_USER` / `MYSQL_PASSWORD`
- 数据库名：`MYSQL_DATABASE`（默认 `yunshu_zhixue`）
- Redis：`REDIS_PASSWORD`
- MinIO：`MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD`

应用连接 MySQL 时请使用：

```text
host: 127.0.0.1
port: 3307
database: yunshu_zhixue
username: yunshu
password: 见 .env 的 MYSQL_PASSWORD
```

> 如果应用也运行在 Docker Compose 网络中，host 应改为服务名 `mysql`，端口用容器端口 `3306`；Redis 同理改为 `redis:6379`，MinIO 改为 `minio:9000`。

## 初始化说明

1. MySQL 只在数据卷为空时执行 `scripts/sql/schema.sql`。
2. 如果修改了建表脚本并希望重新初始化，执行 `docker compose down -v` 后重新 `up`。
3. `minio-init` 是一次性容器，启动后会自动创建两个私有桶：
   - `yunshu-recordings`：面试录音
   - `yunshu-exports`：导出文件
4. 桶名可通过 `.env` 的 `MINIO_BUCKET_RECORDINGS`、`MINIO_BUCKET_EXPORTS` 调整。

## 常见问题

### 拉取镜像超时

当前网络访问 Docker Hub 可能超时。可以配置 Docker Desktop 的镜像加速器，或使用公司内部镜像仓库；配置后重新执行 `docker compose up -d`。

也可以直接在 `.env` 中把镜像地址替换为可用的镜像代理，例如：

```dotenv
MYSQL_IMAGE=你的镜像代理/library/mysql:8.0.42
REDIS_IMAGE=你的镜像代理/library/redis:7.4-alpine
MINIO_IMAGE=cgr.dev/chainguard/minio:latest
```

镜像代理地址请以你实际可访问的仓库为准。

> MinIO 官方社区镜像已不再允许匿名拉取，因此本配置改用 Chainguard 维护的 `cgr.dev/chainguard/minio:latest`。该镜像包含 `minio` 和 `mc`，并已通过本地拉取验证。

### 端口被占用

修改 `.env` 中对应端口后重新 `up`。MySQL 默认 3307 是为了避开本机已运行的 MySQL 3306。

### MySQL 初始化失败

查看日志：

```bash
docker compose logs mysql
```

常见原因是 `schema.sql` 语法错误或数据卷中已有旧数据。确认脚本无误后，执行 `docker compose down -v` 重新初始化。

### MinIO 桶没有创建

查看一次性初始化容器日志：

```bash
docker compose logs minio-init
```

如果 MinIO 尚未就绪，容器会自动重试；也可以手动重新执行：

```bash
docker compose run --rm minio-init
```

## 安全提示

- 该编排面向本地开发，未配置 TLS、备份、监控和多节点高可用。
- `.env` 含真实密码，不要提交到代码仓库或发给他人。
- 部署到共享/生产环境前，请更换所有密码，并通过环境变量或密钥管理系统注入。
