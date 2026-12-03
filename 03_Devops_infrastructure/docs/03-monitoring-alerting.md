# Requirement 3: Monitoring & Alerting (Node Exporter, Prometheus, Grafana)

## 1. Objective
Collect host-level metrics (CPU, Memory, Disk usage & availability, Network utilization, Uptime) and systemd unit states (`nginx`, `ssh`/`sshd`, `rsyslog`) using **Node Exporter**, scraped by **Prometheus** and visualized in **Grafana**.

Automated script: [`scripts/setup_monitoring.sh`](../scripts/setup_monitoring.sh)  
Systemd unit: [`configs/monitoring/node_exporter.service`](../configs/monitoring/node_exporter.service)  
Prometheus config: [`configs/monitoring/prometheus.yml`](../configs/monitoring/prometheus.yml)  
Alert rules: [`configs/monitoring/alert_rules.yml`](../configs/monitoring/alert_rules.yml)  
Grafana dashboard: [`configs/monitoring/grafana-dashboard.json`](../configs/monitoring/grafana-dashboard.json)

---

## 2. Metrics Collected

| Metric Category | Prometheus / Node Exporter Metric |
| :--- | :--- |
| **CPU Usage** | `node_cpu_seconds_total{mode!="idle"}` |
| **Memory Usage** | `node_memory_MemTotal_bytes`, `node_memory_MemAvailable_bytes` |
| **Disk Usage & Free Space** | `node_filesystem_size_bytes`, `node_filesystem_avail_bytes` |
| **Network Utilization** | `node_network_receive_bytes_total`, `node_network_transmit_bytes_total` |
| **Server Uptime** | `time() - node_boot_time_seconds` |
| **Systemd Services (`nginx`, `ssh`, `rsyslog`)** | `node_systemd_unit_state{name=~"nginx\\.service\|ssh\\.service\|sshd\\.service\|rsyslog\\.service"}` |

---

## 3. Alerting Rules ([`alert_rules.yml`](../configs/monitoring/alert_rules.yml))
- `HighCPUUsage`: Triggers warning when CPU > 85% for 2 minutes.
- `HighMemoryUsage`: Triggers warning when memory usage > 85% for 2 minutes.
- `LowDiskSpace`: Triggers critical alert when `/` free space < 15% for 5 minutes.
- `SystemdServiceDown`: Triggers critical alert when `nginx`, `ssh`/`sshd`, or `rsyslog` leaves `active` state.

---

## 4. Verification Commands
```bash
# Verify Node Exporter systemd unit & metrics endpoint
sudo systemctl status node_exporter --no-pager
curl -s http://localhost:9100/metrics | grep -E '^(node_cpu_seconds_total|node_memory_MemAvailable_bytes|node_filesystem_avail_bytes|node_systemd_unit_state)' | head -n 20

# Launch Prometheus & Grafana via Docker Compose
cd docker && docker compose up -d prometheus grafana
# Prometheus UI: http://localhost:9090
# Grafana UI:    http://localhost:3001 (admin / paytabs-demo)
```
