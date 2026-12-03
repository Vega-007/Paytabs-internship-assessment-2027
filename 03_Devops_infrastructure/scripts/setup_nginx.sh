#!/usr/bin/env bash
# ==============================================================================
# Requirement 2: Web Application Hosting with Nginx
# Installs Nginx, deploys the sample portal, configures custom hostname and
# access/error logs, and validates HTTP responses.
# ==============================================================================
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
  echo "ERROR: Run this script as root (e.g., sudo ./setup_nginx.sh)." >&2
  exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
HOSTNAME_CUSTOM="${HOSTNAME_CUSTOM:-paytabs-app.local}"
WEB_ROOT="/var/www/paytabs-portal/html"

log() {
  printf '[%s] %s\n' "$(date -u +'%Y-%m-%dT%H:%M:%SZ')" "$*"
}

if command -v apt-get >/dev/null 2>&1; then
  apt-get update -y
  apt-get install -y nginx curl
elif command -v dnf >/dev/null 2>&1; then
  dnf install -y nginx curl
fi

mkdir -p "${WEB_ROOT}" /var/log/nginx
cp "${REPO_DIR}/configs/nginx/index.html" "${WEB_ROOT}/index.html"

if [[ -d /etc/nginx/sites-available ]]; then
  cp "${REPO_DIR}/configs/nginx/paytabs-portal.conf" /etc/nginx/sites-available/paytabs-portal.conf
  ln -sf /etc/nginx/sites-available/paytabs-portal.conf /etc/nginx/sites-enabled/paytabs-portal.conf
  rm -f /etc/nginx/sites-enabled/default
else
  cp "${REPO_DIR}/configs/nginx/paytabs-portal.conf" /etc/nginx/conf.d/paytabs-portal.conf
fi

if ! grep -q "${HOSTNAME_CUSTOM}" /etc/hosts; then
  printf '127.0.0.1 %s\n' "${HOSTNAME_CUSTOM}" >> /etc/hosts
fi

nginx -t
systemctl enable --now nginx
systemctl reload nginx

log "Validating Nginx endpoints..."
curl -fsS -I http://localhost
curl -fsS -I "http://${HOSTNAME_CUSTOM}"
log "Nginx web hosting configured and verified."
