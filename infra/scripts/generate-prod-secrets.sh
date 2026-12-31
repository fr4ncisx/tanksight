#!/usr/bin/env sh
set -eu

SCRIPT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
REPO_ROOT="$(CDPATH= cd -- "${SCRIPT_DIR}/../.." && pwd)"
CERTS_DIR="${REPO_ROOT}/infra/certs"
ACME_DIR="${REPO_ROOT}/infra/traefik/acme"

mkdir -p "${CERTS_DIR}" "${ACME_DIR}"

if [ ! -f "${CERTS_DIR}/jwt-private.pem" ] || [ "${FORCE_ROTATE:-0}" = "1" ]; then
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:4096 -out "${CERTS_DIR}/jwt-private.pem"
  openssl rsa -pubout -in "${CERTS_DIR}/jwt-private.pem" -out "${CERTS_DIR}/jwt-public.pem"
  chmod 600 "${CERTS_DIR}/jwt-private.pem"
  chmod 644 "${CERTS_DIR}/jwt-public.pem"
  printf 'Generated RSA 4096 JWT keypair in %s\n' "${CERTS_DIR}"
else
  printf 'Existing JWT keypair preserved in %s (set FORCE_ROTATE=1 to rotate)\n' "${CERTS_DIR}"
fi

touch "${ACME_DIR}/acme.json"
chmod 600 "${ACME_DIR}/acme.json"
if [ "$(id -u)" -eq 0 ]; then
  chown -R 65534:65534 "${ACME_DIR}"
else
  printf 'Run on VPS as root: chown -R 65534:65534 %s\n' "${ACME_DIR}"
fi

printf '\nSuggested random values for your VPS .env (copy manually, never commit):\n'
for key in \
  POSTGRES_SUPERUSER_PASSWORD \
  IDENTITY_DB_PASSWORD \
  NETWORK_DB_PASSWORD \
  TELEMETRY_DB_PASSWORD \
  ALERTING_DB_PASSWORD \
  COMPLAINTS_DB_PASSWORD \
  REDIS_PASSWORD \
  INTERNAL_SERVICE_TOKEN \
  DEMO_ADMIN_PASSWORD \
  DEMO_OPERATOR_PASSWORD \
  DEMO_CREW_PASSWORD \
  DEMO_CITIZEN_PASSWORD; do
  printf '%s=%s\n' "${key}" "$(openssl rand -base64 24 | tr -d '/+=' | cut -c1-32)"
done
