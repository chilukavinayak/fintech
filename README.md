# 🏦 FinTech Platform - Enterprise AWS EKS Architecture

> **Production-Ready, Multi-Million User Scale, Zero-Downtime Fintech Platform**

## 📋 Table of Contents

1. [Quick Start](#quick-start)
2. [Local Development](#local-development)
3. [AWS EKS Deployment](#aws-eks-deployment)
4. [Architecture Overview](#architecture-overview)
5. [Project Structure](#project-structure)
6. [Configuration](#configuration)

---

## 🚀 Quick Start

### Local Development (Docker Compose - Easiest)

```bash
# 1. Clone repository
git clone https://github.com/fintech/platform.git
cd fintech-platform

# 2. Deploy locally
./scripts/local-deploy.sh docker-compose

# 3. Verify
open http://localhost:8080/actuator/health
```

### AWS EKS Production

```bash
# 1. Deploy infrastructure
cd infrastructure/terraform/environments/prod
terraform init && terraform apply

# 2. Configure kubectl
aws eks update-kubeconfig --name fintech-prod-eks

# 3. Deploy applications
helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
  --namespace fintech \
  --values ./helm-charts/fintech-platform/values-prod.yaml
```

---

## 🏠 Local Development

We support multiple local deployment options:

| Method | Best For | Command |
|--------|----------|---------|
| **Docker Compose** | Quick testing, debugging | `./scripts/local-deploy.sh docker-compose` |
| **Minikube** | Full K8s experience | `./scripts/local-deploy.sh minikube` |
| **Kind** | CI/CD testing, multi-node | `./scripts/local-deploy.sh kind` |
| **Docker Desktop** | Mac/Windows users | `./scripts/local-deploy.sh docker-desktop` |

### Prerequisites

```bash
# Required for all methods
java -version      # Java 17+
mvn -version       # Maven 3.9+
docker --version   # Docker 24+
kubectl version    # kubectl 1.28+
helm version       # Helm 3.12+

# For specific methods
minikube version   # If using Minikube
kind version       # If using Kind
```

### Configuration

All URLs are externalized via environment variables:

```yaml
# Local development (application-local.yml)
services:
  auth:
    url: http://localhost:8081
  payment:
    url: http://localhost:8082

# Docker Compose (application-docker.yml)
services:
  auth:
    url: http://auth-service:8080
  payment:
    url: http://payment-service:8080

# Kubernetes (application-k8s-local.yml)
services:
  auth:
    url: http://auth-service.fintech-local.svc.cluster.local:8080
```

See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) for detailed instructions.

---

## ☁️ AWS EKS Deployment

### Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                         AWS CLOUD                               │
│  ┌─────────────┐    ┌─────────────┐    ┌─────────────────────┐ │
│  │ CloudFront  │───▶│     ALB     │───▶│  NGINX Ingress      │ │
│  │    + WAF    │    │  (NLB/ALB)  │    │  Controller         │ │
│  └─────────────┘    └─────────────┘    └─────────────────────┘ │
│                                                   │             │
│  ┌────────────────────────────────────────────────┼──────────┐ │
│  │                    EKS CLUSTER                 │          │ │
│  │  ┌─────────────┐ ┌─────────────┐ ┌─────────────▼──────┐  │ │
│  │  │API Gateway  │ │   Payment   │ │  Auth Service      │  │ │
│  │  │  (Spring)   │ │  Service    │ │  (OAuth2/JWT)      │  │ │
│  │  └─────────────┘ └─────────────┘ └────────────────────┘  │ │
│  │                                                          │ │
│  │  ┌─────────────┐ ┌─────────────┐ ┌─────────────────────┐ │ │
│  │  │   Order     │ │ Notification│ │  Observability      │ │ │
│  │  │  Service    │ │  Service    │ │  (Prom/Grafana)     │ │ │
│  │  └─────────────┘ └─────────────┘ └─────────────────────┘ │ │
│  │                                                          │ │
│  │  ┌─────────────┐ ┌─────────────┐ ┌─────────────────────┐ │ │
│  │  │RDS Aurora   │ │   Redis     │ │  MSK Kafka          │ │ │
│  │  │PostgreSQL   │ │  Cluster    │ │  (Event Streaming)  │ │ │
│  │  └─────────────┘ └─────────────┘ └─────────────────────┘ │ │
│  └──────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
```

### Deployment Steps

```bash
# 1. Infrastructure (Terraform)
cd infrastructure/terraform/environments/prod
terraform init
terraform apply

# 2. Configure kubectl
aws eks update-kubeconfig --region us-east-1 --name fintech-prod-eks

# 3. Deploy core components
kubectl apply -f gitops/argocd/applications/fintech-prod.yaml

# 4. Or use Helm directly
helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
  --namespace fintech \
  --values ./helm-charts/fintech-platform/values-prod.yaml
```

See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) for complete instructions.

---

## 🏗️ Architecture Overview

### Key Features

| Feature | Implementation |
|---------|----------------|
| **Scalability** | HPA (5→50 pods), Cluster Autoscaler, Karpenter |
| **Security** | IRSA, Network Policies, mTLS, External Secrets |
| **Reliability** | Blue-Green, Canary, Circuit Breakers, PDBs |
| **Observability** | Prometheus, Grafana, Loki, Distributed Tracing |
| **CI/CD** | GitHub Actions, ArgoCD, Security Scanning |

### Technology Stack

- **Infrastructure:** AWS EKS, Terraform, VPC, RDS, ElastiCache, MSK
- **Backend:** Java 17, Spring Boot 3, Spring Cloud Gateway
- **Frontend:** React (optional)
- **Data:** PostgreSQL (RDS), Redis, Kafka, S3
- **Observability:** Prometheus, Grafana, Loki, Tempo
- **Security:** OAuth2, JWT, IRSA, Network Policies

---

## 📁 Project Structure

```
fintech-platform/
├── 📚 docs/
│   ├── architecture.md           # Complete architecture guide
│   ├── DEPLOYMENT.md             # Deployment instructions
│   ├── interview-prep.md         # Interview preparation
│   └── runbook.md                # Operations runbook
│
├── 🏗️ infrastructure/terraform/
│   ├── modules/
│   │   ├── vpc/                  # Multi-AZ VPC
│   │   ├── eks/                  # EKS cluster
│   │   └── ...                   # RDS, Redis, MSK
│   └── environments/
│       ├── dev/
│       ├── staging/
│       └── prod/                 # Production config
│
├── ☕ applications/               # Java Spring Boot services
│   ├── api-gateway/              # Spring Cloud Gateway
│   ├── payment-service/          # PCI-DSS payments
│   ├── auth-service/             # OAuth2 + JWT
│   ├── order-service/            # Order management
│   └── notification-service/     # WebSocket notifications
│
├── ⛵ helm-charts/
│   └── fintech-platform/
│       ├── values.yaml           # Base values
│       ├── values-local.yaml     # Local development
│       ├── values-prod.yaml      # Production
│       └── templates/            # K8s manifests
│
├── 🔄 .github/workflows/
│   ├── build-and-deploy.yaml     # CI/CD pipeline
│   └── rollback.yaml             # Emergency rollback
│
├── 🔒 security/
│   ├── network-policies/         # Zero-trust policies
│   ├── rbac/                     # RBAC configs
│   └── opa-policies/             # Policy enforcement
│
├── 📊 observability/
│   └── prometheus/               # Monitoring config
│
├── 🌐 gitops/argocd/             # GitOps configurations
│
├── 🐳 docker/
│   └── docker-compose.yml        # Local development
│
└── 🔧 scripts/
    ├── local-deploy.sh           # Local deployment helper
    └── diagnose.sh               # Diagnostic script
```

---

## ⚙️ Configuration

### URL Configuration

All service URLs are externalized via environment variables:

```bash
# Environment variables for services
export AUTH_SERVICE_URL=http://auth-service:8080
export PAYMENT_SERVICE_URL=http://payment-service:8080
export ORDER_SERVICE_URL=http://order-service:8080
export REDIS_HOST=redis-master
export KAFKA_BOOTSTRAP_SERVERS=kafka:9092
```

### Spring Profiles

| Profile | Use Case |
|---------|----------|
| `local` | Local development (IntelliJ/Eclipse) |
| `docker` | Docker Compose |
| `k8s-local` | Minikube/Kind/Docker Desktop |
| `prod` | AWS EKS Production |

---

## 📖 Documentation

- **[Architecture Guide](docs/architecture.md)** - Complete system design
- **[Deployment Guide](docs/DEPLOYMENT.md)** - Local & AWS EKS deployment
- **[Interview Prep](docs/interview-prep.md)** - How to present this system
- **[Operations Runbook](docs/runbook.md)** - Incident response procedures

---

## 🔧 Useful Commands

```bash
# Local deployment
./scripts/local-deploy.sh docker-compose
./scripts/local-deploy.sh minikube

# Diagnostics
./scripts/diagnose.sh fintech-local

# Port forwarding
kubectl port-forward -n fintech svc/api-gateway 8080:8080

# View logs
kubectl logs -n fintech -l app=api-gateway --tail=100

# Rollback
helm rollback fintech-platform -n fintech
```

---

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Run tests: `mvn test`
5. Submit a pull request

---

## 📞 Support

- **Slack:** #fintech-platform-support
- **On-call:** PagerDuty rotation
- **Documentation:** [Confluence](https://wiki.fintech-platform.com)

---

**Built with ❤️ by the FinTech Platform Team**
