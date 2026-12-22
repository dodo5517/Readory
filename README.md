# Readory

> Readory (Reading + Memory)  
> 아이폰 단축어로 책의 문장과 감상을 남기고, 여러 ebook 앱의 독서 기록을 한곳에 모으는 셀프호스팅 독서 기록 서비스

**기간:** 2025.07.28 ~ 현재 (초기 개발 후 지속적 유지보수 중)  
**개인 프로젝트**

아이폰 단축어 소개: [블로그 글](https://dodo5517.tistory.com/173)  
통합 전 프론트엔드 PR 기록: [readory-front](https://github.com/dodo5517/readory-front/pulls?q=is%3Apr) (보관된 레포)

공개 데모는 운영하지 않습니다. 직접 서버에 올려서 쓰는 방법은 [셀프호스팅](#셀프호스팅)을 참고하세요.

---

## 화면 미리보기

**Desktop**

<img src="https://github.com/user-attachments/assets/03403272-2886-44d4-b150-debcb011182d" width="32%"> <img src="https://github.com/user-attachments/assets/25cd8593-7297-4148-81f8-3553dd9986f1" width="32%"> <img src="https://github.com/user-attachments/assets/049eb8a9-7933-4bd8-96aa-80a5b79f595c" width="32%">

**Mobile**

<img src="https://github.com/user-attachments/assets/4c785920-43e6-49fa-975f-60c4fa65c862" width="24%"> <img src="https://github.com/user-attachments/assets/fe029ee5-6c64-4be8-8f3b-cfdff7b23399"  width="24%"> <img  src="https://github.com/user-attachments/assets/ad0206f1-d9bc-4851-8abd-afb101a58be1"  width="24%"> <img src="https://github.com/user-attachments/assets/d789f1e8-df31-4c81-a71e-3988beeec154" width="24%">

---

## 서비스 흐름

아이폰 단축어에서 책 정보 / 문장 / 감상을 보내면 API Key 인증을 거쳐 서버에 기록이 저장됩니다.  
저장할 때 ebook 앱이 붙이는 출처 문구를 지우고, 제목과 작가명으로 책을 자동 매칭합니다. 결과는 웹에서 보고 고칠 수 있습니다.

```
[아이폰 단축어] → POST /api/records (API Key 인증)
      ↓
[서버] 출처 문구 정리 + 기록 저장 + 책 자동 매칭 (비동기)
      ↓
[웹] 기록 조회 / 책 연결 확정 / 캘린더 통계 / 독후감 작성
```

---

## 레포 구조

```
readory/
├── src/                 # 백엔드 (Spring Boot)
├── build.gradle
├── frontend/            # 프론트엔드 (React)
│   ├── src/
│   └── package.json
└── .github/workflows/   # 배포 워크플로 (백엔드 / 프론트엔드 분리)
```

<details>
<summary>백엔드 패키지 구조</summary>

```
me.dodo.readingnotes
├── config          # Security, OAuth2, 필터 등 설정
├── controller      # REST API 엔드포인트
├── domain          # JPA 엔티티
├── dto             # 요청/응답 DTO
├── event           # 도메인 이벤트 (기록 저장 후 책 매칭 등)
├── exception       # 전역 예외 처리
├── external        # 외부 API 연동 (카카오·국립중앙도서관 어댑터, LLM 클라이언트)
├── repository      # JPA Repository
├── scheduler       # 정기 배치 (도서 정보 갱신, 공지 만료)
├── service         # 비즈니스 로직
└── util            # 공통 유틸리티
```

</details>

<details>
<summary>프론트엔드 구조</summary>

```
frontend/src/
├── api/          # API 요청 함수
├── components/   # 공통 UI 컴포넌트 (calendar, modal, pagination)
├── contexts/     # 전역 Context (UserContext, ThemeContext)
├── hook/         # 커스텀 훅
├── layouts/      # 레이아웃 (일반, 관리자)
├── pages/        # 라우팅 페이지
├── styles/       # CSS Modules
├── types/        # TypeScript 타입 정의
└── utils/        # 공통 유틸리티
```

</details>

---

## 기술 스택

| 구분 | 사용 기술 |
|------|-----------|
| Backend | Java 17, Spring Boot 3.4.4, Spring Data JPA, Spring Security (JWT, OAuth2 Client), Gradle |
| Frontend | TypeScript, React 19 (CRA), React Router v7, CSS Modules, Recharts, react-markdown |
| Database | PostgreSQL |
| Storage | S3 호환 스토리지 (Supabase Storage 사용 중) |
| 외부 API | 카카오 책 검색, 국립중앙도서관 서지정보 API, 구글 / 카카오 / 네이버 OAuth2 |
| LLM | Anthropic Claude (Messages API 또는 Claude Code CLI) |
| 기타 | Thumbnailator (이미지 리사이징), Apache Commons Text (JaroWinkler 유사도) |
| 인프라 | Raspberry Pi, Nginx, Tailscale, GitHub Actions |

---

## 주요 기능

### 독서 기록

- 단축어에서 API Key로 기록 저장, 웹에서도 직접 작성 (기록 날짜 지정 가능)
- 전체 / 월별 / 일별 / 책별 조회, 검색 (제목·작가·문장·메모)
- 기록 수정, 단일 삭제, 책 전체 삭제
- 문장 부분 하이라이트 (드래그로 구간 선택, 모바일 지원)
- 책별 감상 작성, 책 고정(핀)
- 책 기록 PDF 저장 (전용 프린트 뷰)

### 출처 문구 정리

- 교보eBook, 밀리의 서재, 네이버시리즈 등 ebook 앱이 문장 뒤에 붙이는 출처·URL을 정규식으로 제거 (`EbookSourceCleaner`)
- 원문은 `sentenceOriginal`에 보존하고, 정리된 문장은 `sentence`에 저장
- 관리자 화면에서 기존 기록을 원문 기준으로 일괄 재정리

### 책 매칭

- 기록 저장 후 제목·작가로 자동 매칭 (비동기)
- JaroWinkler 유사도 점수가 0.88 이상이면 자동 확정, 아니면 후보를 보여주고 사용자가 선택
- 카카오 → 국립중앙도서관 순서로 조회하는 어댑터 구조
- 캐시된 도서 정보 갱신 배치: 매일 새벽 4시, 마지막 갱신 후 90일 지난 도서를 최대 100권 재조회

| MatchStatus | 설명 |
|------|------|
| PENDING | 매칭 시도 전 (기본값) |
| RESOLVED_AUTO | 자동 매칭 완료 |
| RESOLVED_MANUAL | 사용자가 직접 선택하여 확정 |
| NO_CANDIDATE | 후보 없음 |
| MULTIPLE_CANDIDATES | 후보 여러 개, 사용자 선택 필요 |

### 책장 & 캘린더

- 연결된 책 목록 (연도별 그룹, 최근순 / 제목순 정렬, 검색)
- Activity Log: 월간 달력에 날짜별 기록 수, 날짜를 누르면 그날 기록으로 이동
- 연간 뷰 "한 해의 글": 하루 한 낱말이 이어지는 문단으로 1년 기록량 표현
- Reading Calendar: 그날 읽은 책 표지를 달력에 표시

### 독후감 (LLM, 선택 기능)

- 책 한 권의 기록을 감정 결에 따라 묶어 개요 생성
- 개요를 바탕으로 섹션별 독후감을 SSE로 스트리밍 생성
- 감상 더 끌어내기: 질문에 답하며 기록에 없던 생각을 꺼내 기록으로 저장
- `REFLECTION_OWNER_ID`로 지정한 사용자에게만 노출

### 인증 & 회원

- 이메일 회원가입 / 로그인, 구글·카카오·네이버 소셜 로그인
- JWT Access Token + Refresh Token (HttpOnly 쿠키, 해시 저장, 기기 정보 검증)
- 단축어용 API Key 발급·재발급
- 닉네임 / 비밀번호 / 프로필 이미지 변경, 현재 기기·전체 기기 로그아웃, 탈퇴

### 관리자

- 유저 / 책 / 기록 관리, 공지 배너, 출처 패턴 관리
- API 요청 로그, 인증 이벤트 로그, 활동 통계

---

## 셀프호스팅

기본 구성은 **한 대의 서버**에 Spring Boot(백엔드)와 Nginx(프론트 정적 파일 + API 프록시)를 함께 올리는 방식입니다. 제가 라즈베리파이에서 쓰는 구성과 같습니다.

```
브라우저 / 아이폰 단축어
      ↓ https://your-domain
    Nginx ─┬─ /                              → frontend/build (정적 파일)
           └─ /api, /oauth2, /login/oauth2   → Spring Boot (localhost:8080)
                                                ├─ PostgreSQL
                                                └─ S3 호환 스토리지
```

> 프론트와 API는 **같은 도메인**에서 서비스해야 합니다.  
> Refresh Token 쿠키가 `SameSite=Strict`라서 도메인이 다르면 로그인이 유지되지 않습니다.

### 1. 준비물

| 항목 | 필수 | 비고 |
|------|------|------|
| Java 17, Node.js 20 | O | 빌드용 (다른 곳에서 빌드한다면 서버에는 Java 17만 있으면 됨) |
| PostgreSQL | O | 직접 설치하거나 Supabase 무료 플랜 |
| S3 호환 스토리지 버킷 | O | 프로필 이미지 저장용. Supabase Storage, AWS S3, MinIO 등 |
| 카카오 REST API 키 | O | [Kakao Developers](https://developers.kakao.com)에서 앱 생성 후 발급 (책 검색). 종료 예정, 아래 안내 참고 |
| 국립중앙도서관 인증키 | O | [서지정보 Open API](https://www.nl.go.kr/seoji/)에서 신청 |
| OAuth 클라이언트 (구글·카카오·네이버) | - | 소셜 로그인을 쓸 때만 |
| Anthropic API 키 또는 Claude Code CLI | - | 독후감 기능을 쓸 때만 |
| 도메인 + HTTPS | 권장 | 아이폰 단축어와 쿠키(`Secure`) 때문에 HTTPS 권장 |

> **카카오 책 검색 종료 안내**  
> Daum 검색 API(책 검색 포함)는 2027년 1월 2일부터 신규 이용이 중단되고, 2027년 4월 2일에 종료됩니다. ([카카오 공지](https://devtalk.kakao.com/t/daum-api-daum-search-api-new-usage-suspension-and-end-of-service/152877))  
> 카카오 키를 쓸 수 없다면 `EXTERNAL_KAKAO_BOOK_REST_API_KEY`에 `unused`를 넣으세요. 국립중앙도서관 검색만으로 동작합니다. 다만 표지가 없는 책이 많을 수 있습니다.

### 2. 데이터베이스 준비

운영 프로파일(`prod`)은 `ddl-auto=validate`라서 테이블을 직접 만들어 두어야 합니다.

```bash
psql "postgresql://user:password@host:5432/postgres" -f src/main/resources/schema.sql
```

Supabase를 쓴다면 대시보드의 **SQL Editor**에 `schema.sql` 내용을 붙여 넣고 실행하면 됩니다.

### 3. 스토리지 버킷 준비

프로필 이미지는 `{SUPABASE_STORAGE_PUBLIC_URL}/{버킷}/{파일명}` 형태의 URL로 바로 보여주기 때문에 **공개(public) 버킷**으로 만들어야 합니다.  
Supabase라면 Storage에서 public 버킷을 만들고, Storage 설정의 S3 Connection에서 액세스 키를 발급합니다.

### 4. 환경 변수

서버는 실행 위치의 `.env` 파일을 자동으로 읽습니다 (`spring.config.import=optional:file:./.env`).  
**아래 변수는 모두 값이 있어야 서버가 시작됩니다.** 쓰지 않는 기능(소셜 로그인, LLM)은 `unused`처럼 아무 값이나 넣어 두면 됩니다.

```env
SPRING_PROFILES_ACTIVE=prod
SERVER_PORT=8080
FRONTEND_URL=https://your-domain          # 프론트 주소 (CORS, 소셜 로그인 후 이동 위치)
JWT_SECRET=                               # Base64 문자열, 32바이트 이상: openssl rand -base64 32
COOKIE_SECURE=true                        # HTTPS면 true, 로컬 HTTP면 false

# 로그 (성공한 요청까지 남길지)
API_LOG_SUCCESS_ENABLED=false
AUTH_LOG_SUCCESS_ENABLED=false

# PostgreSQL
DB_URL=jdbc:postgresql://host:5432/postgres
DB_USERNAME=
DB_PASSWORD=

# S3 호환 스토리지
SUPABASE_STORAGE_URL=                     # S3 엔드포인트
SUPABASE_STORAGE_PUBLIC_URL=              # 공개 파일 URL 앞부분
SUPABASE_STORAGE_REGION=
SUPABASE_STORAGE_ACCESS_KEY=
SUPABASE_STORAGE_SECRET_KEY=
SUPABASE_STORAGE_BUCKET=

# 책 검색
EXTERNAL_KAKAO_BOOK_REST_API_KEY=
EXTERNAL_NLK_BOOK_CERT_KEY=

# 독후감 (선택)
EXTERNAL_LLM_PROVIDER=api                 # api | cli
EXTERNAL_ANTHROPIC_API_KEY=unused         # provider=api일 때 실제 키
CLAUDE_CLI_PATH=claude                    # provider=cli일 때
REFLECTION_OWNER_ID=                      # 독후감을 쓸 사용자 id (비우면 아무도 못 씀)

# 소셜 로그인 (선택)
OAUTH2_GOOGLE_CLIENT_ID=unused
OAUTH2_GOOGLE_CLIENT_SECRET=unused
OAUTH2_GOOGLE_REDIRECT_URI=https://your-domain/login/oauth2/code/google
OAUTH2_NAVER_CLIENT_ID=unused
OAUTH2_NAVER_CLIENT_SECRET=unused
OAUTH2_NAVER_REDIRECT_URI=https://your-domain/login/oauth2/code/naver
OAUTH2_KAKAO_CLIENT_ID=unused
OAUTH2_KAKAO_CLIENT_SECRET=unused
OAUTH2_KAKAO_REDIRECT_URI=https://your-domain/login/oauth2/code/kakao
```

### 5. 백엔드 빌드 & 실행

```bash
./gradlew bootJar
# build/libs/readory-0.0.1-SNAPSHOT.jar 를 서버로 옮긴 뒤, .env가 있는 폴더에서
java -jar readory-0.0.1-SNAPSHOT.jar
```

<details>
<summary>systemd 서비스 예시</summary>

```ini
# /etc/systemd/system/readory.service
[Unit]
Description=Readory
After=network.target

[Service]
User=readory
# .env가 있는 폴더
WorkingDirectory=/opt/readory
ExecStart=/usr/bin/java -jar /opt/readory/readory-0.0.1-SNAPSHOT.jar
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl enable --now readory
```

</details>

### 6. 프론트엔드 빌드

```bash
cd frontend
npm ci
REACT_APP_API_BASE_URL=/api npm run build
# frontend/build/ 를 Nginx 정적 파일 경로(예: /var/www/readory-app)로 복사
```

### 7. Nginx 설정

```nginx
server {
    listen 443 ssl;
    server_name your-domain;
    # ssl_certificate ... (Let's Encrypt 등)

    root /var/www/readory-app;
    index index.html;

    # React 라우팅
    location / {
        try_files $uri /index.html;
    }

    # API, 소셜 로그인
    location ~ ^/(api|oauth2|login/oauth2)/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;

        # 독후감 SSE 스트리밍
        proxy_buffering off;
        proxy_read_timeout 300s;
    }
}
```

### 8. 첫 실행 후

1. 웹에서 회원가입합니다.
2. 관리자 권한이 필요하면 DB에서 직접 바꿉니다.
   ```sql
   UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
   ```
3. 마이페이지에서 API Key를 복사해 아이폰 단축어에 넣습니다. 단축어 설정 방법은 [블로그 글](https://dodo5517.tistory.com/173)을 참고하고, 요청 주소는 `https://your-domain/api/records`로 바꿉니다.

### 개인 서버가 없다면

무료 플랜만으로도 돌릴 수 있습니다. 무료 한도와 정책은 바뀔 수 있으니 가입 전에 확인하세요.

| 서비스 | 용도 | 메모 |
|--------|------|------|
| [Supabase](https://supabase.com) | PostgreSQL + Storage | DB와 이미지 저장소를 한 번에 해결. 무료 프로젝트는 한동안 사용이 없으면 일시 중지됨 |
| [Oracle Cloud Always Free](https://www.oracle.com/cloud/free/) | 백엔드 + Nginx | 상시 무료 VM에 위 구성을 그대로 올리면 됨. **Oracle VM + Supabase** 조합을 추천 |
| [Vercel](https://vercel.com) / Cloudflare Pages | 프론트엔드 | 정적 사이트만 올라가서 백엔드는 따로 필요. 쿠키 때문에 아래처럼 API를 같은 도메인으로 프록시해야 함 |

<details>
<summary>Vercel에 프론트를 올릴 때</summary>

Vercel 프로젝트의 Root Directory를 `frontend`, 환경 변수를 `REACT_APP_API_BASE_URL=/api`로 설정하고 `frontend/vercel.json`을 추가합니다.  
API 요청을 Vercel이 백엔드로 넘겨주므로 브라우저 입장에서는 같은 도메인이 됩니다.

```json
{
  "rewrites": [
    { "source": "/api/:path*", "destination": "https://your-backend-domain/api/:path*" },
    { "source": "/oauth2/:path*", "destination": "https://your-backend-domain/oauth2/:path*" },
    { "source": "/login/oauth2/:path*", "destination": "https://your-backend-domain/login/oauth2/:path*" },
    { "source": "/(.*)", "destination": "/index.html" }
  ]
}
```

이때 백엔드의 `FRONTEND_URL`과 OAuth 리다이렉트 URI는 Vercel 도메인 기준으로 적습니다.

</details>

### 자동 배포 (선택)

main 브랜치에 push하면 GitHub Actions가 바뀐 쪽만 빌드해서 배포합니다.

| 워크플로 | 실행 조건 | 하는 일 |
|----------|-----------|---------|
| `deploy-backend.yml` | `src/`, Gradle 파일 변경 | `bootJar` 빌드 → JAR 업로드 → `systemctl restart readory` |
| `deploy-frontend.yml` | `frontend/` 변경 (`.md` 제외) | `npm run build` → 정적 파일 교체 → `systemctl reload nginx` |
| `test-build.yml` | 수동 실행 | 백엔드·프론트 빌드만 확인 |
| `test-connection.yml` | 수동 실행 | SSH 접속, 업로드 경로 쓰기, 재시작 권한 확인 |

러너는 Tailscale로 서버에 접속합니다. 포크해서 쓴다면 아래 시크릿을 등록하고, 워크플로 안의 업로드 경로(`/home/dodo/apps/readory`, `/var/www/readory-app`)를 자기 서버에 맞게 바꾸세요.  
서버가 공인 IP로 SSH를 열어 두었다면 Tailscale 단계는 지워도 됩니다.

| 시크릿 | 설명 |
|--------|------|
| `SSH_HOST`, `SSH_PORT`, `SSH_USER`, `SSH_PRIVATE_KEY` | 배포 대상 서버 SSH 정보 |
| `TS_OAUTH_CLIENT_ID`, `TS_OAUTH_SECRET` | Tailscale OAuth 클라이언트 (`tag:ci`) |
| `REACT_APP_API_BASE_URL` | 프론트 빌드 시 API 주소 (`/api`) |

---

## 로컬 개발

```bash
# 백엔드: 루트에 .env 작성 (COOKIE_SECURE=false, FRONTEND_URL=http://localhost:3000)
./gradlew bootRun --args='--spring.profiles.active=dev'

# 프론트엔드
cd frontend
echo "REACT_APP_API_BASE_URL=http://localhost:8080/api" > .env
npm start
```

`dev` 프로파일은 `ddl-auto=update`라서 엔티티 변경이 DB에 바로 반영되고 SQL 로그가 출력됩니다.

---

## 데이터 모델

```
Users ──< ReadingRecords >── Books
  │            └──< RecordHighlight
  │
  ├──< BookComment >── Books
  ├──< UserBookPin >── Books
  ├──< Reflection  >── Books
  ├── RefreshToken
  ├── UserAuthLog
  └── ApiLog

Books ──< BookSourceLink
Notice
```

| 엔티티 | 주요 필드 |
|--------|-----------|
| User | id, username, email, password, provider, providerId, apiKey, profileImageUrl, userStatus, role |
| Book | id, title, author, publisher, isbn10, isbn13, publishedDate, coverUrl, deletedAt |
| BookSourceLink | bookId, source, externalId, metaJson |
| ReadingRecord | id, userId, bookId, sentence, sentenceOriginal, comment, rawTitle, rawAuthor, matchStatus, recordedAt, matchedAt |
| RecordHighlight | recordId, startOffset, endOffset, color |
| BookComment | userId, bookId, content |
| UserBookPin | userId, bookId |
| Reflection | userId, bookId, title, content (마크다운) |
| Notice | message, enabled |
| RefreshToken | id, userId, token (해시), deviceInfo, expiryDate |
| ApiLog | userId, method, path, statusCode, executionTimeMs, errorCode |
| UserAuthLog | userId, eventType, result, failReason, ipAddress, userAgent, provider |

---

## 라이선스

[MIT License](LICENSE)
