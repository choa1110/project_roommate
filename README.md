# 캠퍼스 룸메이트 · 백엔드

대학생이 학교 근처의 방이나 함께 살 사람을 찾고, 관심 있는 글에서 바로 대화를 시작할 수 있도록 만든 앱입니다.

한 사람이 여러 매물을 올리면 같은 상대와 이야기해도 어느 방에 대한 문의인지 헷갈릴 수 있습니다. 그래서 채팅방을 찾을 때 두 사람의 ID와 함께 게시글의 종류와 번호를 확인합니다. 같은 글에서 다시 문의하면 이전 대화가 이어집니다.

채팅은 WebSocket과 STOMP로 구현했습니다. 대화방을 열면 최근 메시지 20개를 먼저 보여 주고, 위로 스크롤하면 가장 오래된 메시지의 ID를 기준으로 이전 대화를 가져옵니다.

Java 21 · Spring Boot · Spring Data JPA · PostgreSQL

[백엔드 구현 보기](backend/src/main/java/com/hyun/project_roommate) · [모바일 앱](https://github.com/choa1110/campus-roommate_frontend)

## 구현과 검증

[채팅방 목록 쿼리](backend/src/main/java/com/hyun/project_roommate/repository/ChatRoomRepository.java)는 같은 학교에서 인증한 상대만 남기고 차단 관계를 제외합니다. 방마다 별도 조회를 반복하는지 확인하려고 방이 0개, 10개, 100개인 경우를 테스트합니다.

### 로컬 실행

1. Java 21에서 `cd backend` 후 Windows는 `.\gradlew.bat test bootJar`, macOS와 Linux는 `./gradlew test bootJar`로 테스트와 패키징을 실행합니다.
2. 저장소 루트에서 `.env.example`을 `.env`로 복사합니다. 개발 전용 DB 비밀번호와 Google 웹 클라이언트 ID 및 시크릿을 설정합니다. JWT_SECRET과 APP_CAMPUS_KEY에는 각각 독립적으로 생성한 난수 64바이트를 Base64로 변환해 사용하세요.
3. Docker Compose에서 `docker compose up --build`로 PostgreSQL과 API를 시작합니다. API 주소는 `http://localhost:8080`입니다. fresh 프로필은 빈 개발 DB에만 사용하세요. [마이그레이션](backend/src/main/resources/db/fresh)은 기존 운영 데이터 이전용이 아닙니다.

학교 인증 메일은 기본적으로 꺼져 있습니다. 실제 가입을 테스트하려면 수신 가능한 학교 도메인과 발송 계정을 별도로 설정하세요. 저장소에는 회원 데이터와 운영 설정이 포함되지 않습니다.

### 선택 기능 — 영상

[VideoService](backend/src/main/java/com/hyun/project_roommate/service/VideoService.java)와 정리 작업은 AWS SDK를 사용합니다. 영상은 기본적으로 비활성화됩니다. 활성화하려면 별도 S3 버킷과 변환 환경, 배포 주소 및 접근 권한이 필요하며 사용료가 발생할 수 있습니다.
