#!/usr/bin/env bash
# ==============================================================================
# Requirement 1: Linux Server Setup & Hardening (Ubuntu 24.04 / Rocky Linux 9)
# Creates adminuser & appuser, enforces SSH key auth, disables root SSH login,
# configures password aging/complexity policy, and locks firewall to 22/80/443.
# ==============================================================================
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
  echo "ERROR: Run this script as root (e.g., sudo ./harden_server.sh)." >&2
  exit 1
fi

ADMIN_USER="adminuser"
APP_USER="appuser"
ADMIN_PUBKEY="${ADMIN_PUBKEY:-}"

if [[ -z "${ADMIN_PUBKEY}" ]]; then
  echo "ERROR: ADMIN_PUBKEY environment variable is required before disabling SSH password auth." >&2
  echo "Usage: export ADMIN_PUBKEY=\"\$(cat ~/.ssh/id_ed25519.pub)\" && sudo -E ./harden_server.sh" >&2
  exit 1
fi

if [[ ! "${ADMIN_PUBKEY}" =~ ^(ssh-ed25519|ssh-rsa|ecdsa-sha2-nistp[0-9]+|sk-ssh-ed25519@openssh\.com)[[:space:]]+[A-Za-z0-9+/=]+ ]]; then
  echo "ERROR: ADMIN_PUBKEY does not look like a valid OpenSSH public key." >&2
  exit 1
fi

log() {
  printf '[%s] %s\n' "$(date -u +'%Y-%m-%dT%H:%M:%SZ')" "$*"
}

detect_os() {
  if [[ -f /etc/os-release ]]; then
    # shellcheck disable=SC1091
    . /etc/os-release
    echo "${ID:-unknown}"
  else
    echo "unknown"
  fi
}

OS_ID="$(detect_os)"
log "Detected OS: ${OS_ID}"

# 1. User Management
if ! id "${ADMIN_USER}" >/dev/null 2>&1; then
  useradd -m -s /bin/bash "${ADMIN_USER}"
  log "Created user ${ADMIN_USER}"
fi

if ! id "${APP_USER}" >/dev/null 2>&1; then
  useradd -m -s /bin/bash "${APP_USER}"
  log "Created user ${APP_USER}"
fi

if getent group sudo >/dev/null 2>&1; then
  usermod -aG sudo "${ADMIN_USER}"
elif getent group wheel >/dev/null 2>&1; then
  usermod -aG wheel "${ADMIN_USER}"
fi
log "Granted sudo privileges to ${ADMIN_USER}"

# 2. SSH Key-Based Authentication for adminuser
ADMIN_HOME="$(getent passwd "${ADMIN_USER}" | cut -d: -f6)"
SSH_DIR="${ADMIN_HOME}/.ssh"
AUTH_KEYS="${SSH_DIR}/authorized_keys"

mkdir -p "${SSH_DIR}"
touch "${AUTH_KEYS}"
if [[ -n "${ADMIN_PUBKEY}" ]] && ! grep -qxF "${ADMIN_PUBKEY}" "${AUTH_KEYS}"; then
  printf '%s\n' "${ADMIN_PUBKEY}" >> "${AUTH_KEYS}"
  log "Added ADMIN_PUBKEY to ${AUTH_KEYS}"
fi
chown -R "${ADMIN_USER}:${ADMIN_USER}" "${SSH_DIR}"
chmod 700 "${SSH_DIR}"
chmod 600 "${AUTH_KEYS}"

# 3. Password Policy (/etc/login.defs + pwquality)
if [[ -f /etc/login.defs ]]; then
  sed -i.bak -E \
    -e 's/^#?PASS_MAX_DAYS.*/PASS_MAX_DAYS   90/' \
    -e 's/^#?PASS_MIN_DAYS.*/PASS_MIN_DAYS   7/' \
    -e 's/^#?PASS_WARN_AGE.*/PASS_WARN_AGE   14/' \
    /etc/login.defs
  log "Updated password aging policy in /etc/login.defs"
fi

if [[ -d /etc/security/pwquality.conf.d ]] || [[ -f /etc/security/pwquality.conf ]]; then
  mkdir -p /etc/security/pwquality.conf.d
  cat <<'EOF' > /etc/security/pwquality.conf.d/99-paytabs-policy.conf
minlen = 12
dcredit = -1
ucredit = -1
lcredit = -1
ocredit = -1
maxrepeat = 3
EOF
  log "Configured password complexity policy in /etc/security/pwquality.conf.d/99-paytabs-policy.conf"
fi

# 4. SSHD Hardening (Disable direct root login & password auth only after key is verified)
if [[ ! -s "${AUTH_KEYS}" ]]; then
  echo "ERROR: ${AUTH_KEYS} is empty; refusing to disable SSH password authentication." >&2
  exit 1
fi

mkdir -p /etc/ssh/sshd_config.d
cat <<'EOF' > /etc/ssh/sshd_config.d/99-hardening.conf
PermitRootLogin no
PasswordAuthentication no
PubkeyAuthentication yes
PermitEmptyPasswords no
ChallengeResponseAuthentication no
KbdInteractiveAuthentication no
MaxAuthTries 3
X11Forwarding no
AllowUsers adminuser
EOF

sshd -t
if systemctl is-active --quiet ssh; then
  systemctl reload ssh
elif systemctl is-active --quiet sshd; then
  systemctl reload sshd
fi
log "Validated and reloaded SSH daemon configuration"

# 5. Firewall Configuration (Allow only SSH 22, HTTP 80, HTTPS 443 without wiping existing rules)
if command -v ufw >/dev/null 2>&1; then
  ufw default deny incoming
  ufw default allow outgoing
  ufw allow 22/tcp comment 'SSH'
  ufw allow 80/tcp comment 'HTTP'
  ufw allow 443/tcp comment 'HTTPS'
  ufw --force enable
  ufw status verbose
elif command -v firewall-cmd >/dev/null 2>&1; then
  systemctl enable --now firewalld
  firewall-cmd --permanent --set-default-zone=public
  firewall-cmd --permanent --add-service=ssh
  firewall-cmd --permanent --add-service=http
  firewall-cmd --permanent --add-service=https
  firewall-cmd --reload
  firewall-cmd --list-all
else
  log "WARNING: Neither ufw nor firewalld found; configure iptables/nftables manually."
fi

log "Server hardening completed successfully."
