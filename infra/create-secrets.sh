#!/usr/bin/env bash
# Creates the app's passwords directly in the cluster, with random values.
# Run once, before the first deployment. Nothing is written to a file.
set -euo pipefail

export KUBECONFIG="${KUBECONFIG:-$HOME/.kube/cinevision.yaml}"
NAMESPACE="${1:-cinevision}"

kubectl get namespace "$NAMESPACE" >/dev/null 2>&1 || kubectl create namespace "$NAMESPACE"

random() { openssl rand -hex "$1"; }

# Existing secrets are kept: the databases store their password on first
# start, so a new value would lock the app out.
create() {
  local name="$1"; shift
  kubectl -n "$NAMESPACE" get secret "$name" >/dev/null 2>&1 ||
    kubectl -n "$NAMESPACE" create secret generic "$name" "$@"
}

create eureka-login --from-literal=EUREKA_USER=eureka --from-literal=EUREKA_PASSWORD="$(random 16)"
create database-login --from-literal=DB_PASSWORD="$(random 16)"
create mongo-login --from-literal=MONGO_PASSWORD="$(random 16)"
create jwt-key --from-literal=JWT_KEY="$(random 48)"
kubectl -n "$NAMESPACE" get secrets
