# XuanOps OnCall

XuanOps OnCall 是面向生产环境的智能运维服务。所有对话均调用真实的阿里云
DashScope 模型；RAG 使用 DashScope Embedding 与 Milvus，不提供本地假模型或
Mock 数据降级。

## 技术架构

- Java 17、Spring Boot 3.2、Spring AI Alibaba
- DashScope `qwen3-max` 流式对话与工具调用
- DashScope `text-embedding-v4` 向量化
- Milvus 向量检索与可解释混合重排
- 可选接入真实 Prometheus 和 MCP 服务
- 有界 Agent 线程池、会话容量上限与空闲 TTL
- Docker 多阶段构建、非 root 运行、健康检查和优雅停机

## 必需配置

复制 `.env.example` 为 `.env`，然后只在本机或部署平台的 Secret Manager 中填写：

```text
DASHSCOPE_API_KEY=
MINIO_ROOT_USER=
MINIO_ROOT_PASSWORD=
```

不要把 `.env` 或任何真实密钥提交到 Git。

生产配置默认启用。缺少真实 `DASHSCOPE_API_KEY`，或启用 RAG 但未启用 Milvus 时，
应用会直接拒绝启动。

## Docker 部署

前提：Docker Engine 24+ 与 Docker Compose v2。

```bash
docker compose up -d --build
docker compose ps
curl http://localhost:9900/health/ready
```

应用只绑定到宿主机 `127.0.0.1:9900`。公网部署时应使用 Nginx、Caddy 或云负载均衡
提供 HTTPS、访问认证、限流和域名，不要直接暴露 Java 端口、Milvus、MinIO 或 etcd。

停止服务：

```bash
docker compose down
```

数据保存在 Docker named volumes 中；生产环境需对 `uploads-data`、`milvus-data`、
`minio-data` 和 `etcd-data` 制定备份策略。

## 本地构建

```bash
mvn -B -s .mvn/settings.xml verify
```

直接运行 JAR 时，需要自行提供真实模型和 Milvus 配置：

```powershell
$env:SPRING_PROFILES_ACTIVE="prod"
$env:DASHSCOPE_API_KEY="在本机填写"
$env:RAG_ENABLED="true"
$env:MILVUS_ENABLED="true"
$env:MILVUS_HOST="localhost"
java -jar target\xuanops-oncall-1.0.0.jar
```

## 主要接口

| 方法 | 路径 | 用途 |
|---|---|---|
| `GET` | `/health/live` | 进程存活检查 |
| `GET` | `/health/ready` | Milvus 真实连接就绪检查 |
| `POST` | `/api/chat` | DashScope 完整对话 |
| `POST` | `/api/chat_stream` | DashScope SSE 流式对话 |
| `POST` | `/api/ai_ops` | 多 Agent 运维分析 |
| `POST` | `/api/upload` | 上传文档并调用真实 Embedding 写入 Milvus |

Prometheus 与 MCP 默认关闭。只有配置真实服务地址后才启用：

```text
PROMETHEUS_ENABLED=true
PROMETHEUS_BASE_URL=https://prometheus.example.com

MCP_ENABLED=true
MCP_SERVER_URL=https://mcp.example.com
MCP_SSE_ENDPOINT=/sse
```

项目不包含虚构的 CLS 查询实现；日志能力应通过已认证的真实 MCP 服务接入。

## 验证

CI 执行 Maven Verify、JUnit 5 和 JaCoCo。生产验收还必须包含：

1. 使用真实 DashScope Key 完成流式对话。
2. 上传文档并确认真实 Embedding 写入 Milvus。
3. 验证容器健康检查、重启恢复和数据持久化。
4. 在 HTTPS 入口验证认证、限流和请求大小限制。

详细变更与量化结果见 [`docs/OPTIMIZATION_REPORT.md`](docs/OPTIMIZATION_REPORT.md)。
