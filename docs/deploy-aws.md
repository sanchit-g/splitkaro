# Deploying to AWS

One EC2 `t4g.small` (2 vCPU ARM, 2 GB) in Mumbai (`ap-south-1`) running `docker-compose.prod.yml`:
nginx, the backend, MySQL and certbot. Roughly $14 a month; check the
[AWS calculator](https://calculator.aws) for current prices.

Placeholders: `splitter.example.com` is your domain, `<account>` your 12-digit AWS account id,
`<server>` the server's IP address.

Images are built on your Mac and pulled by the server. The server never builds: 2 GB is not
enough to run Maven beside the app. Both machines are ARM; on an Intel machine add
`--platform linux/arm64` to the builds.

## Once: AWS

1. **Budget alert first.** Billing → Budgets → monthly cost budget, $20, email at 80%.
2. **Registry.** ECR → create two private repositories, `splitter-backend` and
   `splitter-frontend`. Give each a lifecycle rule keeping the last 5 images, because storage is billed.
3. **Role.** IAM → role for EC2 with the `AmazonEC2ContainerRegistryReadOnly` policy. The server
   pulls images with this, so no AWS key is ever stored on it.
4. **Server.** EC2 → launch: Ubuntu 24.04 **arm64**, `t4g.small`, 20 GB gp3 **encrypted**, the
   role above, and a new key pair.
5. **Security group.** Inbound: 80 and 443 from anywhere, 22 from **your IP only**. Nothing else:
   MySQL and the backend are not published, and this is the second lock on that door.
6. **Address.** Allocate an Elastic IP and associate it, or the address changes on a stop and start.

## Once: domain and Google

1. DNS: an `A` record from `splitter.example.com` to the Elastic IP. Wait until
   `dig +short splitter.example.com` shows it; Let's Encrypt needs it to resolve.
2. Google Cloud console → Credentials → your OAuth client → add the redirect URI
   `https://splitter.example.com/login/oauth2/code/google`. Keep the localhost one for development.
3. While the consent screen is in "Testing", only listed test users can sign in. Move it to
   "In production" for everyone else.

## Once: the server

```bash
ssh ubuntu@<server>
```

Then, on the server:

```bash
curl -fsSL https://get.docker.com | sudo sh        # Docker and the compose plugin
sudo usermod -aG docker ubuntu
sudo snap install aws-cli --classic

# Swap: a memory spike slows the server down instead of killing MySQL.
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab

mkdir -p ~/splitter
```

Log out and back in for the group change. Create `~/splitter/.env`, then `chmod 600` it:

```properties
COMPOSE_FILE=docker-compose.prod.yml
COMPOSE_PROFILES=tls
DOMAIN=splitter.example.com
TAG=<set by each release>
BACKEND_IMAGE=<account>.dkr.ecr.ap-south-1.amazonaws.com/splitter-backend
FRONTEND_IMAGE=<account>.dkr.ecr.ap-south-1.amazonaws.com/splitter-frontend
DB_PASSWORD=<openssl rand -hex 24>
MYSQL_ROOT_PASSWORD=<openssl rand -hex 24>
GOOGLE_CLIENT_ID=<from Google Cloud console>
GOOGLE_CLIENT_SECRET=<from Google Cloud console>
```

The database passwords are fixed when MySQL first starts; changing them here later does not
change them in MySQL.

## Every release

On your Mac, from the repository root, with everything committed and `./mvnw verify` green:

```bash
export REGISTRY=<account>.dkr.ecr.ap-south-1.amazonaws.com
export BACKEND_IMAGE=$REGISTRY/splitter-backend FRONTEND_IMAGE=$REGISTRY/splitter-frontend
export TAG=$(git rev-parse --short HEAD) DOMAIN=unused

aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin $REGISTRY
docker compose -f docker-compose.prod.yml build
docker compose -f docker-compose.prod.yml push backend frontend
scp docker-compose.prod.yml ubuntu@<server>:splitter/
```

On the server, in `~/splitter`, set `TAG` in `.env` to the new value, then:

```bash
aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin <account>.dkr.ecr.ap-south-1.amazonaws.com
docker compose pull
docker compose up -d --wait
docker image prune -af          # old images fill a 20 GB disk quickly
```

Expect the API to answer 502 for the seconds it takes the new backend to start, and everyone to
be signed out: sessions live in the backend's memory.

**Rolling back** is the same with the previous `TAG`, but the database does not go back with it.
Flyway only moves forward, so a migration must leave the previous release able to run.

## Once: the certificate

After the first release. nginx starts with a self-signed placeholder, because it must be running
to answer Let's Encrypt's challenge. Rehearse first; real attempts are rate limited.

```bash
docker compose run --rm --entrypoint certbot certbot certonly --webroot -w /var/www/certbot \
  -d splitter.example.com --agree-tos --register-unsafely-without-email --dry-run
```

If that succeeds, run it again without `--dry-run`, then switch nginx over:

```bash
docker compose exec frontend sh -c 'tls-sync && nginx -s reload'
```

From here the `certbot` service renews it and nginx picks up the new one within the hour.

## Check it

```bash
curl -sI https://splitter.example.com/                    # 200, no certificate warning
curl -s  https://splitter.example.com/api/public/ping     # {"status":"ok"}
curl -s -o /dev/null -w '%{http_code}\n' https://splitter.example.com/api/me      # 401
nc -zv -w3 splitter.example.com 3306                      # must fail
nc -zv -w3 splitter.example.com 8080                      # must fail
```

Then sign in with Google in a browser and add an expense.

## Backups

EC2 → Lifecycle Manager → EBS snapshot policy: daily, keep 7, targeting the server's volume. A
snapshot is what a power cut would leave behind, which InnoDB recovers from on start.

Before a release with a migration, also take a dump, which can be restored on its own:

```bash
docker compose exec -T mysql sh -c 'exec mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction splitter' | gzip > ~/splitter-$(date +%F).sql.gz
```

Try a restore once before you need it: create a volume from a snapshot, attach it to a spare
server, and start the stack there.

## When something is wrong

```bash
docker compose ps                          # which service is unhealthy
docker compose logs --tail 100 backend
docker stats --no-stream                   # memory against each limit
```

| Symptom | Usual cause |
|---|---|
| Google says `redirect_uri_mismatch` | The URI in Google Cloud console differs from `https://<DOMAIN>/login/oauth2/code/google` |
| Every request is 502 | The backend is starting or crashing; read its log |
| The connection closes with no response | The address used is not `DOMAIN` (an IP, or `www.`) |
| Backend restarts in a loop | Out of memory, or `DB_PASSWORD` no longer matches the one MySQL was created with |

## Taking it down

Terminate the instance, then delete what is billed separately: the Elastic IP, snapshots, any
leftover volume, and the ECR repositories.
