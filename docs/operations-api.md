# 우산 운영 API

이 문서는 기존 대여 API에 추가된 칸별 상태, 연체 관리, 분실 신고, 푸시 알림 API를 설명합니다. 사용자 API는 JWT가 필요하며 `/admin/**`는 관리자 권한이 필요합니다.

## 칸별 상태

- `GET /umbrella/slots`: 모든 칸의 `deviceId`와 `status`(`AVAILABLE`, `RENTED`, `LOCKED`)를 반환합니다. 이 값은 서버 DB의 현재 상태이며 기기의 실물 상태를 실시간으로 확인한 값은 아닙니다.
- `lockReason`과 `lockNote`는 잠금 사유와 메모입니다. 대여 중인 칸에는 `rentalStatus`와 표시용 `rentalMessage`가 추가됩니다.
- `rentalStatus`는 기한이 지난 미반납 대여면 `OVERDUE`, 그 외에는 로그인한 사용자 본인의 대여면 `RENTED_BY_ME`, 다른 사용자면 `RENTED_BY_OTHER`입니다. 활성 대여 기록을 찾을 수 없는 대여 중 칸은 `RENTED`로 표시합니다. 대여 중이 아닌 칸의 두 대여 필드는 `null`입니다.
- `message`는 모든 칸에 표시할 안내 문구입니다. 잠긴 칸은 입력된 메모 또는 잠금 사유별 기본 문구를, 대여 중인 칸은 본인·타인의 대여 여부나 연체 여부에 따른 문구를 반환합니다. 대여자의 이름은 응답에 포함하지 않습니다.
- `POST /umbrella/slots/{deviceId}/lock`: 관리자만 `reason`과 선택 항목인 `note`를 보내 특정 칸을 잠글 수 있습니다. 일반 사용자에게는 `403 Forbidden`을 반환합니다.
- `PATCH /admin/lock/umbrella`: 관리자가 `{ "deviceId": 1, "locked": false }`를 보내 칸 잠금을 해제합니다.

## 기기 명령

- `GET /api/commands/latest?deviceId=1`: 기기가 처리할 명령을 조회합니다. `type`은 `RENT`, `RETURN`, `OPEN` 중 하나입니다.
- 서버는 칸을 여는 명령만 보냅니다. 기기는 칸을 연 뒤 0.5초 뒤에 스스로 닫고, 닫은 다음 `POST /api/commands/{commandId}/complete`로 완료를 보고합니다. 서버는 이 보고를 칸이 닫힌 것으로 봅니다.
- 대여 명령(`RENT`)의 완료 보고가 오기 전에는 반납 요청(`POST /umbrella/return`)을 `409 Conflict` "우산 칸이 닫힌 뒤에 반납할 수 있습니다."로 거절합니다. 완료 보고가 오면 바로 반납할 수 있습니다.
- 예전 자동 닫힘 기능이 남긴 대기 중인 `CLOSE` 명령은 기기에 전달하지 않고 반납도 막지 않습니다.

## 연체 관리

- `GET /admin/rentals/overdue`: 반납되지 않고 대여 후 7일이 지난 건의 대여 ID, 사용자 ID, 학번, 칸 ID, 대여 시각, 연체 시작 시각, 연체 분, 관리자 확인 시각·메모를 반환합니다.
- `POST /admin/rentals/{rentalId}/remind`: 해당 대여가 현재 연체 중이면 사용자에게 알림을 새로 생성합니다. 푸시가 설정되고 토큰이 등록돼 있으면 푸시도 발송합니다. 반납 처리나 이용 제한은 자동으로 수행하지 않습니다.
- `PATCH /admin/rentals/{rentalId}/overdue`: `{ "note": "연락 완료" }`로 관리자의 연체 확인 시각과 처리 메모를 기록합니다. 대여가 끝난 것으로 표시하지 않습니다.

## 분실 신고

- `POST /umbrella/loss-reports`: `{ "rentalId": 1, "category": "KEY", "description": "분실 경위" }`로 본인의 진행 중인 대여를 신고합니다. `category`는 우산(`UMBRELLA`) 또는 키(`KEY`)입니다. 생략하거나 기존 기록이면 `UMBRELLA`로 처리합니다. 한 대여에서 처리 중인 신고는 종류별로 하나씩 접수할 수 있습니다.
- `GET /umbrella/loss-reports/me`: 본인의 신고와 처리 상태를 조회합니다.
- `GET /admin/umbrella/loss-reports`: 관리자가 전체 신고를 조회합니다. `?category=UMBRELLA` 또는 `?category=KEY`로 필터할 수 있습니다. 관리자 조회 및 상태 변경 응답에는 `reporter.name`, `reporter.studentNumber`, `reporter.email`이 포함됩니다. 학번 정보가 없는 계정은 `studentNumber`가 `null`입니다.
- `PATCH /admin/umbrella/loss-reports/{id}`: `{ "status": "IN_PROGRESS", "note": "확인 중" }` 또는 `{ "status": "RESOLVED", "note": "처리 내용" }`으로 상태를 변경합니다. 종결할 때는 사유가 필요합니다. 신고 처리 상태 변경은 대여를 반납 처리하지 않습니다.

## 푸시 알림

- `POST /alarm/push-tokens`: `{ "token": "FCM registration token" }`으로 로그인한 사용자의 푸시 토큰을 등록합니다.
- `DELETE /alarm/push-tokens`: 같은 요청 본문으로 토큰 등록을 해제합니다.
- 기존 알림 기록이 생성되면 등록된 토큰마다 발송 작업을 생성합니다. Firebase Cloud Messaging을 설정한 경우 기본 10초 주기로 발송을 시도하고, 실패하면 최대 5회까지 재시도합니다. 토큰을 해제하거나 다른 사용자에게 옮긴 경우 이전 사용자의 대기 작업은 발송하지 않습니다.
- `PUSH_ENABLED=true`와 `FIREBASE_CREDENTIALS_FILE`(비공개 Firebase 서비스 계정 JSON 경로)을 설정하거나 Google Application Default Credentials를 제공합니다. 설정하지 않으면 기존 앱 내 알림은 계속 저장되지만 푸시는 발송되지 않습니다. 서비스 계정 파일을 Git에 추가하지 마세요.

푸시 토큰은 앱에서 발급받아 등록해야 합니다. 이 저장소에는 앱 코드가 없습니다.

## 회원 탈퇴

- `DELETE /auth/account` (JWT 필요)
- 요청 본문은 `{ "password": "현재 비밀번호" }`입니다.
- `204 No Content` 성공 시 계정, 비밀번호, 대여 이력, 대여 로그, 알림 및 푸시 발송 기록, 푸시 토큰, 리프레시 토큰, 이메일 인증 기록을 삭제합니다. 기존 액세스 토큰도 사용할 수 없습니다.
- 분실 신고와 문의 및 답변은 관리자 기록으로 유지합니다. 탈퇴한 작성자 ID와 신고의 대여 ID는 `null`이 되며 재가입 후 본인 내역에는 나타나지 않습니다. 신고의 우산 칸 ID는 유지합니다.
- `400 Bad Request` 비밀번호 입력 누락, `401 Unauthorized` 인증 실패 또는 비밀번호 불일치, `409 Conflict` 미반납 우산 존재 시 반환됩니다.
- 학생 정보는 DataGSM으로부터 다시 조회될 수 있으며, 탈퇴한 학생은 이후 회원가입을 새로 진행할 수 있습니다.

## 인증번호 재발송

- `POST /auth/email/signup-code`, `POST /auth/email/password-reset-code`에서 같은 이메일 및 인증 목적의 재발송 요청은 30초 이후 허용됩니다. 제한 시간 내 재발송은 `429 Too Many Requests`를 반환하며 기존 인증번호는 계속 사용할 수 있습니다.
