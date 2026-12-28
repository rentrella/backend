# 우산 운영 API

이 문서는 기존 대여 API에 추가된 칸별 상태, 연체 관리, 분실 신고, 푸시 알림 API를 설명합니다. 사용자 API는 JWT가 필요하며 `/admin/**`는 관리자 권한이 필요합니다.

## 칸별 상태

- `GET /umbrella/slots`: 모든 칸의 `deviceId`와 `status`(`AVAILABLE`, `RENTED`, `LOCKED`)를 반환합니다. 이 값은 서버 DB의 현재 상태이며 기기의 실물 상태를 실시간으로 확인한 값은 아닙니다.
- `lockReason`과 `lockNote`는 잠금 사유와 메모입니다. 대여 중인 칸과 대여 중에 잠근 칸에는 `rentalStatus`와 표시용 `rentalMessage`가 추가됩니다.
- `rentalStatus`는 기한이 지난 미반납 대여면 `OVERDUE`, 그 외에는 로그인한 사용자 본인의 대여면 `RENTED_BY_ME`, 다른 사용자면 `RENTED_BY_OTHER`입니다. 활성 대여 기록을 찾을 수 없는 대여 중 칸은 `RENTED`로 표시합니다. 대여 기록이 없는 칸의 두 대여 필드는 `null`입니다.
- `message`는 모든 칸에 표시할 안내 문구입니다. 잠긴 칸은 입력된 메모 또는 잠금 사유별 기본 문구를, 대여 중인 칸은 본인·타인의 대여 여부나 연체 여부에 따른 문구를 반환합니다. 대여자의 이름은 응답에 포함하지 않습니다.
- `opening`은 칸이 열리기를 기다리는 중인지입니다. 대여·반납 요청을 받은 뒤 기기가 `RENT` 또는 `RETURN` 명령의 완료를 보고하기 전까지 `true`이고, 보고하면 `closing`으로 넘어갑니다. 기기가 응답하지 않으면 계속 `true`입니다. 관리자 열기(`OPEN`)는 포함하지 않습니다.
- `closing`은 칸이 자동으로 닫히기를 기다리는 중인지입니다. 기기가 `RENT` 또는 `RETURN`의 완료를 보고한 뒤, 또는 관리자가 강제로 닫은 뒤 `CLOSE` 명령의 완료를 보고하기 전까지 `true`입니다. `closesAt`은 그 `CLOSE` 명령을 기기에 전달할 수 있게 되는 시각이고, 닫히는 중이 아니면 `null`입니다. 이 시각이 지났어도 기기가 `CLOSE`의 완료를 보고하기 전까지는 `closing`이 `true`입니다. 칸 잠금 응답에도 `opening`, `closing`, `closesAt`이 있습니다.
- `managed`는 관리자가 관리 중인 칸인지입니다. 관리자가 칸을 강제로 열거나 닫으면 `true`가 되고, 관리 해제를 하기 전까지 유지됩니다. 그동안 대여와 반납은 `409 Conflict`이고, `GET /umbrella`와 `GET /umbrella/me`의 대여 가능 수에서도 빠집니다. 대여 중이 아닌 칸은 `managed`를 모르는 앱에서도 대여할 수 없도록 `status`를 `LOCKED`로 반환하고, `message`는 "관리자가 관리 중인 칸이에요"입니다.
- 대여한 칸이 관리 중이면 그 사용자의 `GET /umbrella/me`도 잠긴 칸과 같이 `unavailableReason`을 `SLOT_LOCKED`로 반환합니다. 관리 해제를 하면(칸이 잠겨 있지 않다면) `null`로 돌아갑니다.
- `GET /umbrella/me`: 대여 중이면 그 칸의 `opening`, `closing`, `closesAt`을 같은 기준으로 반환합니다. 대여 중이 아니면 `false`, `false`, `null`입니다. 반납한 뒤 열리거나 닫히는 중인 칸은 `GET /umbrella/slots`에서 확인합니다.
- `POST /umbrella/slots/{deviceId}/lock`: 관리자만 `reason`과 선택 항목인 `note`를 보내 특정 칸을 잠글 수 있습니다. 대여 중인 칸도 바로 `LOCKED`가 되고 대여는 유지되지만, 잠긴 동안 학생의 직접 반납은 `409 Conflict`이며 대여한 사용자의 `GET /umbrella/me`는 `unavailableReason`을 `SLOT_LOCKED`로 반환합니다. 잠가도 문을 움직이는 명령은 보내지 않습니다. 일반 사용자에게는 `403 Forbidden`을 반환합니다.
- `PATCH /admin/lock/umbrella`: 관리자가 `{ "deviceId": 1, "locked": false }`를 보내 칸 잠금을 해제합니다. 잠겼던 칸에 진행 중인 대여가 있으면 반납 시각과 반납 로그를 기록하고 학생과 칸의 대여 상태를 초기화합니다. 문을 여는 명령은 보내지 않습니다. 전체 잠금도 즉시 적용되며 전체 해제는 잠긴 칸에만 같은 반납 처리를 적용합니다.

## 기기 명령과 자동 닫힘

- `GET /api/commands/latest?deviceId=1`: 기기가 처리할 명령을 조회합니다. `type`은 `RENT`, `RETURN`, `OPEN`, `CLOSE` 중 하나입니다.
- 기기가 `RENT` 또는 `RETURN` 명령의 완료를 보고하면 서버가 60초 뒤에 전달할 `CLOSE` 명령을 예약합니다. 기기는 `CLOSE`를 받으면 칸을 닫고, 다른 명령과 같이 `POST /api/commands/{commandId}/complete`로 완료를 보고합니다.
- `RENT`와 `RETURN`의 완료는 칸을 연 직후에 보고해야 합니다. 보고 시점부터 60초를 셉니다.
- `CLOSE`가 처리되기 전에 같은 칸에 대여·반납·관리자 열기·닫기 요청이 오면 예약된 `CLOSE`는 취소됩니다.
- 대여로 칸이 열려 있는 동안(`RENT` 대기 또는 자동 닫힘 `CLOSE` 대기)에는 반납 요청(`POST /umbrella/return`)을 `409 Conflict`로 거절합니다. 메시지는 `RENT` 대기 중이면 "우산 칸이 열리는 중입니다. 칸이 닫힌 뒤에 반납할 수 있습니다.", `CLOSE` 대기 중이면 "우산 칸이 닫힌 뒤에 반납할 수 있습니다."입니다. 칸이 닫히면 반납할 수 있습니다. 관리자가 열거나 닫은 칸은 관리 해제 뒤에 반납할 수 있습니다.
- `PATCH /admin/open`, `PATCH /admin/close`: 관리자가 `{ "deviceId": 1 }`을 보내 칸을 강제로 열거나 닫습니다. 대여 중이거나 잠긴 칸에도 동작하고, 그 칸의 대기 명령(예약된 `CLOSE` 포함)을 모두 취소한 뒤 `OPEN` 또는 `CLOSE` 하나만 바로 전달합니다. 대여와 잠금 상태는 바꾸지 않고, 칸을 관리 상태(`managed`)로 만듭니다.
- `PATCH /admin/release`: 관리자가 `{ "deviceId": 1 }`을 보내 관리 상태를 해제합니다. 해제해야 사용자가 그 칸에서 다시 대여·반납할 수 있습니다. 기기에는 명령을 보내지 않으므로, 열어 둔 칸은 먼저 `PATCH /admin/close`로 닫고 해제하세요. 전체 잠금 해제는 관리 상태를 해제하지 않습니다.
- 관리자 열기(`OPEN`)의 완료 뒤에는 `CLOSE`를 예약하지 않습니다. 관리자가 닫거나, 관리 해제 뒤 대여·반납의 자동 닫힘이 실행될 때까지 열려 있습니다. 기기도 `OPEN`을 받으면 스스로 닫지 말고 열어 두어야 합니다.
- 관리자 닫기(`CLOSE`)도 기기가 완료를 보고하기 전까지 `closing`이 `true`이고, `closesAt`은 관리자가 요청한 시각입니다. 대여 중인 칸이면 관리 해제를 먼저 해도 완료 보고 전까지 반납 요청은 `409 Conflict`입니다.
- 반납할 때 키를 다시 꽂았는지는 확인하지 않습니다. 키가 없어도 `RETURN` 완료 60초 뒤에 `CLOSE`를 전달합니다.
- 실제로 닫히는 시각은 60초가 지난 뒤 기기가 처음 명령을 조회하는 때입니다.
- 본래 시간은 60초(1분)이지만, 지금은 테스트를 위해 기본값을 15초로 줄여 두었습니다. 테스트가 끝나면 `application.properties`의 기본값을 60으로 되돌립니다.
- 시간은 환경 변수 `AUTO_CLOSE_SECONDS`로 바꿀 수 있고, `0`이면 자동 닫힘을 끕니다. `CLOSE`를 처리하지 못하는 기기가 있으면 `0`으로 두고 배포하세요.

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

- `GET /admin/students`: DB에 저장된 전체 학생 명단을 학번·이름순으로 조회합니다. 각 항목에는 `userId`, `name`, `studentNumber`, `registered`가 포함됩니다. 미가입 학생도 조회됩니다.
- `POST /admin/message`: `{ "userId": 1, "text": "안내 메시지" }`로 학생 한 명에게 알림을 생성합니다. 성공 시 `202 Accepted`를 반환합니다.
- `POST /admin/message/all`: `{ "text": "전체 공지" }`로 저장된 전체 학생에게 알림을 생성합니다. 성공 시 `202 Accepted`와 `{ "recipientCount": 120 }`을 반환합니다. 메시지는 공백을 제외한 내용이 있어야 하며 최대 1000자입니다.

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
- 탈퇴한 관리자의 이메일 해시는 관리자 역할 복구를 위해 보관합니다. 동일한 이메일로 인증 후 회원가입에 성공하면 `ADMIN` 역할을 복구하고 보관된 해시를 삭제합니다.

## 인증번호 재발송

- `POST /auth/email/signup-code`, `POST /auth/email/password-reset-code`에서 같은 이메일 및 인증 목적의 재발송 요청은 30초 이후 허용됩니다. 제한 시간 내 재발송은 `429 Too Many Requests`를 반환하며 기존 인증번호는 계속 사용할 수 있습니다.
