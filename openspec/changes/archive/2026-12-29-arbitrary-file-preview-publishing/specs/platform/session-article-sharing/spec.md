# Spec Delta

## MODIFIED Requirements

### Requirement: Publishing reads only a safe workspace-relative Markdown file
发布 SHALL 只接受当前会话工作区内的规范化相对路径和有界文件大小；系统 SHALL 拒绝绝对路径、路径穿越、越过工作区根的链接路径、不可读文件和超限内容。文件类型不再限制为 Markdown，所有文件都必须保留下载能力。

#### Scenario: Valid workspace file is snapshotted
- **WHEN** 发布工具提交 `references/design/article.md`、`notes/readme.txt`、`reports/budget.xlsx` 或 `docs/manual.pdf`，且文件位于当前工作区内并满足大小限制
- **THEN** 系统保存发布时的不可变内容快照、路径、文件名、类型、大小和预览模式，并返回共享地址

#### Scenario: Path traversal is rejected
- **WHEN** 发布工具提交包含 `../`、绝对前缀或规范化后位于工作区外的路径
- **THEN** 系统返回稳定的路径校验错误，不读取文件、不创建记录

#### Scenario: Unsupported or oversized file is rejected
- **WHEN** 发布工具提交不可读文件、越过工作区边界的软链接或超过服务端上限的文件
- **THEN** 系统返回稳定的内容校验错误，不创建部分共享记录

### Requirement: Public preview links are anonymous, revocable, and time-bounded
公开地址 SHALL 使用不可猜测的 bearer token 读取已发布快照，无需登录；共享记录被撤销或过期后 SHALL 立即停止公开读取。公开读取 SHALL 只返回安全的文件元数据和预览所需内容，下载接口 SHALL 返回正确的媒体类型和附件文件名，不得返回工作区物理路径、token 摘要或内部异常。

#### Scenario: Anonymous visitor opens an active link
- **WHEN** 未登录访问者使用有效且未过期的公开地址
- **THEN** 系统返回文件标题、文件名、媒体类型、大小、预览模式、过期时间和文本预览内容或下载地址

#### Scenario: Anonymous visitor downloads an active file
- **WHEN** 未登录访问者访问有效共享地址的下载入口
- **THEN** 系统返回发布时保存的原始文件字节、正确的 `Content-Type` 和安全的 `Content-Disposition` 文件名

#### Scenario: Revoked link cannot be opened
- **WHEN** 共享创建者成功撤销公开地址后再次访问该地址
- **THEN** 系统返回稳定的不可用结果，不返回文章正文

#### Scenario: Expired link cannot be opened
- **WHEN** 公开地址超过有效期
- **THEN** 系统返回稳定的不可用结果，并不重新激活或延长共享记录

#### Scenario: Revoked or expired link cannot be opened or downloaded
- **WHEN** 共享创建者撤销公开地址，或公开地址超过有效期后访问预览或下载入口
- **THEN** 系统返回稳定的不可用结果，不返回文件内容

### Requirement: Markdown preview is safely rendered
公开预览 SHALL 按文件预览模式安全渲染 Markdown、纯文本、PDF、DOCX、XLSX 和图片；其他文件 SHALL 显示安全的文件名、类型和大小，并提供下载。任何预览和下载都不得执行脚本、事件属性或危险协议。

#### Scenario: Markdown and text files are readable
- **WHEN** 访问有效共享地址且快照为 Markdown、TXT、properties、JSON、YAML、XML、代码或日志文本
- **THEN** 公开页面显示安全的文本内容，Markdown 保留文章结构，纯文本按等宽或保留换行方式展示，并提供下载

#### Scenario: Markdown article is readable
- **WHEN** 访问有效共享地址且快照包含 Markdown 标题、代码块和表格
- **THEN** 公开页面以文章布局展示这些结构，不要求访问平台后台

#### Scenario: Unsafe Markdown is neutralized
- **WHEN** 快照包含脚本、事件处理属性或 `javascript:` 等危险链接
- **THEN** 页面不执行脚本、不触发危险协议，并保留安全的可读文本或安全链接表现

#### Scenario: PDF, Word and workbook files are previewable
- **WHEN** 访问有效共享地址且快照为 PDF、DOCX 或 XLSX
- **THEN** 公开页面使用对应的安全预览器展示文件内容，并提供下载入口；预览失败时仍显示可理解的错误和下载入口

#### Scenario: Image files are previewable
- **WHEN** 访问有效共享地址且快照为受支持的图片类型
- **THEN** 公开页面显示图片预览、文件名和下载入口，不执行图片携带的脚本内容

#### Scenario: Other binary files fall back to download
- **WHEN** 访问有效共享地址且快照类型无法安全在线预览
- **THEN** 公开页面显示文件名、媒体类型和大小，并提供下载入口，不把二进制字节当文本渲染
