# XuanOps OnCall 工程优化记录

## 1. 生产化整改

### 1.1 真实模型强校验

- 默认启动 Profile 改为 `prod`。
- `DASHSCOPE_API_KEY` 缺失时拒绝启动，不再降级为本地检索。
- `RAG_ENABLED=true` 时强制要求 `MILVUS_ENABLED=true`。
- DashScope Key 仅从环境变量读取，删除日志中的 Key 前缀输出。

### 1.2 删除非真实能力

- 删除本地检索服务、离线诊断 API 和 demo 启动脚本。
- 删除尚未实现真实 CLS 调用的 `QueryLogsTools`。
- Prometheus 删除全部 Mock 分支，仅在配置真实地址时注册。
- 前端删除“本地检索/在线流式”切换，所有聊天统一调用真实 DashScope SSE 接口。

### 1.3 修复工具重复注册

原实现同时向 `ReactAgent` 传入 `methodTools` 和由相同对象生成的
`ToolCallbackProvider`，导致真实请求报错：

```text
Multiple tools with the same name found in ToolCallingChatOptions
```

新实现统一合并项目工具与 MCP 工具，并按工具名去重后只通过 `.tools(...)` 注册。
新增 Spring 上下文回归测试，验证工具名称无重复。

### 1.4 RAG 与上传安全

- RAG 查询不再回退到本地文件，Milvus 不可用时明确失败。
- 上传文件名使用安全基名并校验目标目录，阻止路径穿越。
- 文件覆盖使用 `REPLACE_EXISTING`，向量索引失败时返回 `502`，不再伪报成功。
- 默认单文件上限 5 MB、请求上限 6 MB。

### 1.5 容器与运行治理

- Docker 多阶段构建，运行阶段使用非 root UID。
- 为非 root 用户预创建可写上传目录，并使用独立 `uploads-data` 卷持久化知识库源文件。
- 设置容器内存比例与 OOM 立即退出策略。
- 增加优雅停机和真实 Milvus 就绪检查。
- Compose 中仅应用端口绑定宿主机回环地址；Milvus、MinIO、etcd 不暴露公网端口。
- 移除 Attu 管理界面和默认 MinIO 凭据；Milvus 与 MinIO 复用同一组部署凭据，避免默认账号不一致导致启动失败。

### 1.6 资源边界

- Agent 执行器：核心线程 4、最大线程 12、队列 100。
- 会话：最多 1000 个、保留最近 6 对消息、空闲 30 分钟过期。
- 文档分片：新增句子边界和硬上限兜底。

## 2. 可复现结果

执行：

```bash
mvn -B -s .mvn/settings.xml verify
```

当前结果：

```text
Tests run: 14, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

固定输入为 2400 个无换行连续字符时：

```text
BENCHMARK chunk_limit legacy_max=2400 optimized_max=800 reduction=66.67%
```

该指标表示最大单分片长度从 2400 限制到 800，降低 66.67%，不是文本压缩率。

### 2.1 真实生产栈验收（2026-08-03）

验收环境为 Windows 11、WSL 2.7.11、Docker Desktop 4.84.0、Docker Engine
29.6.2。以下数据均来自本机真实 DashScope、Milvus、MinIO 与 etcd 容器，未使用
Mock 或离线模型；属于单次验收数据，不包装为压测结果。

| 验收项 | 实测结果 |
|---|---:|
| Spring Boot 冷启动日志耗时 | 4.659 s |
| `GET /health/ready` | HTTP 200，Milvus `connected` |
| `qwen3-max` SSE 对话端到端 | 4.445 s |
| 343 B 文档 Embedding + Milvus 入库 | 4.808 s，HTTP 200 |
| RAG 检索 + Agent 回答端到端 | 7.503 s |
| 自动化测试 | 14/14 通过 |

RAG 验收使用唯一验证代码 `XUANOPS-RAG-20260803`。上传后，Agent 能从
`rag-validation.txt` 精确召回恢复命令
`aurora-gateway recover --region cn-test-1 --safe-mode`，同时返回源文件名与验证代码。
这证明真实链路已覆盖“文件上传 → DashScope Embedding → Milvus 写入 → 查询向量化 →
混合重排 → Agent 引用回答”。

## 3. 可用于简历的表述

> 将 Spring AI 运维 Agent 改造为真实 DashScope 模型强校验的生产服务，统一合并并
> 去重本地/MCP 工具回调，修复真实请求中的工具重名异常；删除 Mock 日志和本地模型
> 降级，新增 14 项自动化测试与生产配置校验。

> 完成 Milvus RAG 与文件上传链路安全加固，阻止路径穿越并将向量索引失败从“伪成功”
> 改为明确的 502；通过语义边界和硬上限兜底，将极端输入最大分片从 2400 限制为
> 800（降低 66.67%）。

> 构建非 root 多阶段容器、真实依赖就绪检查、优雅停机、有界线程池和 TTL 会话治理；
> Compose 默认隔离 Milvus/MinIO/etcd，仅通过本机回环端口交由 HTTPS 网关接入；
> 真实环境完成 DashScope SSE 与 Milvus RAG 验收，单次文档向量化入库耗时 4.81 秒，
> 检索到回答端到端耗时 7.50 秒。

## 4. 尚未纳入验收的外部集成

- Prometheus 与 MCP 只有在用户提供真实服务地址后才进行集成验收。
- 公网 HTTPS 网关、域名、身份认证与限流需要在选定云主机和域名后验收。
- `uploads-data`、`milvus-data`、`minio-data` 与 `etcd-data` 已配置持久化卷，但仍需按目标
  云环境制定备份、恢复演练和保留周期。

以上未验收内容不计入量化成果。
