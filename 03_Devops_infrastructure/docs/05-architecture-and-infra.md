# Requirement 6: Infrastructure Documentation & Architecture

## 1. Architecture Diagram

```text
   Users (Browser / curl)
            │
            ▼
        Internet / LAN
            │  (Firewall: Allow 22/TCP, 80/TCP, 443/TCP only)
            ▼
     Nginx Reverse Proxy / Web Server (:80)
     ├── Hostname: paytabs-app.local
     ├── Access & Error Logs (/var/log/nginx/)
     └── /health endpoint
            │
            ▼
   Hardened Linux Server (Ubuntu 24.04 / Rocky 9)
   ├── Users: adminuser (sudo), appuser (non-privileged)
   ├── SSH: Key-based auth only, PermitRootLogin no
   └── Services: nginx, ssh, rsyslog
            │
            ▼
    Prometheus Node Exporter (:9100)
    ├── Host Metrics: CPU, Memory, Disk, Network, Uptime
    └── Systemd Collector: nginx, ssh/sshd, rsyslog
            │
            ▼
      Prometheus (:9090) ──► Grafana Dashboard (:3001)
```

---

## 2. Installation Steps
1. Provision Ubuntu 24.04 LTS or Rocky Linux 9 server.
2. Run [`scripts/harden_server.sh`](../scripts/harden_server.sh) as `root` with `ADMIN_PUBKEY` exported.
3. Run [`scripts/setup_nginx.sh`](../scripts/setup_nginx.sh) to install Nginx and deploy [`configs/nginx/paytabs-portal.conf`](../configs/nginx/paytabs-portal.conf).
4. Run [`scripts/setup_monitoring.sh`](../scripts/setup_monitoring.sh) to install `node_exporter` as a `systemd` unit.
5. Deploy Prometheus & Grafana (or the full Docker stack) using [`docker/docker-compose.yml`](../docker/docker-compose.yml).

---

## 3. Configuration Details
- **SSHD**: [`configs/ssh/99-hardening.conf`](../configs/ssh/99-hardening.conf)
- **Nginx Virtual Host**: [`configs/nginx/paytabs-portal.conf`](../configs/nginx/paytabs-portal.conf)
- **Node Exporter Service**: [`configs/monitoring/node_exporter.service`](../configs/monitoring/node_exporter.service)
- **Prometheus & Alerts**: [`configs/monitoring/prometheus.yml`](../configs/monitoring/prometheus.yml), [`configs/monitoring/alert_rules.yml`](../configs/monitoring/alert_rules.yml)
- **Grafana Provisioning**: [`configs/monitoring/grafana-datasource.yml`](../configs/monitoring/grafana-datasource.yml), [`configs/monitoring/grafana-dashboard.json`](../configs/monitoring/grafana-dashboard.json)

---

## 4. Security Controls
- **Least Privilege**: Separation of administrative (`adminuser`) and application (`appuser`) accounts.
- **Zero Root SSH**: `PermitRootLogin no` and `PasswordAuthentication no` eliminate brute-force password attacks on SSH.
- **Password Hygiene**: Minimum 12-character complexity and 90-day rotation enforced via `pwquality` and `/etc/login.defs`.
- **Network Surface Reduction**: Default-deny inbound firewall permitting only `22/tcp`, `80/tcp`, and `443/tcp`.
- **HTTP Hardening**: `X-Frame-Options`, `X-Content-Type-Options`, and `X-XSS-Protection` headers configured in Nginx.

---

## 5. Monitoring & Automation Setup
- **Continuous Metrics**: `node_exporter` exposes hardware, OS, and `systemd` unit metrics on `:9100`.
- **On-Demand Diagnostics**: [`scripts/healthcheck.sh`](../scripts/healthcheck.sh) outputs a concise health summary (hostname, uptime, CPU, memory, disk, Nginx status, top 5 memory processes).

---

## 6. Troubleshooting Notes
- Always run `sudo nginx -t` and `sudo sshd -t` before reloading services to avoid downtime.
- Use `ss -tulpn` to confirm port bindings and `journalctl -u <service> -n 50` for service startup errors.
- Refer to [`docs/04-troubleshooting-report.md`](04-troubleshooting-report.md) for the complete web-outage RCA playbook.
