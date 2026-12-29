#!/usr/bin/env bash
# Installs Prometheus, Grafana and our dashboard in the cluster.
# Safe to run again, for example after changing the dashboard.
set -euo pipefail

export KUBECONFIG="${KUBECONFIG:-$HOME/.kube/cinevision.yaml}"
cd "$(dirname "$0")/../monitoring"

echo "1. Namespace and a random Grafana password"
kubectl get namespace monitoring >/dev/null 2>&1 || kubectl create namespace monitoring
kubectl -n monitoring get secret grafana-login >/dev/null 2>&1 ||
  kubectl -n monitoring create secret generic grafana-login \
    --from-literal=admin-user=admin \
    --from-literal=admin-password="$(openssl rand -hex 12)"

echo "2. Prometheus and Grafana (the first time takes a few minutes)"
kubectl apply -f prometheus-grafana.yaml
until kubectl -n monitoring get deployment monitoring-grafana >/dev/null 2>&1; do sleep 3; done
until kubectl -n monitoring get statefulset prometheus-monitoring-kube-prometheus-prometheus >/dev/null 2>&1; do sleep 3; done
kubectl -n monitoring rollout status deployment/monitoring-grafana --timeout=300s
kubectl -n monitoring rollout status statefulset/prometheus-monitoring-kube-prometheus-prometheus --timeout=300s

echo "3. Our dashboard and the website numbers"
kubectl apply -f traefik-metrics.yaml
# Grafana loads every ConfigMap with this label as a dashboard
kubectl -n monitoring create configmap cinevision-dashboard \
  --from-file=cinevision-dashboard.json --dry-run=client -o yaml | kubectl apply -f -
kubectl -n monitoring label configmap cinevision-dashboard grafana_dashboard=1 --overwrite

echo "Done: http://192.168.122.50/grafana  user: admin"
echo "Show the password:"
echo "  kubectl -n monitoring get secret grafana-login -o jsonpath='{.data.admin-password}' | base64 -d"
