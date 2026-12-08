#!/usr/bin/env bash
set -euo pipefail

if [[ $(id -u) -ne 0 ]]; then
  echo "Run with sudo from the repository root" >&2
  exit 1
fi
if ! id ubuntu >/dev/null 2>&1; then
  echo "The ubuntu deploy user is required" >&2
  exit 1
fi
if [[ ! -x /usr/bin/java ]] || ! /usr/bin/java -version 2>&1 | grep -q 'version "21\|openjdk 21'; then
  echo "Install Java 21 at /usr/bin/java before continuing" >&2
  exit 1
fi
command -v curl >/dev/null
command -v systemctl >/dev/null

install -d -o ubuntu -g ubuntu -m 0755 /opt/rentrella
install -d -o root -g root -m 0700 /etc/rentrella
if [[ ! -f /etc/rentrella/rentrella.env ]]; then
  install -o root -g root -m 0600 /dev/null /etc/rentrella/rentrella.env
  echo "Created /etc/rentrella/rentrella.env; populate it before deploying"
fi
install -o root -g root -m 0755 deploy/remote-deploy.sh /usr/local/bin/rentrella-deploy
install -o root -g root -m 0644 deploy/rentrella.service /etc/systemd/system/rentrella.service
printf '%s\n' 'ubuntu ALL=(root) NOPASSWD: /usr/local/bin/rentrella-deploy *' > /etc/sudoers.d/rentrella-deploy
chmod 0440 /etc/sudoers.d/rentrella-deploy
visudo -cf /etc/sudoers.d/rentrella-deploy
systemctl daemon-reload
systemctl enable rentrella.service
echo "Rentrella service and restricted deploy command installed"
