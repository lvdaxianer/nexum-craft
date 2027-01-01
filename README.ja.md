# Nexum Craft（CloudDesk · 云工位）

> プライベート環境に自己ホストできるオールインワン AI 作業・コーディングプラットフォーム：**ブラウザはあくまでクライアント。プロジェクト・セッション・ワークスペース・成果物・実行証跡はすべてサーバーに永続化されます。**

[English](README.md) | [简体中文](README.zh-CN.md) | **日本語** | [한국어](README.ko.md)

![Vue 3](https://img.shields.io/badge/Frontend-Vue%203%20%2B%20Vite-42b883)
![Spring Boot](https://img.shields.io/badge/Backend-Spring%20Boot%203.5%20%2F%20Java%2021-6db33f)
![Nexum Runtime](https://img.shields.io/badge/Agent%20Runtime-Bun%20%2B%20nexum--ai%201.4-black)
![Database](https://img.shields.io/badge/Storage-PostgreSQL%20%2F%20SQLite-blue)

Nexum Craft（UI 上の製品ブランド：**CloudDesk / 云工位**）は、**Vue 3 + Spring Boot + Nexum Runtime（Bun / nexum-ai）** で構築されたプライベートデプロイ対応のクラウド統合型 AI 作業プラットフォームです。ユーザーはブラウザ上で **プロジェクト管理 → 資料 Q&A → 要件分析 → PRD → OpenSpec → 開発 → テスト → デプロイ検収** までの一連の流れを完了できます。画面の再読み込み、回線切断、再ログイン、PC の乗り換え後も同じ状態に戻れるのは、すべての状態がサーバー側に保存されているためです。

---

## 目次

- [解決できる課題](#problems)
- [主な機能](#features)
- [画面スクリーンショット](#screenshots)
- [使い方（ユーザー操作の流れ）](#usage)
- [システムアーキテクチャ](#architecture)
- [技術スタック](#stack)
- [クイックスタート（ローカルデプロイ）](#quickstart)
  - [方法 A：フルローカル構成（PostgreSQL + Runtime + Spring Boot + フロントエンド）](#quickstart-full)
  - [方法 B：Spring Boot SQLite POC モード（業務 DB に PostgreSQL 不要）](#quickstart-poc)
- [環境変数・設定リファレンス](#config)
- [デリバリー POC とパイプラインルール](#delivery)
- [ビルド・テスト・スモークチェック](#testing)
- [リポジトリ構成](#layout)
- [ドキュメントマップ](#docs)
- [セキュリティと本番運用チェックリスト](#security)

---

## 解決できる課題 <a id="problems"></a>

| 従来の / ローカル AI ツールの課題 | Nexum Craft の解決方法 |
|---|---|
| AI チャットやコーディングの進捗が特定の PC やブラウザタブに紐づき、再読み込み・クラッシュ・端末変更で消える | **サーバー主導の永続化**：プロジェクト、ワークスペース、メッセージ、Agent イベント、成果物、セッション紐付けをすべてサーバー（PostgreSQL / ファイルシステム）に保存。`/sessions` を開き直すと新規作成ではなく状態が復元される。 |
| AI がいきなりコードを書き始め、要件・設計・人によるチェックが抜ける | **ステージゲート付きデリバリーパイプライン**：`要件 → PRD → OpenSpec → 開発 → テスト → デプロイ検収`。各ステージの成果物は不変バージョンで管理され、承認されると次へ進み、差し戻されるとバージョンが上がる（`v1 → v2`）。承認済みバージョンの上書きは不可。 |
| Shell コマンドの暴走、モデル API キーの漏洩、ブラウザが内部 Agent トークンを保持するリスク | **制御された実行とサーバー側の秘密情報管理**：ワークスペース単位のディレクトリ分離、ホワイトリスト方式のターミナルインタプリタ、権限ポリシー（`Ask every time` / `Full Access`、明示的な `deny` 優先）、モデルキーのサーバー側暗号化保存、Spring Boot Bridge 経由の中継により、**ブラウザが Nexum Runtime トークンやモデルの生の API キーを保持することは一切ない**。 |
| テスト・デプロイコマンドが無制限で、納品の証拠が残らない | **ホワイトリスト化されたビルド/テスト + 証跡アーカイブ**：デリバリーではサーバー側で固定されたコマンド（`mvn test` や `npm run build` など）のみ実行可能。終了コードとログを記録し、jar・`dist`・manifest を `.delivery-runs/{roundId}` にパッケージ化。ファイルヘルスチェックと人の検収を通過して完了となる。 |
| Prompt・Skill・MCP サーバー・モデル設定が散在し、審査やバージョン管理がない | **ガバナンスされたマーケットプレイス**：モデル、Skill、MCP、Prompt、シナリオテンプレートに「審査 → 有効化 → 公開」のライフサイクル、バージョン履歴、スコープ制御（プラットフォーム / プロジェクト / ワークスペース）を提供。 |
| LLM の Token 消費がブラックボックスで、操作監査もできない | **Token 計量と完全な監査証跡**：Runtime の `run.usage` フックで Token 使用量プラグインが Spring Boot に送信し、プロジェクト別・個人別、日・月・年別に集計。主要操作は `traceId` 付きの監査ログに記録される。 |
| 良いワークフローが再利用できず、ワークスペースを壊したときに戻せない | **シナリオテンプレートの再利用、ワークスペース Fork、Git 非依存のバージョン管理**：Prompt + Skill の組み合わせを公開テンプレートとして再利用可能。コンテンツアドレッシング方式の manifest/blob ストレージによるスナップショット、Dinghai ファイルストレージへの非同期同期、diff 表示、復元に対応。 |
| ソースコードや社内データを外部 SaaS に出せない | **100% プライベートデプロイ**：社内ネットワーク内で動作し、自社の OpenAI 互換モデルゲートウェイに接続。データは自社の PostgreSQL または SQLite とローカルファイルストレージに保存され、外部 SaaS 依存がない。 |

---

## 主な機能 <a id="features"></a>

### 1. シナリオ駆動のプロジェクト：入口は一つ、ワークベンチの枠組みも共通
- **唯一の入口「New project（新規プロジェクト）」**：シナリオテンプレートを選び、コードソース（`Git repository`、`Regular folder`、`Blank exploration`）を設定し、モデルを選択して作成。ディレクトリ初期化・リソース準備・最初のワークスペースとセッション作成まで自動で行う。
- **現在 UI で利用可能なシナリオ**：`Code delivery（コードデリバリー）`、`AI Q&A（AI 質問応答）`、`Custom scenario（カスタムシナリオ、公開済みの Prompt + Skill の組み合わせを再利用）`。
- **ウィザードに「Coming soon」として表示されている今後のシナリオ**：コード分析、ドキュメント作成、プロトタイプ検証、データ分析、定期巡回チェック、Skill 開発ワークショップ。
- **プロジェクトに属するワークスペース**：ワークスペースごとに独立したコード・ブランチ・リソース・Agent 実行環境を持ち、Git クローン / Fork とプロジェクト資料ライブラリ（PDF、Word、Excel、CSV、テキストのアップロード・参照）に対応。

### 2. 統合クラウドセッションワークベンチ
- **SSE ストリーミング対応の永続セッション**：完全なメッセージ履歴、ツール呼び出しの可視化、実行時間タイマー、再読み込みや切断後の状態復旧（`Recovering state`）。
- **Plan / Build モード**：まず計画を立てて確認する Plan と、直接変更を実行する Build を切り替え可能。
- **Goal モード（自律ループ）**：明示的な `deny` ルール以外の権限要求を自動承認し、モデルベースの **Goal Verifier**（`createDeliveryGoalVerifier`）が完了条件を検証。未達成や回復可能なエラーは `session.recovery.pending` により自動で再開される。
- **会話まわりの組み込みツール**：
  - ブラウザ内蔵**ターミナル**（xterm.js + ホワイトリストインタプリタ + 仮想ルートパスのサンドボックス）
  - **Monaco コードエディタ**と `dinghai-diff-viewer` による差分表示・バージョン履歴
  - チャンク分割アップロード（`Idempotency-Key` + `x-chunk-sha256` 検証）、CSV のサンプリング解析、大きなファイル向けの `attachment_search` / `attachment_read` ツール
  - 入力欄でのモデル切り替え、権限設定（`Ask every time` など）、セッション共有リンク（`Shared links`）、セッションのアーカイブ（`/sessions/archive`）
  - 独立した **Sessions（セッションモード）** ページ（`/sessions`）でのプロジェクト横断 Q&A や長期メインセッション

### 3. デリバリーパイプライン・レビュー・証跡
- 固定のステージ順序：ラウンド作成時に `requirement` v1（`APPROVED`）が自動生成され、以降は `prd` → `openspec` → `development` → `testing` → `deployment` の順。
- 前のステージに `APPROVED` の成果物がある場合のみ次を生成可能。レビューは明示的な人のゲートで、楽観ロックによるバージョン検証と `Idempotency-Key`（冪等性キー）をサポート。
- テストとデプロイはサーバー側のホワイトリストコマンドのみ実行。デプロイ成果物は `.delivery-runs/{roundId}` にコピーされ、ファイルヘルスチェックで検証される。

### 4. ワークスペースのバージョン管理・diff・復旧
- Git に依存しないバージョンスナップショット（`v1` ベースライン + 設定可能な保持上限）。背後はコンテンツアドレッシングの manifest/blob ストレージ。
- Dinghai ファイルストレージへの非同期同期、同期ステータスパネル、スナップショット間の diff 比較、復元、起動時のディスク復旧チェック。
- RPO と復旧の運用詳細は [`docs/operations/workspace-versioning-recovery.md`](docs/operations/workspace-versioning-recovery.md) を参照。

### 5. ガバナンスされた機能マーケットプレイス
- **モデルマーケットプレイス**：OpenAI 互換のテキスト / マルチモーダルモデルを登録し、コンテキスト長・最大出力・機能タグを設定。ライブ疎通確認（**Probe**）と API キーのプラットフォーム一括暗号化管理（`NEXUM_MODEL_CREDENTIAL_KEY`）に対応。承認されたグローバルモデルはサーバー側から Nexum Runtime に同期される（この API はブラウザには公開されない）。
- **Skill マーケットプレイス**：`SKILL.md` を含む ZIP をアップロード（上限：圧縮時 100 MB / 展開後 500 MB / 2,000 エントリー。危険なパスは拒否）。流れ：`審査待ち` → 審査承認 → 有効化 → 公開（Runtime グローバルへの昇格も可能）。有効化済みの同名 Skill の上書きは拒否される。
- **MCP マーケットプレイス**：MCP ツールサービス（STDIO など）をトランスポートとスコープ付きで登録・審査。Runtime は保護された `active-config` API から承認済みグローバル MCP を同期し、接続失敗時は last-known-good セットを維持する。
- **Prompt / シナリオテンプレート マーケットプレイス**：Prompt を作成・バージョン管理し、審査・公開後に Prompt + Skill を束ねて再利用可能なカスタムシナリオとして公開できる。

### 6. エンタープライズガバナンスとセキュリティ
- **組織と RBAC**：部署、ユーザー、ロール、細粒度のメニュー権限（`platform-admin`、プロジェクト、セッション、マーケットプレイス、監査など）を管理し、ルートとナビゲーションを権限でフィルタリング。
- **強化されたログイン**：SVG キャプチャ（試行回数制限付き）、RSA によるパスワード暗号化送信（`NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY`）、ログインレート制限、短命の Access Token + HttpOnly リフレッシュ Cookie（「Remember me」で 7 日間保持）。
- **監査と Token 分析**：`traceId` 付きの操作監査ログと、プロジェクト別 Token 消費ランキング（日 / 月 / 年）。
- **Git 認証情報**：ユーザーごとにプライベートリポジトリのクローン用 Git 認証情報を管理（アカウント設定 → Git 認証情報）。
- **記事の公開共有**：生成した記事を署名付き公開プレビューリンクで共有（`/share/articles/:token`）。
- **UI の多言語対応**：Web UI 自体はヘッダーから **中国語（中文）** と **英語（English）** を切り替えられる。

---

## 画面スクリーンショット <a id="screenshots"></a>

以下のスクリーンショットと画面録画は、ローカルで実際に起動しているフルスタック（Spring Boot `dev` + Nexum Runtime + Vue 3 フロントエンド）から取得したものです。GIF はページ内で自動再生されます。各 GIF 下の MP4 リンクから、より滑らかな高フレームレート版を再生できます。

### 画面録画デモ

**1. シナリオ駆動の新規プロジェクトウィザード — シナリオを切り替えるとリソース設定欄（コードソース 3 択 ⇄ Prompt + Skill 組み合わせ）が動的に変わります（送信はしていません）：**

![新規プロジェクトウィザードのデモ（GIF）](docs/screenshots/demos/demo-wizard.gif)

[▶ より滑らかな MP4 動画を見る（約 18 秒）](docs/screenshots/demos/demo-wizard.mp4)

**2. クラウドセッションワークベンチ — 内蔵サンドボックスターミナルでホワイトリストコマンド（`help`、`ls`、`pwd`）を実行し、Monaco ワークスペースエディタとバージョンタイムラインを開く：**

![セッションワークベンチのターミナルとエディタのデモ（GIF）](docs/screenshots/demos/demo-workbench.gif)

[▶ より滑らかな MP4 動画を見る（約 20 秒）](docs/screenshots/demos/demo-workbench.mp4)

**3. ガバナンスされたマーケットプレイス — モデルのライブ疎通確認と遅延トースト、`New model` ドロワー、Prompt の審査タブ切り替え：**

![モデルと Prompt マーケットのデモ（GIF）](docs/screenshots/demos/demo-market.gif)

[▶ より滑らかな MP4 動画を見る（約 17 秒）](docs/screenshots/demos/demo-market.mp4)

### 静的スクリーンショット

以下はローカルで実際に起動しているフルスタック（Spring Boot `dev` + Nexum Runtime + Vue 3 フロントエンド）から撮影した実画面です（モックの原型図ではありません）。

| ログイン画面（CloudDesk / 云工位） | ダッシュボード |
|---|---|
| ![ログイン](docs/screenshots/login.png) | ![ダッシュボード](docs/screenshots/dashboard.png) |

**新規プロジェクト作成ウィザード — 作業シナリオとコードソース（Git / フォルダ / 空白）の選択：**

![新規プロジェクトシナリオ選択](docs/screenshots/project-create.png)

**クラウドセッションワークベンチ — 永続化された Agent 会話、ブランチ情報、Plan/Build・Goal モード、モデル選択、ターミナルとエディタ入口：**

![クラウドセッションワークベンチ](docs/screenshots/session-workbench.png)

**プロジェクト一覧とモデルマーケットプレイス（モデル集中管理 + 疎通確認）：**

| プロジェクト一覧 | モデルマーケットプレイス |
|---|---|
| ![プロジェクト](docs/screenshots/projects.png) | ![モデルマーケット](docs/screenshots/model-marketplace.png) |

**ガバナンスされた MCP / Prompt マーケットプレイス（審査・バージョン・スコープ管理）：**

| MCP マーケットプレイス | Prompt マーケットプレイス |
|---|---|
| ![MCP](docs/screenshots/mcp-marketplace.png) | ![Prompt](docs/screenshots/prompt-marketplace.png) |

ドメインモデルと永続化境界の全体像（業務 DB vs. Runtime セッションストア vs. プラットフォームファイルシステム）：

![ドメイン関係図](docs/product/assets/domain-relations.png)

---

## 使い方（ユーザー操作の流れ） <a id="usage"></a>

1. **ログイン**：ブラウザで `http://localhost:11112/login` を開き、管理者から発行されたアカウント（ローカル `dev`/`poc` のデフォルト：`admin` / `Thing@123456`）とキャプチャを入力。右上ヘッダーで UI 言語を中国語・英語に切り替えられる。
2. **モデル設定（管理者）**：**Marketplace → Models → New model** を開く：
   - OpenAI 互換の Base URL、モデル名 / ID、API キーを入力する。
   - **Probe** をクリックして疎通を確認し、有効化する。承認されたグローバルモデルは自動で（またはセッション作成前に）Nexum Runtime へ同期され、以降ブラウザが生の API キーに触れることはない。
3. **（任意）共通機能の準備**：各マーケットプレイスで Skill（`SKILL.md` 入り ZIP）、MCP 設定、Prompt、シナリオテンプレートを公開する。アップロード直後は `審査待ち` となり、管理者の承認・有効化後に利用可能になる。
4. **プロジェクト作成**：右上の **New project**（`/projects/new`）をクリック：
   - シナリオを選択：`Code delivery`（ステージゲート型パイプライン）、`AI Q&A`（資料を基にした継続的な Q&A）、`Custom scenario`。
   - コードソースを選択：リモート Git リポジトリ（自分の **Git 認証情報** を使用）、サーバー上の既存フォルダ、または新規の空白ディレクトリ。
   - 名前と説明を入力して送信すると、プロジェクト・最初のワークスペース・紐付くセッションの初期化が一度に完了し、そのままセッションに入る。
5. **追加ワークスペース・資料の準備**：プロジェクトカードの **New workspace** で追加作成やブランチの Fork が可能。**Project materials（プロジェクト資料ライブラリ）** から参考資料をアップロードできる。
6. **セッションでの作業**：ワークスペースのセッション（`/workspaces/:id/session`）または上部の **Sessions**（`/sessions`）を開く：
   - **Plan / Build** で「まず計画を確認 / 直接実行」を切り替えたり、**Goal mode** をオンにして複数ステップの自律実行と自動検収を行ったりできる。
   - 入力欄のツールバーでモデル（例：`deepseek-v4-pro`）や権限ポリシー（毎回確認 / フルアクセス）を変更できる。
   - ワークベンチ上部の **ターミナル（终端）** や **Editor** から、ホワイトリストコマンドの実行やファイル・差分の確認・編集ができる。
7. **デリバリーラウンドと成果物レビュー（コードデリバリー）**：
   - 要件資料を投入してデリバリーラウンドを作成し、`PRD → OpenSpec → development → testing → deployment` の順に各ステージの成果物を生成する。
   - 成果物 / デリバリーパネルでレビューする：**承認** で次のステージが解禁され、**差し戻し（コメント付き）** で AI が同じステージのバージョンを上げて再作成する。
   - UI（または `POST /api/v1/deliveries/{roundId}/testing/run`、`/deployment/run`）からテスト・デプロイを実行し、ログと実行証跡を確認して最終検収を行う。
8. **バージョン保護・共有・アーカイブ**：
   - バージョン管理ページ（`/workspaces/:id/versions`）でスナップショットの作成、差分比較、復元ができる。
   - **Shared links** でセッション共有リンクを発行したり、**Archive session** で完了した会話を `/sessions/archive` に移動したりできる。
9. **使用量と監査の確認**：**Audit Logs → Token Ranking** でプロジェクト別・期間別の Token 消費を確認し、**Audit Logs** で操作履歴を追跡できる。

---

## システムアーキテクチャ <a id="architecture"></a>

```text
┌───────────────────────────────────────────────────────────────────────┐
│ ブラウザ（Vue 3 + TypeScript + Vite + Pinia + Element Plus、PWA 対応）  │
│  - Runtime トークンもモデルの生 API キーも保持しない                    │
│  - Spring Boot の `/api/v1`（REST + SSE プロキシ）のみを呼び出す        │
└───────────────────────────────┬───────────────────────────────────────┘
                                │ HTTP / SSE（Bearer アクセストークン）
                                ▼
┌───────────────────────────────────────────────────────────────────────┐
│ Spring Boot 3.5 業務バックエンド（Java 21、ポート 8080）                │
│  - 認証（JWT + リフレッシュ Cookie + キャプチャ + RSA）、RBAC、組織権限 │
│  - プロジェクト、ワークスペース、資料、セッション、デリバリーラウンド   │
│  - 成果物レビュー（楽観ロック）、制御されたテスト/デプロイ証跡          │
│  - Skill / MCP / Prompt / モデル / シナリオテンプレート（審査フロー）   │
│  - ワークスペーススナップショット & Dinghai ファイルストレージ同期     │
│  - 監査ログ、Token 使用量受信、ラウンド単位の Nexum Bridge              │
└───────────────┬───────────────────────────────┬───────────────────────┘
                │ JDBC / JPA / Flyway           │ 内部 HTTP + SSE ブリッジ
                ▼                               ▼（127.0.0.1:4317、ループバック限定）
┌──────────────────────────────┐  ┌─────────────────────────────────────┐
│ 業務データベース             │  │ Nexum Runtime（Bun >= 1.4.4、        │
│  - PostgreSQL（dev / prod）  │  │ nexum-ai 1.4.0、ループバックのみ）    │
│  - SQLite（`poc` profile）   │  │  - OpenAI 互換モデルポート           │
└──────────────────────────────┘  │  - プラグイン：token-usage（使用量   │
                                  │    送信）+ requirement-orchestration│
┌──────────────────────────────┐  │  - Goal 検証器と GoalRun 自動復旧    │
│ PostgreSQL（`nexum_*` テーブル）│◄┤  - プラットフォームの active-config  │
│  - Runtime のセッション、    │  │    からモデル・グローバル MCP を同期 │
│    メッセージ、イベント、    │  │  - 自身の `nexum_*` テーブルのみ更新 │
│    実行・冪等レコード        │  └─────────────────────────────────────┘
└──────────────────────────────┘   （dev/prod では Runtime と Spring が
                                    同一の PostgreSQL を共有する）
┌───────────────────────────────────────────────────────────────────────┐
│ サーバーファイルシステムとローカルオブジェクトストレージ（既定 `runtime/`）│
│  - workspaces/  skill-files/  workspace-version-blobs/  data/  logs/   │
│  - `.delivery-runs/{roundId}` デプロイパッケージ                        │
└───────────────────────────────────────────────────────────────────────┘
```

重要な設計原則：
- **データベース同一性の保証**：`dev`/`prod` では Spring Boot と Nexum Runtime が同じ PostgreSQL を指し、Runtime がプラットフォームのセッション紐付けを読めるようにする。`start-local-runtime.sh` と Runtime の起動処理はホスト・ポート・DB 名の一致を検証し、不一致ならポートをリッスンせず起動を拒否する。
- **テーブル所有権の分離**：Runtime は自身の `nexum_*` テーブルのみを管理し、業務データは Spring Boot のテーブルが保持する。プラットフォームのスキーマは Flyway でマイグレーションする。
- **一貫性の 3 要素**：作成・実行エントリポイントの冪等キー（`Idempotency-Key`）、レビュー時の楽観ロックによるバージョンチェック、業務 DB と Runtime の状態を突き合わせるセッション紐付け（リコンシリエーション）。
- **Runtime は内部限定**：ブラウザが `4317` ポートに直接アクセスすることはなく、すべての Runtime 通信は認証済みの Spring Bridge を経由する。

---

## 技術スタック <a id="stack"></a>

| レイヤー | 採用技術 |
|---|---|
| フロントエンド | Vue 3.5、TypeScript 6、Vite 8、Pinia 4、Vue Router、Element Plus 2.14、SCSS |
| ブラウザ内エディタ・パーサー | Monaco Editor 0.58、xterm.js 6、`dinghai-diff-viewer`、`nexum-ai` ChatSurface、PDF.js、Mammoth（docx）、SheetJS（xlsx） |
| フロントエンドビルド | `vite-plugin-pwa`、Vitest（単体テスト）、Playwright（E2E） |
| 業務バックエンド | Spring Boot 3.5.7、Java 21、Spring Security、Spring Data JPA、Flyway、Actuator、Maven |
| ストレージ | PostgreSQL（dev/prod の業務 DB + Runtime 永続化）、SQLite（`poc` モード、テストは H2）、Dinghai File Storage（デフォルトは `local` プロバイダー） |
| Agent Runtime | Bun >= 1.4.4、`nexum-ai@1.4.0`、OpenAI 互換モデルゲートウェイ、MCP（Model Context Protocol） |

---

## クイックスタート（ローカルデプロイ） <a id="quickstart"></a>

### 前提条件

- **JDK 21+** と **Maven 3.8+**
- **Node.js 22.12+**（または >= 20.19。メンテナーは Node 24 LTS を使用）と npm
- **Bun >= 1.4.4**（`nexum-runtime` 内の `nexum-ai@1.4.0` が要求）
- **PostgreSQL 15+**（フルの Agent セッションに必要。事前に `nexum_craft` などの空データベースを作成する）。業務 DB に PostgreSQL を使わない軽量確認は [SQLite POC モード](#quickstart-poc) を参照。

### 方法 A：フルローカル構成（PostgreSQL + Runtime + Spring Boot + フロントエンド） <a id="quickstart-full"></a>

**3 つのプロセス**を起動する：Spring Boot（`:8080`）、Nexum Runtime（`127.0.0.1:4317`）、Vite 開発サーバー（`:11112`）。

#### 1. 環境変数とトークンの準備

以下を Git 管理外のローカル env ファイルに置くか、各シェルでエクスポートする。実際のトークンや API キーをコミットしてはいけない。

```bash
# プラットフォーム識別子とデータベース（Spring と Runtime で同じ PostgreSQL を指す）
export NEXUM_PLATFORM_ID='company-demo'
export DB_NAME='nexum_craft'
export DB_USER='nexum_craft'
export DB_PASSWORD='CHANGE_ME_DB_PASSWORD'
export SPRING_DATASOURCE_URL="jdbc:postgresql://127.0.0.1:5432/${DB_NAME}"
export SPRING_DATASOURCE_USERNAME="$DB_USER"
export SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD"
export NEXUM_DATABASE_URL="postgresql://${DB_USER}:${DB_PASSWORD}@127.0.0.1:5432/${DB_NAME}"

# Runtime ブリッジトークン：NEXUM_AUTH_TOKEN（Runtime）と NEXUM_BRIDGE_TOKEN（Spring）は完全一致が必須
export NEXUM_AUTH_TOKEN='local-runtime-token-change-me'
export NEXUM_BRIDGE_TOKEN="$NEXUM_AUTH_TOKEN"
export NEXUM_PORT=4317
export NEXUM_HOST=127.0.0.1

# 任意：Runtime 起動時のブートストラップモデル（省略可。モデルマーケットプレイスで設定したモデルがセッション作成前に同期される）
export NEXUM_MODEL_ID='poc-model'
export NEXUM_MODEL_BASE_URL='https://api.openai.com/v1'   # 任意の OpenAI 互換 /v1 エンドポイント
export NEXUM_MODEL_NAME='your-model-name'
export NEXUM_MODEL_API_KEY='your-model-api-key'

# 任意：ローカルストレージのルート（省略時は <リポジトリ>/runtime/... に解決）
export NEXUM_RUNTIME_ROOT="$(pwd)/runtime"
```

> DB 整合性チェック：`start-local-runtime.sh` は `SPRING_DATASOURCE_URL` と `NEXUM_DATABASE_URL` のホスト・ポート・DB 名を比較し、Runtime 起動前にも `NEXUM_PLATFORM_DATABASE_URL` が検証される。また `NEXUM_BRIDGE_TOKEN` は空欄不可——未設定や空白のみの場合、Spring Boot は起動段階で設定の読み込みを拒否する。

#### 2. Spring Boot バックエンドの起動（`dev` プロファイル、ポート `8080`）

```bash
# ターミナル 1（リポジトリルートで実行）
export SPRING_PROFILES_ACTIVE=dev
export SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD NEXUM_PLATFORM_ID
export NEXUM_BRIDGE_TOKEN
mvn -f backend/pom.xml spring-boot:run
```

- Flyway が自動的にマイグレーションを適用する。
- `dev` プロファイルではデフォルト管理者が作成される：ユーザー名 `admin`、パスワード `Thing@123456`（`NEXUM_AUTH_ADMIN_PASSWORD` で上書き可能。ローカル開発以外では必ず変更すること）。
- ヘルスチェック：`curl http://127.0.0.1:8080/actuator/health` → `{"status":"UP"}`。

#### 3. Nexum Runtime の起動（Bun、ポート `4317`）

```bash
# ターミナル 2（リポジトリルートで、上記と同じ環境変数をエクスポートした状態で実行）
cd nexum-runtime
npm ci
npm ls nexum-ai --depth=0   # nexum-ai@1.4.0 が 1 つだけ表示されることを確認
cd ..
./scripts/start-local-runtime.sh
```

- `start-local-runtime.sh` はプラットフォーム API を `http://127.0.0.1:8080` に向け、Spring の DB URL を渡して整合性を検証する。
- Runtime は `127.0.0.1:4317`（ループバックのみ）で待ち受ける。外部に公開したりブラウザから直接呼び出したりしないこと。
- Token 使用量の送信（任意）：`NEXUM_USAGE_SINK_URL=http://127.0.0.1:8080/api/internal/nexum/token-usage` と `NEXUM_USAGE_SINK_TOKEN=$NEXUM_BRIDGE_TOKEN` を設定（Spring 側の `nexum.bridge.sink-token` はデフォルトで `NEXUM_BRIDGE_TOKEN` を参照）。

#### 4. フロントエンドの起動（Vite、ポート `11112`）

```bash
# ターミナル 3（リポジトリルートで実行）
cd frontend
npm ci
# デフォルトで VITE_API_MODE=http、/api は http://localhost:8080 へプロキシされる
npm run dev
```

`http://localhost:11112` を開く。Vite は `/api` を `VITE_DEV_API_ORIGIN`（デフォルト `http://localhost:8080`）へプロキシする。

### 方法 B：Spring Boot SQLite POC モード（業務 DB に PostgreSQL 不要） <a id="quickstart-poc"></a>

PostgreSQL を起動せずに、Spring 側の **モデル → プロジェクト → ワークスペース → ワークベンチ → コーディング / デリバリー API** の最小ループだけを確認したい場合：

```bash
SPRING_PROFILES_ACTIVE=poc mvn -f backend/pom.xml spring-boot:run
# その後、上記手順 4 と同様にフロントエンドを起動（cd frontend && npm ci && npm run dev）
```

- 業務データはリポジトリルートの `runtime/nexum-craft.sqlite` に、ワークスペースファイルは `runtime/workspaces` に、Skill パッケージは `runtime/skill-files` に書き込まれる。`runtime/` を削除すればローカルの POC データを消去できる。
- `poc` のデフォルト管理者も `admin` / `Thing@123456` で、Actuator 管理ポートは `127.0.0.1:8081`。
- `poc` は Hikari 接続プールを 1 接続に絞って SQLite の整合性を確保しており、本番の並行負荷には向かない。
- **注意**：独立サービスの Nexum Runtime 自体はセッション保存に PostgreSQL（`NEXUM_DATABASE_URL`）を必要とする。SQLite `poc` で不要になるのは Spring の業務 DB の PostgreSQL のみで、実際の Nexum Agent 会話をつなぐ場合は Runtime 用の PostgreSQL が必要になる。Git worktree から起動する場合は、`NEXUM_RUNTIME_ROOT` にメインリポジトリの絶対パス（`runtime/`）を明示するとよい。

---

## 環境変数・設定リファレンス <a id="config"></a>

主要な環境変数（完全なテンプレートは [`.env.example`](.env.example)）：

| 変数名 | デフォルト / 対象プロファイル | 説明 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev`（PostgreSQL）、`poc`（SQLite）、`prod`（本番強化）、`test`（H2） |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | dev/prod 必須 | 業務 DB の JDBC 接続情報 |
| `NEXUM_PLATFORM_ID` | poc は `poc-platform` | プラットフォームの論理識別子（テナント分離の境界） |
| `NEXUM_RUNTIME_ROOT` | `<repo>/runtime` | ワークスペース、Skill、バージョン blob、ログのルートディレクトリ |
| `NEXUM_WORKSPACE_ROOT` | `${NEXUM_RUNTIME_ROOT}/workspaces` | ワークスペースの物理ルート |
| `NEXUM_SKILL_STORAGE_ROOT` | `${NEXUM_RUNTIME_ROOT}/skill-files` | Skill ZIP のローカル保存先 |
| `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT` | `${NEXUM_RUNTIME_ROOT}/workspace-version-blobs` | スナップショットの blob 保存先 |
| `NEXUM_AUTH_ADMIN_USERNAME` / `NEXUM_AUTH_ADMIN_PASSWORD` | dev/poc は `admin` / `Thing@123456`、**prod はパスワード必須** | 初期管理者のブートストラップ。prod で未設定なら起動失敗 |
| `NEXUM_BRIDGE_TOKEN` | **必須（空白不可）** | Spring → Runtime のブリッジトークン |
| `NEXUM_AUTH_TOKEN` | Runtime 必須 | Runtime の Bearer トークン。ローカルブリッジでは `NEXUM_BRIDGE_TOKEN` と一致させる |
| `NEXUM_DATABASE_URL` | Runtime 必須 | Runtime 用 PostgreSQL URL（`postgresql://user:pass@host:5432/db`） |
| `NEXUM_HOST` / `NEXUM_PORT` | `127.0.0.1` / 必須 | Runtime のバインドアドレスとポート（ローカル例では `4317`） |
| `NEXUM_MODEL_ID` / `NEXUM_MODEL_BASE_URL` / `NEXUM_MODEL_NAME` / `NEXUM_MODEL_API_KEY` | 任意のブートストラップ | Runtime 起動時の初期モデル。省略して Spring のモデルマーケットから同期可能 |
| `NEXUM_MODEL_CREDENTIAL_KEY` | dev/poc ローカル既定値 | モデル認証情報の暗号化キー——本番では必ず変更 |
| `NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY` | ローカルは任意 | ログインパスワード復号用 PKCS#8 Base64 RSA 秘密鍵 |
| `NEXUM_ARTICLE_SHARE_TOKEN_KEY` | ローカル既定値 | 記事公開リンクの署名鍵——本番では必ず変更 |
| `NEXUM_ATTACHMENT_ROOT` / `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES` | 既定上限 `100 MiB` | 添付ファイルの保存先と 1 ファイルのサイズ上限（チャンクは `8 MiB`） |
| `NEXUM_USAGE_SINK_URL` / `NEXUM_USAGE_SINK_TOKEN` | 任意 | Runtime Token 使用量プラグインの送信先 URL とトークン |
| `VITE_API_MODE` / `VITE_DEV_API_ORIGIN` | `http` / `http://localhost:8080` | フロントの API モードと Vite `/api` プロキシ先（画面開発のみなら `mock` を指定可能） |
| `MANAGEMENT_SERVER_ADDRESS` / `MANAGEMENT_SERVER_PORT` | prod は `127.0.0.1` / `8081` | Actuator 管理エンドポイントのバインド先（本番ではループバックを維持） |

---

## デリバリー POC とパイプラインルール <a id="delivery"></a>

デリバリーモジュールは REST `/api/v1` 上に **「要件資料 → PRD → OpenSpec → 開発 → テスト → デプロイ検収」** をモデル化している：

1. **ラウンド作成**：`POST /api/v1/workspaces/{workspaceId}/deliveries` に `Idempotency-Key` ヘッダーと `{ "title", "content" }` を送信。ワークスペースごとにソース資料は 1 つだけで、同一内容は冪等、異なる内容は `409` を返す。作成時に `requirement` v1（`APPROVED`）が自動生成される。
2. **ステージ成果物の生成**：`POST /api/v1/deliveries/{roundId}/artifacts` に `{ "stage": "prd", "content": "..." }` を送信。ステージは厳密に `requirement`、`prd`、`openspec`、`development`、`testing`、`deployment` の順。新しい成果物は `PENDING_REVIEW` となり、差し戻し後に再生成すると `version` が増えて `previousArtifactId` で前版と紐付く。
3. **成果物レビュー**：`POST /api/v1/deliveries/{roundId}/artifacts/{stage}/review` に `{ "version", "approved", "comment" }` を送信。レビュー済みのバージョンは上書き・再レビュー不可（`409 DELIVERY_INVALID_STATE`）。
4. **テストとデプロイ実行**：
   - `POST /api/v1/deliveries/{roundId}/testing/run`
   - `POST /api/v1/deliveries/{roundId}/deployment/run`
   - クライアントが任意のコマンド文字列を渡すことはできない。POC では固定コマンドのみ実行する：バックエンドは `mvn test` / `mvn package -DskipTests`、フロントエンドは `npm run test:unit` / `npm run build`。
   - デプロイはバックエンド jar、フロントエンド `dist`、manifest を `.delivery-runs/{roundId}` にコピーし、ファイルヘルスチェックが通った場合のみ deployment execution を `SUCCEEDED` にする。
- **権限とテナント境界**：すべてのデリバリー API にログインと `menu:projects` 権限が必要。`platformId` は常に認証プリンシパルから解決され、クライアント入力は受け付けない。

完全な API 仕様は [`apis/delivery.md`](apis/delivery.md) を参照。

---

## ビルド・テスト・スモークチェック <a id="testing"></a>

```bash
# バックエンド（独立した H2 インメモリ DB + test プロファイルを使用。dev/prod DB には接続しない）
mvn -f backend/pom.xml test
mvn -f backend/pom.xml package

# フロントエンド
cd frontend
npm run typecheck          # vue-tsc --noEmit
npm run test:unit          # vitest run
npm run build              # 型チェック + 本番ビルド（frontend/dist）
npm run test:e2e           # Playwright E2E

# Nexum Runtime
cd nexum-runtime
npm run typecheck          # tsc --noEmit
npm test                   # bun test
```

エンドツーエンドの POC スモークスクリプト（接続可能な PostgreSQL を指す `NEXUM_DATABASE_URL` が必要）：

```bash
NEXUM_DATABASE_URL='postgresql://user:pass@127.0.0.1:5432/nexum_craft' ./scripts/delivery-poc-smoke.sh
```

このスクリプトはテストモデルを紐付けた Nexum Runtime を起動し、認証・Capabilities・セッションと PostgreSQL 復旧を検証した後、Spring/H2 のデリバリークローズドループとフロントエンドの本番ビルドを実行する。

---

## リポジトリ構成 <a id="layout"></a>

```text
.
├── backend/                 # Spring Boot 3.5（Java 21）業務プラットフォーム、Flyway マイグレーション、デリバリーと RBAC
├── frontend/                # Vue 3 + Vite + TypeScript SPA（CloudDesk UI、マーケットプレイス、セッションワークベンチ）
├── nexum-runtime/           # 独立した Bun + nexum-ai Runtime（ループバック HTTP/SSE、プラグイン、永続化）
├── scripts/                 # start-local-runtime.sh、delivery-poc-smoke.sh、ブラウザ診断スクリプト
├── apis/                    # モジュール別 REST API 仕様（認証、デリバリー、モデル、Skill、MCP など 18 モジュール）
├── docs/
│   ├── product/             # プロダクト設計ドキュメントとアーキテクチャ / ドメイン図
│   ├── operations/          # デプロイ、TLS、ワークスペースバージョン管理・災害復旧の運用 Runbook
│   ├── screenshots/         # README 用の実画面スクリーンショット
│   └── nexum-runtime-springboot-protocol.md
├── openspec/                # OpenSpec 変更提案と仕様書
├── runtime/                 # ローカル実行データ（gitignore 済み：SQLite、ワークスペース、Skill ファイル、ログ）
├── .env.example             # 環境変数テンプレート
└── README*.md               # 多言語 README（デフォルトは英語）
```

---

## ドキュメントマップ <a id="docs"></a>

| ドキュメント | 内容 |
|---|---|
| [`docs/product/README.md`](docs/product/README.md) | プロダクトの位置づけ、シナリオテンプレート、3 スロットのワークベンチ構造、ライフサイクル設計 |
| [`docs/product/01-scenarios-and-interaction.md`](docs/product/01-scenarios-and-interaction.md) | シナリオごとのインタラクション詳細とプロトタイプ図 |
| [`docs/nexum-runtime-springboot-protocol.md`](docs/nexum-runtime-springboot-protocol.md) | Spring Boot ↔ Nexum Runtime ブリッジプロトコル |
| [`nexum-runtime/README.md`](nexum-runtime/README.md) | Runtime 環境変数、Goal モードの検証と復旧、添付ファイルの仕組み、`nexum-ai` 更新時の注意点 |
| [`backend/README.md`](backend/README.md) | バックエンドのプロファイル、本番起動要件、Skill ZIP の検証ルール |
| [`apis/delivery.md`](apis/delivery.md) · [`apis/auth.md`](apis/auth.md) · [`apis/model-management.md`](apis/model-management.md) | モジュール別 API 契約（全 18 モジュールは `apis/` 配下） |
| [`docs/operations/workspace-versioning-recovery.md`](docs/operations/workspace-versioning-recovery.md) | ワークスペースのスナップショット保存、RPO と復旧手順 |
| [`docs/operations/physical-machine-deployment.md`](docs/operations/physical-machine-deployment.md) | 物理マシン / ベアメタルへのデプロイガイド |

---

## セキュリティと本番運用チェックリスト <a id="security"></a>

- 本番では `SPRING_PROFILES_ACTIVE=prod` を設定し、Secret 管理ツールから `NEXUM_AUTH_ADMIN_PASSWORD` を注入する——本番環境はこの値がないと**起動せず**、デフォルトパスワードも存在しない。
- `NEXUM_BRIDGE_TOKEN`、`NEXUM_AUTH_TOKEN`、`NEXUM_MODEL_CREDENTIAL_KEY`、`NEXUM_ARTICLE_SHARE_TOKEN_KEY`、Dinghai の署名鍵、`NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY` には強力なランダム値を設定する。ローカルブリッジでは `NEXUM_BRIDGE_TOKEN == NEXUM_AUTH_TOKEN` を維持する。
- Nexum Runtime は `127.0.0.1`（またはファイアウォールで保護された内部ネットワーク）にバインドし、`4317` ポートをブラウザに公開しないこと。
- 本番の Actuator 管理エンドポイントは `127.0.0.1:8081` のままにし、リモート診断が必要な場合のみ制御された運用プロキシ経由で公開し、診断後はログレベルを戻すこと。
- `.env`、実際の API キー、DB パスワード、トークンをリポジトリにコミットしないこと。`VITE_*` 変数にも秘密情報を入れない（`VITE_` プレフィックスの値はすべてブラウザ用バンドルに埋め込まれるため）。
- 本番では `NEXUM_RUNTIME_ROOT`（および `NEXUM_ATTACHMENT_ROOT`）を、永続化されバックアップ対象のボリュームに向けること。

---

[English](README.md) | [简体中文](README.zh-CN.md) | **日本語** | [한국어](README.ko.md)
