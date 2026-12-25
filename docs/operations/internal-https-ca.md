# 内网 HTTPS 根证书与 PWA 安装说明

`10.100.30.251` 服务器使用项目自建的本地根 CA（`NexumCraft Local Root CA`）签发的 HTTPS 证书。自签服务器证书本身不会被浏览器信任，必须把这里的**根证书公钥**导入访问端电脑的系统信任库，浏览器才会显示安全锁并允许安装 PWA。

## 1. 证书文件与校验信息

- 根证书文件（可直接提交、分发）：[`certs/NexumCraft-RootCA.crt`](./certs/NexumCraft-RootCA.crt)
- 服务器上的副本：`/opt/nexum-craft/conf/tls/rootCA.crt`
- 使用者（Subject）：`CN=NexumCraft Local Root CA, O=Nexum Craft`
- 根 CA 有效期：2026-12-25 至 2036-12-22
- 当前服务器证书有效期：2026-12-25 至 2029-03-29
- 服务器证书 SAN：`IP:10.100.30.251`、`DNS:nexum-craft.local`、`DNS:localhost`、`IP:127.0.0.1`
- 根证书 SHA-256 指纹（导入后可核对）：

  ```text
  CD:E9:9F:E6:EA:48:FA:F1:D7:C3:EA:31:8E:A2:C7:81:09:40:D9:2F:74:0D:81:F4:DB:B2:C0:6A:99:F4:AA:FB
  ```

> **安全红线**：根 CA 私钥 `rootCA.key` 和服务器私钥 `server.key` 绝不提交 Git、绝不发给普通用户。根 CA 私钥仅保存在证书维护人的机器上，用于后续续签服务器证书。仓库中只存放 `.crt` 公钥证书。

## 2. 客户端导入步骤

### macOS

1. 拉取本仓库后双击 `docs/operations/certs/NexumCraft-RootCA.crt`，选择加入「登录」钥匙串；或手动执行：
   ```bash
   security add-trusted-cert -r trustRoot -k ~/Library/Keychains/login.keychain-db docs/operations/certs/NexumCraft-RootCA.crt
   ```
   （若系统授权弹窗被取消，证书会进钥匙串但未设为信任，继续按第 2 步手动设置即可。）
2. 打开「钥匙串访问」App，左侧选 **登录 → 证书**，双击 `NexumCraft Local Root CA`。
3. 展开 **信任**，将「使用此证书时」改为 **始终信任**，关闭窗口并输入开机密码确认。
4. 完全退出 Chrome（`Cmd + Q`）后重新打开。

### Windows

1. 双击 `NexumCraft-RootCA.crt` → 「安装证书」。
2. 选择「当前用户」（或「本地计算机」，需管理员权限）→ 「将所有的证书都放入下列存储」→「浏览」。
3. 选择 **受信任的根证书颁发机构** → 确定并完成导入。
4. 完全退出 Chrome 后重新打开。

## 3. 安装 PWA

1. 用 Chrome 访问 `https://10.100.30.251/sessions`，确认地址栏显示小锁图标、不再出现红色「不安全」。
2. 点击地址栏右侧的 **安装小图标**，或右上角 `⋮` → **投放、保存和分享** → **安装 CloudDesk…**。
3. 如需确认 Service Worker 状态：F12 → **Application → Service Workers**，或 Console 执行 `window.isSecureContext` 应返回 `true`。

## 4. 常见问题排查

- **地址栏仍提示证书错误**：确认系统时间准确、导入的是 `.crt` 且设为「始终信任 / 受信任的根证书颁发机构」，并已用 `Cmd + Q`（或任务管理器确认无残留进程）彻底重启 Chrome。
- **地址栏正常但仍无安装入口**：DevTools → **Application → Storage** → 点击 **Clear site data**（会退出当前网页登录）后刷新，清掉旧自签证书时期残留的 Service Worker。
- **找不到安装按钮**：确认当前未以 PWA 窗口模式运行（若已安装过，`⋮` 菜单中不会再显示安装项）。

## 5. 维护与续签（仅限证书维护人）

- 服务器证书文件位置：
  - 证书：`/opt/nexum-craft/conf/tls/server.crt`
  - 私钥：`/opt/nexum-craft/conf/tls/server.key`（权限 `0600`）
  - Nginx 配置：`/opt/nexum-craft/conf/nginx.conf`（引用上述路径）
  - systemd 服务：`nexum-craft-nginx.service`
- 根 CA 私钥位置（维护人本机，不入库）：`~/.nexum-craft-pki/rootCA.key`（同目录 `rootCA.crt` 为对应公钥）。
- 续签服务器证书时保持 `subjectAltName` 包含 `IP:10.100.30.251,DNS:nexum-craft.local,DNS:localhost,IP:127.0.0.1`，并包含 `extendedKeyUsage=serverAuth`、`authorityKeyIdentifier=keyid,issuer`，有效期建议不超过 825 天。只要根 CA 不变，客户端无需重新导入根证书。
- 替换服务器证书后执行：
  ```bash
  nginx -t -c /opt/nexum-craft/conf/nginx.conf && systemctl reload nexum-craft-nginx.service
  ```
