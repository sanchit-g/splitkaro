# Deploying to AWS

One EC2 `t4g.small` (2 vCPU ARM, 2 GB) in Mumbai (`ap-south-1`) running `docker-compose.prod.yml`:
nginx, the backend, MySQL and certbot. Checked against the real AWS project on 2026-12-23.

| Cost, Mumbai, December 2026 | $ a month |
|---|---|
| `t4g.small`, $0.0112 an hour | 8.18 |
| Public IPv4 address, $0.005 an hour | 3.65 |
| 20 GB gp3 disk | 1.82 |
| Snapshots and stored images, estimated | about 1 |
| **Total** | **about 14.50** |

Under steady heavy CPU use a `t4g` server also bills $0.04 per extra vCPU-hour. SplitKaro should not
come near that; the budget alert below is what would tell you.

The address is `splitkaro.duckdns.org`, a free DuckDNS name. Placeholders: `<account>` is the
12-digit AWS account id inside your project, `<instance>` the server's id (`i-…`).

## The free plan closes the account

The project is on the free plan: $100 of credits, ending on **22 June 2027** or when the credits
run out, whichever is first. Then AWS **closes the account and the site goes down**. It is kept for
90 days, then deleted with everything in it. To stay online, upgrade to the paid plan in
[AWS Settings](https://settings.aws.com) before that date. Unused credits carry over; after them,
the card is charged. On the paid plan you can also set a spend limit, but reaching it pauses the
project, which takes the site down too.

Images are built on your Mac and pulled by the server. The server never builds: 2 GB is not
enough to run Maven beside the app. Both machines are ARM; on an Intel machine add
`--platform linux/arm64` to the builds.

## Once: AWS

Work in `ap-south-1` only: the project blocks every other Region.

1. **Budget alert first.** Billing and Cost Management → Budgets → customised monthly cost budget,
   $20, email at 80%. In its advanced options **exclude credits**: they are included by default, so
   while credits pay the bill the budget would see $0 and never warn you.
2. **Registry.** ECR → create two private repositories, `splitter-backend` and
   `splitter-frontend`. Give each a lifecycle rule keeping the last 5 images, because storage is billed.
3. **Role.** IAM → role for EC2 with two policies: `AmazonEC2ContainerRegistryReadOnly`, to pull
   images, and `AmazonSSMManagedInstanceCore`, to let you connect with Session Manager. No AWS key
   is ever stored on the server.
4. **Server.** EC2 → launch: Ubuntu 24.04 **arm64**, `t4g.small`, 20 GB gp3, the role above, and
   **no key pair**. Tick **encrypted** for the disk; the project does not do it by default. Under
   advanced details set metadata version to **V2 only**, so a hole in the app cannot be used to
   read the role's credentials with a simple request.
5. **Security group.** Inbound: 80 and 443 from anywhere, and nothing else. Not even 22: you
   connect through Session Manager, where the server calls out to AWS.
   MySQL and the backend are not published, and this is the second lock on that door.
6. **Address.** Allocate an Elastic IP and associate it, or the address changes on a stop and start.

## Once: domain and Google

1. DNS: on [duckdns.org](https://www.duckdns.org), set the **current ip** of `splitkaro` to the
   Elastic IP and leave **ipv6** empty. Wait until `dig +short splitkaro.duckdns.org` shows it;
   Let's Encrypt needs it to resolve. The token on that page is a password: never put it in this
   repository. The Elastic IP does not change, so no DuckDNS updater is needed.
2. Google Cloud console → Credentials → your OAuth client → add the redirect URI
   `https://splitkaro.duckdns.org/login/oauth2/code/google`. Keep the localhost one for development.
3. While the consent screen is in "Testing", only listed test users can sign in. Move it to
   "In production" for everyone else.

## Once: the server

On your Mac, once: install the AWS CLI's
[Session Manager plugin](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html).
Then connect, now and whenever this guide says "on the server":

```bash
aws ssm start-session --region ap-south-1 --target <instance>
```

A new server takes a few minutes to appear; until then this says `TargetNotConnected`. You arrive
as `ssm-user`, so switch to `ubuntu`, which owns the app's files:

```bash
sudo -iu ubuntu
```

Then:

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

Type `exit` and run `sudo -iu ubuntu` again for the group change. Create `~/splitter/.env`, then `chmod 600` it:

```properties
COMPOSE_FILE=docker-compose.prod.yml
COMPOSE_PROFILES=tls
DOMAIN=splitkaro.duckdns.org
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

# Copy the compose file over, through the same channel. There is no SSH to copy with.
FILE=$(base64 -i docker-compose.prod.yml | tr -d '\n')
aws ssm send-command --region ap-south-1 --instance-ids <instance> --document-name AWS-RunShellScript \
  --parameters "{\"commands\":[\"echo $FILE | base64 -d | sudo -u ubuntu tee /home/ubuntu/splitter/docker-compose.prod.yml > /dev/null\"]}" \
  --query Command.CommandId --output text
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
  -d splitkaro.duckdns.org --agree-tos --register-unsafely-without-email --dry-run
```

If that succeeds, run it again without `--dry-run`, then switch nginx over:

```bash
docker compose exec frontend sh -c 'tls-sync && nginx -s reload'
```

From here the `certbot` service renews it and nginx picks up the new one within the hour.

## Check it

```bash
curl -sI https://splitkaro.duckdns.org/                    # 200, no certificate warning
curl -s  https://splitkaro.duckdns.org/api/public/ping     # {"status":"ok"}
curl -s -o /dev/null -w '%{http_code}\n' https://splitkaro.duckdns.org/api/me      # 401
nc -zv -w3 splitkaro.duckdns.org 22                        # must fail
nc -zv -w3 splitkaro.duckdns.org 3306                      # must fail
nc -zv -w3 splitkaro.duckdns.org 8080                      # must fail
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
| `TargetNotConnected` | The server is still starting, or its role lacks `AmazonSSMManagedInstanceCore` |
| Every request is 502 | The backend is starting or crashing; read its log |
| The connection closes with no response | The address used is not `DOMAIN` (an IP, or `www.`) |
| Backend restarts in a loop | Out of memory, or `DB_PASSWORD` no longer matches the one MySQL was created with |

## Moving to your own domain

1. Add an `A` record from the new domain to the Elastic IP.
2. Add the new redirect URI in Google Cloud console. Keep the old one until the move is done.
3. Change `DOMAIN` in the server's `.env` and run `docker compose up -d`.
4. Request a certificate for the new domain, as in "Once: the certificate".

The data stays. Everyone signs in again, because cookies belong to the old address.

## Taking it down

Terminate the instance, then delete what is billed separately: the Elastic IP, snapshots, any
leftover volume, and the ECR repositories.
