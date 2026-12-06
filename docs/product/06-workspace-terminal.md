# 06 工作区终端（Terminal）设计

> 右栏终端模拟器：xterm.js 提供真实终端交互，服务端白名单解释器 + 虚拟根路径沙箱。
> 定位：**用户浏览工作区文件、上传资源的可交互入口**——不是自由 shell，不是 Agent 执行观察器。

## 1. 架构选型（方案 A）

- **前端**：`@xterm/xterm` + `addon-fit`。xterm.js 只负责终端体验（光标、滚屏、历史、ANSI 渲染），本地行编辑（回显、退格、↑↓ 历史、Ctrl+C 放弃当前行、Ctrl+L 清屏）。
- **后端**：每个命令一次 `POST /workspaces/:id/terminal/exec`，服务端白名单解析、工作区内执行、返回 ANSI 文本。
- **不引入服务端 PTY**：没有 bash 透传，安全模型与「客户端不能提交任意命令」一致。
- 升级路径：未来若要放开更多命令或真 shell（容器沙箱内），前端不动，只换 exec 的服务端实现。

## 2. 路径沙箱：虚拟根模型（核心）

**终端里的 `/` 就是工作区目录**，用户永远看不到、也到不了物理根目录 A。

```
用户视角（虚拟路径）            物理映射
/                            →  A/{projectId}/{workspaceId}/
/references                  →  A/{pid}/{wid}/references/
/git/src/main                →  A/{pid}/{wid}/git/src/main
```

规则：

1. **虚拟根**：提示符显示 `id01:~$`（`~` = 虚拟根）；`pwd` 输出虚拟路径，绝不泄漏物理路径。
2. **解析算法**：`resolve(虚拟根, cwd, 参数路径)` 得到虚拟目标 → 映射物理路径 → `realpath` 后再次校验前缀（防符号链接逃逸）→ 双重校验任一失败即拒绝。
3. **越权语义**：`cd ../../..` 解析后逃出虚拟根 → 返回 `403 PATH_ESCAPE`，cwd 停留在原地；在根目录 `cd ..` 视为无操作。
4. **cwd 状态无状态化**：服务端不保存终端会话状态；客户端持有 `cwd`，每次 exec 携带，服务端每请求重新校验——天然免会话劫持、免清理。
5. **多工作区隔离**：终端组件按 `workspaceId` keyed，切换工作区即销毁重建；服务端每请求鉴权 workspace 访问权。
6. **只读边界**：白名单内仅 `upload` 一个写通道；写目标同样过虚拟根校验，且限制在 `references/` 或用户当前目录（可配置）。

![终端命令执行时序与路径沙箱](assets/terminal-exec-sequence.png)

## 3. 命令协议

```
POST /api/v1/workspaces/{id}/terminal/exec
请求: { command: "ls -la references/", cwd: "/" }
响应: {
  output: "ANSI 转义文本",         // xterm.js 直接渲染
  cwd: "/",                       // 执行后的新 cwd（cd 会改变）
  exitCode: 0,
  truncated: false                // 输出超过 64KB 时截断并置 true
}
错误: 403 PATH_ESCAPE / 400 UNKNOWN_COMMAND / 413 OUTPUT_TOO_LARGE / 429 RATE_LIMITED
```

- MVP **单命令 + 参数**，不支持管道、重定向、`&&`（解析器只按 shell 词法切词）；管道后置。
- 每命令超时 10s；同终端串行执行（前端 busy 锁 + 服务端 per-workspace 互斥）。
- 每条命令写 `step_event`：`terminal.exec {command, cwd, durationMs, exitCode}`（观测与审计，见 05 文档）。

## 4. 命令白名单（MVP）

| 命令 | 语义 | 备注 |
|---|---|---|
| `ls [-l] [path]` | 列目录 | `-l` 带大小/时间；目录名 ANSI 蓝色 |
| `cd <path>` | 跳转 | 虚拟根内；`cd` 无参回根 |
| `pwd` | 当前虚拟路径 | |
| `cat <file>` | 输出文件 | 二进制拒绝；>64KB 截断 |
| `head/tail [-n N] <file>` | 头部/尾部 | N ≤ 500 |
| `tree [path] [-L n]` | 目录树 | 深度默认 3，防巨型目录 |
| `find <path> -name <pattern>` | 按名查找 | 仅 -name；结果 ≤200 条 |
| `du [-sh] [path]` | 占用统计 | |
| `upload [目标目录]` | 触发上传 | 打开文件选择器（见 §5） |
| `download <file>` | 浏览器下载 | 走鉴权下载链接，不落终端文本 |
| `clear` / `help` | 清屏 / 帮助 | help 列出白名单与示例 |

白名单做成**服务端配置**（平台设置可增删命令），新增命令只需注册解释器函数。

## 5. 上传与下载

- 三个入口：面板顶部「⬆ 上传文件」按钮、`upload` 命令、**拖拽文件到终端区域**。
- 通道：复用 `POST /workspaces/:id/materials`（multipart），目标目录参数化；文件名 sanitize + UUID 落盘 + 原子移入（同 03 文档场景 51/52）。
- 终端回显：`✓ 已上传 → references/竞品分析.pdf (2.4 MB)`；失败回显原因（类型/大小/配额）。
- 下载：`download <file>` 返回一次性鉴权 URL，浏览器直接下载，二进制不经过终端文本流。

## 6. 前端组件设计

```
WorkspaceTerminal.vue（右栏面板）
├── 头部：标题「工作区终端 · {seq}」 + [⬆ 上传] + [收起 »]
├── xterm.js 实例（@xterm/addon-fit 自适应）
│     ├── 本地行编辑：回显/退格/历史(↑↓, 内存 100 条)/Ctrl+C/Ctrl+L
│     ├── prompt 渲染：{workspaceSeq}:~{虚拟cwd}$ 
│     ├── busy 态：命令执行中锁定输入，Ctrl+C 发送取消
│     └── 主题：固定深色面板（不随平台明暗切换，终端识别度）
├── 拖拽层：dragover 高亮 → 释放触发上传 → 终端回显进度与结果
└── 底部提示条：「拖拽上传 · 命令仅在当前工作区内执行」
```

- Tab 补全：后置（先静态补全命令名，后续加服务端路径补全接口）。
- 折叠/展开、宽度 440px、与左资源栏独立记忆（`nexum.session.rightPanel`）。

## 7. 异常场景

| 场景 | 处理 |
|---|---|
| 命令超时 | 服务端 10s kill，返回 timeout 错误与已产生输出 |
| 输出超大 | 64KB 截断 + `truncated` 标记，终端提示「已截断」 |
| 越权路径 | `PATH_ESCAPE`，cwd 不变，提示留在沙箱内 |
| 工作区被删除/权限回收 | exec 403，终端打印会话失效并锁定输入 |
| 上传超限/类型拒绝 | 终端回显原因，不产生半成品（tmp+原子移入） |
| 并发执行 | 前端 busy 锁；服务端 per-workspace 互斥返回 409 |
| xterm 加载失败 | 降级为提示 + 「重试」，不影响中间聊天 |

## 8. MVP 与后置

**MVP**：xterm.js 集成、exec 协议、虚拟根沙箱（双重校验）、§4 全部白名单命令、上传三入口、审计事件、折叠右栏。
**后置**：Tab 补全、管道与 `&&`、`runs`（查 Agent 执行历史）、更多命令、`download` 批量打包、命令审批模式（危险命令需二次确认）。
**不做**：服务端 PTY / 任意 shell（除非未来容器沙箱化后重新评审）。
