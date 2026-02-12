# 📘 FinTech Platform - Operations Runbook

> **Incident response procedures for production operations**

---

## 🚨 Severity Levels

| Level | Description | Response Time | Examples |
|-------|-------------|---------------|----------|
| **P0** | Complete outage | 15 minutes | All payments failing, site down |
| **P1** | Major impact | 30 minutes | Payment success rate < 95% |
| **P2** | Degraded | 2 hours | Elevated error rates, slow responses |
| **P3** | Minor | 24 hours | Non-critical bugs, monitoring gaps |

---

## 🔴 P0 Incident: Complete Payment Outage

### Symptoms
- Payment success rate drops to 0%
- PagerDuty critical alert: `HighPaymentFailureRate`
- Users reporting "Payment declined" errors

### Immediate Response (0-5 min)

```bash
# 1. Verify the scope
kubectl get pods -n fintech -l app=payment-service
kubectl logs -n fintech deployment/payment-service --tail=100

# 2. Check Stripe status
curl https://status.stripe.com/api/v1/status

# 3. Check database connectivity
kubectl exec -n fintech deployment/payment-service -- \
  wget -qO- http://localhost:8081/actuator/health
```

### Decision Tree

```
Is Stripe down?
  YES → Enable offline payment queue mode
        kubectl set env deployment/payment-service -n fintech \
          PAYMENT_MODE=QUEUE
        
  NO → Is it database issue?
         YES → Check RDS dashboard
               Verify connection pool metrics
               Scale RDS if CPU > 80%
               
         NO → Rollback to previous version
               kubectl rollout undo deployment/payment-service -n fintech
```

### Communication

1. **Slack #war-room**: "🚨 P0: Payment outage confirmed. Investigating."
2. **Status Page**: Update to "Major Outage"
3. **Executive**: Notify within 15 minutes

---

## 🟠 P1 Incident: High Error Rate

### Symptoms
- Error rate > 1% for 5 minutes
- Latency p99 > 500ms
- HPA scaling rapidly

### Response

```bash
# Check which service is causing errors
kubectl top pods -n fintech
kubectl get hpa -n fintech

# Check logs for errors
kubectl logs -n fintech deployment/api-gateway --tail=500 | grep ERROR

# Check circuit breaker status
kubectl exec -n fintech deployment/api-gateway -- \
  wget -qO- http://localhost:8081/actuator/circuitbreakers

# If circuit breaker is open, check downstream service
kubectl logs -n fintech deployment/payment-service --tail=200
```

### Mitigation

```bash
# Scale up if needed
kubectl scale deployment/api-gateway -n fintech --replicas=10

# Restart if memory leak suspected
kubectl rollout restart deployment/payment-service -n fintech
```

---

## 🟡 P2 Incident: Database Performance

### Symptoms
- RDS CPU > 80%
- Connection pool exhaustion
- Slow query log alerts

### Response

```bash
# Check current connections
kubectl exec -n fintech deployment/payment-service -- \
  wget -qO- http://localhost:8081/actuator/metrics/jdbc.connections.active

# Scale read replicas
aws rds modify-db-cluster \
  --db-cluster-identifier fintech-postgres-prod \
  --scaling-configuration MinCapacity=4,MaxCapacity=16

# Kill long-running queries (be careful!)
kubectl exec -n fintech deployment/postgres -- \
  psql -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE state = 'active' AND now() - query_start > interval '5 minutes';"
```

---

## 🔧 Common Maintenance Tasks

### Rolling Restart All Services

```bash
#!/bin/bash
NAMESPACE="fintech"
DEPLOYMENTS=("api-gateway" "auth-service" "payment-service" "order-service" "notification-service")

for deploy in "${DEPLOYMENTS[@]}"; do
  echo "Restarting $deploy..."
  kubectl rollout restart deployment/$deploy -n $NAMESPACE
  kubectl rollout status deployment/$deploy -n $NAMESPACE --timeout=300s
done
```

### Scale for Black Friday

```bash
# Pre-scale before event
kubectl scale deployment/payment-service -n fintech --replicas=20
kubectl scale deployment/api-gateway -n fintech --replicas=15

# Increase HPA limits temporarily
kubectl patch hpa payment-service-hpa -n fintech --patch '{"spec":{"maxReplicas":100}}'
```

### Certificate Renewal Check

```bash
# Check cert expiry
kubectl get certificates -n fintech
kubectl describe certificate api-tls -n fintech

# Force renewal if needed
kubectl delete secret api-tls-secret -n fintech
# cert-manager will recreate
```

---

## 📊 Key Metrics Dashboard

```bash
# Quick health check script
#!/bin/bash

echo "=== Cluster Health ==="
kubectl get nodes

echo "=== Pod Status ==="
kubectl get pods -n fintech

echo "=== HPA Status ==="
kubectl get hpa -n fintech

echo "=== Recent Events ==="
kubectl get events -n fintech --sort-by='.lastTimestamp' | tail -20

echo "=== Service Endpoints ==="
kubectl get endpoints -n fintech
```

---

## 🔄 Rollback Procedures

### Rollback a Deployment

```bash
# View history
kubectl rollout history deployment/payment-service -n fintech

# Rollback to previous
kubectl rollout undo deployment/payment-service -n fintech

# Rollback to specific revision
kubectl rollout undo deployment/payment-service -n fintech --to-revision=3

# Verify
kubectl rollout status deployment/payment-service -n fintech
```

### Full Environment Rollback (Emergency)

```bash
# Trigger GitHub Actions rollback workflow
gh workflow run rollback.yaml -f environment=production

# Or manual Helm rollback
helm rollback fintech-platform 0 -n fintech
```

---

## 📞 Escalation Matrix

| Issue | Primary | Escalation |
|-------|---------|------------|
| Payment failures | Payment Team Lead | CTO |
| Infrastructure | Platform SRE | VP Engineering |
| Security incident | Security Lead | CISO |
| Data loss | Platform SRE + DBAs | CTO |

---

## 🔗 Useful Commands Reference

```bash
# Port forward for debugging
kubectl port-forward -n fintech deployment/payment-service 8080:8080

# Exec into pod
kubectl exec -it -n fintech deployment/payment-service -- /bin/sh

# Check resource usage
kubectl top pods -n fintech
kubectl top nodes

# View logs with follow
kubectl logs -f -n fintech deployment/payment-service -c payment-service

# Previous container logs (for crashed pods)
kubectl logs -n fintech deployment/payment-service --previous

# Describe for events
kubectl describe pod -n fintech <pod-name>

# Check network policies
kubectl get networkpolicies -n fintech
```
