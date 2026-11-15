# Readory Frontend

> Readory (Reading + Memory)  
> 아이폰 단축어로 책의 문장과 감상을 웹에 기록하는 독서 기록 서비스

**기간:** 2025.07.28 ~ 현재 (초기 개발 후 지속적 유지보수 중)  
**개인 프로젝트**

백엔드 레포지토리: [Readory Server(Spring Boot)](https://github.com/dodo5517/readory-server)  
아이폰 단축어 소개: [블로그 글](https://dodo5517.tistory.com/173)

---

## 화면 미리보기

**Desktop**

<img src="https://github.com/user-attachments/assets/03403272-2886-44d4-b150-debcb011182d" width="32%"> <img src="https://github.com/user-attachments/assets/25cd8593-7297-4148-81f8-3553dd9986f1" width="32%"> <img src="https://github.com/user-attachments/assets/049eb8a9-7933-4bd8-96aa-80a5b79f595c" width="32%">

**Mobile**

<img src="https://github.com/user-attachments/assets/4c785920-43e6-49fa-975f-60c4fa65c862" width="24%"> <img src="https://github.com/user-attachments/assets/fe029ee5-6c64-4be8-8f3b-cfdff7b23399"  width="24%"> <img  src="https://github.com/user-attachments/assets/ad0206f1-d9bc-4851-8abd-afb101a58be1"  width="24%"> <img src="https://github.com/user-attachments/assets/d789f1e8-df31-4c81-a71e-3988beeec154" width="24%">

---

## 기술 스택

| 구분 | 사용 기술 |
|------|-----------|
| Language | TypeScript |
| Framework | React 19 (CRA) |
| Routing | React Router DOM v7 |
| 상태 관리 | React Context API |
| 스타일 | CSS Modules |
| 차트 | Recharts |
| 마크다운 | react-markdown (독후감 렌더링, 커스텀 remark 플러그인) |
| 아이콘 | Phosphor Icons |
| 인프라 | Raspberry Pi (Nginx), GitHub Actions |

---

## 프로젝트 구조

```
src/
├── api/          # API 요청 함수
├── components/   # 공통 UI 컴포넌트
│   ├── calendar/   # 월/연도 그리드 피커
│   ├── modal/      # 모달 컴포넌트 (일반 + 관리자)
│   └── pagination/ # 페이지네이션
├── contexts/     # 전역 Context (UserContext, ThemeContext)
├── hook/         # 커스텀 훅 (useDemoGuard, useModalOpen)
├── layouts/      # 레이아웃 (일반, 관리자)
├── pages/        # 라우팅 페이지
├── styles/       # CSS Modules
├── types/        # TypeScript 타입 정의
└── utils/        # 공통 유틸리티
```

---

## 주요 기능

### 독서 기록

- 전체 기록 조회, 검색 (제목/작가/문장/메모)
- 기록 생성, 수정, 삭제 (단일 / 책 전체), 기록 날짜 직접 입력
- 책별 기록 페이지 (커서 기반 페이지네이션) + 책 감상 작성
- 문장 부분 하이라이트 (드래그로 선택, 모바일 지원)
- 책 연결 확정 / 해제 (BookSelectModal)
- 책 기록 PDF 저장 (전용 프린트 뷰, `제목-작가(마지막 기록일)` 파일명 자동 지정)

### 독후감 (Reflection)

- 책의 기록을 주제별로 묶어 독후감 목차·초안을 섹션 단위로 생성 (스트리밍)
- Eliciter: 질문에 답하며 기록에 없는 생각을 끌어내 독후감 재료로 저장
- 독후감 저장 / 보기 / 수정 / 삭제, 목차 표시
- 마크다운 렌더링 + 인용문 강조 remark 플러그인
- 접근 권한이 있는 계정에만 노출

### 책장 (My Shelf)

- 연결된 책 목록, 연도별 그룹핑, 최근순 / 제목순 정렬
- 책 고정(즐겨찾기), 더보기
- 책 제목·작가 검색
- 메인 화면 캐러셀로 최근 읽은 책 미리보기

### Activity Log & Reading Calendar

- Activity Log (메인): 월간 달력에 날짜별 기록 수 표시, 날짜 클릭 시 해당 일 기록으로 이동
- 연간 뷰 "한 해의 글": 하루 한 낱말이 이어지는 문단 형태로 1년의 기록량 시각화
- Reading Calendar: 월/연 단위로 그날 읽은 책 표지를 달력에 표시
- 월/연도 그리드 피커, 뷰·월·연도 상태를 URL 쿼리 파라미터로 유지

### 인증

- 이메일 로그인 / 회원가입
- OAuth2 소셜 로그인 (구글, 카카오, 네이버)
- Access Token 만료 시 자동 재발급 (`fetchWithAuth`)
- 로그인 후 원래 접속 경로로 복귀
- 데모 계정 보호 (`useDemoGuard`) - 쓰기 기능 차단 (하이라이트는 허용)

### 마이페이지

- 이름 / 비밀번호 변경
- 프로필 이미지 업로드 / 삭제
- API Key 복사 및 재발급
- 테마 전환, FAQ, 로그아웃
- 위험 구역: 다른 기기 전체 로그아웃, 계정 영구 삭제

### UI

- 라이트 / 다크 테마
- 모바일 하단 탭바 (데스크톱은 상단 헤더)
- 모바일 바텀시트 모달, PWA 아이콘
- 도서 정보 출처 크레딧 공통 푸터

### 관리자

- 유저 관리: 목록 조회, 상태·권한 변경, 강제 로그아웃
- 책 관리: 목록 조회, 소프트 삭제 / 복구
- 기록 관리: userId 기반 기록 조회·수정·삭제 (문의 대응용)
- 공지 관리: 로그인 화면 공지 배너
- 출처 패턴 관리: 문장 출처 패턴 등록 및 기존 문장 일괄 정리
- 로그: API 요청 로그, 인증 이벤트 로그
- 통계: 기록/유저 활동 현황

---

## 인프라 & 배포

main 브랜치에 push하면 GitHub Actions에서 빌드 후 SSH로 Raspberry Pi에 정적 파일을 업로드하고 Nginx를 재로드한다. (`.md` 파일만 바뀐 경우 배포 생략)

```
GitHub push (main)
      ↓
GitHub Actions
  - Node.js 20 설치
  - npm ci
  - npm run build
  - 기존 파일 삭제 후 SCP로 빌드 결과물 업로드 (/var/www/readory-app/)
  - sudo systemctl reload nginx
      ↓
Raspberry Pi (Nginx로 정적 파일 서빙)
```

---

## 환경 변수

```env
REACT_APP_API_BASE_URL=/api
```
