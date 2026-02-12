# ═══════════════════════════════════════════════════════════════════════════════
# Production Environment Infrastructure
# ═══════════════════════════════════════════════════════════════════════════════

terraform {
  required_version = ">= 1.5.0"

  backend "s3" {
    bucket         = "fintech-terraform-state-prod"
    key            = "infrastructure/terraform.tfstate"
    region         = "us-east-1"
    encrypt        = true
    dynamodb_table = "terraform-locks-prod"
  }

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

provider "aws" {
  region = local.region

  default_tags {
    tags = {
      Environment = "production"
      Project     = "fintech-platform"
      ManagedBy   = "terraform"
    }
  }
}

# ═══════════════════════════════════════════════════════════════════════════════
# Locals
# ═══════════════════════════════════════════════════════════════════════════════
locals {
  region       = "us-east-1"
  environment  = "prod"
  cluster_name = "fintech-prod-eks"
  
  common_tags = {
    Environment = local.environment
    Project     = "fintech-platform"
    ManagedBy   = "terraform"
  }
}

# ═══════════════════════════════════════════════════════════════════════════════
# VPC Module
# ═══════════════════════════════════════════════════════════════════════════════
module "vpc" {
  source = "../../modules/vpc"

  environment         = local.environment
  region              = local.region
  vpc_cidr            = "10.0.0.0/16"
  cluster_name        = local.cluster_name
  single_nat_gateway  = false  # Multi-AZ for production
  enable_flow_logs    = true
  flow_logs_retention_days = 365  # Compliance requirement
  enable_vpc_endpoints = true

  tags = local.common_tags
}

# ═══════════════════════════════════════════════════════════════════════════════
# EKS Module
# ═══════════════════════════════════════════════════════════════════════════════
module "eks" {
  source = "../../modules/eks"

  cluster_name        = local.cluster_name
  environment         = local.environment
  kubernetes_version  = "1.28"
  vpc_id              = module.vpc.vpc_id
  private_subnet_ids  = module.vpc.private_app_subnet_ids
  
  enable_public_endpoint = true
  public_access_cidrs    = ["10.0.0.0/8", "172.16.0.0/12"]  # Restrict to corporate/VPN
  
  cluster_enabled_log_types = ["api", "audit", "authenticator", "controllerManager", "scheduler"]
  log_retention_days        = 90
  
  enable_fargate = false

  # Production-grade node groups
  system_node_group = {
    desired_size = 3
    min_size     = 3
    max_size     = 9
  }

  application_node_group = {
    instance_types = ["m6i.2xlarge", "m6i.4xlarge"]
    capacity_type  = "ON_DEMAND"
    desired_size   = 10
    min_size       = 6
    max_size       = 100
  }

  monitoring_node_group = {
    desired_size = 3
    min_size     = 3
    max_size     = 12
  }

  tags = local.common_tags
}

# ═══════════════════════════════════════════════════════════════════════════════
# RDS Aurora PostgreSQL
# ═══════════════════════════════════════════════════════════════════════════════
module "rds" {
  source = "../../modules/rds"

  identifier     = "fintech-postgres-prod"
  environment    = local.environment
  instance_class = "db.r6g.xlarge"
  
  # High availability
  multi_az               = true
  replica_count          = 2
  vpc_id                 = module.vpc.vpc_id
  subnet_ids             = module.vpc.private_data_subnet_ids
  allowed_security_groups = [module.eks.node_security_group_id]
  
  # Backup and maintenance
  backup_retention_period = 35
  backup_window          = "03:00-04:00"
  maintenance_window     = "Mon:04:00-Mon:05:00"
  
  # Encryption
  storage_encrypted = true
  kms_key_id        = aws_kms_key.rds.arn
  
  # Performance Insights
  performance_insights_enabled = true
  
  tags = local.common_tags
}

# ═══════════════════════════════════════════════════════════════════════════════
# ElastiCache Redis Cluster
# ═══════════════════════════════════════════════════════════════════════════════
module "redis" {
  source = "../../modules/redis"

  cluster_id       = "fintech-redis-prod"
  environment      = local.environment
  node_type        = "cache.r6g.xlarge"
  num_cache_nodes  = 3
  
  vpc_id             = module.vpc.vpc_id
  subnet_ids         = module.vpc.private_data_subnet_ids
  security_group_ids = [module.eks.node_security_group_id]
  
  automatic_failover_enabled = true
  multi_az_enabled          = true
  
  at_rest_encryption_enabled = true
  transit_encryption_enabled = true
  
  tags = local.common_tags
}

# ═══════════════════════════════════════════════════════════════════════════════
# MSK Kafka Cluster
# ═══════════════════════════════════════════════════════════════════════════════
module "msk" {
  source = "../../modules/msk"

  cluster_name    = "fintech-kafka-prod"
  environment     = local.environment
  kafka_version   = "3.5.1"
  
  broker_node_instance_type = "kafka.m5.large"
  number_of_broker_nodes    = 3
  
  vpc_id     = module.vpc.vpc_id
  subnet_ids = module.vpc.private_data_subnet_ids
  
  encryption_at_rest_kms_key_arn = aws_kms_key.msk.arn
  encryption_in_transit_client_broker = "TLS"
  
  tags = local.common_tags
}

# ═══════════════════════════════════════════════════════════════════════════════
# KMS Keys
# ═══════════════════════════════════════════════════════════════════════════════
resource "aws_kms_key" "rds" {
  description             = "KMS key for RDS encryption"
  deletion_window_in_days = 30
  enable_key_rotation     = true
  
  tags = local.common_tags
}

resource "aws_kms_key" "msk" {
  description             = "KMS key for MSK encryption"
  deletion_window_in_days = 30
  enable_key_rotation     = true
  
  tags = local.common_tags
}

# ═══════════════════════════════════════════════════════════════════════════════
# S3 Buckets
# ═══════════════════════════════════════════════════════════════════════════════
resource "aws_s3_bucket" "documents" {
  bucket = "fintech-documents-prod-${data.aws_caller_identity.current.account_id}"

  tags = local.common_tags
}

resource "aws_s3_bucket_versioning" "documents" {
  bucket = aws_s3_bucket.documents.id
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_encryption" "documents" {
  bucket = aws_s3_bucket.documents.id

  rule {
    apply_server_side_encryption_by_default {
      kms_master_key_id = aws_kms_key.s3.arn
      sse_algorithm     = "aws:kms"
    }
  }
}

resource "aws_s3_bucket_public_access_block" "documents" {
  bucket = aws_s3_bucket.documents.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_kms_key" "s3" {
  description             = "KMS key for S3 encryption"
  deletion_window_in_days = 30
  enable_key_rotation     = true
  
  tags = local.common_tags
}

# ═══════════════════════════════════════════════════════════════════════════════
# Data Sources
# ═══════════════════════════════════════════════════════════════════════════════
data "aws_caller_identity" "current" {}

# ═══════════════════════════════════════════════════════════════════════════════
# Outputs
# ═══════════════════════════════════════════════════════════════════════════════
output "cluster_endpoint" {
  description = "EKS cluster endpoint"
  value       = module.eks.cluster_endpoint
}

output "cluster_name" {
  description = "EKS cluster name"
  value       = module.eks.cluster_name
}

output "vpc_id" {
  description = "VPC ID"
  value       = module.vpc.vpc_id
}

output "rds_endpoint" {
  description = "RDS cluster endpoint"
  value       = module.rds.cluster_endpoint
  sensitive   = true
}

output "redis_endpoint" {
  description = "Redis cluster endpoint"
  value       = module.redis.cluster_endpoint
  sensitive   = true
}
