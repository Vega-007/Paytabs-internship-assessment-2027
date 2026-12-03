# Requirement 1: Linux Server Setup & Hardening

## 1. Objective
Provision and harden an Ubuntu 24.04 LTS (or Rocky Linux 9) server simulating a production web host with least-privilege users, SSH key authentication, strict password policies, and a minimal firewall footprint.

Automated script: [`scripts/harden_server.sh`](../scripts/harden_server.sh)  
SSH drop-in config: [`configs/ssh/99-hardening.conf`](../configs/ssh/99-hardening.conf)

---

## 2. Commands Executed

### User Management & Sudo Access
```bash
sudo useradd -m -s /bin/bash adminuser
sudo useradd -m -s /bin/bash appuser
sudo usermod -aG sudo adminuser        # Ubuntu/Debian (use 'wheel' on Rocky Linux)
```

### SSH Key-Based Authentication
```bash
sudo mkdir -p /home/adminuser/.ssh
sudo chmod 700 /home/adminuser/.ssh
sudo tee /home/adminuser/.ssh/authorized_keys <<< "<YOUR_PUBLIC_KEY>"
sudo chmod 600 /home/adminuser/.ssh/authorized_keys
sudo chown -R adminuser:adminuser /home/adminuser/.ssh
```

### Password Policy
- `/etc/login.defs`: `PASS_MAX_DAYS 90`, `PASS_MIN_DAYS 7`, `PASS_WARN_AGE 14`
- `/etc/security/pwquality.conf.d/99-paytabs-policy.conf`: minimum length `12`, at least 1 uppercase, 1 lowercase, 1 digit, and 1 special character (`dcredit=-1`, `ucredit=-1`, `lcredit=-1`, `ocredit=-1`, `maxrepeat=3`).

### Disable Direct Root SSH Login & Password Auth
Install [`configs/ssh/99-hardening.conf`](../configs/ssh/99-hardening.conf) into `/etc/ssh/sshd_config.d/99-hardening.conf`:
```bash
sudo sshd -t
sudo systemctl reload ssh
```

### Firewall (Allow Only Ports 22, 80, 443)
Ubuntu (`ufw`):
```bash
sudo ufw default deny incoming
sudo ufw default allow outgoing
sudo ufw allow 22/tcp comment 'SSH'
sudo ufw allow 80/tcp comment 'HTTP'
sudo ufw allow 443/tcp comment 'HTTPS'
sudo ufw --force enable
sudo ufw status verbose
```
Rocky Linux (`firewalld`):
```bash
sudo systemctl enable --now firewalld
sudo firewall-cmd --permanent --add-service=ssh
sudo firewall-cmd --permanent --add-service=http
sudo firewall-cmd --permanent --add-service=https
sudo firewall-cmd --reload
sudo firewall-cmd --list-all
```

---

## 3. Validation Commands
```bash
id adminuser && id appuser
groups adminuser
sudo -l -U adminuser
sudo sshd -T | grep -E 'permitrootlogin|passwordauthentication|pubkeyauthentication|allowusers'
sudo ufw status numbered
ssh -i ~/.ssh/id_ed25519 root@<server-ip>       # Expected: Permission denied (publickey)
ssh -i ~/.ssh/id_ed25519 adminuser@<server-ip>  # Expected: Login succeeds
```
