# PayTabs Internship Assessment 2027

This repository contains my solutions for all three technical assessments in the **PayTabs Internship Hiring 2027** process. Each folder is an independent project with its own setup instructions, source code, tests, and documentation.

---

## Assessments Overview

| Folder | Assessment | Tech Stack | Link |
| :--- | :--- | :--- | :--- |
| `01_Java_Banking_System` | Simplified Banking System POC (two connected microservices + role-based UI) | Java 21, Spring Boot 3, Spring Security, JWT, React, TypeScript, Vite | [README](01_Java_Banking_System/README.md) |
| `02_Golang_Transaction_Engine` | Standalone Transaction Processing Engine (REST API + concurrency safety) | Go (standard library only: `net/http`, `crypto/sha256`, `crypto/rand`, `sync.RWMutex`) | [README](02_Golang_Transaction_Engine/README.md) |
| `03_Devops_infrastructure` | Linux Hardening, Nginx Hosting, Monitoring, Troubleshooting & Docker | Bash, Nginx, UFW, Node Exporter, Prometheus, Grafana, Docker / Compose | [README](03_Devops_infrastructure/README.md) |

---

## Quick Run & Test Commands

### 1. Java Banking System (`01_Java_Banking_System`)
```bash
# Run System 2 (Card Processor) tests
cd 01_Java_Banking_System/backend/card-processor && mvn clean verify

# Run System 1 (Transaction Router) tests
cd 01_Java_Banking_System/backend/transaction-router && mvn clean verify

# Build React frontend
cd 01_Java_Banking_System/frontend && npm install && npm run build
```

### 2. Golang Transaction Engine (`02_Golang_Transaction_Engine`)
```bash
cd 02_Golang_Transaction_Engine
go run ./cmd/server            # Starts on :8082
go test -v -race ./...         # Runs unit, integration, and concurrency tests
go vet ./...
```

### 3. Infra / DevOps (`03_Devops_infrastructure`)
```bash
cd 03_Devops_infrastructure
./scripts/healthcheck.sh

# Docker standalone Nginx (port 8080)
docker run -d --name nginx -p 8080:80 nginx

# Docker Compose stack (Nginx + Node Exporter + Prometheus + Grafana)
cd docker && cp .env.example .env && docker compose up -d --build
```

---

## Security & Known Limitations
- **PIN Hashing**: Both Java and Go assessments use SHA-256 PIN hashing as specified; production payment systems should use HSM-backed PIN verification or salted, memory-hard KDFs (`Argon2id` / `bcrypt`).
- **In-Memory Storage**: Both backend projects use in-memory storage as requested, so data resets on restart.
- **Secrets**: No real production secrets or private keys are committed; environment variables are supported for JWT/internal keys and Grafana credentials.
- **Linux VM Scripts**: The Ubuntu/Rocky `ufw` and `systemd` scripts in `03_Devops_infrastructure/scripts/` are syntax-checked (`bash -n`), while live runtime verification was performed on macOS + Docker Desktop.
