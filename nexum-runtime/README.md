# Nexum Craft Runtime POC

独立 Bun 服务承载 Nexum Runtime 和 Chat Protocol。SQLite 只保存 Nexum session、message、event 等中间产物；交付轮次、审核、执行证据仍由 Spring/PostgreSQL 保存。

## 启动

```bash
cd nexum-runtime
npm install

export NEXUM_MODEL_ID=poc-model
export NEXUM_MODEL_BASE_URL=https://api.example.com/v1
export NEXUM_MODEL_NAME=your-model
export NEXUM_MODEL_API_KEY=your-key
export NEXUM_AUTH_TOKEN=local-poc-token
export NEXUM_SQLITE_PATH="$PWD/.nexum/nexum.sqlite"
bun run start
```

Runtime 工厂会先用 `createOpenAICompatibleModelPort` 绑定模型，再调用 `createLocalRuntime({ model, persistence })`；模型配置缺失时服务不会启动。服务监听默认 `127.0.0.1:4317`，协议默认前缀为 `/api/nexum`。浏览器不应直接访问这个端口；由 Spring delivery bridge 代为转发并注入 `NEXUM_AUTH_TOKEN`。

运行时要求 Bun `>=1.4.4`。启动会校验模型变量、Runtime token、端口范围和 SQLite 父目录读写权限，配置错误会在监听端口前快速失败。

当前安装包要求 Bun `>=1.4.4`。本地如仍是旧 Bun，应先升级再启动服务。

## 校验

```bash
npm run typecheck
npm test
```

SQLite 文件及其 `-wal`/`-shm` 文件属于会话中间产物，可在本机 POC 目录保留；不要提交到 Git。
