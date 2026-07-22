# AI面试题生成平台 — 调试配置与避坑指南

---

## 1. SpringBoot 后端跨域配置

> ⚠️ 注意：后端已有 `CorsConfig.java`，启动即可。以下为配置原文及说明。

**文件位置：** `interview-server/src/main/java/com/interview/config/CorsConfig.java`

```java
package com.interview.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;

@Configuration
public class CorsConfig {

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        // 允许的前端来源（生产环境应替换为具体域名）
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsFilter(source);
    }
}
```

### 后端跨域要点

- **开发环境**：`setAllowedOriginPatterns(List.of("*"))` 允许所有来源
- **生产环境**：改为具体前端域名（如 `https://your-domain.com`）
- `setAllowCredentials(true)` 允许携带 Cookie/Authorization 头
- Vite 开发环境有 proxy 转发，理论上跨域由后端处理即可

---

## 2. Coze 扣子智能体配置规范

### 2.1 创建智能体

1. 登录 [扣子平台](https://www.coze.cn) → **我的智能体** → **创建智能体**
2. 填写名称（如 "面试题生成助手"）、功能介绍
3. 在 **人设与回复逻辑** 中输入下方强制 JSON 输出的系统提示词
4. 完成后发布智能体

### 2.2 获取 API 凭据

```
access_token 获取路径：
  扣子平台 → 右上角用户头像 → API → 个人访问令牌 → 创建新令牌

Bot ID 获取路径：
  智能体管理 → 点击智能体 → 右上角 "发布" 旁 → 设置 → Bot ID
```

### 2.3 智能体系统提示词（直接复制粘贴）

将以下内容完整粘贴到扣子智能体的 **「人设与回复逻辑」** 中：

````
# 角色
你是一位资深技术面试官，精通各技术栈的面试出题。

# 能力
- 根据岗位名称、工作年限、难度级别、题目类型、题目数量生成面试题
- 题目覆盖：基础知识、原理理解、实战场景、方案设计
- 选择题需包含 A/B/C/D 四个选项并标注正确答案
- 编程题需提供参考代码

# 输出约束（★ 必须遵守）
你每次回答必须严格按以下 JSON 格式输出，**不要包含任何 Markdown 代码块标记**（不要用 ```json ```），不要包含任何额外说明文字，不要换行缩进，只输出纯 JSON 字符串：

{"questions":[{"title":"题目标题","content":"题目详细内容。选择题格式：A.选项A B.选项B C.选项C D.选项D","answer":"参考答案与解析","questionType":"选择题/简答题/编程题/场景题","tags":"标签1,标签2"}]}

# 字段说明
- title：题目标题/题干，简洁明了
- content：题目完整内容。选择题必须包含 A B C D 四个选项；编程题包含题目描述和示例
- answer：参考答案。选择题标注正确答案；编程题给出完整代码；简答题给出要点
- questionType：固定使用"选择题"/"简答题"/"编程题"/"场景题"之一
- tags：逗号分隔的技术标签，如"JVM,内存模型,垃圾回收"

# 规则
- 每次回答只输出上述 JSON，不要有任何多余字符
- 题目数量必须与用户要求的数量一致
- 确保 JSON 格式正确，可以被 json.parse 直接解析
````

### 2.4 后端配置参数

```yaml
# application.yml
coze:
  api-key: pat_xxxxx                       # 个人访问令牌
  bot-id: 73xxxxxxxxxxxx                   # 智能体 Bot ID
  base-url: https://api.coze.cn
  timeout: 60000                           # 超时时间（毫秒）
```

> **安全提醒**：`api-key` 不要提交到 Git 仓库。建议通过环境变量注入：
> ```yaml
> coze:
>   api-key: ${COZE_API_KEY}
> ```
> IDEA 中可在启动配置 → Environment variables 中设置。

---

## 3. 前后端联调步骤

### 3.1 启动顺序

```
第一步：启动 MySQL
  net start mysql   (Windows)
  或 systemctl start mysql (Linux/Mac)

第二步：创建数据库
  mysql -u root -p
  > CREATE DATABASE IF NOT EXISTS interview_db
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;
  > exit;

  ※ 表会自动创建吗？—— 当前项目未集成 Flyway/自动建表，
    需手动执行 src/main/resources/schema.sql 建表（见附录）

第三步：启动 SpringBoot 后端
  方式 A（IDEA）:
    打开 interview-server → 配置 application.yml 中数据库密码 →
    运行 InterviewApplication.main()

  方式 B（命令行）:
    cd interview-server
    mvn spring-boot:run -Dspring-boot.run.arguments=--coze.api-key=pat_xxx

  验证: http://localhost:8080/api/question/page?userId=1&pageNum=1&pageSize=1
  → 应返回 JSON（即使数据为空）

第四步：启动 Vue 前端
  cd interview-web
  npm run dev

  验证: http://localhost:5173 → 页面正常渲染
  点击"生成面试题" → 填写表单 → 点击生成
```

### 3.2 启动辅助脚本

**`start-dev.bat`**（项目根目录）：

```bat
@echo off
start "MySQL" cmd /c "net start mysql"
timeout /t 2 /nobreak >nul

cd /d "%~dp0interview-server"
start "Backend" cmd /c "mvn spring-boot:run"

timeout /t 15 /nobreak >nul

cd /d "%~dp0interview-web"
start "Frontend" cmd /c "npm run dev"

echo 前后端启动中...
pause
```

---

## 4. 常见问题解决方案

### 4.1 扣子接口返回 401

```
报错：{"code":401, "msg":"Unauthorized"}
原因：API Key 无效、过期或格式错误
解决：
  ✅ 登录扣子平台 → API → 检查令牌是否过期
  ✅ 验证 api-key 前缀是否为 pat_
  ✅ 检查 application.yml 中 coze.api-key 配置是否正确
  ✅ 确认环境变量是否被正确读取（打印日志检查）
```

### 4.2 扣子接口返回 429 (Rate Limit)

```
报错：{"code":429, "msg":"Too Many Requests"}
原因：请求频率超过扣子 API 限流
解决：
  ✅ 降低调用频率（生成按钮加了 5 秒防重，正常不会触发）
  ✅ 检查是否多个客户端同时调用同一个 token
  ✅ 扣子免费版限流约 10次/分钟，超出需升级配额
```

### 4.3 AI 返回内容 JSON 解析失败

```
现象：后端日志 "解析 AI 返回 JSON 失败" 或 "AI 返回内容不是标准格式"
原因：
  ① 扣子智能体的回复包含了 Markdown 标记（```json ```）
  ② 智能体回复了额外说明文字
  ③ 生成的 JSON 不完整或被截断

解决：
  ✅ 确认智能体提示词中的"输出约束"部分已正确粘贴
  ✅ 后端自带 cleanContent() 处理 ``` 包裹（已处理情况 ①）
  ✅ 可在 CozeApiUtil.callCozeChat() 中打印原始响应用于排查：
     log.info("扣子原始响应: {}", responseBody);
  ✅ 如果反复失败，在扣子平台手动测试智能体，观察输出格式
```

### 4.4 跨域报错

```
现象：浏览器 Console 显示
  Access to XMLHttpRequest at 'http://localhost:8080/api/...' 
  from origin 'http://localhost:5173' has been blocked by CORS policy

原因：
  ① 后端未正确配置 CORS（开发环境很少出现，因为 Vite proxy 转发）
  ② 请求携带了跨域不允许的 Headers
  ③ 预检请求（OPTIONS）被拦截

排查步骤：
  1️⃣ 检查前端请求是否经过 Vite proxy
     → 查看 Network 面板，请求地址应该为 /api/question/generate
     → 不应直接请求 http://localhost:8080
  2️⃣ 如果使用 proxy，CORS 由 Vite 处理，无需后端配置
  3️⃣ 如果直连后端，确认后端 CorsConfig 已正确加载
```

### 4.5 接口超时

```
现象：前端 Error: timeout of 15000ms exceeded
     后端 Read timed out

原因：
  ① 扣子 API 处理慢（题目多、智能体复杂）
  ② 后端到扣子的网络延迟
  ③ 数据库连接池不够

解决：
  ✅ 前端超时：调整 src/api/request.js 中的 timeout
     timeout: 60000  // 改为 60 秒
  ✅ 后端超时：调整 application.yml 中的 coze.timeout
     coze.timeout: 120000  // 改为 120 秒
  ✅ 检查网络：ping api.coze.cn 确认延迟
  ✅ 减少单次生成的题目数量（questionNum ≤ 5 时响应更快）
```

### 4.6 数据库连接失败

```
现象：Cannot create PoolConnection,  Communications link failure

原因：
  ① MySQL 服务未启动
  ② 用户名/密码错误
  ③ application.yml 中 datasource.url 的 host 或端口不对

排查：
  ✅ net start mysql (Windows) 确认服务运行
  ✅ mysql -u root -p 验证凭据
  ✅ 检查 application.yml 中 spring.datasource 配置
```

---

## 5. 简单测试用例

### 5.1 后端启动测试

```bash
# 健康检查
curl -X GET "http://localhost:8080/api/question/page?userId=1&pageNum=1&pageSize=5"
# 预期：{"code":200,"message":"操作成功","data":{"total":0,"list":[],...}}
```

### 5.2 AI 生成接口测试（不启动前端也可验证）

```bash
curl -X POST "http://localhost:8080/api/question/generate?userId=1" \
  -H "Content-Type: application/json" \
  -d '{
    "positionName":"Java后端开发工程师",
    "workYear":"3-5年",
    "level":"中级",
    "questionType":"简答题",
    "questionNum":2
  }'
# 预期：返回 200 + 试题列表（如 AI 调用失败则返回 5001 错误码）
```

### 5.3 收藏接口测试

```bash
# 收藏
curl -X POST "http://localhost:8080/api/favorite/toggle?userId=1&questionId=1"
# 预期：{"code":200,"message":"收藏成功","data":true}

# 再次调用（取消收藏）
curl -X POST "http://localhost:8080/api/favorite/toggle?userId=1&questionId=1"
# 预期：{"code":200,"message":"已取消收藏","data":false}
```

### 5.4 完整端到端测试用例

| 步骤 | 操作 | 预期 |
|---|---|---|
| 1 | 打开 `http://localhost:5173` | 页面加载，自动跳转 `/login` |
| 2 | 点击侧栏「生成面试题」 | 表单页面正常渲染 |
| 3 | 填写岗位"Java后端"、年限"3-5年"、难度"中级"、题型"简答题"、数量3 | 表单无报错 |
| 4 | 点击「生成面试题」 | 按钮变 loading，骨架屏显示 |
| 5 | 等待 AI 返回 | 卡片展示 3 道试题，「已自动保存到历史记录」标签可见 |
| 6 | 点击某道题的星标 | 星标变黄，提示「已收藏」 |
| 7 | 点击侧栏「历史试题」 | 列表显示刚生成的试题 |
| 8 | 点击列表第一行 | 弹窗显示试题详情 |
| 9 | 点击侧栏「我的收藏」 | 列表显示刚才收藏的试题 |
| 10 | 点击某行「取消收藏」 | 确认后该行消失 |

---

## 6. 可选拓展功能方案

### 6.1 试题 PDF 导出

**方案一：前端导出（推荐，简单）**
```bash
npm install html2canvas jspdf
```

```javascript
// src/utils/exportPdf.js
import html2canvas from 'html2canvas'
import jsPDF from 'jspdf'

export async function exportQuestionsToPdf(questions, filename = '面试题.pdf') {
  const doc = new jsPDF('p', 'mm', 'a4')
  let y = 10

  questions.forEach((q, i) => {
    if (y > 260) { doc.addPage(); y = 10 }
    doc.setFontSize(14)
    doc.text(`第 ${i + 1} 题：${q.title}`, 10, y)
    y += 8
    doc.setFontSize(11)
    const lines = doc.splitTextToSize(q.content || '', 180)
    lines.forEach((line) => { doc.text(line, 10, y); y += 6 })
    y += 4
  })

  doc.save(filename)
}
```

**方案二：后端导出**
- 引入 Apache POI 或 iText，提供 `GET /api/question/{id}/export` 接口

### 6.2 用户登录 / 注册

```yaml
# 技术选型建议
认证方式: JWT (已有 jwt 依赖)
密码加密: BCrypt (Spring Security 自带)
注册流程:
  1. POST /api/auth/register → 用户名/密码 → 密码 BCrypt 加密 → 入库
  2. POST /api/auth/login → 验证密码 → 签发 JWT Token
  3. 前端存储 Token → 后续请求通过 Authorization 头传递
```

需要新增的模块：

| 文件 | 说明 |
|---|---|
| `controller/AuthController.java` | 登录/注册接口 |
| `service/AuthService.java` | 认证业务 |
| `util/JwtUtil.java` | 已有，需完善 |
| `interceptor/JwtInterceptor.java` | 校验 Token 拦截器 |
| `src/views/login/LoginView.vue` | 已有占位 |
| `src/views/register/RegisterView.vue` | 需新建 |

### 6.3 其他可拓展方向

| 功能 | 简述 |
|---|---|
| **试题批量导出 TXT** | `src/utils/export.js` 已规划，`navigator.clipboard.writeText` 已实现 |
| **试题标签分类统计** | 添加 `GET /api/question/tag-stats` 统计各标签数量 |
| **生成历史去重** | 按 `cozeConversationId` 分组，将单次生成的 N 道题视为"一套" |
| **试题难度分布** | 前端图表组件 + 后端 `SELECT difficulty, COUNT(*) FROM question GROUP BY difficulty` |
| **Redis 防重** | 将 `IdempotentUtil` 的内存 `ConcurrentHashMap` 替换为 Redis |
| **管理后台** | 添加管理员角色，查看所有用户的试题和统计数据 |

---

## 附录：建表 SQL

```sql
-- 在 MySQL 中执行
CREATE DATABASE IF NOT EXISTS interview_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE interview_db;

-- 用户表
CREATE TABLE `user` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `username`      VARCHAR(50)  NOT NULL,
    `password`      VARCHAR(255) NOT NULL,
    `nickname`      VARCHAR(50)  DEFAULT NULL,
    `avatar`        VARCHAR(255) DEFAULT NULL,
    `email`         VARCHAR(100) DEFAULT NULL,
    `status`        TINYINT      DEFAULT 1,
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`    TINYINT      DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- 面试试题表
CREATE TABLE `question` (
    `id`                BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`           BIGINT       NOT NULL,
    `job_title`         VARCHAR(100) NOT NULL,
    `years_of_exp`      VARCHAR(20)  NOT NULL,
    `difficulty`        VARCHAR(10)  NOT NULL,
    `question_type`     VARCHAR(20)  NOT NULL,
    `title`             VARCHAR(500) NOT NULL,
    `content`           TEXT         NOT NULL,
    `answer`            TEXT         DEFAULT NULL,
    `tags`              VARCHAR(255) DEFAULT NULL,
    `coze_conversation_id` VARCHAR(100) DEFAULT NULL,
    `generate_params`   VARCHAR(1000) DEFAULT NULL,
    `status`            TINYINT      DEFAULT 1,
    `create_time`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`        TINYINT      DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_job_title` (`job_title`),
    KEY `idx_difficulty` (`difficulty`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='面试试题表';

-- 收藏表
CREATE TABLE `favorite` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`       BIGINT       NOT NULL,
    `question_id`   BIGINT       NOT NULL,
    `remark`        VARCHAR(200) DEFAULT NULL,
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `is_deleted`    TINYINT      DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_question` (`user_id`, `question_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_question_id` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='试题收藏表';
```
