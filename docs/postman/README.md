# 云枢智学 · Postman 接口集合

文件：[云枢智学后端.postman_collection.json](云枢智学后端.postman_collection.json)

## 使用方式

1. 启动后端（默认 `http://localhost:8080`）。
2. Postman 导入本 JSON 文件。
3. 确认集合变量：
   - `baseUrl`：默认 `http://localhost:8080`
   - `phone`：测试学员手机号
   - `password`：测试学员密码
   - `smsCode`：本地固定 `123456`
   - `stageId`：练习阶段 ID，默认 `11`
4. 依次执行：

```text
02 公开认证 → 注册学员 / 密码登录 / 验证码登录
03 学员首页与学习
04 刷题与错题
05 面试与报告
06 消息、申诉与个人中心
07 管理端
```

## 自动处理

- 集合级 Pre-request Script 会根据请求地址自动读取：
  - 学员端：`ys_student_csrf`
  - 管理端：`ys_admin_csrf`
- 自动写入 `X-CSRF-Token` 请求头。
- Postman 会自动保存登录返回的 Cookie。
- 部分请求使用 Test Script 自动写入集合变量：
  - `practiceTicket`
  - `clientSessionKey`
  - `practiceQuestionId`
  - `interviewSessionId`
  - `interviewQuestionId`
  - `interviewReportId`
  - `wrongQuestionId`
  - `messageId`

## 管理端登录

后台登录需要验证码：

1. 先执行“获取后台验证码”。
2. 从返回的 `image_base64` 查看验证码。
3. 将验证码填入集合变量 `captcha`。
4. 执行“后台登录”。

默认后台账号来自后端配置：

```text
admin / Admin@123456
```

如果数据库中已存在后台账号，初始化账号不会重复创建。

## 说明

- OAuth 请求使用本地模拟授权，浏览器打开后会走本地回调。
- AI 面试与简答评分使用本地模拟评分，不调用大模型。
- 短信验证码为本地固定 `123456`。
- 管理端接口需要对应权限点；默认超级管理员拥有全部权限。
