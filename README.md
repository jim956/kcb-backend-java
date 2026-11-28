# kcb-services

按业务域拆分的微服务工程。服务之间通过 Nacos 注册发现，使用 Spring Cloud OpenFeign 做同步调用；异步通知、投影事件走 RabbitMQ。

## 服务划分

| 模块 | 应用名 | 端口 | 业务职责 | 主要存储 |
| --- | --- | --- | --- | --- |
| `auth-service` | `kcb-auth` | 8081 | 账号、登录、刷新/注销、JWT 会话、登录审计、管理员鉴权 | MySQL `account` / `login_session` / `login_audit`、Redis |
| `file-service` | `kcb-file` | 8082 | 文件上传/下载、用途限额、文件策略审计 | MySQL `private_file` / `upload_policy` / `policy_audit`、本地磁盘 |
| `timetable-service` | `kcb-timetable` | 8083 | 学期/节次/课程/排课规则/调课、好友/群组/共享授权/空档、课表导入任务、demo 接口 | MySQL `term` / `course*` / `schedule_exception` / `timetable_import` / social 表 |
| `chat-service` | `kcb-chat` | 8084 | 会话消息、已读回执、通知、WebSocket 推送、聊天归档、消息全文检索 | MongoDB、Elasticsearch、RabbitMQ |
| `knowledge-service` | `kcb-knowledge` | 8085 | 知识库文档解析/切片/向量检索、RAG、Neo4j/ES 投影 | MySQL `knowledge_*` / `projection_checkpoint`、Neo4j、Elasticsearch |
| `assistant-service` | `kcb-assistant` | 8086 | AI 会话/分支/运行/SSE、AI 工具编排 | MySQL `ai_*` |
| `gateway` | `kcb-gateway` | 8088 | 统一入口、按路径路由、WebSocket 路由 | — |
| `common` | — | — | 共享 DTO、OpenFeign 契约、内部调用鉴权 | — |

前端统一访问 `http://<gateway>:8088`，不再直连各服务端口。

## 包结构约定

每个业务服务统一采用：

```
cn.kcb.<service>
├── controller   HTTP/WebSocket 入口
├── mapper       持久层（MyBatis-Plus / MongoDB 访问器）
├── service      业务接口
│   └── impl     业务实现
├── entity       数据库实体 / Mongo 文档模型
├── dto          请求响应对象
├── feign        （可选）本服务专用 Feign 扩展
└── config       配置、队列、定时任务、客户端 Bean
```

跨服务 DTO 和 Feign 接口集中在 `common`：

- `cn.kcb.common.api`：`AuthUser`、`Term`、`Week`、`AvailabilityMatch`、`SearchHit`、`KnowledgeCitation` 等。
- `cn.kcb.common.feign`：`AuthClient`、`FileClient`、`TimetableClient`、`SocialClient`、`ChatClient`、`KnowledgeClient`。
- `cn.kcb.common.web`：内部调用键校验 `InternalKeyFilter`、Feign 异常转换 `FeignExceptionHandler`。

## 服务间调用关系

```
gateway
  ├─ auth-service
  ├─ file-service  ──Feign──> auth-service
  ├─ timetable-service ──Feign──> auth-service, file-service
  ├─ chat-service ──Feign──> auth-service, timetable-service(social), file-service
  ├─ knowledge-service ──Feign──> auth-service, file-service, timetable-service(term projection)
  └─ assistant-service ──Feign──> auth-service, file-service, timetable-service, chat-service, knowledge-service
```

异步链路：

- `timetable-service` → RabbitMQ `kcb.social` → `chat-service` 生成通知并推送 WebSocket。
- `timetable-service` → RabbitMQ `kcb.knowledge.events` → `knowledge-service` 写入 `knowledge_event`。
- `knowledge-service` → RabbitMQ `kcb.sources` → 外部投影消费者（与拆分前一致）。
- 聊天消息通知通过 `kcb.notice` 队列投递到 WebSocket。

### 内部接口鉴权

- `/internal/auth/**`、`/internal/timetable/**`、`/internal/social/**`、`/internal/chat/**`、`/internal/knowledge/**` 由 `X-Internal-Key` 保护。
- `X-Internal-Key` 由 Feign 拦截器统一下发，值取自 `KCB_INTERNAL_KEY`（默认 `kcb-internal-dev-key`，生产必须覆盖）。
- `/internal/ai/**` 使用 `X-Agent-Key`；`/internal/projections` 使用 `X-Projection-Key`。

## 数据库

默认所有服务连接同一个 MySQL schema `kcb`，但**每张表只由一个服务写入**，Flyway 历史表按服务隔离：

- `auth_schema_history`
- `file_schema_history`
- `timetable_service_schema_history`
- `knowledge_schema_history`
- `assistant_schema_history`

迁移脚本中已移除跨服务外键；服务之间只通过 Feign 或消息交互，不直接读写对方的表。

## 构建与运行

```bash
mvn clean package -DskipTests

# 各服务独立启动
java -jar auth-service/target/auth-service-0.1.0-SNAPSHOT.jar
java -jar file-service/target/file-service-0.1.0-SNAPSHOT.jar
java -jar timetable-service/target/timetable-service-0.1.0-SNAPSHOT.jar
java -jar chat-service/target/chat-service-0.1.0-SNAPSHOT.jar
java -jar knowledge-service/target/knowledge-service-0.1.0-SNAPSHOT.jar
java -jar assistant-service/target/assistant-service-0.1.0-SNAPSHOT.jar
java -jar gateway/target/gateway-0.1.0-SNAPSHOT.jar
```

`timetable-service` 的图片课表（OCR）依赖系统命令 `tesseract`，容器构建时由根目录 `Dockerfile` 安装。
