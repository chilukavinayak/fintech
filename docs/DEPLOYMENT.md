# 🚀 Deployment Guide

> **Complete deployment instructions for AWS EKS and Local Development**

---

## 📋 Table of Contents

1. [Local Development Deployment](#local-development-deployment)
   - [Option A: Docker Compose](#option-a-docker-compose-simplest)
   - [Option B: Minikube](#option-b-minikube)
   - [Option C: Kind](#option-c-kind)
   - [Option D: Docker Desktop Kubernetes](#option-d-docker-desktop-kubernetes)
2. [AWS EKS Production Deployment](#aws-eks-production-deployment)
3. [Environment Configuration](#environment-configuration)
4. [Troubleshooting](#troubleshooting)

---

## 🏠 Local Development Deployment

### Prerequisites

```bash
# Required tools
java -version          # Java 17+
mvn -version           # Maven 3.9+
docker --version       # Docker 24+
kubectl version        # kubectl 1.28+

# For specific options:
minikube version       # If using Minikube
kind version           # If using Kind
helm version           # Helm 3.12+
```

---

### Option A: Docker Compose (Simplest)

**Best for:** Quick local testing, no Kubernetes needed

```bash
# 1. Clone and build
git clone https://github.com/fintech/platform.git
cd platform

# 2. Build all services
mvn clean package -DskipTests -f applications/pom.xml

# 3. Start infrastructure and services
docker-compose -f docker/docker-compose.yml up -d

# 4. Verify
docker-compose ps
curl http://localhost:8080/actuator/health
```

**Docker Compose File:**

```yaml
# docker/docker-compose.yml
version: '3.8'

services:
  # Infrastructure
  postgres:
    image: postgres:15-alpine
    environment:
      POSTGRES_USER: fintech
      POSTGRES_PASSWORD: fintech
      POSTGRES_DB: fintech
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"

  kafka:
    image: confluentinc/cp-kafka:latest
    ports:
      - "9092:9092"
    environment:
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092

  zookeeper:
    image: confluentinc/cp-zookeeper:latest
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181

  # Microservices
  auth-service:
    build: ../applications/auth-service
    ports:
      - "8081:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - DB_HOST=postgres
      - REDIS_HOST=redis
    depends_on:
      - postgres
      - redis

  payment-service:
    build: ../applications/payment-service
    ports:
      - "8082:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - DB_HOST=postgres
      - REDIS_HOST=redis
      - KAFKA_BOOTSTRAP_SERVERS=kafka:29092
    depends_on:
      - postgres
      - redis
      - kafka

  order-service:
    build: ../applications/order-service
    ports:
      - "8083:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - DB_HOST=postgres
      - REDIS_HOST=redis
    depends_on:
      - postgres
      - redis

  notification-service:
    build: ../applications/notification-service
    ports:
      - "8084:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - REDIS_HOST=redis
    depends_on:
      - redis

  api-gateway:
    build: ../applications/api-gateway
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - REDIS_HOST=redis
    depends_on:
      - auth-service
      - payment-service
      - order-service

volumes:
  postgres_data:
```

---

### Option B: Minikube

**Best for:** Full Kubernetes experience locally

```bash
# 1. Start Minikube with sufficient resources
minikube start --cpus=4 --memory=8192 --driver=docker

# 2. Enable ingress addon
minikube addons enable ingress

# 3. Build images inside Minikube
eval $(minikube docker-env)

# 4. Build services
cd applications/api-gateway
docker build -t api-gateway:latest .
cd ../payment-service
docker build -t payment-service:latest .
# ... repeat for other services

# 5. Deploy using Helm
kubectl create namespace fintech-local

helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
  --namespace fintech-local \
  --values ./helm-charts/fintech-platform/values-local.yaml \
  --wait

# 6. Access services
minikube service api-gateway -n fintech-local

# Or get URL
minikube service api-gateway -n fintech-local --url

# 7. Open dashboard
minikube dashboard
```

---

### Option C: Kind (Kubernetes in Docker)

**Best for:** CI/CD testing, multi-node clusters locally

```bash
# 1. Create cluster config (kind-config.yaml)
cat > kind-config.yaml <<EOF
kind: Cluster
apiVersion: kind.x-k8s.io/v1alpha4
nodes:
  - role: control-plane
    extraPortMappings:
      - containerPort: 30080
        hostPort: 8080
        protocol: TCP
  - role: worker
  - role: worker
EOF

# 2. Create cluster
kind create cluster --config kind-config.yaml --name fintech-local

# 3. Build and load images
# Build locally
docker build -t api-gateway:latest applications/api-gateway
docker build -t payment-service:latest applications/payment-service
# ... build others

# Load into Kind
kind load docker-image api-gateway:latest --name fintech-local
kind load docker-image payment-service:latest --name fintech-local
# ... load others

# 4. Deploy
kubectl create namespace fintech-local
helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
  --namespace fintech-local \
  --values ./helm-charts/fintech-platform/values-local.yaml

# 5. Access via port-forward
kubectl port-forward -n fintech-local svc/api-gateway 8080:8080
```

---

### Option D: Docker Desktop Kubernetes

**Best for:** Mac/Windows users, simplest K8s setup

```bash
# 1. Enable Kubernetes in Docker Desktop settings
# Settings -> Kubernetes -> Enable Kubernetes

# 2. Verify
kubectl config current-context  # Should show docker-desktop

# 3. Build images (Docker Desktop shares Docker daemon with K8s)
docker build -t api-gateway:latest applications/api-gateway
docker build -t payment-service:latest applications/payment-service
# ... build others

# 4. Deploy
kubectl create namespace fintech-local

helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
  --namespace fintech-local \
  --values ./helm-charts/fintech-platform/values-local.yaml

# 5. Access
kubectl port-forward -n fintech-local svc/api-gateway 8080:8080

# Or use LoadBalancer (Docker Desktop provides)
# Change apiGateway.service.type to LoadBalancer in values
```

---

## ☁️ AWS EKS Production Deployment

### Prerequisites

```bash
# AWS CLI
aws --version  # >= 2.0
aws configure  # Set credentials

# Tools
terraform --version  # >= 1.5.0
kubectl version --client  # >= 1.28
helm version  # >= 3.12
```

### Step 1: Deploy Infrastructure

```bash
# 1. Navigate to environment
cd infrastructure/terraform/environments/prod

# 2. Initialize Terraform
terraform init

# 3. Plan deployment
terraform plan -var-file="terraform.tfvars" -out=tfplan

# 4. Apply (takes ~30 minutes)
terraform apply tfplan

# 5. Configure kubectl
aws eks update-kubeconfig \
  --region us-east-1 \
  --name fintech-prod-eks

# 6. Verify cluster
kubectl get nodes
kubectl get pods -n kube-system
```

### Step 2: Install Core Components

```bash
# 1. Install NGINX Ingress Controller
helm upgrade --install ingress-nginx ingress-nginx \
  --repo https://kubernetes.github.io/ingress-nginx \
  --namespace ingress-nginx \
  --create-namespace \
  --set controller.service.type=LoadBalancer \
  --set controller.service.annotations."service\.beta\.kubernetes\.io/aws-load-balancer-type"=nlb \
  --wait

# 2. Install cert-manager for TLS
helm upgrade --install cert-manager cert-manager \
  --repo https://charts.jetstack.io \
  --namespace cert-manager \
  --create-namespace \
  --set installCRDs=true \
  --wait

# 3. Install AWS Load Balancer Controller (optional, for ALB)
helm upgrade --install aws-load-balancer-controller aws-load-balancer-controller \
  --repo https://aws.github.io/eks-charts \
  --namespace kube-system \
  --set clusterName=fintech-prod-eks \
  --set serviceAccount.create=false \
  --set serviceAccount.name=aws-load-balancer-controller

# 4. Install External Secrets Operator
helm upgrade --install external-secrets external-secrets \
  --repo https://charts.external-secrets.io \
  --namespace external-secrets \
  --create-namespace \
  --wait
```

### Step 3: Configure Secrets

```bash
# 1. Create AWS Secrets Manager secrets
aws secretsmanager create-secret \
  --name prod/payment-service/stripe \
  --secret-string '{"api_key":"sk_live_..."}'

aws secretsmanager create-secret \
  --name prod/payment-service/db-credentials \
  --secret-string '{"username":"payment","password":"..."}'

# 2. Create ExternalSecret resources
kubectl apply -f - <<EOF
apiVersion: external-secrets.io/v1beta1
kind: ExternalSecret
metadata:
  name: payment-service-secrets
  namespace: fintech
spec:
  refreshInterval: 1h
  secretStoreRef:
    kind: ClusterSecretStore
    name: aws-secrets-manager
  target:
    name: payment-service-secrets
    creationPolicy: Owner
  data:
    - secretKey: STRIPE_API_KEY
      remoteRef:
        key: prod/payment-service/stripe
        property: api_key
EOF
```

### Step 4: Deploy Applications

```bash
# Option A: Using Helm directly
kubectl create namespace fintech

helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
  --namespace fintech \
  --values ./helm-charts/fintech-platform/values-prod.yaml \
  --set global.image.tag=v2.5.1 \
  --atomic \
  --timeout 15m \
  --wait

# Option B: Using ArgoCD (GitOps)
kubectl create namespace argocd
kubectl apply -n argocd -f https://raw.githubusercontent.com/argoproj/argo-cd/stable/manifests/install.yaml

# Apply application
kubectl apply -f gitops/argocd/applications/fintech-prod.yaml
```

### Step 5: Verify Deployment

```bash
# Check all pods
kubectl get pods -n fintech

# Check services
kubectl get svc -n fintech

# Check ingress
kubectl get ingress -n fintech

# Test API
export API_URL=$(kubectl get ingress -n fintech -o jsonpath='{.items[0].status.loadBalancer.ingress[0].hostname}')
curl https://$API_URL/actuator/health

# View logs
kubectl logs -n fintech -l app=api-gateway --tail=100
```

---

## ⚙️ Environment Configuration

### URL Configuration Matrix

| Environment | URL Source | Configuration Method |
|-------------|------------|---------------------|
| **Local Dev** | Hardcoded localhost | `application-local.yml` |
| **Docker Compose** | Service names | `application-docker.yml` |
| **Minikube/Kind** | K8s DNS | `application-k8s-local.yml` |
| **AWS EKS** | K8s DNS + Env Vars | `application-prod.yml` + ConfigMap |

### Externalized Configuration

All URLs are externalized via environment variables:

```yaml
# In your deployment.yaml
env:
  # Service discovery URLs
  - name: AUTH_SERVICE_URL
    value: "http://auth-service.{{ .Release.Namespace }}.svc.cluster.local:8080"
  
  - name: PAYMENT_SERVICE_URL
    valueFrom:
      configMapKeyRef:
        name: fintech-config
        key: payment.service.url
  
  # External services
  - name: STRIPE_API_URL
    value: "https://api.stripe.com"
  
  - name: REDIS_HOST
    valueFrom:
      secretKeyRef:
        name: redis-credentials
        key: host
```

### ConfigMap for Environment URLs

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: fintech-config
  namespace: fintech
data:
  # Internal service URLs
  auth.service.url: "http://auth-service.fintech.svc.cluster.local:8080"
  payment.service.url: "http://payment-service.fintech.svc.cluster.local:8080"
  order.service.url: "http://order-service.fintech.svc.cluster.local:8080"
  notification.service.url: "http://notification-service.fintech.svc.cluster.local:8080"
  
  # Infrastructure URLs
  redis.host: "redis-master.fintech.svc.cluster.local"
  redis.port: "6379"
  kafka.bootstrap.servers: "kafka.fintech.svc.cluster.local:9092"
  
  # External API URLs
  stripe.api.url: "https://api.stripe.com"
  
  # Frontend URLs (for CORS)
  cors.allowed.origins: "https://fintech-platform.com,https://admin.fintech-platform.com"
```

---

## 🔧 Troubleshooting

### Local Development Issues

```bash
# Pods stuck in Pending
kubectl describe pod -n fintech-local <pod-name>
# Common causes: Insufficient resources, PVC not bound

# ImagePullBackOff
# Ensure images are built and loaded into local registry/minikube/kind
minikube image load api-gateway:latest
kind load docker-image api-gateway:latest --name fintech-local

# Service unavailable
curl http://localhost:8080/actuator/health
# Check port-forward: kubectl port-forward -n fintech-local svc/api-gateway 8080:8080

# Database connection failed
kubectl logs -n fintech-local deployment/payment-service | grep -i "connection"
# Verify postgres is running: kubectl get pods -n fintech-local -l app=postgresql
```

### AWS EKS Issues

```bash
# Pods can't pull images
# Verify ECR access and IRSA configuration
kubectl describe pod -n fintech <pod-name>

# Ingress not working
kubectl get ingress -n fintech
kubectl logs -n ingress-nginx deployment/ingress-nginx-controller

# DNS not resolving
# Check CoreDNS: kubectl logs -n kube-system -l k8s-app=kube-dns

# RDS connection timeout
# Verify security groups allow traffic from EKS nodes
aws ec2 describe-security-groups --group-ids <sg-id>

# High latency
kubectl top pods -n fintech
kubectl top nodes
# Check HPA: kubectl get hpa -n fintech
```

### Quick Diagnostics Script

```bash
#!/bin/bash
# diagnose.sh - Run to check cluster health

echo "=== Node Status ==="
kubectl get nodes

echo "=== Pod Status ==="
kubectl get pods --all-namespaces | grep -v Running | grep -v Completed

echo "=== Events (Warnings) ==="
kubectl get events --all-namespaces --field-selector type=Warning --sort-by='.lastTimestamp' | tail -20

echo "=== HPA Status ==="
kubectl get hpa --all-namespaces

echo "=== Ingress Status ==="
kubectl get ingress --all-namespaces

echo "=== Top Resource Usage ==="
kubectl top pods --all-namespaces --sort-by=cpu | head -10
```

---

## 📚 Next Steps

1. **Local Development:** Start with Docker Compose for fastest feedback loop
2. **Testing:** Use Minikube or Kind for Kubernetes-specific testing
3. **Staging:** Deploy to AWS EKS staging environment
4. **Production:** Use GitOps (ArgoCD) for production deployments

For detailed architecture information, see [architecture.md](./architecture.md).
For interview preparation, see [interview-prep.md](./interview-prep.md).
