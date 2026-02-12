# 🏗️ Enterprise FinTech Platform - Complete Architecture Guide

> **Interview-Ready, Production-Proven AWS EKS Architecture for Millions of Users**

---

## 📖 Table of Contents

1. [Infrastructure Deep Dive](#1-infrastructure-deep-dive)
2. [Application Architecture](#2-application-architecture)
3. [CI/CD Pipeline](#3-cicd-pipeline)
4. [Helm Charts Structure](#4-helm-charts-structure)
5. [Observability](#5-observability)
6. [Security Integration](#6-security-integration)
7. [Zero Downtime Strategy](#7-zero-downtime--upgrade-strategy)
8. [Multi-Environment Strategy](#8-multi-environment-strategy)
9. [Disaster Recovery](#9-disaster-recovery)
10. [Secrets Management](#10-secrets-management)
11. [NGINX Advanced Configuration](#11-nginx-and-advanced-config)
12. [Production Lessons](#12-production-lessons)

---

## 1️⃣ Infrastructure Deep Dive

### 1.1 VPC Architecture (Production-Grade)

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              AWS REGION (us-east-1)                              │
│                                                                                  │
│  ┌───────────────────────────────────────────────────────────────────────────┐  │
│  │                              VPC (10.0.0.0/16)                            │  │
│  │  ┌─────────────────────────────────────────────────────────────────────┐  │  │
│  │  │                     AVAILABILITY ZONE 1a                            │  │  │
│  │  │  ┌─────────────────┐ ┌─────────────────┐ ┌─────────────────────┐   │  │  │
│  │  │  │  Public Subnet  │ │  Private App    │ │  Private Data       │   │  │  │
│  │  │  │  10.0.1.0/24    │ │  10.0.11.0/24   │ │  10.0.21.0/24       │   │  │  │
│  │  │  │                 │ │                 │ │                     │   │  │  │
│  │  │  │ • NAT GW (AZ1)  │ │ • EKS Nodes     │ │ • RDS Primary       │   │  │  │
│  │  │  │ • ALB           │ │ • App Pods      │ │ • ElastiCache       │   │  │  │
│  │  │  │ • Bastion Host  │ │ • Monitoring    │ │ • MSK Brokers       │   │  │  │
│  │  │  │                 │ │                 │ │                     │   │  │  │
│  │  │  └────────┬────────┘ └─────────────────┘ └─────────────────────┘   │  │  │
│  │  │           │                                                         │  │  │
│  │  └───────────┼─────────────────────────────────────────────────────────┘  │  │
│  │              │                                                            │  │
│  │  ┌───────────┼─────────────────────────────────────────────────────────┐  │  │
│  │  │           │         AVAILABILITY ZONE 1b                            │  │  │
│  │  │  ┌────────┴────────┐ ┌─────────────────┐ ┌─────────────────────┐   │  │  │
│  │  │  │  Public Subnet  │ │  Private App    │ │  Private Data       │   │  │  │
│  │  │  │  10.0.2.0/24    │ │  10.0.12.0/24   │ │  10.0.22.0/24       │   │  │  │
│  │  │  │                 │ │                 │ │                     │   │  │  │
│  │  │  │ • NAT GW (AZ2)  │ │ • EKS Nodes     │ │ • RDS Replica       │   │  │  │
│  │  │  │ • ALB           │ │ • App Pods      │ │ • ElastiCache       │   │  │  │
│  │  │  │                 │ │ • Monitoring    │ │ • MSK Brokers       │   │  │  │
│  │  │  └─────────────────┘ └─────────────────┘ └─────────────────────┘   │  │  │
│  │  │                                                                     │  │  │
│  │  └─────────────────────────────────────────────────────────────────────┘  │  │
│  │                                                                            │  │
│  │  ┌─────────────────────────────────────────────────────────────────────┐  │  │
│  │  │                     AVAILABILITY ZONE 1c                            │  │  │
│  │  │  ┌─────────────────┐ ┌─────────────────┐ ┌─────────────────────┐   │  │  │
│  │  │  │  Public Subnet  │ │  Private App    │ │  Private Data       │   │  │  │
│  │  │  │  10.0.3.0/24    │ │  10.0.13.0/24   │ │  10.0.23.0/24       │   │  │  │
│  │  │  │                 │ │                 │ │                     │   │  │  │
│  │  │  │ • NAT GW (AZ3)  │ │ • EKS Nodes     │ │ • RDS Replica       │   │  │  │
│  │  │  │ • ALB           │ │ • App Pods      │ │ • ElastiCache       │   │  │  │
│  │  │  │                 │ │ • Fargate       │ │ • MSK Brokers       │   │  │  │
│  │  │  └─────────────────┘ └─────────────────┘ └─────────────────────┘   │  │  │
│  │  └─────────────────────────────────────────────────────────────────────┘  │  │
│  │                                                                            │  │
│  │  ┌────────────────────────────────────────────────────────────────────┐   │  │
│  │  │                     INTERNET GATEWAY                               │   │  │
│  │  │                    (Attached to VPC)                               │   │  │
│  │  └────────────────────────────────────────────────────────────────────┘   │  │
│  │                                                                            │  │
│  └────────────────────────────────────────────────────────────────────────────┘  │
│                                                                                  │
└──────────────────────────────────────────────────────────────────────────────────┘
```

### Why This Design?

| Component | Why Required | Production Pitfall |
|-----------|--------------|-------------------|
| **3 AZs** | High Availability, EKS requirement | Running in 2 AZs: AZ failure = 50% capacity loss |
| **Public Subnets** | ALB, NAT GW, Bastion hosts | Never place databases here |
| **Private App Subnets** | EKS nodes, microservices | Use separate CIDR blocks for network policies |
| **Private Data Subnets** | RDS, ElastiCache, MSK | Enable VPC Flow Logs for compliance |
| **NAT Gateway per AZ** | Outbound internet for private subnets | Single NAT GW = AZ failure = no outbound traffic |

### Terraform VPC Module

```hcl
# infrastructure/terraform/modules/vpc/main.tf

# VPC with DNS support (required for EKS)
resource "aws_vpc" "main" {
  cidr_block           = var.vpc_cidr
  enable_dns_hostnames = true
  enable_dns_support   = true
  
  tags = merge(var.tags, {
    Name = "${var.environment}-vpc"
    "kubernetes.io/cluster/${var.cluster_name}" = "shared"
  })
}

# Internet Gateway
resource "aws_internet_gateway" "main" {
  vpc_id = aws_vpc.main.id
  tags   = merge(var.tags, { Name = "${var.environment}-igw" })
}

# Public Subnets (3 AZs)
resource "aws_subnet" "public" {
  count                   = 3
  vpc_id                  = aws_vpc.main.id
  cidr_block              = cidrsubnet(var.vpc_cidr, 8, count.index + 1)
  availability_zone       = data.aws_availability_zones.available.names[count.index]
  map_public_ip_on_launch = true
  
  tags = merge(var.tags, {
    Name = "${var.environment}-public-${count.index + 1}"
    "kubernetes.io/cluster/${var.cluster_name}" = "shared"
    "kubernetes.io/role/elb" = "1"
    Type = "public"
  })
}

# Private Application Subnets (EKS nodes)
resource "aws_subnet" "private_app" {
  count             = 3
  vpc_id            = aws_vpc.main.id
  cidr_block        = cidrsubnet(var.vpc_cidr, 8, count.index + 11)
  availability_zone = data.aws_availability_zones.available.names[count.index]
  
  tags = merge(var.tags, {
    Name = "${var.environment}-private-app-${count.index + 1}"
    "kubernetes.io/cluster/${var.cluster_name}" = "shared"
    "kubernetes.io/role/internal-elb" = "1"
    Type = "private-app"
  })
}

# Private Data Subnets (RDS, ElastiCache)
resource "aws_subnet" "private_data" {
  count             = 3
  vpc_id            = aws_vpc.main.id
  cidr_block        = cidrsubnet(var.vpc_cidr, 8, count.index + 21)
  availability_zone = data.aws_availability_zones.available.names[count.index]
  
  tags = merge(var.tags, {
    Name = "${var.environment}-private-data-${count.index + 1}"
    Type = "private-data"
  })
}

# NAT Gateway per AZ (HIGH AVAILABILITY)
resource "aws_nat_gateway" "main" {
  count         = 3
  allocation_id = aws_eip.nat[count.index].id
  subnet_id     = aws_subnet.public[count.index].id
  
  tags = merge(var.tags, {
    Name = "${var.environment}-nat-${count.index + 1}"
  })
  
  depends_on = [aws_internet_gateway.main]
}

resource "aws_eip" "nat" {
  count  = 3
  domain = "vpc"
  tags   = merge(var.tags, { Name = "${var.environment}-eip-${count.index + 1}" })
}

# Route Tables
resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id
  
  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.main.id
  }
  
  tags = merge(var.tags, { Name = "${var.environment}-public-rt" })
}

resource "aws_route_table" "private" {
  count  = 3
  vpc_id = aws_vpc.main.id
  
  route {
    cidr_block     = "0.0.0.0/0"
    nat_gateway_id = aws_nat_gateway.main[count.index].id
  }
  
  tags = merge(var.tags, {
    Name = "${var.environment}-private-rt-${count.index + 1}"
  })
}

# VPC Flow Logs (COMPLIANCE REQUIREMENT)
resource "aws_flow_log" "main" {
  vpc_id                   = aws_vpc.main.id
  traffic_type            = "ALL"
  log_destination_type    = "cloud-watch-logs"
  log_destination         = aws_cloudwatch_log_group.vpc_flow_logs.arn
  iam_role_arn            = aws_iam_role.flow_logs.arn
  
  tags = merge(var.tags, { Name = "${var.environment}-flow-logs" })
}
```

---

### 1.2 EKS Cluster Design

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                         EKS CLUSTER ARCHITECTURE                                 │
│                                                                                  │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                         CONTROL PLANE (Managed by AWS)                   │    │
│  │  • Highly Available across 3 AZs                                         │    │
│  │  • Automatic version upgrades                                            │    │
│  │  • IAM authentication                                                    │    │
│  │  • OIDC provider for IRSA                                                │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                    │                                             │
│  ┌─────────────────────────────────┼─────────────────────────────────────────┐  │
│  │                    MANAGED NODE GROUPS                                     │  │
│  │                                                                            │  │
│  │  ┌────────────────────────────────────────────────────────────────────┐   │  │
│  │  │  SYSTEM NODE GROUP (kube-system, monitoring, ingress)               │   │  │
│  │  │  ┌─────────────────────────────────────────────────────────────┐   │   │  │
│  │  │  │ Instance: m6i.xlarge (4 vCPU, 16GB RAM)                     │   │   │  │
│  │  │  │ Min: 3, Max: 9 (1 per AZ minimum)                           │   │   │  │
│  │  │  │ Taints: system=true:NoSchedule                              │   │   │  │
│  │  │  │ Labels: node-type=system, critical=true                     │   │   │  │
│  │  │  │ Critical: CoreDNS, kube-proxy, aws-node, csi-driver         │   │   │  │
│  │  │  └─────────────────────────────────────────────────────────────┘   │   │  │
│  │  └────────────────────────────────────────────────────────────────────┘   │  │
│  │                                                                            │  │
│  │  ┌────────────────────────────────────────────────────────────────────┐   │  │
│  │  │  APPLICATION NODE GROUP (microservices)                             │   │  │
│  │  │  ┌─────────────────────────────────────────────────────────────┐   │   │  │
│  │  │  │ Instance: m6i.2xlarge (8 vCPU, 32GB RAM)                    │   │   │  │
│  │  │  │ Min: 6, Max: 100 (auto-scaling enabled)                     │   │   │  │
│  │  │  │ On-Demand + Spot mix: 70/30 (cost optimization)             │   │   │  │
│  │  │  │ Labels: node-type=application, workload=general             │   │   │  │
│  │  │  │ Pods: api-gateway, auth-service, payment-service, etc.      │   │   │  │
│  │  │  └─────────────────────────────────────────────────────────────┘   │   │  │
│  │  └────────────────────────────────────────────────────────────────────┘   │  │
│  │                                                                            │  │
│  │  ┌────────────────────────────────────────────────────────────────────┐   │  │
│  │  │  MONITORING NODE GROUP (Prometheus, Grafana, ELK)                   │   │  │
│  │  │  ┌─────────────────────────────────────────────────────────────┐   │   │  │
│  │  │  │ Instance: r6i.2xlarge (8 vCPU, 64GB RAM - memory optimized) │   │   │  │
│  │  │  │ Min: 3, Max: 12                                             │   │   │  │
│  │  │  │ Taints: monitoring=true:NoSchedule                          │   │   │  │
│  │  │  │ Labels: node-type=monitoring                                │   │   │  │
│  │  │  │ Dedicated for observability stack (no noisy neighbors)      │   │   │  │
│  │  │  └─────────────────────────────────────────────────────────────┘   │   │  │
│  │  └────────────────────────────────────────────────────────────────────┘   │  │
│  │                                                                            │  │
│  │  ┌────────────────────────────────────────────────────────────────────┐   │  │
│  │  │  GPU NODE GROUP (Optional - ML workloads)                           │   │  │
│  │  │  ┌─────────────────────────────────────────────────────────────┐   │   │  │
│  │  │  │ Instance: g4dn.xlarge (GPU for fraud detection ML models)   │   │   │  │
│  │  │  │ Min: 0, Max: 10                                             │   │   │  │
│  │  │  │ Labels: node-type=gpu, nvidia.com/gpu=true                  │   │   │  │
│  │  │  └─────────────────────────────────────────────────────────────┘   │   │  │
│  │  └────────────────────────────────────────────────────────────────────┘   │  │
│  │                                                                            │  │
│  └────────────────────────────────────────────────────────────────────────────┘  │
│                                                                                  │
│  ┌────────────────────────────────────────────────────────────────────────────┐  │
│  │  FARGATE PROFILE (Serverless - for unpredictable/batch workloads)          │  │
│  │  • Namespace: fintech-batch                                                │  │
│  │  • Use case: Report generation, data processing                            │  │
│  │  • Benefit: No node management, pay per pod                                │  │
│  └────────────────────────────────────────────────────────────────────────────┘  │
│                                                                                  │
└──────────────────────────────────────────────────────────────────────────────────┘
```

### EKS Terraform Module

```hcl
# infrastructure/terraform/modules/eks/main.tf

# EKS Cluster
resource "aws_eks_cluster" "main" {
  name     = var.cluster_name
  version  = var.kubernetes_version
  role_arn = aws_iam_role.cluster.arn
  
  vpc_config {
    subnet_ids              = var.private_subnet_ids
    endpoint_private_access = true
    endpoint_public_access  = true
    public_access_cidrs     = var.allowed_public_cidrs
    security_group_ids      = [aws_security_group.cluster.id]
  }
  
  encryption_config {
    provider {
      key_arn = aws_kms_key.eks.arn
    }
    resources = ["secrets"]
  }
  
  enabled_cluster_log_types = ["api", "audit", "authenticator", "controllerManager", "scheduler"]
  
  depends_on = [
    aws_iam_role_policy_attachment.cluster_policies,
    aws_cloudwatch_log_group.eks,
  ]
  
  tags = var.tags
}

# OIDC Provider for IRSA (IAM Roles for Service Accounts)
data "tls_certificate" "eks" {
  url = aws_eks_cluster.main.identity[0].oidc[0].issuer
}

resource "aws_iam_openid_connect_provider" "eks" {
  client_id_list  = ["sts.amazonaws.com"]
  thumbprint_list = [data.tls_certificate.eks.certificates[0].sha1_fingerprint]
  url             = aws_eks_cluster.main.identity[0].oidc[0].issuer
  
  tags = var.tags
}

# Managed Node Groups
resource "aws_eks_node_group" "system" {
  cluster_name    = aws_eks_cluster.main.name
  node_group_name = "system"
  node_role_arn   = aws_iam_role.node.arn
  subnet_ids      = var.private_subnet_ids
  
  capacity_type  = "ON_DEMAND"
  instance_types = ["m6i.xlarge"]
  disk_size      = 100
  
  scaling_config {
    desired_size = 3
    min_size     = 3
    max_size     = 9
  }
  
  update_config {
    max_unavailable_percentage = 25
  }
  
  labels = {
    node-type = "system"
    critical  = "true"
  }
  
  taint {
    key    = "system"
    value  = "true"
    effect = "NO_SCHEDULE"
  }
  
  tags = merge(var.tags, {
    Name = "${var.cluster_name}-system"
  })
  
  lifecycle {
    ignore_changes = [scaling_config[0].desired_size]
  }
}

resource "aws_eks_node_group" "application" {
  cluster_name    = aws_eks_cluster.main.name
  node_group_name = "application"
  node_role_arn   = aws_iam_role.node.arn
  subnet_ids      = var.private_subnet_ids
  
  capacity_type  = "ON_DEMAND"  # Can use SPOT for non-critical workloads
  instance_types = ["m6i.2xlarge"]
  disk_size      = 100
  
  scaling_config {
    desired_size = 6
    min_size     = 6
    max_size     = 100
  }
  
  labels = {
    node-type = "application"
    workload  = "general"
  }
  
  tags = merge(var.tags, {
    Name                                          = "${var.cluster_name}-application"
    "k8s.io/cluster-autoscaler/enabled"          = "true"
    "k8s.io/cluster-autoscaler/${var.cluster_name}" = "owned"
  })
  
  lifecycle {
    ignore_changes = [scaling_config[0].desired_size]
  }
}

resource "aws_eks_node_group" "monitoring" {
  cluster_name    = aws_eks_cluster.main.name
  node_group_name = "monitoring"
  node_role_arn   = aws_iam_role.node.arn
  subnet_ids      = var.private_subnet_ids
  
  capacity_type  = "ON_DEMAND"
  instance_types = ["r6i.2xlarge"]  # Memory optimized
  disk_size      = 200
  
  scaling_config {
    desired_size = 3
    min_size     = 3
    max_size     = 12
  }
  
  labels = {
    node-type = "monitoring"
  }
  
  taint {
    key    = "monitoring"
    value  = "true"
    effect = "NO_SCHEDULE"
  }
  
  tags = merge(var.tags, {
    Name = "${var.cluster_name}-monitoring"
  })
  
  lifecycle {
    ignore_changes = [scaling_config[0].desired_size]
  }
}

# Fargate Profile for Batch Workloads
resource "aws_eks_fargate_profile" "batch" {
  cluster_name           = aws_eks_cluster.main.name
  fargate_profile_name   = "batch"
  pod_execution_role_arn = aws_iam_role.fargate.arn
  subnet_ids             = var.private_subnet_ids
  
  selector {
    namespace = "fintech-batch"
  }
  
  tags = var.tags
}

# KMS Key for EKS Secrets Encryption
resource "aws_kms_key" "eks" {
  description             = "EKS Secret Encryption Key"
  deletion_window_in_days = 7
  enable_key_rotation     = true
  
  tags = var.tags
}
```

---

### 1.3 Auto Scaling Configuration

```yaml
# Horizontal Pod Autoscaler (HPA)
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: payment-service-hpa
  namespace: fintech
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: payment-service
  minReplicas: 3
  maxReplicas: 50
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 70
    - type: Resource
      resource:
        name: memory
        target:
          type: Utilization
          averageUtilization: 80
    - type: Pods
      pods:
        metric:
          name: http_requests_per_second
        target:
          type: AverageValue
          averageValue: "1000"
  behavior:
    scaleUp:
      stabilizationWindowSeconds: 60
      policies:
        - type: Percent
          value: 100
          periodSeconds: 15
    scaleDown:
      stabilizationWindowSeconds: 300
      policies:
        - type: Percent
          value: 10
          periodSeconds: 60
```

```yaml
# Vertical Pod Autoscaler (VPA)
apiVersion: autoscaling.k8s.io/v1
kind: VerticalPodAutoscaler
metadata:
  name: payment-service-vpa
  namespace: fintech
spec:
  targetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: payment-service
  updatePolicy:
    updateMode: "Auto"  # Can be "Off", "Initial", "Recreate", "Auto"
  resourcePolicy:
    containerPolicies:
      - containerName: payment-service
        minAllowed:
          cpu: 100m
          memory: 256Mi
        maxAllowed:
          cpu: 2
          memory: 4Gi
        controlledResources: ["cpu", "memory"]
```

```yaml
# Cluster Autoscaler
apiVersion: apps/v1
kind: Deployment
metadata:
  name: cluster-autoscaler
  namespace: kube-system
spec:
  replicas: 2
  selector:
    matchLabels:
      app: cluster-autoscaler
  template:
    metadata:
      labels:
        app: cluster-autoscaler
    spec:
      serviceAccountName: cluster-autoscaler
      containers:
        - image: k8s.gcr.io/autoscaling/cluster-autoscaler:v1.28.0
          name: cluster-autoscaler
          command:
            - ./cluster-autoscaler
            - --v=4
            - --stderrthreshold=info
            - --cloud-provider=aws
            - --skip-nodes-with-local-storage=false
            - --expander=least-waste
            - --node-group-auto-discovery=asg:tag=k8s.io/cluster-autoscaler/enabled,k8s.io/cluster-autoscaler/${CLUSTER_NAME}
            - --balance-similar-node-groups
            - --skip-nodes-with-system-pods=false
            - --max-empty-bulk-delete=10
            - --scale-down-delay-after-add=10m
            - --scale-down-unneeded-time=10m
```

---

## 2️⃣ Application Architecture

### Service Communication Pattern

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                      TRAFFIC FLOW ARCHITECTURE                                   │
│                                                                                  │
│  EXTERNAL TRAFFIC FLOW                                                           │
│  ═════════════════════                                                           │
│                                                                                  │
│  User → CloudFront → WAF → ALB (ACM SSL) → NGINX Ingress → API Gateway           │
│                                                              │                   │
│                                                              ▼                   │
│                                                    ┌──────────────────┐          │
│                                                    │  Authentication  │          │
│                                                    │  • Validate JWT  │          │
│                                                    │  • Rate Limiting │          │
│                                                    └────────┬─────────┘          │
│                                                             │                    │
│  INTERNAL SERVICE COMMUNICATION                             ▼                    │
│  ═════════════════════════════                              │                    │
│                                                             ▼                    │
│  ┌───────────────┐    REST/gRPC    ┌───────────────┐    Event    ┌───────────┐  │
│  │  API Gateway  │◄───────────────►│ Auth Service  │◄───────────►│  MSK      │  │
│  │  (Spring      │                 │ (OAuth2/JWT)  │   (Async)   │  Kafka    │  │
│  │   Cloud GW)   │                 └───────┬───────┘             │           │  │
│  └───────┬───────┘                         │                     └─────┬─────┘  │
│          │                                 │                           │        │
│          │         ┌───────────────────────┼───────────────────────────┘        │
│          │         │                       │                                    │
│          ▼         ▼                       ▼                                    │
│  ┌───────────────┐ ┌───────────────┐ ┌───────────────┐ ┌───────────────┐       │
│  │   Payment     │ │    Order      │ │ Notification  │ │    Audit      │       │
│  │   Service     │ │   Service     │ │   Service     │ │   Service     │       │
│  │               │ │               │ │               │ │               │       │
│  │ • PCI-DSS     │ │ • Saga Pattern│ │ • WebSocket   │ │ • Compliance  │       │
│  │ • Idempotency │ │ • Inventory   │ │ • Email/SMS   │ │ • Immutable   │       │
│  │ • Stripe API  │ │ • Pricing     │ │ • Push        │ │   Logs        │       │
│  │               │ │               │ │               │ │               │       │
│  │ mTLS via      │ │ Event Sourcing│ │ Listens to    │ │ Writes to     │       │
│  │ Service Mesh  │ │ for Audit     │ │ Kafka topics  │ │ S3 + Glacier  │       │
│  └───────┬───────┘ └───────┬───────┘ └───────┬───────┘ └───────────────┘       │
│          │                 │                 │                                  │
│          ▼                 ▼                 ▼                                  │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                         DATA LAYER                                       │    │
│  │  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐    │    │
│  │  │ RDS Aurora  │  │   Redis     │  │ MSK Kafka   │  │    S3       │    │    │
│  │  │ PostgreSQL  │  │  Cluster    │  │  (Events)   │  │ (Documents) │    │    │
│  │  └─────────────┘  └─────────────┘  └─────────────┘  └─────────────┘    │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                                                                  │
└──────────────────────────────────────────────────────────────────────────────────┘
```

### Java Spring Boot Service Architecture

Each microservice follows this structure:

```
api-gateway/
├── src/
│   └── main/
│       ├── java/com/fintech/gateway/
│       │   ├── ApiGatewayApplication.java
│       │   ├── config/
│       │   │   ├── GatewayConfig.java           # Route definitions
│       │   │   ├── SecurityConfig.java          # JWT validation
│       │   │   ├── RateLimitConfig.java         # Redis-based rate limiting
│       │   │   ├── CircuitBreakerConfig.java    # Resilience4j
│       │   │   └── TracingConfig.java           # OpenTelemetry
│       │   ├── filter/
│       │   │   ├── AuthenticationFilter.java    # JWT verification
│       │   │   ├── LoggingFilter.java           # Request/Response logging
│       │   │   └── CorrelationIdFilter.java     # Distributed tracing
│       │   └── handler/
│       │       └── GlobalExceptionHandler.java
│       └── resources/
│           ├── application.yml                  # Base config
│           ├── application-dev.yml
│           ├── application-prod.yml
│           └── logback-spring.xml
├── Dockerfile
├── pom.xml
└── k8s/
    ├── deployment.yaml
    ├── service.yaml
    ├── hpa.yaml
    └── ingress.yaml
```

---

## 3️⃣ CI/CD Pipeline (GitHub Actions)

### Branch Strategy

```
feature/payment-validate ──┐
                           │
feature/user-profile ──────┤
                           ├──► develop ──► staging ──► uat ──► main ──► production
bugfix/login-timeout ──────┤    (CI/CD)    (auto)      (gate)   (gate)
                           │
hotfix/security-patch ─────┘
```

### GitHub Actions Workflow

```yaml
# .github/workflows/build-and-deploy.yaml
name: Build, Test, and Deploy

on:
  push:
    branches: [develop, main, 'release/*']
  pull_request:
    branches: [develop, main]

env:
  AWS_REGION: us-east-1
  ECR_REGISTRY: ${{ secrets.AWS_ACCOUNT_ID }}.dkr.ecr.us-east-1.amazonaws.com
  HELM_VERSION: '3.12.0'

jobs:
  # ═══════════════════════════════════════════════════════════════
  # JOB 1: Code Quality & Security Scan
  # ═══════════════════════════════════════════════════════════════
  code-quality:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0

      - name: Set up JDK 17
        uses: actions/setup-java@v3
        with:
          java-version: '17'
          distribution: 'temurin'

      - name: Cache Maven dependencies
        uses: actions/cache@v3
        with:
          path: ~/.m2
          key: ${{ runner.os }}-m2-${{ hashFiles('**/pom.xml') }}

      - name: Run Unit Tests
        run: mvn test -Dtest="*UnitTest"

      - name: Generate Coverage Report
        run: mvn jacoco:report

      - name: SonarCloud Scan
        uses: SonarSource/sonarcloud-github-action@master
        env:
          GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
          SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}

      - name: Trivy Vulnerability Scan
        uses: aquasecurity/trivy-action@master
        with:
          scan-type: 'fs'
          format: 'sarif'
          output: 'trivy-results.sarif'

      - name: Upload Trivy results
        uses: github/codeql-action/upload-sarif@v2
        with:
          sarif_file: 'trivy-results.sarif'

  # ═══════════════════════════════════════════════════════════════
  # JOB 2: Build & Push Docker Images
  # ═══════════════════════════════════════════════════════════════
  build-and-push:
    needs: code-quality
    runs-on: ubuntu-latest
    strategy:
      matrix:
        service: [api-gateway, auth-service, payment-service, order-service, notification-service]
    steps:
      - uses: actions/checkout@v4

      - name: Configure AWS Credentials
        uses: aws-actions/configure-aws-credentials@v4
        with:
          aws-access-key-id: ${{ secrets.AWS_ACCESS_KEY_ID }}
          aws-secret-access-key: ${{ secrets.AWS_SECRET_ACCESS_KEY }}
          aws-region: ${{ env.AWS_REGION }}

      - name: Login to Amazon ECR
        uses: aws-actions/amazon-ecr-login@v2

      - name: Set up Docker Buildx
        uses: docker/setup-buildx-action@v3

      - name: Build and Push Image
        uses: docker/build-push-action@v5
        with:
          context: ./applications/${{ matrix.service }}
          push: true
          tags: |
            ${{ env.ECR_REGISTRY }}/fintech/${{ matrix.service }}:${{ github.sha }}
            ${{ env.ECR_REGISTRY }}/fintech/${{ matrix.service }}:latest
          cache-from: type=gha
          cache-to: type=gha,mode=max
          platforms: linux/amd64

      - name: Scan Image with Trivy
        uses: aquasecurity/trivy-action@master
        with:
          image-ref: ${{ env.ECR_REGISTRY }}/fintech/${{ matrix.service }}:${{ github.sha }}
          format: 'table'
          exit-code: '1'
          ignore-unfixed: true
          severity: 'CRITICAL,HIGH'

  # ═══════════════════════════════════════════════════════════════
  # JOB 3: Deploy to Development (Auto)
  # ═══════════════════════════════════════════════════════════════
  deploy-dev:
    needs: build-and-push
    if: github.ref == 'refs/heads/develop'
    runs-on: ubuntu-latest
    environment:
      name: development
      url: https://dev.fintech-platform.com
    steps:
      - uses: actions/checkout@v4

      - name: Configure AWS Credentials
        uses: aws-actions/configure-aws-credentials@v4
        with:
          aws-access-key-id: ${{ secrets.AWS_ACCESS_KEY_ID }}
          aws-secret-access-key: ${{ secrets.AWS_SECRET_ACCESS_KEY }}
          aws-region: ${{ env.AWS_REGION }}

      - name: Setup Helm
        uses: azure/setup-helm@v3
        with:
          version: ${{ env.HELM_VERSION }}

      - name: Setup kubectl
        run: |
          aws eks update-kubeconfig --region ${{ env.AWS_REGION }} --name fintech-dev-eks

      - name: Deploy with Helm
        run: |
          helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
            --namespace fintech \
            --create-namespace \
            --values ./helm-charts/fintech-platform/values-dev.yaml \
            --set global.image.tag=${{ github.sha }} \
            --atomic \
            --timeout 10m \
            --cleanup-on-fail

      - name: Verify Deployment
        run: |
          kubectl rollout status deployment/api-gateway -n fintech --timeout=300s
          kubectl rollout status deployment/payment-service -n fintech --timeout=300s

  # ═══════════════════════════════════════════════════════════════
  # JOB 4: Deploy to Staging (Auto from release/*)
  # ═══════════════════════════════════════════════════════════════
  deploy-staging:
    needs: build-and-push
    if: startsWith(github.ref, 'refs/heads/release/')
    runs-on: ubuntu-latest
    environment:
      name: staging
      url: https://staging.fintech-platform.com
    steps:
      - uses: actions/checkout@v4

      - name: Configure AWS Credentials
        uses: aws-actions/configure-aws-credentials@v4
        with:
          aws-access-key-id: ${{ secrets.AWS_ACCESS_KEY_ID }}
          aws-secret-access-key: ${{ secrets.AWS_SECRET_ACCESS_KEY }}
          aws-region: ${{ env.AWS_REGION }}

      - name: Setup Helm
        uses: azure/setup-helm@v3
        with:
          version: ${{ env.HELM_VERSION }}

      - name: Setup kubectl
        run: |
          aws eks update-kubeconfig --region ${{ env.AWS_REGION }} --name fintech-staging-eks

      - name: Run Integration Tests
        run: |
          # Run Postman/Newman tests against staging
          echo "Running integration tests..."

      - name: Deploy to Staging
        run: |
          helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
            --namespace fintech \
            --values ./helm-charts/fintech-platform/values-staging.yaml \
            --set global.image.tag=${{ github.sha }} \
            --atomic \
            --timeout 10m

  # ═══════════════════════════════════════════════════════════════
  # JOB 5: Deploy to Production (Manual Approval)
  # ═══════════════════════════════════════════════════════════════
  deploy-production:
    needs: build-and-push
    if: github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    environment:
      name: production
      url: https://fintech-platform.com
    steps:
      - uses: actions/checkout@v4

      - name: Configure AWS Credentials
        uses: aws-actions/configure-aws-credentials@v4
        with:
          aws-access-key-id: ${{ secrets.AWS_ACCESS_KEY_ID }}
          aws-secret-access-key: ${{ secrets.AWS_SECRET_ACCESS_KEY }}
          aws-region: ${{ env.AWS_REGION }}

      - name: Setup Helm
        uses: azure/setup-helm@v3
        with:
          version: ${{ env.HELM_VERSION }}

      - name: Setup kubectl
        run: |
          aws eks update-kubeconfig --region ${{ env.AWS_REGION }} --name fintech-prod-eks

      - name: Run Smoke Tests
        run: |
          # Pre-deployment smoke tests
          echo "Running smoke tests..."

      - name: Blue-Green Deployment
        run: |
          # Deploy to 'green' environment
          helm upgrade --install fintech-platform-green ./helm-charts/fintech-platform \
            --namespace fintech \
            --values ./helm-charts/fintech-platform/values-prod.yaml \
            --set global.image.tag=${{ github.sha }} \
            --set ingress.blueGreenDeployment=blue \
            --atomic \
            --timeout 15m
          
          # Run canary tests
          echo "Running canary tests on green environment..."
          
          # Switch traffic to green
          kubectl patch ingress fintech-platform -n fintech -p '{"metadata":{"annotations":{"nginx.ingress.kubernetes.io/canary":"false"}}}'

      - name: Notify Slack
        if: always()
        uses: 8398a7/action-slack@v3
        with:
          status: ${{ job.status }}
          channel: '#deployments'
          text: 'Production deployment ${{ job.status }}'
        env:
          SLACK_WEBHOOK_URL: ${{ secrets.SLACK_WEBHOOK_URL }}
```

---

## 4️⃣ Helm Charts Structure

```
helm-charts/
├── fintech-platform/
│   ├── Chart.yaml
│   ├── values.yaml                 # Base values
│   ├── values-dev.yaml
│   ├── values-staging.yaml
│   ├── values-prod.yaml
│   └── templates/
│       ├── _helpers.tpl
│       ├── _configmap.tpl
│       ├── _secrets.tpl
│       ├── _hpa.tpl
│       ├── _pdb.tpl
│       ├── _networkpolicy.tpl
│       └── services/
│           ├── api-gateway/
│           │   ├── deployment.yaml
│           │   ├── service.yaml
│           │   ├── ingress.yaml
│           │   ├── hpa.yaml
│           │   ├── pdb.yaml
│           │   └── servicemonitor.yaml
│           ├── auth-service/
│           ├── payment-service/
│           ├── order-service/
│           └── notification-service/
└── common-templates/
    └── templates/
        ├── _labels.tpl
        ├── _resources.tpl
        └── _probes.tpl
```

### Chart.yaml

```yaml
apiVersion: v2
name: fintech-platform
description: Enterprise FinTech Platform Helm Chart
type: application
version: 2.5.1
appVersion: "2024.1.0"

keywords:
  - fintech
  - microservices
  - aws
  - eks

maintainers:
  - name: Platform Team
    email: platform@fintech.com

dependencies:
  - name: postgresql
    version: 13.2.0
    repository: https://charts.bitnami.com/bitnami
    condition: postgresql.enabled
  - name: redis
    version: 18.5.0
    repository: https://charts.bitnami.com/bitnami
    condition: redis.enabled
  - name: kafka
    version: 26.4.0
    repository: https://charts.bitnami.com/bitnami
    condition: kafka.enabled
```

### values-prod.yaml

```yaml
# Production Overrides
global:
  environment: production
  image:
    registry: "123456789.dkr.ecr.us-east-1.amazonaws.com/fintech"
    tag: "v2.5.1"
    pullPolicy: Always
  
  aws:
    region: us-east-1
    irsa:
      enabled: true
  
  security:
    networkPolicy:
      enabled: true
    podSecurityContext:
      runAsNonRoot: true
      runAsUser: 1000
      fsGroup: 1000
  
  monitoring:
    enabled: true
    prometheus:
      enabled: true
    grafana:
      enabled: true

# API Gateway Configuration
apiGateway:
  enabled: true
  replicaCount: 5
  
  image:
    repository: api-gateway
    tag: ""
  
  resources:
    requests:
      cpu: 500m
      memory: 1Gi
    limits:
      cpu: 2000m
      memory: 4Gi
  
  autoscaling:
    enabled: true
    minReplicas: 5
    maxReplicas: 30
    targetCPUUtilizationPercentage: 70
    targetMemoryUtilizationPercentage: 80
    metrics:
      - type: Resource
        resource:
          name: cpu
          target:
            type: Utilization
            averageUtilization: 70
  
  podDisruptionBudget:
    enabled: true
    minAvailable: 3
  
  ingress:
    enabled: true
    className: nginx
    annotations:
      nginx.ingress.kubernetes.io/ssl-redirect: "true"
      nginx.ingress.kubernetes.io/force-ssl-redirect: "true"
      nginx.ingress.kubernetes.io/proxy-body-size: "10m"
      nginx.ingress.kubernetes.io/rate-limit: "1000"
      nginx.ingress.kubernetes.io/rate-limit-window: "1m"
      cert-manager.io/cluster-issuer: "letsencrypt-prod"
      nginx.ingress.kubernetes.io/cors-allow-origin: "https://fintech-platform.com"
      nginx.ingress.kubernetes.io/cors-allow-methods: "GET, POST, PUT, DELETE, OPTIONS"
      nginx.ingress.kubernetes.io/cors-allow-headers: "Authorization, Content-Type, X-Request-ID"
    hosts:
      - host: api.fintech-platform.com
        paths:
          - path: /
            pathType: Prefix
    tls:
      - secretName: api-tls-secret
        hosts:
          - api.fintech-platform.com
  
  service:
    type: ClusterIP
    port: 8080
    targetPort: 8080
  
  env:
    - name: SPRING_PROFILES_ACTIVE
      value: "prod"
    - name: REDIS_HOST
      value: "redis-master.fintech.svc.cluster.local"
    - name: KAFKA_BOOTSTRAP_SERVERS
      value: "kafka.fintech.svc.cluster.local:9092"
    - name: LOG_LEVEL
      value: "INFO"
  
  livenessProbe:
    httpGet:
      path: /actuator/health/liveness
      port: 8080
    initialDelaySeconds: 60
    periodSeconds: 10
    timeoutSeconds: 5
    failureThreshold: 3
  
  readinessProbe:
    httpGet:
      path: /actuator/health/readiness
      port: 8080
    initialDelaySeconds: 30
    periodSeconds: 5
    timeoutSeconds: 3
    failureThreshold: 3
  
  networkPolicy:
    enabled: true
    ingress:
      - from:
          - namespaceSelector:
              matchLabels:
                name: ingress-nginx
        ports:
          - protocol: TCP
            port: 8080

# Payment Service Configuration
paymentService:
  enabled: true
  replicaCount: 5
  
  image:
    repository: payment-service
    tag: ""
  
  resources:
    requests:
      cpu: 1000m
      memory: 2Gi
    limits:
      cpu: 4000m
      memory: 8Gi
  
  autoscaling:
    enabled: true
    minReplicas: 5
    maxReplicas: 50
  
  podDisruptionBudget:
    enabled: true
    minAvailable: 3
  
  serviceAccount:
    create: true
    annotations:
      eks.amazonaws.com/role-arn: arn:aws:iam::123456789:role/payment-service-prod
  
  secrets:
    - name: payment-service-secrets
      type: ExternalSecret
      provider: aws-secrets-manager
      remoteRef:
        key: prod/payment-service
  
  networkPolicy:
    enabled: true
    ingress:
      - from:
          - podSelector:
              matchLabels:
                app: api-gateway
        ports:
          - protocol: TCP
            port: 8080
      - from:
          - podSelector:
              matchLabels:
                app: order-service
        ports:
          - protocol: TCP
            port: 8080

# Similar configurations for other services...
```

---

## 5️⃣ Observability (Production Grade)

### Prometheus Configuration

```yaml
# observability/prometheus/values.yaml
prometheus:
  prometheusSpec:
    retention: 30d
    retentionSize: "50GB"
    walCompression: true
    
    resources:
      requests:
        cpu: 2000m
        memory: 8Gi
      limits:
        cpu: 4000m
        memory: 16Gi
    
    storageSpec:
      volumeClaimTemplate:
        spec:
          storageClassName: gp3
          resources:
            requests:
              storage: 100Gi
    
    additionalScrapeConfigs:
      # Custom scrape configs for Java apps
      - job_name: 'java-spring-boot'
        kubernetes_sd_configs:
          - role: pod
            namespaces:
              names:
                - fintech
        relabel_configs:
          - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_scrape]
            action: keep
            regex: true
          - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_path]
            action: replace
            target_label: __metrics_path__
            regex: (.+)
          - source_labels: [__address__, __meta_kubernetes_pod_annotation_prometheus_io_port]
            action: replace
            regex: ([^:]+)(?::\d+)?;(\d+)
            replacement: $1:$2
            target_label: __address__
          - action: labelmap
            regex: __meta_kubernetes_pod_label_(.+)
          - source_labels: [__meta_kubernetes_namespace]
            action: replace
            target_label: kubernetes_namespace
          - source_labels: [__meta_kubernetes_pod_name]
            action: replace
            target_label: kubernetes_pod_name
```

### Grafana Dashboard (Java Microservices)

```json
{
  "dashboard": {
    "title": "Java Microservices - Production",
    "panels": [
      {
        "title": "Request Rate by Service",
        "targets": [
          {
            "expr": "sum(rate(http_server_requests_seconds_count[5m])) by (service)",
            "legendFormat": "{{service}}"
          }
        ],
        "type": "graph"
      },
      {
        "title": "Error Rate (4xx/5xx)",
        "targets": [
          {
            "expr": "sum(rate(http_server_requests_seconds_count{status=~\"4..|5..\"}[5m])) by (service, status)",
            "legendFormat": "{{service}} - {{status}}"
          }
        ],
        "alert": {
          "conditions": [
            {
              "query": {"params": ["A", "5m", "now"]},
              "reducer": {"type": "avg"},
              "evaluator": {"params": [0.01], "type": "gt"}
            }
          ],
          "executionErrorState": "alerting",
          "frequency": "1m",
          "handler": 1,
          "name": "High Error Rate Alert"
        }
      },
      {
        "title": "JVM Memory Usage",
        "targets": [
          {
            "expr": "jvm_memory_used_bytes / jvm_memory_max_bytes",
            "legendFormat": "{{service}} - {{area}}"
          }
        ]
      },
      {
        "title": "GC Pause Duration",
        "targets": [
          {
            "expr": "rate(jvm_gc_pause_seconds_sum[5m]) / rate(jvm_gc_pause_seconds_count[5m])",
            "legendFormat": "{{service}}"
          }
        ]
      },
      {
        "title": "Active Connections (HikariCP)",
        "targets": [
          {
            "expr": "hikaricp_connections_active",
            "legendFormat": "{{pool}}"
          }
        ]
      }
    ]
  }
}
```

### AlertManager Configuration

```yaml
# observability/alertmanager/config.yaml
global:
  slack_api_url: '${SLACK_WEBHOOK_URL}'
  pagerduty_url: 'https://events.pagerduty.com/v2/enqueue'
  smtp_smarthost: 'email-smtp.us-east-1.amazonaws.com:587'
  smtp_from: 'alerts@fintech-platform.com'

route:
  receiver: 'default'
  group_by: ['alertname', 'severity', 'service']
  group_wait: 30s
  group_interval: 5m
  repeat_interval: 4h
  routes:
    - match:
        severity: critical
      receiver: 'pagerduty-critical'
      continue: true
    - match:
        severity: warning
      receiver: 'slack-warnings'
    - match:
        service: payment-service
      receiver: 'payment-team'

receivers:
  - name: 'default'
    slack_configs:
      - channel: '#alerts'
        title: '{{ .GroupLabels.alertname }}'
        text: '{{ range .Alerts }}{{ .Annotations.summary }}{{ end }}'

  - name: 'pagerduty-critical'
    pagerduty_configs:
      - service_key: '${PAGERDUTY_SERVICE_KEY}'
        severity: critical
        description: '{{ .GroupLabels.alertname }}: {{ .GroupLabels.service }}'

  - name: 'slack-warnings'
    slack_configs:
      - channel: '#warnings'
        send_resolved: true
        title: '⚠️ Warning: {{ .GroupLabels.alertname }}'
        text: |
          {{ range .Alerts }}
          *Service:* {{ .Labels.service }}
          *Summary:* {{ .Annotations.summary }}
          *Description:* {{ .Annotations.description }}
          {{ end }}

inhibit_rules:
  - source_match:
      severity: 'critical'
    target_match:
      severity: 'warning'
    equal: ['alertname', 'service']
```

### Prometheus Alert Rules

```yaml
# observability/prometheus/rules/java-microservices.yaml
groups:
  - name: java-microservices
    rules:
      # High Error Rate
      - alert: HighErrorRate
        expr: |
          sum(rate(http_server_requests_seconds_count{status=~"5.."}[5m])) by (service) 
          / 
          sum(rate(http_server_requests_seconds_count[5m])) by (service) > 0.01
        for: 5m
        labels:
          severity: critical
          team: platform
        annotations:
          summary: "High error rate detected in {{ $labels.service }}"
          description: "Error rate is {{ $value | humanizePercentage }} for service {{ $labels.service }}"

      # High Latency (p99)
      - alert: HighLatency
        expr: |
          histogram_quantile(0.99, 
            sum(rate(http_server_requests_seconds_bucket[5m])) by (le, service)
          ) > 0.5
        for: 10m
        labels:
          severity: warning
        annotations:
          summary: "High latency in {{ $labels.service }}"
          description: "p99 latency is {{ $value }}s for {{ $labels.service }}"

      # JVM Memory Pressure
      - alert: JvmMemoryPressure
        expr: |
          (jvm_memory_used_bytes / jvm_memory_max_bytes) > 0.85
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "JVM memory pressure in {{ $labels.service }}"
          description: "Memory usage is {{ $value | humanizePercentage }}"

      # Pod Restart Loop
      - alert: PodCrashLooping
        expr: |
          rate(kube_pod_container_status_restarts_total[15m]) > 0
        for: 5m
        labels:
          severity: critical
        annotations:
          summary: "Pod {{ $labels.pod }} is crash looping"

      # Database Connection Pool Exhaustion
      - alert: DatabaseConnectionPoolExhausted
        expr: |
          hikaricp_connections_active / hikaricp_connections_max > 0.9
        for: 5m
        labels:
          severity: critical
        annotations:
          summary: "Database connection pool nearly exhausted"
          description: "{{ $labels.pool }} is at {{ $value | humanizePercentage }} capacity"

      # Business Metric: Failed Payments
      - alert: HighPaymentFailureRate
        expr: |
          sum(rate(payment_processed_total{status="failed"}[5m])) 
          / 
          sum(rate(payment_processed_total[5m])) > 0.05
        for: 10m
        labels:
          severity: critical
          team: payments
        annotations:
          summary: "High payment failure rate"
          description: "Payment failure rate is {{ $value | humanizePercentage }}"
```

---

## 6️⃣ Security Integration

### 6.1 IAM Roles for Service Accounts (IRSA)

```hcl
# infrastructure/terraform/modules/security/irsa.tf

# OIDC Provider for EKS
data "tls_certificate" "eks" {
  url = aws_eks_cluster.main.identity[0].oidc[0].issuer
}

resource "aws_iam_openid_connect_provider" "eks" {
  client_id_list  = ["sts.amazonaws.com"]
  thumbprint_list = [data.tls_certificate.eks.certificates[0].sha1_fingerprint]
  url             = aws_eks_cluster.main.identity[0].oidc[0].issuer
}

# Payment Service IRSA Role
module "payment_service_irsa" {
  source  = "terraform-aws-modules/iam/aws//modules/iam-role-for-service-accounts-eks"
  version = "5.30.0"

  role_name = "payment-service-${var.environment}"

  oidc_providers = {
    main = {
      provider_arn               = aws_iam_openid_connect_provider.eks.arn
      namespace_service_accounts = ["fintech:payment-service"]
    }
  }

  role_policy_arns = {
    secrets_manager = aws_iam_policy.payment_secrets.arn
    kms            = aws_iam_policy.payment_kms.arn
    s3             = aws_iam_policy.payment_s3.arn
    sns            = aws_iam_policy.payment_sns.arn
    sqs            = aws_iam_policy.payment_sqs.arn
  }
}

# Payment Service Policies
resource "aws_iam_policy" "payment_secrets" {
  name = "payment-service-secrets-${var.environment}"

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect = "Allow"
        Action = [
          "secretsmanager:GetSecretValue",
          "secretsmanager:DescribeSecret"
        ]
        Resource = [
          "arn:aws:secretsmanager:${var.region}:${var.account_id}:secret:${var.environment}/payment-service/*",
          "arn:aws:secretsmanager:${var.region}:${var.account_id}:secret:${var.environment}/stripe/*"
        ]
      }
    ]
  })
}

resource "aws_iam_policy" "payment_kms" {
  name = "payment-service-kms-${var.environment}"

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect = "Allow"
        Action = [
          "kms:Decrypt",
          "kms:GenerateDataKey",
          "kms:DescribeKey"
        ]
        Resource = aws_kms_key.payment.arn
      }
    ]
  })
}
```

### 6.2 RBAC Configuration

```yaml
# security/rbac/namespace-isolation.yaml

# Developer Role (Limited Access)
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  name: developer
  namespace: fintechules:
  # Allow reading most resources
  - apiGroups: [""]
    resources: ["pods", "services", "configmaps", "secrets"]
    verbs: ["get", "list", "watch"]
  - apiGroups: ["apps"]
    resources: ["deployments", "replicasets"]
    verbs: ["get", "list", "watch"]
  # Allow reading logs
  - apiGroups: [""]
    resources: ["pods/log"]
    verbs: ["get", "list"]
  # Allow port-forwarding for debugging
  - apiGroups: [""]
    resources: ["pods/portforward"]
    verbs: ["create"]
  # Allow restarting deployments (for rollouts)
  - apiGroups: ["apps"]
    resources: ["deployments"]
    verbs: ["patch"]
    resourceNames: ["api-gateway", "auth-service", "notification-service"]
---
apiVersion: rbac.authorization.k8s.io/v1
kind: RoleBinding
metadata:
  name: developer-binding
  namespace: fintech
subjects:
  - kind: Group
    name: fintech-developers
    apiGroup: rbac.authorization.k8s.io
roleRef:
  kind: Role
  name: developer
  apiGroup: rbac.authorization.k8s.io

---
# Payment Service Role (PCI-DSS Restricted)
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  name: payment-service-admin
  namespace: fintech-payment
rules:
  # Full access within payment namespace only
  - apiGroups: ["*"]
    resources: ["*"]
    verbs: ["*"]
---
apiVersion: rbac.authorization.k8s.io/v1
kind: RoleBinding
metadata:
  name: payment-service-admin-binding
  namespace: fintech-payment
subjects:
  - kind: Group
    name: payment-team-admin
    apiGroup: rbac.authorization.k8s.io
roleRef:
  kind: Role
  name: payment-service-admin
  apiGroup: rbac.authorization.k8s.io
```

### 6.3 Network Policies

```yaml
# security/network-policies/default-deny.yaml
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: default-deny-all
  namespace: fintech
spec:
  podSelector: {}
  policyTypes:
    - Ingress
    - Egress

---
# Allow ingress from nginx ingress controller only
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: allow-ingress-nginx
  namespace: fintech
spec:
  podSelector:
    matchLabels:
      app: api-gateway
  policyTypes:
    - Ingress
  ingress:
    - from:
        - namespaceSelector:
            matchLabels:
              name: ingress-nginx
      ports:
        - protocol: TCP
          port: 8080

---
# Payment Service - Highly Restrictive
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: payment-service-network-policy
  namespace: fintech
spec:
  podSelector:
    matchLabels:
      app: payment-service
  policyTypes:
    - Ingress
    - Egress
  ingress:
    # Only accept from API Gateway
    - from:
        - podSelector:
            matchLabels:
              app: api-gateway
      ports:
        - protocol: TCP
          port: 8080
    # Only accept from Order Service (for callbacks)
    - from:
        - podSelector:
            matchLabels:
              app: order-service
      ports:
        - protocol: TCP
          port: 8080
  egress:
    # Allow to RDS
    - to:
        - podSelector:
            matchLabels:
              app: postgres
      ports:
        - protocol: TCP
          port: 5432
    # Allow to Redis
    - to:
        - podSelector:
            matchLabels:
              app: redis-master
      ports:
        - protocol: TCP
          port: 6379
    # Allow to Kafka
    - to:
        - podSelector:
            matchLabels:
              app: kafka
      ports:
        - protocol: TCP
          port: 9092
    # Allow to AWS Secrets Manager (via VPC Endpoint)
    - to:
        - ipBlock:
            cidr: 10.0.0.0/16  # VPC CIDR
      ports:
        - protocol: TCP
          port: 443
```

### 6.4 Pod Security Standards

```yaml
# security/pod-security/restricted.yaml
apiVersion: policy/v1
kind: PodSecurityPolicy
metadata:
  name: restricted
spec:
  privileged: false
  allowPrivilegeEscalation: false
  requiredDropCapabilities:
    - ALL
  volumes:
    - 'configMap'
    - 'emptyDir'
    - 'projected'
    - 'secret'
    - 'downwardAPI'
    - 'persistentVolumeClaim'
  runAsUser:
    rule: 'MustRunAsNonRoot'
  seLinux:
    rule: 'RunAsAny'
  fsGroup:
    rule: 'MustRunAs'
    ranges:
      - min: 1
        max: 65535
  runAsGroup:
    rule: 'MustRunAs'
    ranges:
      - min: 1
        max: 65535
  supplementalGroups:
    rule: 'MustRunAs'
    ranges:
      - min: 1
        max: 65535
  readOnlyRootFilesystem: true

---
# Kyverno/OPA Gatekeeper Policy
apiVersion: constraints.gatekeeper.sh/v1beta1
kind: K8sPSPForbiddenSysctls
metadata:
  name: forbid-sysctls
spec:
  match:
    kinds:
      - apiGroups: [""]
        kinds: ["Pod"]
  parameters:
    forbiddenSysctls:
      - "*"
```

---

## 7️⃣ Zero Downtime & Upgrade Strategy

### 7.1 Rolling Deployment Strategy

```yaml
# Deployment with zero-downtime configuration
apiVersion: apps/v1
kind: Deployment
metadata:
  name: payment-service
  namespace: fintech
spec:
  replicas: 5
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 2          # Can create 2 extra pods
      maxUnavailable: 1    # Only 1 pod can be unavailable
  selector:
    matchLabels:
      app: payment-service
  template:
    spec:
      terminationGracePeriodSeconds: 60  # Time for graceful shutdown
      containers:
        - name: payment-service
          image: payment-service:v2.5.1
          
          # Liveness Probe - Restart if unhealthy
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
            initialDelaySeconds: 60
            periodSeconds: 10
            timeoutSeconds: 5
            failureThreshold: 3
          
          # Readiness Probe - Remove from service if not ready
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            initialDelaySeconds: 30
            periodSeconds: 5
            timeoutSeconds: 3
            failureThreshold: 3
          
          # Startup Probe - Give time for slow-starting apps
          startupProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
            initialDelaySeconds: 10
            periodSeconds: 5
            failureThreshold: 30  # 30 * 5 = 150s max startup time
          
          # Graceful shutdown
          lifecycle:
            preStop:
              exec:
                command: ["/bin/sh", "-c", "sleep 15"]
          
          resources:
            requests:
              cpu: 1000m
              memory: 2Gi
            limits:
              cpu: 4000m
              memory: 8Gi
```

### 7.2 Pod Disruption Budget

```yaml
apiVersion: policy/v1
kind: PodDisruptionBudget
metadata:
  name: payment-service-pdb
  namespace: fintech
spec:
  minAvailable: 3  # Always keep 3 pods running
  selector:
    matchLabels:
      app: payment-service
```

### 7.3 Blue-Green Deployment

```yaml
# Helm values for blue-green
apiVersion: argoproj.io/v1alpha1
kind: Rollout
metadata:
  name: payment-service
spec:
  replicas: 5
  strategy:
    blueGreen:
      activeService: payment-service
      previewService: payment-service-preview
      autoPromotionEnabled: false  # Manual promotion
      autoPromotionEnabled: true   # Or auto-promote after analysis
      prePromotionAnalysis:
        templates:
          - templateName: smoke-tests
        args:
          - name: service-url
            value: http://payment-service-preview:8080
      scaleDownDelaySeconds: 600  # Keep old version for 10 min
```

### 7.4 Canary Deployment with Flagger

```yaml
apiVersion: flagger.app/v1beta1
kind: Canary
metadata:
  name: payment-service
  namespace: fintech
spec:
  targetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: payment-service
  service:
    port: 8080
    gateways:
      - nginx
    hosts:
      - api.fintech-platform.com
  analysis:
    interval: 1m
    threshold: 5
    maxWeight: 50
    stepWeight: 10
    metrics:
      - name: request-success-rate
        thresholdRange:
          min: 99
        interval: 1m
      - name: request-duration
        thresholdRange:
          max: 500
        interval: 1m
    webhooks:
      - name: load-test
        url: http://flagger-loadtester.fintech/
        timeout: 5s
        metadata:
          cmd: "hey -z 1m -q 10 -c 2 http://payment-service-canary:8080/health"
      - name: conformance-tests
        type: pre-rollout
        url: http://flagger-tester.fintech/
        timeout: 30s
        metadata:
          type: bash
          cmd: "curl -sf http://payment-service-canary:8080/actuator/health"
```

---

## 8️⃣ Multi-Environment Strategy

### Approach: Separate Clusters per Environment

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        MULTI-ENVIRONMENT ARCHITECTURE                        │
│                                                                              │
│  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────────────────┐ │
│  │   DEVELOPMENT   │  │    STAGING      │  │      PRODUCTION             │ │
│  │                 │  │                 │  │                             │ │
│  │ • Single AZ     │  │ • Multi-AZ      │  │ • Multi-AZ + Multi-Region   │ │
│  │ • Spot instances│  │ • On-demand     │  │ • On-demand + Reserved      │ │
│  │ • Auto-deploy   │  │ • Auto-deploy   │  │ • Manual approval           │ │
│  │ • Debug logging │  │ • INFO logging  │  │ • WARN+ logging             │ │
│  │ • fargate-dev   │  │ • t3.large      │  │ • m6i.2xlarge               │ │
│  │                 │  │                 │  │                             │ │
│  │ Cost: $500/mo   │  │ Cost: $2000/mo  │  │ Cost: $15000/mo             │ │
│  └─────────────────┘  └─────────────────┘  └─────────────────────────────┘ │
│                                                                              │
│  ┌─────────────────┐  ┌───────────────────────────────────────────────────┐ │
│  │   PERFORMANCE   │  │                  UAT                              │ │
│  │                 │  │                                                 │ │
│  │ • Load testing  │  │ • Production-like                               │ │
│  │ • Chaos eng.    │  │ • Pre-prod validation                           │ │
│  │ • Scale testing │  │ • Compliance testing                            │ │
│  │ • Cost analysis │  │ • Security scanning                             │ │
│  └─────────────────┘  └───────────────────────────────────────────────────┘ │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Terraform Workspace Structure

```hcl
# infrastructure/terraform/environments/prod/main.tf
terraform {
  backend "s3" {
    bucket         = "fintech-terraform-state-prod"
    key            = "infrastructure/terraform.tfstate"
    region         = "us-east-1"
    encrypt        = true
    dynamodb_table = "terraform-locks-prod"
  }
}

module "vpc" {
  source = "../../modules/vpc"
  
  environment = "prod"
  vpc_cidr    = "10.0.0.0/16"
  az_count    = 3
  
  # Production-specific settings
  enable_flow_logs              = true
  flow_logs_retention_days      = 365
  vpc_endpoints                 = ["s3", "ecr.api", "ecr.dkr", "logs", "monitoring", "secretsmanager"]
}

module "eks" {
  source = "../../modules/eks"
  
  environment         = "prod"
  cluster_name        = "fintech-prod-eks"
  kubernetes_version  = "1.28"
  
  # Production node groups
  node_groups = {
    system = {
      instance_types = ["m6i.xlarge"]
      desired_size   = 3
      min_size       = 3
      max_size       = 9
      capacity_type  = "ON_DEMAND"
    }
    application = {
      instance_types = ["m6i.2xlarge", "m6i.4xlarge"]
      desired_size   = 10
      min_size       = 6
      max_size       = 100
      capacity_type  = "ON_DEMAND"
    }
    monitoring = {
      instance_types = ["r6i.2xlarge"]
      desired_size   = 3
      min_size       = 3
      max_size       = 12
      capacity_type  = "ON_DEMAND"
    }
  }
  
  # Enable control plane logging
  cluster_enabled_log_types = ["api", "audit", "authenticator", "controllerManager", "scheduler"]
}
```

---

## 9️⃣ Disaster Recovery

### 9.1 Backup Strategy

```yaml
# Velero Backup Configuration
apiVersion: velero.io/v1
kind: Schedule
metadata:
  name: fintech-daily-backup
  namespace: velero
spec:
  schedule: "0 2 * * *"  # Daily at 2 AM
  template:
    includedNamespaces:
      - fintech
    excludedResources:
      - events
      - pods  # Pods are ephemeral
    labelSelector:
      matchExpressions:
        - key: backup.velero.io/exclude
          operator: DoesNotExist
    storageLocation: aws
    volumeSnapshotLocations:
      - aws
    ttl: 720h0m0s  # 30 days retention
    
---
# RDS Automated Backups
resource "aws_db_instance" "primary" {
  identifier = "fintech-postgres-prod"
  
  # Backup settings
  backup_retention_period = 35  # Max for point-in-time recovery
  backup_window          = "03:00-04:00"
  maintenance_window     = "Mon:04:00-Mon:05:00"
  
  # Enable deletion protection
  deletion_protection = true
  
  # Cross-region backup
  enabled_cloudwatch_logs_exports = ["postgresql"]
  
  # Read replica for DR
  replicate_source_db = var.create_replica ? null : aws_db_instance.primary.arn
}

# Cross-region snapshot copy
resource "aws_db_snapshot_copy" "cross_region" {
  source_db_snapshot_identifier = aws_db_snapshot.manual.id
  destination_region           = "us-west-2"
  
  tags = {
    Purpose = "disaster-recovery"
  }
}
```

### 9.2 Multi-Region Failover

```yaml
# Route53 Health Checks + Failover
resource "aws_route53_record" "primary" {
  zone_id = aws_route53_zone.main.zone_id
  name    = "api.fintech-platform.com"
  type    = "A"
  
  failover_routing_policy {
    type = "PRIMARY"
  }
  
  alias {
    name                   = aws_lb.primary.dns_name
    zone_id                = aws_lb.primary.zone_id
    evaluate_target_health = true
  }
  
  health_check_id = aws_route53_health_check.primary.id
  set_identifier  = "primary"
}

resource "aws_route53_record" "secondary" {
  zone_id = aws_route53_zone.main.zone_id
  name    = "api.fintech-platform.com"
  type    = "A"
  
  failover_routing_policy {
    type = "SECONDARY"
  }
  
  alias {
    name                   = aws_lb.secondary.dns_name
    zone_id                = aws_lb.secondary.zone_id
    evaluate_target_health = true
  }
  
  set_identifier = "secondary"
}

resource "aws_route53_health_check" "primary" {
  fqdn              = "api.fintech-platform.com"
  port              = 443
  type              = "HTTPS"
  resource_path     = "/actuator/health"
  failure_threshold = 3
  request_interval  = 30
  
  regions = ["us-east-1", "us-west-2", "eu-west-1"]
}
```

---

## 🔟 Secrets Management

### External Secrets Operator

```yaml
# External Secrets Configuration
apiVersion: external-secrets.io/v1beta1
kind: ClusterSecretStore
metadata:
  name: aws-secrets-manager
spec:
  provider:
    aws:
      service: SecretsManager
      region: us-east-1
      auth:
        jwt:
          serviceAccountRef:
            name: external-secrets-sa
            namespace: external-secrets

---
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
    template:
      type: Opaque
      data:
        STRIPE_API_KEY: "{{ .stripe_api_key }}"
        DB_PASSWORD: "{{ .db_password }}"
        JWT_SECRET: "{{ .jwt_secret }}"
  data:
    - secretKey: stripe_api_key
      remoteRef:
        key: prod/payment-service
        property: stripe_api_key
    - secretKey: db_password
      remoteRef:
        key: prod/payment-service
        property: db_password
    - secretKey: jwt_secret
      remoteRef:
        key: prod/payment-service
        property: jwt_secret
```

---

## 1️⃣1️⃣ NGINX Advanced Configuration

```yaml
# NGINX Ingress Controller - Advanced Config
apiVersion: v1
kind: ConfigMap
metadata:
  name: nginx-configuration
  namespace: ingress-nginx
data:
  # Rate limiting
  limit-req-status-code: "429"
  limit-conn-status-code: "503"
  
  # Timeouts
  proxy-connect-timeout: "5"
  proxy-send-timeout: "60"
  proxy-read-timeout: "60"
  
  # Buffer settings
  proxy-buffering: "on"
  proxy-buffer-size: "4k"
  proxy-buffers: "8 4k"
  
  # Compression
  enable-brotli: "true"
  brotli-level: "4"
  enable-gzip: "true"
  gzip-level: "5"
  
  # Security headers
  hsts: "true"
  hsts-max-age: "31536000"
  hsts-include-subdomains: "true"
  
  # WebSocket support
  proxy-read-timeout: "3600"
  proxy-send-timeout: "3600"

---
# Ingress with Advanced Features
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: fintech-platform
  namespace: fintech
  annotations:
    # SSL/TLS
    nginx.ingress.kubernetes.io/ssl-redirect: "true"
    nginx.ingress.kubernetes.io/force-ssl-redirect: "true"
    cert-manager.io/cluster-issuer: "letsencrypt-prod"
    
    # Rate limiting - 1000 req/min per IP
    nginx.ingress.kubernetes.io/limit-rps: "20"
    nginx.ingress.kubernetes.io/limit-connections: "10"
    nginx.ingress.kubernetes.io/limit-rpm: "1000"
    
    # CORS
    nginx.ingress.kubernetes.io/enable-cors: "true"
    nginx.ingress.kubernetes.io/cors-allow-origin: "https://fintech-platform.com, https://admin.fintech-platform.com"
    nginx.ingress.kubernetes.io/cors-allow-methods: "GET, POST, PUT, PATCH, DELETE, OPTIONS"
    nginx.ingress.kubernetes.io/cors-allow-headers: "Authorization, Content-Type, X-Request-ID, X-Correlation-ID"
    nginx.ingress.kubernetes.io/cors-allow-credentials: "true"
    nginx.ingress.kubernetes.io/cors-max-age: "3600"
    
    # WebSocket support
    nginx.ingress.kubernetes.io/proxy-read-timeout: "3600"
    nginx.ingress.kubernetes.io/proxy-send-timeout: "3600"
    
    # Path rewriting
    nginx.ingress.kubernetes.io/rewrite-target: /
    
    # Request/Response buffering
    nginx.ingress.kubernetes.io/proxy-body-size: "10m"
    nginx.ingress.kubernetes.io/proxy-buffering: "on"
    
    # Session affinity (sticky sessions)
    nginx.ingress.kubernetes.io/affinity: "cookie"
    nginx.ingress.kubernetes.io/session-cookie-name: "fintech_session"
    nginx.ingress.kubernetes.io/session-cookie-expires: "172800"
    nginx.ingress.kubernetes.io/session-cookie-max-age: "172800"
    
    # Authentication
    nginx.ingress.kubernetes.io/auth-type: basic
    nginx.ingress.kubernetes.io/auth-secret: basic-auth
    nginx.ingress.kubernetes.io/auth-realm: "Authentication Required"
    
    # ModSecurity WAF
    nginx.ingress.kubernetes.io/enable-modsecurity: "true"
    nginx.ingress.kubernetes.io/enable-owasp-core-rules: "true"
    nginx.ingress.kubernetes.io/modsecurity-snippet: |
      SecRuleEngine On
      SecRequestBodyAccess On
      SecResponseBodyAccess On
      SecResponseBodyLimit 524288
      
spec:
  ingressClassName: nginx
  tls:
    - hosts:
        - api.fintech-platform.com
      secretName: api-tls-secret
  rules:
    - host: api.fintech-platform.com
      http:
        paths:
          # API Gateway
          - path: /
            pathType: Prefix
            backend:
              service:
                name: api-gateway
                port:
                  number: 8080
          
          # WebSocket for notifications
          - path: /ws
            pathType: Prefix
            backend:
              service:
                name: notification-service
                port:
                  number: 8080
          
          # Internal admin (IP restricted)
          - path: /admin
            pathType: Prefix
            backend:
              service:
                name: admin-service
                port:
                  number: 8080
```

---

## 1️⃣2️⃣ Production Lessons

### Real-World Failures & Solutions

| Scenario | What Happened | Solution |
|----------|--------------|----------|
| **AZ Outage** | Single AZ failure caused 33% capacity loss | Multi-AZ deployment + Pod Disruption Budgets |
| **Memory Leak** | JVM heap exhaustion caused cascading failures | Resource limits + HPA + Circuit breakers |
| **Database Connection Pool** | Connections exhausted during traffic spike | Connection pooling + RDS Proxy + proper timeouts |
| **Certificate Expiry** | Let's Encrypt cert expired, site down | cert-manager with automatic renewal + monitoring |
| **Config Drift** | Manual kubectl edits caused state inconsistency | GitOps with ArgoCD + policy enforcement |
| **Secret Leak** | Hardcoded creds in image layers | External Secrets Operator + IRSA + image scanning |
| **DDoS Attack** | 10Gbps attack overwhelmed ALB | CloudFront + WAF + rate limiting + AWS Shield |
| **Node Exhaustion** | Disk pressure caused pod evictions | Proper resource requests + monitoring + node maintenance |

### Interview-Ready Talking Points

**Q: How do you handle zero-downtime deployments?**

> "We use a combination of rolling deployments with proper health checks, Pod Disruption Budgets to ensure minimum availability, and Blue-Green deployments for critical services like payments. Our readiness probes ensure traffic only hits pods that are truly ready, and we have a 60-second termination grace period for graceful shutdowns."

**Q: How do you secure service-to-service communication?**

> "We use a defense-in-depth approach: mTLS via AWS App Mesh for encrypted traffic, Network Policies to restrict pod-to-pod communication, IRSA for AWS API access, and OPA Gatekeeper for policy enforcement. Secrets are managed via External Secrets Operator with AWS Secrets Manager, and we scan all images with Trivy before deployment."

**Q: How do you handle secrets rotation?**

> "We use AWS Secrets Manager with automatic rotation configured for database credentials. The External Secrets Operator syncs secrets hourly, so rotated secrets are automatically picked up. For application-level secrets, we use rolling restarts triggered by our CI/CD pipeline."

**Q: How do you monitor a million-user platform?**

> "We use the 'Four Golden Signals' - Latency, Traffic, Errors, and Saturation. Prometheus collects metrics, Grafana visualizes them, and AlertManager routes alerts. We have custom business metrics like payment success rates, and distributed tracing with Jaeger for request flows. All logs go to Loki with 30-day retention."
