#!/bin/bash
# Local Deployment Script for FinTech Platform

set -e

DEPLOYMENT_TYPE="${1:-docker-compose}"
PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "FinTech Platform - Local Deployment"
echo "======================================"
echo "Deployment Type: $DEPLOYMENT_TYPE"
echo ""

deploy_docker_compose() {
    echo "[INFO] Deploying with Docker Compose..."
    cd "$PROJECT_ROOT/docker"
    
    # Create .env if not exists
    if [ ! -f .env ]; then
        echo "[WARN] .env file not found, creating..."
        cat > .env <<EOF
STRIPE_TEST_KEY=sk_test_dummy_key_for_local
LOG_LEVEL=DEBUG
EOF
    fi
    
    docker-compose down -v 2>/dev/null || true
    docker-compose up --build -d
    
    echo "[INFO] Waiting for services..."
    sleep 30
    
    echo "[INFO] Checking health..."
    curl -f http://localhost:8080/actuator/health && echo "[INFO] API Gateway is healthy"
    
    echo "[INFO] Deployment successful!"
    echo "  API Gateway: http://localhost:8080"
    echo "  Auth Service: http://localhost:8081"
    echo "  Payment Service: http://localhost:8082"
}

deploy_minikube() {
    echo "[INFO] Deploying to Minikube..."
    
    if ! minikube status | grep -q "Running"; then
        echo "[INFO] Starting Minikube..."
        minikube start --cpus=4 --memory=8192
    fi
    
    minikube addons enable ingress
    eval $(minikube docker-env)
    
    echo "[INFO] Building images..."
    cd "$PROJECT_ROOT"
    docker build -t api-gateway:latest applications/api-gateway
    docker build -t payment-service:latest applications/payment-service
    docker build -t auth-service:latest applications/auth-service
    
    echo "[INFO] Deploying with Helm..."
    kubectl create namespace fintech-local --dry-run=client -o yaml | kubectl apply -f -
    
    helm upgrade --install fintech-platform ./helm-charts/fintech-platform \
        --namespace fintech-local \
        --values ./helm-charts/fintech-platform/values-local.yaml \
        --wait
    
    echo "[INFO] Deployment successful!"
    minikube service api-gateway -n fintech-local --url
}

case "$DEPLOYMENT_TYPE" in
    docker-compose)
        deploy_docker_compose
        ;;
    minikube)
        deploy_minikube
        ;;
    *)
        echo "Usage: $0 [docker-compose|minikube|kind|docker-desktop]"
        exit 1
        ;;
esac
