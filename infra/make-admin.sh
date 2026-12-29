#!/usr/bin/env bash
# Makes a registered user an administrator, who can add movies on the site.
#   ./infra/make-admin.sh someone@example.com
# The user must log out and in again afterwards.
set -euo pipefail

export KUBECONFIG="${KUBECONFIG:-$HOME/.kube/cinevision.yaml}"
EMAIL="${1:?Usage: $0 email}"
NAMESPACE="${2:-cinevision}"

kubectl -n "$NAMESPACE" exec -i mongodb-0 -- env EMAIL="$EMAIL" sh -c \
  'mongosh --quiet -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin user --file /dev/stdin' <<'JS'
const admin = db.claim.findOne({ claimName: "ADMIN" });
const result = db.user.updateOne({ email: process.env.EMAIL }, { $set: { claim: admin } });
print(result.matchedCount === 1 ? "Done, this user is now an admin." : "No user with this email.");
JS
