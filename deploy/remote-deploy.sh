#!/usr/bin/env bash
set -euo pipefail

revision="${1:-}"
if [[ ! "$revision" =~ ^[0-9a-f]{40}$ ]]; then
  echo "Expected a 40-character Git commit SHA" >&2
  exit 2
fi

incoming=/home/ubuntu/rentrella-upload.jar
app_dir=/opt/rentrella
env_file=/etc/rentrella/rentrella.env
if [[ ! -s "$incoming" || ! -s "$env_file" ]]; then
  echo "Upload or environment file is missing" >&2
  exit 1
fi

port=$(sed -n 's/^SERVER_PORT=//p' "$env_file" | tail -n 1)
port="${port:-8888}"
if [[ ! "$port" =~ ^[0-9]{1,5}$ ]] || (( port < 1 || port > 65535 )); then
  echo "Invalid SERVER_PORT in $env_file" >&2
  exit 1
fi

install -d -o ubuntu -g ubuntu -m 0755 "$app_dir"
had_previous=false
if [[ -f "$app_dir/current.jar" ]]; then
  cp -p "$app_dir/current.jar" "$app_dir/previous.jar"
  had_previous=true
fi
install -o ubuntu -g ubuntu -m 0644 "$incoming" "$app_dir/$revision.jar"
mv -f "$app_dir/$revision.jar" "$app_dir/current.jar"
rm -f "$incoming"

systemctl restart rentrella.service
healthy=false
for attempt in {1..30}; do
  if curl --fail --silent --max-time 2 "http://127.0.0.1:$port/actuator/health" | grep -q '"status":"UP"'; then
    healthy=true
    break
  fi
  sleep 2
done

if [[ "$healthy" != true ]]; then
  echo "New release failed health check; restoring previous JAR" >&2
  if [[ "$had_previous" == true ]]; then
    mv -f "$app_dir/previous.jar" "$app_dir/current.jar"
    systemctl restart rentrella.service
  else
    systemctl stop rentrella.service
  fi
  journalctl -u rentrella.service -n 40 --no-pager >&2 || true
  exit 1
fi

printf '%s\n' "$revision" > "$app_dir/revision"
echo "Deployed $revision"
