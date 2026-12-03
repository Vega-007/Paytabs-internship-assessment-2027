# PayTabs DevOps & Infrastructure Assessment

This folder contains my scripts, config files, documentation, Docker setup, and test screenshots for **Assessment 3 (IT Administration, DevOps & Infrastructure)**.

## Folder Layout

```text
03_Devops_infrastructure/
├── README.md
├── scripts/
│   ├── harden_server.sh          # Req 1: Users, SSH hardening, password policy, firewall
│   ├── setup_nginx.sh            # Req 2: Nginx setup, custom hostname, logs, sample page
│   ├── setup_monitoring.sh       # Req 3: Node Exporter + systemd unit monitoring
│   └── healthcheck.sh            # Req 5: Server health report script (Linux + macOS)
├── configs/
│   ├── ssh/99-hardening.conf     # SSHD config (no root login, key auth only)
│   ├── nginx/                    # Nginx virtual host config + index.html
│   └── monitoring/               # Node Exporter service, Prometheus, alerts, Grafana dashboard
├── docker/
│   ├── Dockerfile                # Custom Nginx image
│   └── docker-compose.yml        # Nginx + Node Exporter + Prometheus + Grafana
├── docs/
│   ├── 01-linux-hardening.md
│   ├── 02-nginx-hosting.md
│   ├── 03-monitoring-alerting.md
│   ├── 04-troubleshooting-report.md
│   ├── 05-architecture-and-infra.md
│   └── 06-docker-deployment.md
├── outputs/
│   └── healthcheck-sample-run.txt
└── screenshots/                  # Screenshots from Docker, Nginx, Grafana, and healthcheck.sh
```

## What Each Requirement Maps To
1. **Linux Server Setup & Hardening**: [`scripts/harden_server.sh`](scripts/harden_server.sh), [`configs/ssh/99-hardening.conf`](configs/ssh/99-hardening.conf), [`docs/01-linux-hardening.md`](docs/01-linux-hardening.md)
2. **Nginx Web Hosting**: [`scripts/setup_nginx.sh`](scripts/setup_nginx.sh), [`configs/nginx/paytabs-portal.conf`](configs/nginx/paytabs-portal.conf), [`docs/02-nginx-hosting.md`](docs/02-nginx-hosting.md)
3. **Monitoring & Alerting**: [`scripts/setup_monitoring.sh`](scripts/setup_monitoring.sh), [`configs/monitoring/`](configs/monitoring), [`docs/03-monitoring-alerting.md`](docs/03-monitoring-alerting.md)
4. **Troubleshooting Report**: [`docs/04-troubleshooting-report.md`](docs/04-troubleshooting-report.md)
5. **Healthcheck Script**: [`scripts/healthcheck.sh`](scripts/healthcheck.sh), [`outputs/healthcheck-sample-run.txt`](outputs/healthcheck-sample-run.txt)
6. **Architecture & Docs**: [`docs/05-architecture-and-infra.md`](docs/05-architecture-and-infra.md)
7. **Docker Deployment**: [`docker/Dockerfile`](docker/Dockerfile), [`docker/docker-compose.yml`](docker/docker-compose.yml), [`docs/06-docker-deployment.md`](docs/06-docker-deployment.md)

## How to Run

### 1. Run `healthcheck.sh` Locally
```bash
cd 03_Devops_infrastructure
chmod +x scripts/healthcheck.sh
./scripts/healthcheck.sh
```

### 2. Run on a Linux Server (Ubuntu 24.04 / Rocky Linux 9)
```bash
export ADMIN_PUBKEY="$(cat ~/.ssh/id_ed25519.pub)"
sudo -E bash scripts/harden_server.sh
sudo bash scripts/setup_nginx.sh
sudo bash scripts/setup_monitoring.sh
```

### 3. Run with Docker
Standalone Nginx container:
```bash
docker run -d --name nginx -p 8080:80 nginx
curl -I http://localhost:8080
```

Full stack (Nginx + Node Exporter + Prometheus + Grafana):
```bash
cd 03_Devops_infrastructure/docker
cp .env.example .env   # Set a strong GF_ADMIN_PASSWORD
docker compose up -d --build
```
- Nginx Portal: `http://localhost:8080`
- Node Exporter Metrics (bound to localhost): `http://127.0.0.1:9100/metrics`
- Prometheus (bound to localhost): `http://127.0.0.1:9090`
- Grafana (bound to localhost): `http://127.0.0.1:3001` (credentials from `.env`)

## Note
I developed and tested the Docker stack, Nginx portal, Node Exporter/Prometheus/Grafana setup, and `healthcheck.sh` locally on macOS + Docker Desktop. Note that the Docker Compose `node_exporter` container reports container/Docker-VM metrics for cross-platform demo purposes, whereas `scripts/setup_monitoring.sh` installs `node_exporter` as a `systemd` service on Ubuntu 24.04 / Rocky Linux 9 to monitor actual Linux host metrics and `nginx`/`ssh`/`rsyslog` units. The `ufw`/`systemd` scripts (`harden_server.sh`, `setup_nginx.sh`, `setup_monitoring.sh`) are written and syntax-checked (`bash -n`), but were not executed on a live Ubuntu VM.
