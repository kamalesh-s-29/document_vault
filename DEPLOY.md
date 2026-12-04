# Putting Document Vault online (one AWS server, Docker)

Everything runs on a single EC2 server with Docker Compose:
MySQL + Spring Boot backend + Caddy (serves the React app, proxies /api, gets HTTPS automatically).
Uploaded files live on a Docker volume on that server (S3 is a later upgrade).

## 1. Push the project (your PC)
```
git add .
git commit -m "Complete project: files, sharing, audit, admin, email, Docker"
git push
```
`.env` is in .gitignore, so no secrets are pushed.
Make the repository **public** for now so the server can clone it without a login
(there are no secrets in it), or use a GitHub personal access token.

## 2. AWS account (if you do not have one)
1. aws.amazon.com/free, create an account, choose the **Free plan**.
2. Turn on MFA for the root user, and set a monthly budget alert in Billing.
3. Top right, choose the region **Asia Pacific (Mumbai) ap-south-1**.

## 3. Launch the server
EC2, **Launch instance**:
- Name: `document-vault`
- Image: **Ubuntu Server 24.04 LTS**
- Instance type: **t3.small** (2 GB RAM). If your plan only allows a smaller one, it still works, you just must do the swap step below.
- Key pair: create one and keep the downloaded file safe
- Network settings, allow: **SSH (22) from My IP**, **HTTP (80)** and **HTTPS (443)** from anywhere
- Storage: 20 GB

After it starts, open **Elastic IPs**, allocate one, and associate it with the instance.
Without it, the public IP changes every time the server restarts.

## 4. Free domain name (gives you HTTPS)
1. Go to duckdns.org, sign in, create a name like `myvault`. You get `myvault.duckdns.org`.
2. Set its IP to your Elastic IP and click update.

No domain? Use `http://YOUR_IP` instead. That works, but passwords travel unencrypted,
so use it only to test, never with real passwords.

## 5. Set up the server
In the EC2 console choose your instance, **Connect**, **EC2 Instance Connect**, **Connect**. A terminal opens in the browser.
```
sudo apt-get update && sudo apt-get install -y git
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
```
Close the browser terminal and connect again, so the Docker permission applies. Then add swap (protects small servers while building):
```
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
```
Get the project and create the secrets:
```
git clone https://github.com/YOUR-USER/YOUR-REPO.git document_vault
cd document_vault
./scripts/generate-env.sh myvault.duckdns.org
grep VAULT_MASTER_KEY .env
```
**Copy the VAULT_MASTER_KEY line into your password manager.** If it is lost, uploaded files can never be decrypted.

Start everything (the first build takes several minutes):
```
docker compose up -d --build
docker compose ps
```
All three services should be running. Open **https://myvault.duckdns.org**.
If something looks wrong: `docker compose logs backend`

## 6. Real emails (recommended)
With email off, the verification link only appears in the server log:
`docker compose logs backend | grep "VERIFICATION LINK"`

To send real emails with Gmail:
1. Google Account, Security, turn on 2-Step Verification, then create an **App password**.
2. `nano .env` and set:
```
MAIL_ENABLED=true
MAIL_FROM=you@gmail.com
SMTP_USERNAME=you@gmail.com
SMTP_PASSWORD=the-16-letter-app-password
```
3. `docker compose up -d` to restart the backend.

Emails from a personal Gmail may land in spam. The login page has a "Resend verification email" button.

## 7. Make yourself admin
Register and verify in the browser first, then:
```
docker compose exec db mysql -uroot -p document_vault
```
Paste the MYSQL_ROOT_PASSWORD from `.env` when asked, then:
```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
exit
```
Log out and in again. The Admin link appears.

## Everyday commands
| Task | Command |
| --- | --- |
| Update after a git push | `git pull && docker compose up -d --build` |
| Watch logs | `docker compose logs -f backend` |
| Restart | `docker compose restart` |
| Database backup | `docker compose exec db sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" document_vault' > backup.sql` |

Back up the database **and** the `vault_data` volume (the encrypted files) **and** `VAULT_MASTER_KEY`. You need all three to restore.

## Troubleshooting
| Problem | Fix |
| --- | --- |
| Site does not open | Check the security group allows ports 80 and 443, and `docker compose ps` shows all services running |
| No HTTPS or certificate error | The domain must point to the server IP, and ports 80 and 443 must be open. Then `docker compose restart web` |
| 502 Bad Gateway | The backend is still starting. Wait a minute, then `docker compose logs backend` |
| Backend says `Could not resolve placeholder` | A value is missing in `.env` |
| Build is killed or very slow | Add the swap from step 5, or use a bigger instance |

## Costs
Stop or terminate the instance when you no longer need it, and release the Elastic IP.
Check the Billing page regularly.
