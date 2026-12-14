# Design

## Context

`ApiClient` 已在 `finally` 中结束全局 loading，重命名页面也在请求结束后复位局部提交状态。但 `HttpApiTransport` 直接等待原生 `fetch`，没有默认 deadline，也没有把浏览器网络异常转换为稳定的 `ApiError`。服务不可达或连接长期 pending 时，页面只能持续等待或展示底层英文异常。

## Decisions

### 在 HTTP transport 设置默认 deadline

在 `HttpApiTransport` 内为每个真实请求创建内部 `AbortController`，使用固定的 10 秒 deadline；请求完成、失败或取消时清理 timer。调用方传入的 `AbortSignal` 继续生效，用户主动取消不误报为超时。SSE 不经过该 transport，因此不会受到影响。

### 统一错误语义

内部 deadline 触发时返回 `ApiError`，错误码为 `REQUEST_TIMEOUT`，提示用户稍后重试；原生 fetch 的网络连接失败转换为 `NETWORK_ERROR`，提示检查服务是否运行。服务端返回的 HTTP/API 错误保持现有解析逻辑不变。

### 保持页面恢复路径

不在重命名页面增加第二套 timer，也不做乐观改名。现有 store、页面和弹窗继续等待 transport 的终态：成功后同步并关闭，超时或网络失败后由 `catch/finally` 停止 loading、保留输入并允许再次提交。

## Verification

- RED：先为超时中止和网络失败映射增加传输层测试，确认现有实现无法满足。
- GREEN：实现最小 transport deadline、signal 清理和错误映射。
- Broader：运行 API 单元测试、工作区/会话相关单元测试、前端 typecheck 和 build。
- 通过真实浏览器在服务不可达时验证重命名弹窗回到可操作状态且显示中文错误。

## Risks

- 统一 deadline 可能暴露已有慢请求；10 秒足以覆盖普通平台 API，且会明确释放卡死请求。
- 调用方自定义取消不能被误报为超时；通过单独记录内部 deadline 触发状态区分两者。
