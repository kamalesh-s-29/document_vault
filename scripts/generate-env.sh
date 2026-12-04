#!/usr/bin/env bash
# Run ONCE on the server, from anywhere inside the project:
#   ./scripts/generate-env.sh yourname.duckdns.org      (a domain: HTTPS is set up automatically)
#   ./scripts/generate-env.sh http://YOUR.SERVER.IP     (no domain: plain HTTP, testing only)
# It writes .env with fresh random secrets. .env is never committed to Git.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -f .env ]; then
  echo ".env already exists. Not touching it."
  echo "Replacing VAULT_MASTER_KEY would make every stored file unreadable."
  exit 1
fi
if [ $# -ne 1 ]; then
  echo "Usage: $0 <domain or http://ip>"
  exit 1
fi

target="$1"
if [[ "$target" == http://* ]]; then
  domain=":80"
  url="$target"
else
  domain="$target"
  url="https://$target"
fi

alnum() { openssl rand -base64 36 | tr -d '/+=\n' | cut -c1-32; }

cat > .env <<ENV
DOMAIN=$domain
APP_FRONTEND_URL=$url

MYSQL_ROOT_PASSWORD=$(alnum)
DB_USERNAME=vault_user
DB_PASSWORD=$(alnum)

JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')
VAULT_MASTER_KEY=$(openssl rand -base64 32 | tr -d '\n')

# Email (see DEPLOY.md). Leave MAIL_ENABLED=false until you have an SMTP account.
MAIL_ENABLED=false
MAIL_FROM=
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=
SMTP_PASSWORD=
ENV
chmod 600 .env

echo ".env created for $url"
echo "IMPORTANT: copy VAULT_MASTER_KEY from .env into your password manager now."
echo "           Without it, uploaded files can never be decrypted."
