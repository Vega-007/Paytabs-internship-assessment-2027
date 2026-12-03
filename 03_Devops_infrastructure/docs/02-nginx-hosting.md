# Requirement 2: Web Application Hosting (Nginx)

## 1. Objective
Install Nginx, host a custom portal page, configure a custom hostname, separate access/error logs, and validate HTTP access via `localhost` and server IP.

Automated script: [`scripts/setup_nginx.sh`](../scripts/setup_nginx.sh)  
Nginx config: [`configs/nginx/paytabs-portal.conf`](../configs/nginx/paytabs-portal.conf)  
Sample site: [`configs/nginx/index.html`](../configs/nginx/index.html)

---

## 2. Configuration Details
- **Document Root**: `/var/www/paytabs-portal/html/index.html`
- **Custom Hostname**: `paytabs-app.local` (mapped in `/etc/hosts` for local testing)
- **Access Log**: `/var/log/nginx/paytabs-portal.access.log`
- **Error Log**: `/var/log/nginx/paytabs-portal.error.log`
- **Health Endpoint**: `GET /health` returns `200 OK` JSON `{"status":"UP","service":"nginx-portal"}`

---

## 3. Setup & Validation Commands
```bash
sudo bash scripts/setup_nginx.sh

# Validate syntax and service status
sudo nginx -t
sudo systemctl status nginx --no-pager

# Validate via localhost, server IP, and custom hostname
curl -i http://localhost
curl -i http://<server-ip>
curl -i http://paytabs-app.local
curl -s http://localhost/health

# Inspect logs
sudo tail -n 10 /var/log/nginx/paytabs-portal.access.log
sudo tail -n 10 /var/log/nginx/paytabs-portal.error.log
```
