# Payfield on AWS (Free-Tier Credits + Automated CD)

This guide deploys Payfield's full stack (API, Web, Redis, Kafka, Prometheus, Grafana, Tempo) onto **Amazon EC2** backed by **Amazon RDS PostgreSQL**, pulling immutable `sha-<7-char>` images from **GHCR** via automated GitHub Actions CD.

Keep **EC2** and **RDS** in the **same region** (for example, `ap-south-1` — Asia Pacific Mumbai).

---

## 1. Earn Extra Free Credits & Set a Budget

On the AWS Home dashboard (**Explore AWS → Earn AWS credits**), completing 5 of the 7 short activities earns **+ $100** (bringing your balance up to **$200**):

- **Create an Aurora or RDS database** (+$20) — do this in Step 3 below.
- **Set up an AWS Budget** (+$20, if listed on page 2) — set a **$5 monthly alert**.
- **DynamoDB / Lambda / Bedrock / Amplify** (+$20 each) — delete demo resources right after earning each credit so nothing burns credits afterward.

On the **Free Plan**, AWS cannot charge your card; access stops automatically when credits or the 6-month window ends.

---

## 2. Create Security Groups (Same Region)

1. **`payfield-ec2-sg`** (Inbound rules):
   - `HTTP` (TCP `80`) from `0.0.0.0/0` (public web app + `/api/` + Swagger proxy)
   - `SSH` (TCP `22`) from **My IP** only *(update if your home IP changes; add GitHub runner access only when using automated CD)*
   - Keep `3000`, `9090`, `3200`, `4318`, `6379`, and `9092` **closed** publicly.
2. **`payfield-rds-sg`** (Inbound rules):
   - `PostgreSQL` (TCP `5432`) from source **`payfield-ec2-sg`** only (never `0.0.0.0/0`!).

---

## 3. Create Amazon RDS PostgreSQL

- **Engine:** PostgreSQL **17** (single-AZ, Free Tier template / Dev-Test)
- **Instance class:** **`db.t4g.micro`** (or `db.t3.micro`) — 1 GB RAM
- **Storage:** `20 GB` General Purpose SSD (`gp3`), disable storage autoscaling
- **DB identifier:** `payfield-db`
- **Master username:** `payroll` (record a strong random password)
- **Initial database name:** `payroll` *(under Additional configuration)*
- **Public access:** **No**
- **VPC security group:** `payfield-rds-sg`

Copy the RDS **Endpoint** once status is **Available** (e.g., `payfield-db.xxxx.ap-south-1.rds.amazonaws.com`).

---

## 4. Launch Amazon EC2 (`t3.medium`)

- **AMI:** Ubuntu Server **24.04 LTS** (64-bit x86)
- **Instance type:** **`t3.medium`** (2 vCPU, 4 GB RAM — fits Kafka + Spring Boot + Redis + Prometheus + Grafana + Tempo cleanly)
- **Storage:** `20 GB` `gp3`
- **Key pair:** create/download `.pem` key (keep out of Git!)
- **Security group:** `payfield-ec2-sg`

SSH in and install Docker Engine + Compose plugin:

```bash
ssh -i payfield-key.pem ubuntu@<EC2_PUBLIC_IP>

sudo apt-get update
sudo apt-get install -y docker.io docker-compose-v2 git curl
sudo usermod -aG docker ubuntu
newgrp docker

sudo mkdir -p /opt/payfield
sudo chown -R ubuntu:ubuntu /opt/payfield
git clone https://github.com/codeForlife-007/payfield.git /opt/payfield
cd /opt/payfield
git checkout develop
```

---

## 5. Configure `/opt/payfield/.env` & Start

Generate strong random values for `PAYFIELD_JWT_KEY` (base64 of 32 bytes) and passwords:

```bash
openssl rand -base64 32   # PAYFIELD_JWT_KEY
openssl rand -hex 24      # PAYFIELD_ADMIN_PASSWORD / GRAFANA_ADMIN_PASSWORD
```

Create `/opt/payfield/.env` (never commit it):

```env
IMAGE_TAG=develop
DB_URL=jdbc:postgresql://<RDS_ENDPOINT>:5432/payroll?sslmode=require
DB_USER=payroll
DB_PASSWORD=<RDS_PASSWORD>
PAYFIELD_JWT_KEY=<BASE64_32_BYTES>
PAYFIELD_ADMIN_EMAIL=admin@payfield.test
PAYFIELD_ADMIN_PASSWORD=<STRONG_PASSWORD>
PAYFIELD_SECURE_COOKIE=false
GRAFANA_ADMIN_PASSWORD=<STRONG_GRAFANA_PASSWORD>
TRACING_SAMPLING_PROBABILITY=0.5
```

> **Note:** Set `PAYFIELD_SECURE_COOKIE=true` once HTTPS (TLS) is configured via a domain + Caddy/Nginx or ALB.

Make sure `payfield-api` and `payfield-web` packages on GHCR are **Public** (or run `docker login ghcr.io` on EC2 with a `read:packages` token), then start:

```bash
docker compose -f compose.aws.yaml pull api web
docker compose -f compose.aws.yaml up -d
docker compose -f compose.aws.yaml ps
```

Open `http://<EC2_PUBLIC_IP>/` (and `http://<EC2_PUBLIC_IP>/swagger-ui.html`).

---

## 6. View Grafana, Tempo & Prometheus Safely (SSH Tunnel)

All observability tools bind strictly to `127.0.0.1` on EC2. Forward them securely from your laptop:

```cmd
ssh -i payfield-key.pem -L 3000:127.0.0.1:3000 -L 9090:127.0.0.1:9090 ubuntu@<EC2_PUBLIC_IP>
```

Then open:
- **Grafana (metrics + Tempo traces):** `http://localhost:3000` (user: `admin`, password: `GRAFANA_ADMIN_PASSWORD`)
- **Prometheus:** `http://localhost:9090`

---

## 7. Enable Automated CD (`GitHub -> GHCR -> AWS EC2`)

In your GitHub repo (**Settings → Secrets and variables → Actions**):

- **Secrets:**
  - `AWS_EC2_HOST` — EC2 public IP or DNS name
  - `AWS_EC2_USER` — `ubuntu`
  - `AWS_EC2_SSH_KEY` — full contents of your private `.pem` key
- **Variable:**
  - `AWS_DEPLOY_ENABLED` — `true`

Every merge to `develop` (after `Release images to GHCR` succeeds) automatically deploys the exact `sha-<7-char>` image and runs HTTP smoke checks. To roll back, run **Actions → Deploy to AWS EC2 → Run workflow** with a previous `sha-<7-char>` tag.

> **Security tip:** For GitHub-hosted runners connecting over SSH, ensure `payfield-ec2-sg` allows TCP `22` (or move to AWS SSM Session Manager in a hardened setup).

---

## 8. Stretching Credits (Stop When Idle)

- **EC2 `t3.medium`:** stop it in the AWS Console when not demoing (~$30/mo 24/7 vs ~$5/mo part-time; containers auto-restart on boot via `restart: unless-stopped`).
- **RDS `db.t4g.micro`:** you can also stop RDS for up to 7 days at a time when idle (AWS auto-restarts it after 7 days).
