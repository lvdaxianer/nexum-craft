# Nexum Craft（CloudDesk · 云工位）

> 사내 폐쇄망에 직접 배포해 쓰는 올인원 AI 작업·코딩 플랫폼: **브라우저는 클라이언트일 뿐, 프로젝트·세션·워크스페이스·산출물·실행 증거는 모두 서버에 저장됩니다.**

[English](README.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | **한국어**

![Vue 3](https://img.shields.io/badge/Frontend-Vue%203%20%2B%20Vite-42b883)
![Spring Boot](https://img.shields.io/badge/Backend-Spring%20Boot%203.5%20%2F%20Java%2021-6db33f)
![Nexum Runtime](https://img.shields.io/badge/Agent%20Runtime-Bun%20%2B%20nexum--ai%201.4-black)
![Database](https://img.shields.io/badge/Storage-PostgreSQL%20%2F%20SQLite-blue)

Nexum Craft(UI 제품 브랜드: **CloudDesk / 云工位**)는 **Vue 3 + Spring Boot + Nexum Runtime(Bun / nexum-ai)** 기반의 프라이빗 배포형 클라우드 통합 AI 작업 플랫폼입니다. 사용자는 브라우저만으로 **프로젝트 관리 → 자료 Q&A → 요구사항 분석 → PRD → OpenSpec → 개발 → 테스트 → 배포 검수** 전 과정을 수행할 수 있습니다. 페이지 새로고침, 네트워크 단절, 재로그인, 기기 변경 후에도 그대로 이어서 작업할 수 있는 이유는 모든 상태가 서버에 영속화되기 때문입니다.

---

## 목차

- [해결하는 문제](#problems)
- [핵심 기능](#features)
- [화면 스크린샷](#screenshots)
- [사용 방법(사용자 워크플로우)](#usage)
- [시스템 아키텍처](#architecture)
- [기술 스택](#stack)
- [빠른 시작(로컬 배포)](#quickstart)
  - [방법 A: 풀 로컬 스택(PostgreSQL + Runtime + Spring Boot + 프론트엔드)](#quickstart-full)
  - [방법 B: Spring Boot SQLite POC 모드(비즈니스 DB에 PostgreSQL 불필요)](#quickstart-poc)
- [환경 변수 및 설정 레퍼런스](#config)
- [딜리버리 POC 및 파이프라인 규칙](#delivery)
- [빌드·테스트·스모크 검증](#testing)
- [저장소 디렉터리 구조](#layout)
- [문서 안내](#docs)
- [보안 및 프로덕션 체크리스트](#security)

---

## 해결하는 문제 <a id="problems"></a>

| 기존 / 로컬 AI 도구의 한계 | Nexum Craft의 해결 방식 |
|---|---|
| AI 대화와 코딩 진행 상태가 특정 노트북이나 브라우저 탭에 묶여 있어 새로고침·크래시·기기 변경 시 유실 | **서버 중심 영속화**: 프로젝트, 워크스페이스, 메시지, Agent 이벤트, 산출물, 세션 바인딩이 모두 서버(PostgreSQL / 파일 시스템)에 저장됩니다. `/sessions`를 다시 열면 새로 만들지 않고 기존 상태를 복구합니다. |
| AI가 요구사항·설계·사람의 검토 없이 바로 코드부터 수정 | **단계 게이트 딜리버리 파이프라인**: `요구사항 → PRD → OpenSpec → 개발 → 테스트 → 배포 검수`. 각 단계 산출물은 불변 버전으로 관리되며, 승인해야 다음 단계로 넘어가고 반려하면 버전이 올라갑니다(`v1 → v2`). 이미 승인된 버전은 절대 덮어쓸 수 없습니다. |
| Shell 명령 통제 부재, 모델 API 키 유출, 브라우저가 내부 Agent 토큰을 직접 보유하는 위험 | **통제된 실행과 서버 측 비밀 관리**: 워크스페이스별 디렉터리 격리, 허용 목록 기반 터미널 인터프리터, 권한 정책(`Ask every time` / `Full Access`, 명시적 `deny` 우선), 서버 측 모델 키 암호화 저장, Spring Boot Bridge 중계를 통해 **브라우저는 Nexum Runtime 토큰이나 모델의 원본 API 키를 전혀 보유하지 않습니다**. |
| 테스트·배포 스크립트를 마음대로 실행할 수 있고 납품 증거가 남지 않음 | **허용 목록 빌드/테스트 + 증거 아카이빙**: 서버에 고정된 명령(`mvn test`, `npm run build` 등)만 실행하며 종료 코드와 로그를 기록합니다. jar와 `dist`, manifest를 `.delivery-runs/{roundId}`로 패키징하고 파일 헬스 체크와 사람의 검수를 통과해야 완료됩니다. |
| Prompt·Skill·MCP 서버·모델 설정이 흩어져 있고 검토나 버전 관리가 없음 | **거버넌스 마켓플레이스**: 모델, Skill, MCP, Prompt, 시나리오 템플릿에 「검토 → 활성화 → 게시」 생명주기, 버전 이력, 스코프 제어(플랫폼 / 프로젝트 / 워크스페이스)를 제공합니다. |
| LLM Token 지출이 블랙박스이고 작업 감사가 어려움 | **Token 계량과 전면 감사 추적**: Runtime의 `run.usage` 훅이 Token 사용량 플러그인을 통해 Spring Boot로 데이터를 보내고, 프로젝트별·개인별 및 일·월·년별 통계를 집계합니다. 주요 작업은 `traceId`가 포함된 감사 로그로 남습니다. |
| 검증된 워크플로우를 재사용하기 어렵고 워크스페이스가 망가져도 복구가 힘듦 | **시나리오 템플릿 재사용, 워크스페이스 Fork, Git 비의존 버전 관리**: Prompt + Skill 조합을 게시된 템플릿으로 재사용할 수 있습니다. 콘텐츠 주소 기반 manifest/blob 스토리지 스냅샷, Dinghai 파일 스토리지 비동기 동기화, diff 비교와 복원을 지원합니다. |
| 소스 코드와 사내 데이터를 외부 SaaS로 볼낼 수 없음 | **100% 프라이빗 배포**: 사내 네트워크 안에서 실행되고 자체 OpenAI 호환 모델 게이트웨이에 연결됩니다. 데이터는 자체 PostgreSQL 또는 SQLite와 로컬 파일 스토리지에 저장되며 외부 SaaS 의존성이 없습니다. |

---

## 핵심 기능 <a id="features"></a>

### 1. 시나리오 기반 프로젝트: 하나의 진입점, 하나의 워크벤치 셸
- **유일한 진입점「New project」**: 시나리오 템플릿 선택 → 코드 소스(`Git repository`, `Regular folder`, `Blank exploration`) 설정 → 모델 선택 → 생성. 디렉터리 초기화, 리소스 준비, 첫 워크스페이스 및 세션 생성까지 자동으로 수행합니다.
- **현재 UI에서 사용 가능한 시나리오**: `Code delivery(코드 딜리버리)`, `AI Q&A(AI 질의응답)`, `Custom scenario(커스텀 시나리오 — 게시된 Prompt + Skill 조합 재사용)`.
- **마법사에 「Coming soon」으로 표시된 로드맵 시나리오**: 코드 분석, 문서 작성, 프로토타입 검증, 데이터 분석, 정기 점검, Skill 개발 워크숍.
- **프로젝트에 속하는 워크스페이스**: 워크스페이스마다 독립적인 코드·브랜치·리소스·Agent 실행 환경을 가지며 Git 클론 / Fork와 프로젝트 자료 라이브러리(PDF, Word, Excel, CSV, 텍스트 업로드 및 참조)를 지원합니다.

### 2. 통합 클라우드 세션 워크벤치
- **SSE 스트리밍 영속 세션**: 전체 메시지 이력, 도구 호출 표시, 작업 시간 타이머, 새로고침·연결 끊김 후 상태 복구(`Recovering state`)를 지원합니다.
- **Plan / Build 모드**: 먼저 계획을 세우고 검토하는 Plan과 바로 수정을 실행하는 Build를 전환할 수 있습니다.
- **Goal 모드(자율 루프)**: 명시적 `deny` 규칙을 제외한 권한 요청을 자동 승인하고, 모델 기반 **Goal Verifier**(`createDeliveryGoalVerifier`)가 완료 조건을 검증합니다. 미달성이나 복구 가능한 오류는 `session.recovery.pending`을 통해 자동으로 재개됩니다.
- **대화 주변의 내장 도구**:
  - 브라우저 내장 **터미널**(xterm.js + 허용 목록 인터프리터 + 가상 루트 경로 샌드박스)
  - **Monaco 코드 에디터**와 `dinghai-diff-viewer` 기반 diff 및 버전 이력
  - 청크 분할 업로드(`Idempotency-Key` + `x-chunk-sha256` 검증), CSV 샘플링 파싱, 대용량 파일용 `attachment_search` / `attachment_read` 도구
  - 입력창에서 모델 전환, 권한 설정(`Ask every time` 등), 세션 공유 링크(`Shared links`), 세션 보관(`Archive`, `/sessions/archive`)
  - 독립적인 **Sessions(세션 모드)** 페이지(`/sessions`)에서 프로젝트를 넘나드는 Q&A와 장기 메인 세션 이용 가능

### 3. 딜리버리 파이프라인·리뷰·증거
- 고정된 단계 순서: 라운드 생성 시 `requirement` v1(`APPROVED`)이 자동 생성되고, 이후 `prd` → `openspec` → `development` → `testing` → `deployment` 순서로 진행됩니다.
- 이전 단계에 `APPROVED` 산출물이 있을 때만 다음 단계를 생성할 수 있습니다. 리뷰는 명시적인 사람의 게이트이며 낙관적 락 버전 검증과 `Idempotency-Key` 멱등성을 지원합니다.
- 테스트와 배포는 서버 측 허용 목록 명령만 실행합니다. 배포 산출물은 `.delivery-runs/{roundId}`에 복사되고 파일 헬스 체크로 검증됩니다.

### 4. 워크스페이스 버전·diff·복구
- Git에 의존하지 않는 버전 스냅샷(`v1` 기준선 + 설정 가능한 보관 상한)을 제공하며, 내부에는 콘텐츠 주소 방식의 manifest/blob 스토리지를 사용합니다.
- Dinghai 파일 스토리지로 비동기 동기화, 동기화 상태 패널, 스냅샷 diff 비교, 복원, 시작 시 디스크 복구 점검을 지원합니다.
- RPO와 복구 운영 가이드는 [`docs/operations/workspace-versioning-recovery.md`](docs/operations/workspace-versioning-recovery.md)를 참고하세요.

### 5. 거버넌스가 적용된 기능 마켓플레이스
- **모델 마켓플레이스**: OpenAI 호환 텍스트 / 멀티모달 모델을 등록하고 컨텍스트 길이, 최대 출력, 기능 태그를 설정합니다. 실시간 연결 테스트(**Probe**)와 플랫폼 중앙 API 키 암호화 관리(`NEXUM_MODEL_CREDENTIAL_KEY`)를 제공합니다. 승인된 글로벌 모델은 서버 측에서 Nexum Runtime으로 동기화되며 해당 API는 브라우저에 노출되지 않습니다.
- **Skill 마켓플레이스**: `SKILL.md`가 들어 있는 ZIP을 업로드합니다(제한: 압축 100 MB / 해제 후 500 MB / 최대 2,000개 항목, 안전하지 않은 경로 거부). 흐름: `검토 대기` → 승인 → 활성화 → 게시(Runtime 글로벌 반영 가능). 활성화된 동명 Skill은 덮어쓸 수 없습니다.
- **MCP 마켓플레이스**: MCP 도구 서비스(STDIO 등)를 전송 방식과 스코프 정보와 함께 등록·검토합니다. Runtime은 보호된 `active-config` API에서 승인된 글로벌 MCP를 동기화하며, 연결 실패 시 last-known-good 세트를 유지합니다.
- **Prompt / 시나리오 템플릿 마켓플레이스**: Prompt를 만들고 버전 관리하며 검토·게시 후 Prompt + Skill을 묶어 재사용 가능한 커스텀 시나리오로 배포할 수 있습니다.

### 6. 엔터프라이즈 거버넌스와 보안
- **조직 및 RBAC**: 부서, 사용자, 역할, 세분화된 메뉴 권한(`platform-admin`, 프로젝트, 세션, 마켓플레이스, 감사 등)을 관리하고 라우트와 낸비게이션을 권한별로 필터링합니다.
- **강화된 로그인**: SVG 캡차(시도 횟수 제한), RSA 비밀번호 암호화 전송(`NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY`), 로그인 속도 제한, 단기 Access Token + HttpOnly Refresh Cookie(`Remember me` 선택 시 7일 유지).
- **감사 및 Token 분석**: `traceId`가 포함된 작업 감사 로그와 프로젝트별 Token 소비 랭킹(일 / 월 / 년).
- **Git 자격 증명**: 사용자별 프라이빗 저장소 클론용 Git 자격 증명을 관리합니다(계정 설정 → Git 자격 증명).
- **글 공유**: 생성된 문서를 서명된 공개 미리보기 링크로 공유합니다(`/share/articles/:token`).
- **UI 다국어**: 웹 UI 자체는 상단 헤더에서 **중국어(中文)**와 **영어(English)**를 전환할 수 있습니다.

---

## 화면 스크린샷 <a id="screenshots"></a>

아래 스크린샷과 화면 녹화는 로컬에서 실제로 실행 중인 풀 스택(Spring Boot `dev` + Nexum Runtime + Vue 3 프론트엔드)에서 촬영한 것입니다. GIF는 문서 안에서 자동 재생되며, 각 GIF 아래의 MP4 링크를 누르면 더 부드러운 고프레임 버전을 볼 수 있습니다.

### 화면 녹화 데모

**1. 시나리오 기반 새 프로젝트 마법사 — 시나리오를 전환하면 리소스 설정 영역(코드 소스 3종 ↔ Prompt + Skill 조합)이 동적으로 바뀝니다(실제 생성 제출은 하지 않음):**

![새 프로젝트 마법사 데모(GIF)](docs/screenshots/demos/demo-wizard.gif)

[▶ 더 부드러운 MP4 영상 보기(약 18초)](docs/screenshots/demos/demo-wizard.mp4)

**2. 클라우드 세션 워크벤치 — 내장 샌드박스 터미널에서 허용 명령(`help`, `ls`, `pwd`)을 실행하고 Monaco 워크스페이스 에디터와 버전 타임라인을 여는 과정:**

![세션 워크벤치 터미널·에디터 데모(GIF)](docs/screenshots/demos/demo-workbench.gif)

[▶ 더 부드러운 MP4 영상 보기(약 20초)](docs/screenshots/demos/demo-workbench.mp4)

**3. 거버넌스 마켓플레이스 — 모델 실시간 연결 테스트와 지연 알림, `New model` 드로어, Prompt 검토 탭 전환:**

![모델·Prompt 마켓 데모(GIF)](docs/screenshots/demos/demo-market.gif)

[▶ 더 부드러운 MP4 영상 보기(약 17초)](docs/screenshots/demos/demo-market.mp4)

### 정적 스크린샷

아래 이미지는 로컬에서 실제로 실행 중인 풀 스택(Spring Boot `dev` + Nexum Runtime + Vue 3 프론트엔드)을 캡처한 실제 화면입니다(정적 목업이 아님).

| 로그인 화면(CloudDesk / 云工位) | 대시보드 |
|---|---|
| ![로그인](docs/screenshots/login.png) | ![대시보드](docs/screenshots/dashboard.png) |

**새 프로젝트 마법사 — 작업 시나리오와 코드 소스(Git / 폴더 / 빈 디렉터리) 선택:**

![새 프로젝트 시나리오 선택](docs/screenshots/project-create.png)

**클라우드 세션 워크벤치 — 영속화된 Agent 대화, 브랜치 정보, Plan/Build·Goal 모드, 모델 선택, 터미널·에디터 진입점:**

![클라우드 세션 워크벤치](docs/screenshots/session-workbench.png)

**프로젝트 목록 및 모델 마켓플레이스(중앙 모델 관리 + 연결 테스트):**

| 프로젝트 목록 | 모델 마켓플레이스 |
|---|---|
| ![프로젝트](docs/screenshots/projects.png) | ![모델 마켓](docs/screenshots/model-marketplace.png) |

**거버넌스 마켓플레이스 — MCP와 Prompt(검토·버전·스코프 관리):**

| MCP 마켓플레이스 | Prompt 마켓플레이스 |
|---|---|
| ![MCP](docs/screenshots/mcp-marketplace.png) | ![Prompt](docs/screenshots/prompt-marketplace.png) |

도메인 모델 및 저장 경계 개요(비즈니스 DB vs. Runtime 세션 스토어 vs. 플랫폼 파일 시스템):

![도메인 관계도](docs/product/assets/domain-relations.png)

---

## 사용 방법(사용자 워크플로우) <a id="usage"></a>

1. **로그인**: 브라우저에서 `http://localhost:11112/login`을 열고 관리자가 발급한 계정(로컬 `dev`/`poc` 기본값: `admin` / `Thing@123456`)과 캡차를 입력합니다. 필요하면 상단 헤더에서 UI 언어를 중국어/영어로 바꿀 수 있습니다.
2. **모델 설정(관리자)**: **Marketplace → Models → New model**로 이동합니다:
   - OpenAI 호환 Base URL, 모델 이름/ID, API 키를 입력합니다.
   - **Probe**를 눌러 연결을 확인한 뒤 활성화합니다. 승인된 글로벌 모델은 자동으로(또는 세션 생성 전에) Nexum Runtime에 동기화되며, 이후 브라우저는 원본 API 키를 보지 않습니다.
3. **(선택) 공통 기능 준비**: 각 마켓플레이스에서 Skill(`SKILL.md` 포함 ZIP), MCP 설정, Prompt, 시나리오 템플릿을 등록합니다. 업로드 직후에는 `검토 대기` 상태이며 관리자가 승인·활성화해야 사용할 수 있습니다.
4. **프로젝트 생성**: 우측 상단 **New project**(`/projects/new`)를 클릭합니다:
   - 시나리오 선택: `Code delivery`(단계 게이트 파이프라인), `AI Q&A`(자료 기반 지속적 Q&A), `Custom scenario`.
   - 코드 소스 선택: 원격 Git 저장소(본인의 **Git 자격 증명** 사용), 서버의 기존 폴더, 또는 새 빈 디렉터리.
   - 이름과 설명을 입력하고 제출하면 프로젝트·첫 워크스페이스·연결된 세션 초기화가 한 번에 완료되고 바로 세션으로 진입합니다.
5. **추가 워크스페이스·자료 준비**: 프로젝트 카드의 **New workspace**로 추가 생성하거나 기존 브랜치를 Fork할 수 있고, **Project materials(프로젝트 자료실)**에서 참고 자료를 업로드할 수 있습니다.
6. **세션에서 작업**: 워크스페이스 세션(`/workspaces/:id/session`) 또는 상단 **Sessions**(`/sessions`)를 엽니다:
   - **Plan / Build**로 「계획 먼저 확인 / 바로 실행」을 전환하거나 **Goal mode**를 켜서 여러 단계의 자율 실행과 자동 검수를 진행합니다.
   - 입력창 툴 바에서 모델(예: `deepseek-v4-pro`)과 권한 정책(매번 확인 / 전체 접근)을 바꿀 수 있습니다.
   - 워크벤치 상단의 **터미널(终端)** 또는 **Editor**를 눌러 허용된 명령을 실행하거나 파일과 diff를 직접 확인·수정합니다.
7. **딜리버리 라운드와 산출물 리뷰(코드 딜리버리)**:
   - 요구사항 자료를 넣어 딜리버리 라운드를 만들고 `PRD → OpenSpec → development → testing → deployment` 순서로 각 단계 산출물을 생성합니다.
   - 산출물/딜리버리 패널에서 리뷰합니다: **승인**하면 다음 단계가 열리고, **반려(코멘트 작성)**하면 AI가 같은 단계에서 버전을 올려 다시 생성합니다.
   - UI(또는 `POST /api/v1/deliveries/{roundId}/testing/run`, `/deployment/run`)에서 테스트와 배포를 실행하고 로그와 실행 증거를 확인한 뒤 최종 검수합니다.
8. **버전 보호·공유·보관**:
   - 버전 페이지(`/workspaces/:id/versions`)에서 스냅샷 생성, diff 비교, 복원을 할 수 있습니다.
   - **Shared links**로 세션 공유 링크를 만들거나 **Archive session**으로 끝난 대화를 `/sessions/archive`로 이동할 수 있습니다.
9. **사용량과 감사 확인**: **Audit Logs → Token Ranking**에서 프로젝트별·기간별 Token 소비량을 보고, **Audit Logs**에서 작업 이력을 추적합니다.

---

## 시스템 아키텍처 <a id="architecture"></a>

```text
┌───────────────────────────────────────────────────────────────────────┐
│ 브라우저(Vue 3 + TypeScript + Vite + Pinia + Element Plus, PWA 지원)     │
│  - Runtime 토큰도, 모델 원본 API 키도 보유하지 않음                      │
│  - Spring Boot `/api/v1`(REST + SSE 프록시)만 호출                       │
└───────────────────────────────┬───────────────────────────────────────┘
                                │ HTTP / SSE(Bearer 액세스 토큰)
                                ▼
┌───────────────────────────────────────────────────────────────────────┐
│ Spring Boot 3.5 비즈니스 백엔드(Java 21, 포트 8080)                     │
│  - 인증(JWT + 리프레시 쿠키 + 캡차 + RSA), RBAC, 조직·역할 권한         │
│  - 프로젝트, 워크스페이스, 자료, 세션, 딜리버리 라운드                  │
│  - 산출물 리뷰(낙관적 락), 통제된 테스트/배포 증거 관리                 │
│  - Skill / MCP / Prompt / 모델 / 시나리오 마켓(검토 플로우)             │
│  - 워크스페이스 스냅샷 & Dinghai 파일 스토리지 동기화, 감사, Token 집계│
│  - 라운드 범위 Nexum Bridge(서버 측에서 NEXUM_BRIDGE_TOKEN 주입)        │
└───────────────┬───────────────────────────────┬───────────────────────┘
                │ JDBC / JPA / Flyway           │ 내부 HTTP + SSE 브리지
                ▼                               ▼(127.0.0.1:4317, 루프백 전용)
┌──────────────────────────────┐  ┌─────────────────────────────────────┐
│ 비즈니스 데이터베이스        │  │ Nexum Runtime(Bun >= 1.4.4,          │
│  - PostgreSQL(dev / prod)    │  │ nexum-ai 1.4.0, 루프백만 리슨)        │
│  - SQLite(`poc` 프로파일)    │  │  - OpenAI 호환 모델 포트             │
└──────────────────────────────┘  │  - 플러그인: token-usage(사용량 전송)│
                                  │    + requirement-orchestration 루프  │
┌──────────────────────────────┐  │  - Goal 검증기 및 GoalRun 자동 복구   │
│ PostgreSQL(`nexum_*` 테이블) │◄─┤  - 플랫폼 active-config API에서      │
│  - Runtime 세션, 메시지,     │  │    모델·글로벌 MCP 동기화            │
│    이벤트, 실행·멱등 레코드  │  │  - 자체 `nexum_*` 테이블만 쓰기/읽기  │
└──────────────────────────────┘  └─────────────────────────────────────┘
                                   (dev/prod에서는 Runtime과 Spring이
                                    같은 PostgreSQL을 공유해야 함)
┌───────────────────────────────────────────────────────────────────────┐
│ 서버 파일 시스템 및 로컬 오브젝트 스토리지(기본 루트 `runtime/`)         │
│  - workspaces/  skill-files/  workspace-version-blobs/  data/  logs/   │
│  - `.delivery-runs/{roundId}` 배포 패키지                               │
└───────────────────────────────────────────────────────────────────────┘
```

핵심 설계 원칙:
- **데이터베이스 동일성 보장**: `dev`/`prod`에서 Spring Boot와 Nexum Runtime은 같은 PostgreSQL을 가리켜 Runtime이 플랫폼의 세션 바인딩을 읽을 수 있어야 합니다. `start-local-runtime.sh`와 Runtime 시작 단계는 호스트·포트·DB 이름 일치를 검사하며, 다르면 포트를 열지 않고 시작을 거부합니다.
- **테이블 소유권 분리**: Runtime은 자체 `nexum_*` 테이블만 관리하고, 비즈니스 데이터는 Spring Boot 테이블이 보관합니다. 플랫폼 스키마는 Flyway로 마이그레이션합니다.
- **일관성 3요소**: 생성·실행 엔드포인트의 멱등성 키(`Idempotency-Key`), 리뷰 시 낙관적 락 버전 검증, 비즈니스 DB와 Runtime 상태를 맞추는 세션 바인딩 대사(reconciliation).
- **Runtime은 내부 전용**: 브라우저는 `4317` 포트를 직접 호출하지 않으며, 모든 Runtime 트래픽은 인증된 Spring Bridge를 거칩니다.

---

## 기술 스택 <a id="stack"></a>

| 계층 | 사용 기술 |
|---|---|
| 프론트엔드 | Vue 3.5, TypeScript 6, Vite 8, Pinia 4, Vue Router, Element Plus 2.14, SCSS |
| 브라우저 에디터·파서 | Monaco Editor 0.58, xterm.js 6, `dinghai-diff-viewer`, `nexum-ai` ChatSurface, PDF.js, Mammoth(docx), SheetJS(xlsx) |
| 프론트엔드 빌드 | `vite-plugin-pwa`, Vitest(단위 테스트), Playwright(E2E) |
| 비즈니스 백엔드 | Spring Boot 3.5.7, Java 21, Spring Security, Spring Data JPA, Flyway, Actuator, Maven |
| 스토리지 | PostgreSQL(dev/prod 비즈니스 DB + Runtime 영속화), SQLite(`poc` 모드, 테스트는 H2), Dinghai File Storage(기본 `local` 프로바이더) |
| Agent Runtime | Bun >= 1.4.4, `nexum-ai@1.4.0`, OpenAI 호환 모델 게이트웨이, MCP(Model Context Protocol) |

---

## 빠른 시작(로컬 배포) <a id="quickstart"></a>

### 사전 요구 사항

- **JDK 21+** 및 **Maven 3.8+**
- **Node.js 22.12+**(또는 >= 20.19, 메인테이너는 Node 24 LTS 사용) 및 npm
- **Bun >= 1.4.4**(`nexum-runtime`의 `nexum-ai@1.4.0`이 요구)
- **PostgreSQL 15+**(전체 Agent 세션에 필요, `nexum_craft` 같은 빈 DB를 미리 생성). 비즈니스 DB에 PostgreSQL 없이 간단히 확인하려면 아래 [SQLite POC 모드](#quickstart-poc)를 참고하세요.

### 방법 A: 풀 로컬 스택(PostgreSQL + Runtime + Spring Boot + 프론트엔드) <a id="quickstart-full"></a>

**3개 프로세스**를 실행합니다: Spring Boot(`:8080`), Nexum Runtime(`127.0.0.1:4317`), Vite 개발 서버(`:11112`).

#### 1. 환경 변수와 토큰 준비

아래 값을 Git 관리 밖의 로컬 env 파일에 두거나 셸에 export하세요. 실제 토큰과 키를 커밋하지 마세요.

```bash
# 플랫폼 식별자와 데이터베이스(Spring과 Runtime이 같은 PostgreSQL을 가리켜야 함)
export NEXUM_PLATFORM_ID='company-demo'
export DB_NAME='nexum_craft'
export DB_USER='nexum_craft'
export DB_PASSWORD='CHANGE_ME_DB_PASSWORD'
export SPRING_DATASOURCE_URL="jdbc:postgresql://127.0.0.1:5432/${DB_NAME}"
export SPRING_DATASOURCE_USERNAME="$DB_USER"
export SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD"
export NEXUM_DATABASE_URL="postgresql://${DB_USER}:${DB_PASSWORD}@127.0.0.1:5432/${DB_NAME}"

# Runtime 브리지 토큰: NEXUM_AUTH_TOKEN(Runtime)과 NEXUM_BRIDGE_TOKEN(Spring)이 정확히 같아야 함
export NEXUM_AUTH_TOKEN='local-runtime-token-change-me'
export NEXUM_BRIDGE_TOKEN="$NEXUM_AUTH_TOKEN"
export NEXUM_PORT=4317
export NEXUM_HOST=127.0.0.1

# 선택: Runtime 부트스트랩 모델(생략 가능 — 모델 마켓에서 설정한 모델이 세션 생성 전에 동기화됨)
export NEXUM_MODEL_ID='poc-model'
export NEXUM_MODEL_BASE_URL='https://api.openai.com/v1'   # 임의의 OpenAI 호환 /v1 엔드포인트
export NEXUM_MODEL_NAME='your-model-name'
export NEXUM_MODEL_API_KEY='your-model-api-key'

# 선택: 로컬 스토리지 루트(생략 시 <저장소>/runtime/... 으로 해석)
export NEXUM_RUNTIME_ROOT="$(pwd)/runtime"
```

> DB 일치 검증: `start-local-runtime.sh`는 `SPRING_DATASOURCE_URL`과 `NEXUM_DATABASE_URL`의 호스트·포트·DB 이름을 비교하고, Runtime도 시작 전에 `NEXUM_PLATFORM_DATABASE_URL`을 검증합니다. 또한 `NEXUM_BRIDGE_TOKEN`은 비워둘 수 없습니다. 누락되거나 공백만 있으면 Spring Boot가 시작 단계에서 설정 로딩을 거부합니다.

#### 2. Spring Boot 백엔드 시작(`dev` 프로파일, 포트 `8080`)

```bash
# 터미널 1(저장소 루트에서 실행)
export SPRING_PROFILES_ACTIVE=dev
export SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD NEXUM_PLATFORM_ID
export NEXUM_BRIDGE_TOKEN
mvn -f backend/pom.xml spring-boot:run
```

- Flyway가 자동으로 마이그레이션을 적용합니다.
- `dev` 프로파일은 기본 관리자를 생성합니다: 아이디 `admin`, 비밀번호 `Thing@123456`(`NEXUM_AUTH_ADMIN_PASSWORD`로 변경 가능, 로컬 개발 외 환경에서는 즉시 변경하세요).
- 헬스 체크: `curl http://127.0.0.1:8080/actuator/health` → `{"status":"UP"}`.

#### 3. Nexum Runtime 시작(Bun, 포트 `4317`)

```bash
# 터미널 2(저장소 루트에서, 위와 같은 환경 변수를 export한 상태로 실행)
cd nexum-runtime
npm ci
npm ls nexum-ai --depth=0   # 정확히 하나의 nexum-ai@1.4.0만 표시되어야 함
cd ..
./scripts/start-local-runtime.sh
```

- `start-local-runtime.sh`는 플랫폼 API 주소를 `http://127.0.0.1:8080`으로 지정하고 Spring의 DB URL을 전달해 일치 여부를 검증합니다.
- Runtime은 `127.0.0.1:4317`(루프백 전용)에서만 리슨합니다. 외부에 공개하거나 브라우저에서 직접 호출하지 마세요.
- Token 사용량 전송(선택): `NEXUM_USAGE_SINK_URL=http://127.0.0.1:8080/api/internal/nexum/token-usage`와 `NEXUM_USAGE_SINK_TOKEN=$NEXUM_BRIDGE_TOKEN`을 설정합니다(Spring의 `nexum.bridge.sink-token` 기본값은 `NEXUM_BRIDGE_TOKEN`).

#### 4. 프론트엔드 시작(Vite, 포트 `11112`)

```bash
# 터미널 3(저장소 루트에서 실행)
cd frontend
npm ci
# 기본 VITE_API_MODE=http, /api는 http://localhost:8080으로 프록시됨
npm run dev
```

브라우저에서 `http://localhost:11112`를 엽니다. Vite는 `/api`를 `VITE_DEV_API_ORIGIN`(기본 `http://localhost:8080`)으로 프록시합니다.

### 방법 B: Spring Boot SQLite POC 모드(비즈니스 DB에 PostgreSQL 불필요) <a id="quickstart-poc"></a>

PostgreSQL 없이 Spring 측 **모델 → 프로젝트 → 워크스페이스 → 워크벤치 → 코딩 / 딜리버리 API** 최소 루프만 확인하고 싶을 때:

```bash
SPRING_PROFILES_ACTIVE=poc mvn -f backend/pom.xml spring-boot:run
# 이후 위 4단계와 같이 프론트엔드 시작(cd frontend && npm ci && npm run dev)
```

- 비즈니스 데이터는 기본적으로 저장소 루트 `runtime/nexum-craft.sqlite`에, 워크스페이스 파일은 `runtime/workspaces`에, Skill 파일은 `runtime/skill-files`에 저장됩니다. `runtime/`을 삭제하면 로컬 POC 데이터를 모두 지울 수 있습니다.
- `poc`의 기본 관리자도 `admin` / `Thing@123456`이며 Actuator 관리 포트는 `127.0.0.1:8081`입니다.
- `poc`는 SQLite 정합성을 위해 Hikari 풀을 단일 연결로 제한하므로 로컬 검증용이며 프로덕션 동시성 구성이 아닙니다.
- **참고**: 독립 실행형 Nexum Runtime 자체는 세션 저장을 위해 PostgreSQL(`NEXUM_DATABASE_URL`)이 필요합니다. SQLite `poc`로 없애는 것은 Spring 비즈니스 DB의 PostgreSQL 의존성뿐이며, 실제 Nexum Agent 대화를 연결하려면 Runtime용 PostgreSQL이 필요합니다. Git worktree에서 실행할 때는 `NEXUM_RUNTIME_ROOT`를 메인 저장소 `runtime/`의 절대 경로로 명시하는 것이 좋습니다.

---

## 환경 변수 및 설정 레퍼런스 <a id="config"></a>

주요 환경 변수(전체 템플릿은 [`.env.example`](.env.example) 참고):

| 변수 | 기본값 / 적용 프로파일 | 설명 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev`(PostgreSQL), `poc`(SQLite), `prod`(프로덕션 강화), `test`(H2) |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | dev/prod 필수 | 비즈니스 DB JDBC 접속 정보 |
| `NEXUM_PLATFORM_ID` | poc 기본 `poc-platform` | 플랫폼 논리 식별자(테넌트 격리 경계) |
| `NEXUM_RUNTIME_ROOT` | `<repo>/runtime` | 워크스페이스, Skill, 버전 blob, 로그 루트 디렉터리 |
| `NEXUM_WORKSPACE_ROOT` | `${NEXUM_RUNTIME_ROOT}/workspaces` | 워크스페이스 물리적 루트 |
| `NEXUM_SKILL_STORAGE_ROOT` | `${NEXUM_RUNTIME_ROOT}/skill-files` | Skill ZIP 로컬 저장 경로 |
| `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT` | `${NEXUM_RUNTIME_ROOT}/workspace-version-blobs` | 스냅샷 콘텐츠 주소형 blob 저장 경로 |
| `NEXUM_AUTH_ADMIN_USERNAME` / `NEXUM_AUTH_ADMIN_PASSWORD` | dev/poc 기본 `admin` / `Thing@123456`, **prod는 비밀번호 필수** | 초기 관리자 부트스트랩. prod에서 미설정 시 시작 실패 |
| `NEXUM_BRIDGE_TOKEN` | **필수(공백 불가)** | Spring → Runtime 브리지 토큰 |
| `NEXUM_AUTH_TOKEN` | Runtime 필수 | Runtime Bearer 토큰. 로컬 브리지에서는 `NEXUM_BRIDGE_TOKEN`과 동일해야 함 |
| `NEXUM_DATABASE_URL` | Runtime 필수 | Runtime PostgreSQL URL(`postgresql://user:pass@host:5432/db`) |
| `NEXUM_HOST` / `NEXUM_PORT` | `127.0.0.1` / 필수 | Runtime 바인드 주소와 포트(로컬 예시는 `4317`) |
| `NEXUM_MODEL_ID` / `NEXUM_MODEL_BASE_URL` / `NEXUM_MODEL_NAME` / `NEXUM_MODEL_API_KEY` | 선택 부트스트랩 | Runtime 시작 시 초기 모델. 생략하고 Spring 모델 마켓에서 동기화 가능 |
| `NEXUM_MODEL_CREDENTIAL_KEY` | dev/poc 로컬 기본값 | 저장된 모델 키 암호화 키 — 프로덕션에서 반드시 변경 |
| `NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY` | 로컬 선택 | 로그인 비밀번호 복호화용 PKCS#8 Base64 RSA 개인 키 |
| `NEXUM_ARTICLE_SHARE_TOKEN_KEY` | 로컬 기본값 | 공개 글 공유 링크 서명 키 — 프로덕션에서 반드시 변경 |
| `NEXUM_ATTACHMENT_ROOT` / `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES` | 기본 상한 `100 MiB` | 첨부 파일 캐시 위치와 단일 파일 크기 제한(청크는 `8 MiB`) |
| `NEXUM_USAGE_SINK_URL` / `NEXUM_USAGE_SINK_TOKEN` | 선택 | Runtime Token 사용량 플러그인 전송 URL과 토큰 |
| `VITE_API_MODE` / `VITE_DEV_API_ORIGIN` | `http` / `http://localhost:8080` | 프론트 API 모드와 Vite `/api` 프록시 대상(화면 개발 시 `mock` 선택 가능) |
| `MANAGEMENT_SERVER_ADDRESS` / `MANAGEMENT_SERVER_PORT` | prod 기본 `127.0.0.1` / `8081` | Actuator 관리 바인드 주소(프로덕션은 루프백 유지) |

---

## 딜리버리 POC 및 파이프라인 규칙 <a id="delivery"></a>

딜리버리 모듈은 REST `/api/v1` 위에 **「요구사항 자료 → PRD → OpenSpec → 개발 → 테스트 → 배포 검수」** 를 모델링합니다:

1. **라운드 생성**: `Idempotency-Key` 헤더와 `{ "title", "content" }`를 담아 `POST /api/v1/workspaces/{workspaceId}/deliveries` 호출. 워크스페이스당 원본 자료는 하나뿐이며 같은 내용은 멱등, 다른 내용은 `409`를 반환합니다. 생성 시 `requirement` v1(`APPROVED`)이 자동 생성됩니다.
2. **단계 산출물 생성**: `{ "stage": "prd", "content": "..." }`를 보내 `POST /api/v1/deliveries/{roundId}/artifacts` 호출. 단계는 엄격히 `requirement`, `prd`, `openspec`, `development`, `testing`, `deployment` 순서입니다. 새 산출물은 `PENDING_REVIEW`가 되며, 반려 후 재생성하면 `version`이 증가하고 `previousArtifactId`로 이전 버전과 연결됩니다.
3. **산출물 리뷰**: `{ "version", "approved", "comment" }`를 보내 `POST /api/v1/deliveries/{roundId}/artifacts/{stage}/review` 호출. 이미 리뷰된 버전은 덮어쓰거나 재리뷰할 수 없습니다(`409 DELIVERY_INVALID_STATE`).
4. **테스트 및 배포 실행**:
   - `POST /api/v1/deliveries/{roundId}/testing/run`
   - `POST /api/v1/deliveries/{roundId}/deployment/run`
   - 클라이언트가 임의의 명령 문자열을 넘길 수 없습니다. POC는 고정 명령만 실행합니다: 백엔드 `mvn test` / `mvn package -DskipTests`, 프론트엔드 `npm run test:unit` / `npm run build`.
   - 배포는 백엔드 jar, 프론트엔드 `dist`, manifest를 `.delivery-runs/{roundId}`로 복사하고 파일 헬스 체크를 통과해야 deployment execution을 `SUCCEEDED`로 표시합니다.
- **권한 및 테넌트 경계**: 모든 딜리버리 API는 로그인과 `menu:projects` 권한을 요구합니다. `platformId`는 항상 인증 주체에서 추출하며 클라이언트 입력을 받지 않습니다.

전체 API 명세는 [`apis/delivery.md`](apis/delivery.md)를 참고하세요.

---

## 빌드·테스트·스모크 검증 <a id="testing"></a>

```bash
# 백엔드(독립 H2 인메모리 DB + test 프로파일 사용, dev/prod DB에 접속하지 않음)
mvn -f backend/pom.xml test
mvn -f backend/pom.xml package

# 프론트엔드
cd frontend
npm run typecheck          # vue-tsc --noEmit
npm run test:unit          # vitest run
npm run build              # 타입 체크 + 프로덕션 빌드(frontend/dist)
npm run test:e2e           # Playwright E2E

# Nexum Runtime
cd nexum-runtime
npm run typecheck          # tsc --noEmit
npm test                   # bun test
```

E2E POC 스모크 스크립트(연결 가능한 PostgreSQL을 가리키는 `NEXUM_DATABASE_URL` 필요):

```bash
NEXUM_DATABASE_URL='postgresql://user:pass@127.0.0.1:5432/nexum_craft' ./scripts/delivery-poc-smoke.sh
```

스크립트는 테스트 모델이 바인딩된 Nexum Runtime을 띄워 인증, Capabilities, 세션과 PostgreSQL 복구를 검증한 뒤 Spring/H2 딜리버리 폐쇄 루프와 프론트엔드 프로덕션 빌드를 수행합니다.

---

## 저장소 디렉터리 구조 <a id="layout"></a>

```text
.
├── backend/                 # Spring Boot 3.5(Java 21) 비즈니스 플랫폼, Flyway 마이그레이션, 딜리버리와 RBAC
├── frontend/                # Vue 3 + Vite + TypeScript SPA(CloudDesk UI, 마켓플레이스, 세션 워크벤치)
├── nexum-runtime/           # 독립 Bun + nexum-ai Runtime(루프백 HTTP/SSE, 플러그인, 영속화)
├── scripts/                 # start-local-runtime.sh, delivery-poc-smoke.sh, 브라우저 진단 스크립트
├── apis/                    # 모듈별 REST API 명세(인증, 딜리버리, 모델, Skill, MCP 등 18개 모듈)
├── docs/
│   ├── product/             # 제품 설계 문서와 아키텍처 / 도메인 다이어그램
│   ├── operations/          # 배포, TLS, 워크스페이스 버전 관리 및 재해 복구 운영 Runbook
│   ├── screenshots/         # README 실제 화면 스크린샷
│   └── nexum-runtime-springboot-protocol.md
├── openspec/                # OpenSpec 변경 제안과 명세
├── runtime/                 # 로컬 실행 데이터(gitignore 대상: SQLite, 워크스페이스, Skill 파일, 로그)
├── .env.example             # 환경 변수 템플릿
└── README*.md               # 다국어 README(기본은 영어)
```

---

## 문서 안내 <a id="docs"></a>

| 문서 | 내용 |
|---|---|
| [`docs/product/README.md`](docs/product/README.md) | 제품 포지셔닝, 시나리오 템플릿 체계, 3슬롯 워크벤치 셸, 라이프사이클 설계 |
| [`docs/product/01-scenarios-and-interaction.md`](docs/product/01-scenarios-and-interaction.md) | 시나리오별 상호작용 상세와 프로토타입 그림 |
| [`docs/nexum-runtime-springboot-protocol.md`](docs/nexum-runtime-springboot-protocol.md) | Spring Boot ↔ Nexum Runtime 브리지 프로토콜 |
| [`nexum-runtime/README.md`](nexum-runtime/README.md) | Runtime 환경 변수, Goal 모드 검증·복구, 첨부 파일 구조, `nexum-ai` 업그레이드 주의사항 |
| [`backend/README.md`](backend/README.md) | 백엔드 프로파일, 프로덕션 시작 요건, Skill ZIP 검증 규칙 |
| [`apis/delivery.md`](apis/delivery.md) · [`apis/auth.md`](apis/auth.md) · [`apis/model-management.md`](apis/model-management.md) | 모듈별 API 계약(전체 18개 모듈은 `apis/` 디렉터리 참고) |
| [`docs/operations/workspace-versioning-recovery.md`](docs/operations/workspace-versioning-recovery.md) | 워크스페이스 스냅샷 저장, RPO 및 복구 절차 |
| [`docs/operations/physical-machine-deployment.md`](docs/operations/physical-machine-deployment.md) | 물리 서버 / 베어메탈 배포 가이드 |

---

## 보안 및 프로덕션 체크리스트 <a id="security"></a>

- 프로덕션에서는 `SPRING_PROFILES_ACTIVE=prod`를 설정하고 Secret 관리 시스템에서 `NEXUM_AUTH_ADMIN_PASSWORD`를 주입하세요. 프로덕션은 이 값이 없으면 **시작되지 않으며** 기본 비밀번호도 없습니다.
- `NEXUM_BRIDGE_TOKEN`, `NEXUM_AUTH_TOKEN`, `NEXUM_MODEL_CREDENTIAL_KEY`, `NEXUM_ARTICLE_SHARE_TOKEN_KEY`, Dinghai 서명 키, `NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY`에 강력한 난수 값을 설정하세요. 로컬 브리지에서는 `NEXUM_BRIDGE_TOKEN == NEXUM_AUTH_TOKEN`을 유지합니다.
- Nexum Runtime은 `127.0.0.1`(또는 방화벽으로 보호된 내부 네트워크)에만 바인딩하고 `4317` 포트를 브라우저에 노출하지 마세요.
- 프로덕션 Actuator 관리 엔드포인트는 `127.0.0.1:8081`로 유지하고, 원격 진단이 필요할 때만 통제된 운영 프록시를 통해 노출한 뒤 진단이 끝나면 로그 레벨을 원복하세요.
- `.env`, 실제 API 키, DB 비밀번호, 토큰을 저장소에 커밋하지 마세요. `VITE_*` 변수에도 비밀 값을 넣지 마세요(`VITE_` 접두사 값은 모두 브라우저 번들에 포함됩니다).
- 프로덕션에서는 `NEXUM_RUNTIME_ROOT`(와 `NEXUM_ATTACHMENT_ROOT`)를 영속적이며 백업되는 볼륨으로 지정하세요.

---

[English](README.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | **한국어**
