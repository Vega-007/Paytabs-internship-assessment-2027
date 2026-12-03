# Requirement 4: Network & Service Troubleshooting Report

> **Note**: This document is a structured troubleshooting & Root Cause Analysis (RCA) playbook demonstrating the diagnostic workflow on an Ubuntu/Nginx host (documented scenario, not captured from a live Ubuntu VM).

## 1. Problem Statement
Users and monitoring alerts report that the hosted web portal (`http://paytabs-app.local` / `http://<server-ip>`) is unreachable and returns connection timeouts or `ERR_CONNECTION_REFUSED` from client browsers.

---

## 2. Investigation Performed

### Step 1: Verify Network Reachability & Routing
```bash
ping -c 4 <server-ip>
traceroute <server-ip>
```
- **Observation**: ICMP echo replies succeed with low latency (`< 2ms`), and `traceroute` reaches the host without intermediate packet drops. Layer-3 routing is healthy.

### Step 2: Test Local vs. Remote HTTP Connectivity
```bash
curl -v http://localhost
curl -v http://<server-ip>
```
- **Observation**: `curl` fails with `Failed to connect to localhost port 80: Connection refused`, indicating no process is actively accepting connections on TCP port `80` (or the firewall is dropping external traffic).

### Step 3: Inspect Listening Sockets
```bash
ss -tulpn | grep -E ':80|:443'
# Alternative legacy command:
netstat -tulpn | grep -E ':80|:443'
```
- **Observation**: Neither `ss -tulpn` nor `netstat -tulpn` lists `nginx` listening on `0.0.0.0:80`.

### Step 4: Check Service Status & System Logs
```bash
sudo systemctl status nginx --no-pager
sudo journalctl -u nginx -n 50 --no-pager
sudo nginx -t
```
- **Observation**:
  - `systemctl status nginx` reports `Active: failed (Result: exit-code)`.
  - `journalctl -u nginx` and `nginx -t` report a configuration syntax/path error (`nginx: [emerg] open() "/var/log/nginx/paytabs-portal.access.log" failed` or missing `;` in `/etc/nginx/sites-enabled/paytabs-portal.conf`), causing the reload/restart to fail.
  - Additionally, verify firewall rules (`sudo ufw status verbose`) to confirm port `80/tcp` is allowed for remote clients.

---

## 3. Root Cause
Nginx failed to start after a configuration change due to an invalid directive / missing log directory in the site configuration, leaving TCP port `80` unbound (`Connection refused`).

---

## 4. Resolution
1. Fix the Nginx configuration issue (or ensure `/var/log/nginx` exists with proper permissions) and validate syntax:
   ```bash
   sudo mkdir -p /var/log/nginx
   sudo nginx -t
   ```
2. Restart Nginx and verify it is active and enabled on boot:
   ```bash
   sudo systemctl enable --now nginx
   sudo systemctl status nginx --no-pager
   ```
3. Confirm port `80` is bound and allowed by the firewall:
   ```bash
   ss -tulpn | grep ':80'
   sudo ufw allow 80/tcp
   ```
4. Verify end-to-end HTTP responses locally and externally:
   ```bash
   curl -I http://localhost
   curl -I http://paytabs-app.local
   ```
   Both return `HTTP/1.1 200 OK`.
