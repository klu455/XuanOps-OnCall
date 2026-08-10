# Changelog

## 1.0.0 - 2026-07-31

### Production

- 所有聊天统一调用真实 DashScope 模型，缺少 API Key 时拒绝启动
- RAG 强制使用 DashScope Embedding 与 Milvus，不提供本地检索降级
- Prometheus 仅在配置真实服务时启用，删除 Mock 与未实现的 CLS 工具
- 统一合并并去重 Agent 工具，修复工具重名异常
- 增加生产配置校验、Milvus 就绪检查和容器健康检查
- Compose 隔离 Milvus、MinIO 与 etcd，删除默认凭据和管理界面

### Security

- 修复上传文件路径穿越风险
- 限制上传请求大小
- 向量索引失败时返回明确错误，不再报告虚假成功
- 删除日志中的 API Key 前缀

### Reliability

- 有界 Agent 线程池
- 会话容量上限与空闲 TTL
- 优雅停机和非 root 容器
- 14 项自动化测试
