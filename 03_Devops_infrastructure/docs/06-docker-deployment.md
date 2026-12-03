# Requirement 7: Docker Deployment

## 1. Single-Container Nginx Deployment
Run the exact required Nginx deployment command:
```bash
docker run -d --name nginx -p 8080:80 nginx
```
Verify the container is running and serving HTTP traffic:
```bash
docker ps
curl -I http://localhost:8080
docker logs nginx
```

---

## 2. Custom Portal + Monitoring Stack (Docker Compose)
Files: [`docker/Dockerfile`](../docker/Dockerfile) and [`docker/docker-compose.yml`](../docker/docker-compose.yml)

Start Nginx, Node Exporter, Prometheus, and Grafana together:
```bash
cd docker
docker compose up -d --build
```
Access endpoints:
- **Nginx Portal**: `http://localhost:8080` (Health: `http://localhost:8080/health`)
- **Node Exporter**: `http://localhost:9100/metrics`
- **Prometheus**: `http://localhost:9090`
- **Grafana**: `http://localhost:3001` (`admin` / `paytabs-demo`)

Stop the stack:
```bash
docker compose down
```

---

## 3. Core Docker Concepts Explained

### Images
An **image** (e.g., `nginx:1.27-alpine`) is a read-only, immutable filesystem template containing the application binary, runtime libraries, and default configuration layers. Images are built from a `Dockerfile` (`docker build`) or pulled from a registry (`docker pull`).

### Containers
A **container** (`--name nginx`) is a live, isolated runnable instance of an image with its own writable layer, process namespace, and network interface. Multiple containers can run concurrently from the same image without interfering with each other.

### Port Mapping
The `-p 8080:80` flag publishes container port `80` (where Nginx listens internally) onto host port `8080`. Traffic sent to `http://localhost:8080` on the host machine is forwarded by Docker's network bridge into port `80` inside the container.

### Logs
Docker captures `stdout` and `stderr` from the container's PID 1 process (Nginx access and error streams) so operators can inspect runtime behavior without entering the container:
```bash
docker logs -f --tail 50 nginx
```

### Restart Policies
Restart policies control whether the Docker daemon automatically restarts a container on exit or host reboot:
- `no` (default): Do not automatically restart.
- `on-failure[:max-retries]`: Restart only if the container exits with a non-zero exit code.
- `always`: Always restart regardless of exit code, including on daemon startup.
- `unless-stopped` (used in `docker-compose.yml`): Always restart unless an operator explicitly runs `docker stop`.
