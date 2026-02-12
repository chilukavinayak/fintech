#!/bin/bash
# Diagnostic Script for FinTech Platform

NAMESPACE="${1:-fintech}"

echo "======================================"
echo "FinTech Platform Diagnostics"
echo "Namespace: $NAMESPACE"
echo "======================================"
echo ""

echo "=== Node Status ==="
kubectl get nodes

echo ""
echo "=== Pod Status ==="
kubectl get pods -n "$NAMESPACE" -o wide

echo ""
echo "=== Pod Resource Usage ==="
kubectl top pods -n "$NAMESPACE" 2>/dev/null || echo "Metrics server not available"

echo ""
echo "=== Services ==="
kubectl get svc -n "$NAMESPACE"

echo ""
echo "=== HPA Status ==="
kubectl get hpa -n "$NAMESPACE" 2>/dev/null || echo "No HPA configured"

echo ""
echo "=== Recent Warning Events ==="
kubectl get events -n "$NAMESPACE" --field-selector type=Warning --sort-by='.lastTimestamp' | tail -10

echo ""
echo "=== Service Health Checks ==="

API_POD=$(kubectl get pods -n "$NAMESPACE" -l app=api-gateway -o jsonpath='{.items[0].metadata.name}' 2>/dev/null || echo "")
if [ -n "$API_POD" ]; then
    echo -n "API Gateway: "
    kubectl exec -n "$NAMESPACE" "$API_POD" -- wget -qO- http://localhost:8081/actuator/health/liveness > /dev/null 2>&1 && echo "HEALTHY" || echo "UNHEALTHY"
fi

echo ""
echo "======================================"
echo "Diagnostics Complete"
echo "======================================"
