# 배포 운영

`main`에 push되면 GitHub Actions가 Java 21로 테스트와 JAR 빌드를 마친 후
`ssh.gsmsv.site:27148`의 `ubuntu` 계정에 업로드한다. 서버에서 systemd 서비스를
재시작하고 `/actuator/health`가 `UP`인지 확인한다. 실패하면 이전 JAR로 복구한다.
현재 HTTPS 주소는 `https://rentrella.https.gsmsv.site`이며 호스팅 설정에서
서버 내부 포트 `8085`로 연결된다.

## 서버 최초 설정

1. 서버에 Java 21(`/usr/bin/java`), `curl`, MySQL 연결 환경을 준비한다.
2. 이 저장소를 서버에 복사하고 저장소 루트에서 `sudo bash deploy/setup.sh`를 실행한다.
3. `/etc/rentrella/rentrella.env`에 `.env.example`의 운영 값을 입력한다.
   파일은 root 소유, 권한 0600을 유지한다. `DB_URL`, `DB_USERNAME`,
   `DB_PASSWORD`, `JWT_SECRET`, 메일 설정, `DATAGSM_API_KEY`가 필요하다.
   이 서버의 `SERVER_PORT`는 `8085`이다. SMTP를 설정하기 전까지는
   `MANAGEMENT_HEALTH_MAIL_ENABLED=false`로 두고 메일 기능을 사용하지 않는다.
4. 배포 전용 SSH 공개키를 `/home/ubuntu/.ssh/authorized_keys`에 등록한다.
5. 대응하는 개인키를 GitHub 저장소의 Actions secret `DEPLOY_SSH_KEY`로 등록한다.
6. `develop`에서 테스트한 변경을 `main`에 병합하면 배포가 시작된다.

`deploy/known_hosts`는 확인한 서버 호스트 키를 고정한다. 서버 키가 바뀌면
실제 서버 지문을 독립적으로 확인한 뒤 파일을 갱신한다.

## 확인과 복구

회원 탈퇴 시 신고·문의 기록을 보존하기 위해 `inquiries.user_user_id`, `umbrella_loss_reports.reporter_user_id`, `umbrella_loss_reports.rental_id` 외래 키 컬럼은 NULL 값을 허용해야 한다. 앱 시작 시 기존 DB의 컬럼 제약을 확인해 필요한 변경을 적용한다.

인증 메일의 발송 주소는 실제 SMTP 계정 주소(`MAIL_USERNAME`)를 기본으로 사용한다.
별도 주소를 사용하려면 SMTP 제공업체에서 인증한 주소를 `MAIL_FROM`에 설정한다.
Gmail SMTP를 사용한다면 `MAIL_FROM`을 로그인에 사용한 Gmail 주소와 일치시킨다. 이전 예제의 `no-reply@rentrella.local` 주소는 SMTP 로그인 주소로 자동 대체한다.
메일 도메인의 DNS에서 SMTP 제공업체가 안내하는 SPF와 DKIM 레코드를 설정하고 DMARC를 구성한다.
`gmail.com` 주소를 발신자로 쓰는 경우 SPF, DKIM, DMARC는 Google이 관리한다. 스팸 문제가 지속되면 수신 메일의 원본 헤더와 발신 평판을 확인한다.
메시지 ID는 서비스의 공개 호스트명(`MAIL_MESSAGE_ID_DOMAIN`)과 무작위 UUID로 생성한다. 같은 이메일 주소 및 인증 목적에 대한 재발송 요청은 30초 간격으로 제한한다.
운영 메일의 원본 헤더에서 SPF, DKIM, DMARC 인증을 확인한다.
SMTP는 기본적으로 STARTTLS를 사용하며, 수신 메일 서비스가 최종 스팸 분류를 결정한다.
인증 메일은 발급 후 3분간 유효하다.

```bash
sudo systemctl status rentrella.service
sudo journalctl -u rentrella.service -n 100 --no-pager
curl -fsS http://127.0.0.1:8085/actuator/health
curl -fsS https://rentrella.https.gsmsv.site/actuator/health
```

포트를 변경했다면 `curl`의 포트도 `SERVER_PORT` 값으로 바꾼다. 배포 스크립트는
기동 실패 시 `previous.jar`로 자동 복구한다. 수동 복구가 필요하면 이전 JAR을
`/opt/rentrella/current.jar`로 복사한 뒤 서비스를 재시작한다.
