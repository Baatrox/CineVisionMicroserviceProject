# Project log: decisions and how things work

This file records what we did, why, and how we checked it. It is the base for the final report.
We update it after each step. No passwords or private keys belong here, because the repository is public.

## 1. The project in short

We take an existing microservices web app (CineVision) and build a DevOps workflow around it.
A change pushed to GitHub should be tested, packaged and deployed to Kubernetes automatically.

```
GitHub <- Jenkins checks for changes (in Docker, on the laptop)
             | test -> build images -> push
             v
          Docker Hub
             | the cluster downloads the images
             v
Jenkins --kubectl--> VM (our simulated cloud): k3s runs the app
```

## 2. Status

| Step | Status |
| --- | --- |
| Java build and runnable JARs | Done |
| Repo cleanup | Done |
| `eureka-server` Docker image | Done |
| VM | Done |
| k3s on the VM | Done |
| Jenkins installed | Done |
| Jenkins accounts and credentials | Done |
| `eureka-server` goes from push to k3s automatically | Done on 29 Dec (main milestone) |
| PostgreSQL, `movieService` and `api-gateway` with Docker Compose | Done |
| The same three on k3s, with Kubernetes Secrets | Done, live since 29 Dec |
| Frontend, with its first real tests | Done, live since 29 Dec at http://192.168.122.50 |
| Tests for `movieService` and `userService` | Done |
| `userService` with MongoDB | Tested in a separate namespace, goes live with the next merge |
| Monitoring with Prometheus and Grafana | Done, at http://192.168.122.50/grafana |
| Guide for teammates | Done, `docs/guide.pdf` |
| Demo rehearsal, with a rollback done by Jenkins | Next |
| Report and demo | To do |

## 3. Decisions

### Scope and planning

| Decision | Why |
| --- | --- |
| Finish this week, in about 8 hours | Other projects and exams at the same time |
| Keep the frontend, `api-gateway`, `eureka-server`, `movieService` and PostgreSQL | Enough to browse movies and to show the whole pipeline |
| Drop `emailService`, Kafka, Zookeeper, Redis, Zipkin, Keycloak and mongo-express | More to run, but no new DevOps skills to show |
| Drop `userService` and MongoDB at first, bring them back at the end (29 Dec) | The pipeline came first. With it in place, adding a service was quick |
| Add monitoring at the end | Seeing how a system behaves is a standard part of DevOps |

What we lose: ticket purchase will not work. The code of the dropped services stays in the repository.

### Tools

| Decision | Why |
| --- | --- |
| Jenkins on the laptop, no GitHub Actions | Required by the teacher |
| Jenkins polls GitHub | GitHub cannot reach a laptop to send webhooks |
| Docker Hub for images, tagged with the Git commit ID | We always know which code is running, and can go back to an older version |
| k3s on a single VM | Real Kubernetes, but light enough for a laptop |
| Jenkins outside the VM | Like a real setup: the pipeline tool and the servers are separate |

### What changed from the original project

| Original | Now |
| --- | --- |
| JARs could not be started with `java -jar` | They can |
| No Dockerfiles | One for each service we run, and none runs as root |
| Compose only started databases and tools | Compose runs our app |
| No pipeline, no Kubernetes | Test, build, push, deploy, verify, and rollback on failure |
| Docker settings had passwords in the code | They come from environment variables and Kubernetes Secrets |
| 119 compiled files in Git | Removed and ignored |
| Empty database | Script with 6 sample movies |
| Website only worked with an API on `localhost:8080` | Works at any address |
| The only frontend test was a broken template, and the Java tests never ran | Two frontend tests and three for `movieService` |

What we dropped, and what that costs:

| Dropped | Consequence |
| --- | --- |
| mongo-express | No web page to look inside MongoDB |
| `emailService`, Kafka, Zookeeper | Ticket purchase does not work |
| Redis | No cache, every request reads the database |
| Zipkin, Keycloak | No request tracing. Keycloak was already switched off in the code |

We changed very little of the app's own code. Almost everything else is new DevOps work.

## 4. What we did

### 4.1 Java build

- **Problem:** JDK 17 was not installed. `eureka-server` and `emailService` ask for Java 1.7 as their language level. JDK 17 still accepts that with a warning, but JDK 20 and later do not.
- **Decision:** build in a Docker container with Maven and JDK 17. Nothing to install, and Jenkins will build the same way.
- **Result:** all 5 modules compile without code changes.
- **Problem:** the JARs contained only our own classes, so `java -jar` could not start them.
- **Fix:** we added the Spring Boot plugin's `repackage` step. It puts all libraries inside the JAR.
- **Check:** the JARs grew from 5-91 KB to 62-96 MB, and `eureka-server` started from its JAR.

### 4.2 Repo cleanup

- We stopped tracking 119 compiled files under `target/`. Build output can be recreated from the source, and committed copies go out of date.
- We added `.gitattributes`, so text files use LF line endings on every machine. Windows line endings (CRLF) break shell scripts in Linux containers.

### 4.3 Docker image for `eureka-server`

`eureka-server` is the address book of the app: services register there, and the gateway uses it to find them.

| Choice in the Dockerfile | Why |
| --- | --- |
| Two stages (multi-stage build) | Maven and the source code stay in the first stage. The final image has only Java and the JAR |
| Cache mount for Maven | Libraries are not downloaded again for every build |
| Runs as user `10001`, not root | An attacker who breaks into the app does not get root in the container |
| Java may use 75% of the memory limit | The default is 25%, which wastes most of the container's memory |
| `.dockerignore` | Keeps `.git`, `target/` and `node_modules` out of the build |

Checks, with a 512 MB memory limit:

| Check | Result |
| --- | --- |
| Startup | About 7 seconds, 225 MB of memory used |
| Request without login | `401`, as expected |
| Request with login | `200` |
| First build / rebuild after a code change | 58 s with downloads / 10 s |

### 4.4 The VM (our simulated cloud)

| Setting | Value |
| --- | --- |
| Name | `cinevision-k3s` |
| System | Ubuntu Server 24.04 LTS |
| Size | 4 vCPUs, 6 GB RAM, disk of up to 50 GB |
| Fixed IP | `192.168.122.50` |
| User | `devops`, SSH key only |

- **Cloud image instead of the installer ISO:** Ubuntu is already installed in it, and a **cloud-init** file sets the user, SSH key and hostname on first boot. Cloud providers create servers the same way.
- **Infrastructure as code:** `infra/create-vm.sh` and `infra/user-data.template` describe the whole VM, so we can create it again with one command.
- **Fixed IP:** Jenkins and `kubectl` need an address that never changes. We reserved it in libvirt's network for the VM's MAC address.
- **`sudo` without a password** works inside the VM only. It has no effect on the laptop.
- **Checks:** SSH works, the VM has the right size and IP, and it can reach the k3s site and Docker Hub.

### 4.5 k3s (our Kubernetes cluster)

- `infra/install-k3s.sh` installs a pinned version, `v1.37.4+k3s1`, so a new install gives the same result.
- k3s also brings **Traefik**, which receives web traffic and sends it to the right service.
- **Access file (kubeconfig):** `kubectl` uses it to find the cluster and log in. The script copies it to `~/.kube/cinevision.yaml` and replaces `127.0.0.1` with the VM's IP. It gives full control of the cluster, so it is never committed.
- **Checks:** the node is ready, all system pods run, and we opened a test nginx app from the laptop, then removed it.
- **Problem:** a normal Docker container on the laptop cannot connect to the VM (connection refused at once). The likely cause is libvirt's NAT network, which blocks new connections coming from other networks, such as Docker's.
- **Decision:** the Jenkins container will use the laptop's own network (`--network host`). We tested that this reaches the cluster, and it needs no firewall change. Jenkins must then listen on `127.0.0.1` only, so other machines on the Wi-Fi cannot open it.

### 4.6 VM accounts

- `devops` and `root` have no password. `devops` logs in with the SSH key, and `sudo -i` gives a root shell.
- **Why:** a password that does not exist cannot be guessed or leaked.

### 4.7 Jenkins

- `jenkins/Dockerfile` takes the official Jenkins LTS image (2.580.3) and adds the Docker command line, `kubectl` and our plugins (`jenkins/plugins.txt`). Jenkins does not need Maven or JDK 17, because the app is built inside its own Dockerfile.
- `jenkins/docker-compose.yml` holds all start options, so one command starts Jenkins the same way every time. Its data is kept in a Docker volume and survives restarts.

| Choice | Why |
| --- | --- |
| Uses the laptop's network | A normal container cannot reach the VM (see 4.5) |
| Listens on `127.0.0.1:8080` only | Other machines on the network cannot open it |
| Agent port closed | We have no separate build machines |
| Docker socket mounted | Jenkins builds images with the laptop's Docker |
| SELinux separation off for this container only | SELinux blocked the Docker socket. We tested that this was the cause. SELinux stays on for the rest of the laptop |

- **Risk we accept:** access to the Docker socket is like having root on the laptop. So Jenkins stays private, and it must never build pull requests from forks, because that would run strangers' code.
- **Checks:** from inside Jenkins we built the `eureka-server` image and listed the cluster's node. The page opens on `localhost`, and not through the laptop's network address.

### 4.8 Pipeline and Kubernetes files

The `Jenkinsfile` in the repository describes the pipeline:

| Stage | Runs on | What it does |
| --- | --- | --- |
| Test | Every branch | Runs the first stage of the Dockerfile: compile and tests |
| Build image | Every branch | Builds the final image, tagged with the Git commit ID |
| Push image | `main` only | Uploads the image to Docker Hub |
| Deploy | `main` only | Gives the new version to Kubernetes with `kubectl apply` |
| Verify | `main` only | Waits until the new version is ready, then sends it a real request (smoke test). If either fails, it rolls back |

| Decision | Why |
| --- | --- |
| Only `main` is pushed and deployed | Branches are checked, but unfinished work never reaches the cluster |
| The rollback belongs to the Verify stage only | If an earlier stage fails, nothing new is running. A rollback would replace a good version with an older one |
| The smoke test expects `401` | Eureka asks for a login on every page, so `401` proves that it is up and protected |
| Three health checks (probes) | Startup gives Java time to start, readiness controls traffic, liveness restarts a stuck container |
| Memory limit of 512 MB | One service cannot use up the whole VM |

**Checks on the cluster, by hand:** the good version started and passed the smoke test. We then deployed an image that does not exist: the old version kept answering, and the rollback restored it.

**Limits to know:**

- A rollback changes the cluster, not Git. `main` still has the broken code, so it must be fixed or reverted.
- The very first deployment has no previous version to go back to.

### 4.9 First automatic deployment

Pull request #1 was the first test of the whole route. After the merge, Jenkins pushed the image to Docker Hub, deployed it to k3s and passed the smoke test, without any manual step.

What we learned on the way:

- **Credential IDs:** Jenkins gives a credential a random ID if the ID field is empty, and it cannot be changed later. The pipeline looks for `dockerhub` and `kubeconfig`, so we created those two again.
- **GitHub token:** Jenkins needs the permission "Commit statuses: Read and write" to show pass or fail on a pull request.
- **Pull requests from forks are switched off** in the Jenkins job, so strangers' code never runs on the laptop.

### 4.10 Backend with Docker Compose

`docker-compose.yml` now starts our app instead of the old tools: PostgreSQL, `eureka-server`, `movieService` and `api-gateway`. It is for testing on one machine. Kubernetes stays the real target.

| Decision | Why |
| --- | --- |
| Passwords come from environment variables | New values never enter Git. Locally they are in `.env`, which Git ignores. `.env.example` shows what to fill in |
| No cache | We dropped Redis. An in-memory cache could remember an empty movie list from before the sample data was loaded |
| Services register with their IP address | Other containers cannot always find each other by container name |
| PostgreSQL pinned to version 17 | An untagged image could change its version by itself |
| Blender open movies as sample data | Real movies with free licences |

- **Sample data:** `db/seed.sql`. A movie only appears if it has a category, a director and an image. The script does nothing if there are movies already.
- **Kafka is missing on purpose:** `movieService` logs warnings while it starts, and then works.
- **Checks:** through the gateway we got 4 movies in cinemas, 2 coming soon and 3 categories. `movieService` reports itself and its database as healthy. Its internal status pages are not reachable through the gateway.

### 4.11 Backend on k3s

| Part | Kubernetes object | Why |
| --- | --- | --- |
| PostgreSQL | StatefulSet with a 2 GB disk | Made for apps that keep data: the pod gets the same disk back |
| `eureka-server`, `movieService`, `api-gateway` | Deployment | They keep no data, so Kubernetes can replace them freely |
| Passwords | Two Secrets: `eureka-login` and `database-login` | Each service gets only the passwords it needs |

- **Secrets:** `infra/create-secrets.sh` creates random passwords directly in the cluster. They are in no file and not in Git. Jenkins stops before deploying if they are missing.
- **One list of images:** Jenkins builds and pushes with `docker compose`, using the same `docker-compose.yml` as we do by hand.
- **Smoke test:** Jenkins asks the gateway for the movies. This uses the gateway, Eureka, `movieService` and PostgreSQL in one request.
- **Rollback:** if the check fails, all three services go back together, because they were released together.

**Problems we found and fixed while testing:**

| Problem | Cause | Fix |
| --- | --- | --- |
| The gateway needed 148 seconds to start and was restarted | It called Eureka before Eureka was listening, and that connection hung for 135 seconds | Init containers wait until the needed services answer |
| `movieService` needed 56 seconds to start | Part of that was a 30-second wait for Kafka, which we dropped | Stop looking after 3 seconds |
| After a rollback the movies stayed away for 73 seconds | The restarted Eureka had an empty list, and the services report only every 30 seconds | Report and refresh every 5 seconds: 42 seconds |

**Checks in a test namespace:** a fresh start took 42 seconds. The movies survived a restart of the database. A broken `movieService` version never received traffic, and the rollback removed it. The whole cluster used about 1.9 GB of memory.

### 4.12 Frontend

nginx serves the React pages and forwards every address that starts with `/api/` to the gateway. The browser only knows one address, so the same image works on every machine.

```
Browser -> Traefik (port 80 of the VM) -> frontend (nginx) -> api-gateway -> movieService -> PostgreSQL
```

| Decision | Why |
| --- | --- |
| Relative `/api/...` addresses | The original had `http://localhost:8080` written in 10 files |
| Fixed 36 code warnings | Jenkins sets `CI=true`, and then a warning stops the build. That keeps the code clean |
| Tests run while the image is built | An image can only exist if its tests passed |
| An Ingress opens the site at the VM's address | Traefik comes with k3s, so nothing extra to install |
| Own simple posters in `frontend/public/posters` | No copyright questions, and no pictures from other sites |

**The two tests:** the home page shows the movies in cinemas, and the "coming soon" tab shows the others. To prove that they work, we put the old address back in a copy: both tests failed and the image was not built.

**A bug from the original:** before a movie was loaded, the hidden trailer frame got the address `undefined?autoplay=0`, so the browser loaded the whole site a second time inside it. Now the frame stays empty until the address is known.

**The smoke test in Jenkins now works like a user:** it opens the website and asks for the movies through it.

### 4.13 Tests for `movieService`

| Test | What it checks |
| --- | --- |
| `MovieDaoTest` (2 tests) | Released movies count as "in cinemas", future ones as "coming soon". It uses H2, a small database that lives in memory only during the test |
| `MovieControllerTest` (1 test) | The address the website calls exists and returns the movies as JSON |

- We removed the old placeholder tests of `movieService` and `api-gateway`. They only checked `true`, and never ran.
- To prove that the tests work, we broke the "in cinemas" rule in a copy: the test failed and the image was not built.

### 4.14 `userService` and MongoDB

Registration, login, comments and the admin pages work again.

| Original problem | Fix |
| --- | --- |
| The key that signs logins was written in the code, in a public repository. Anyone could make themselves an admin | The key comes from a Secret. A test proves that a login signed with another key is rejected |
| Registration needs a role `CUSTOMER` that nothing created | `db/mongo-init.js` creates the roles when MongoDB starts for the first time |
| Four admin checks called a wrong address | Corrected |
| A new movie poster was saved without its address, so the movie never appeared | Corrected |

- **No default admin:** a known admin password would be a risk. Register on the site, then run `./infra/make-admin.sh your@email`.
- **Checks in a test namespace:** register, log in, wrong password refused, comment, delete, become admin, add a movie and see it on the site. Users survive a restart of MongoDB.

### 4.15 Monitoring

- **Prometheus** collects numbers every few seconds. **Grafana** shows them as graphs.
- We use the standard package `kube-prometheus-stack`, pinned to one version. k3s installs it itself from `monitoring/prometheus-grafana.yaml`. Alerts are switched off.
- Our dashboard (`monitoring/cinevision-dashboard.json`) shows which services run, website requests and errors, response time, memory, CPU and restarts.
- The website numbers come from Traefik, because every visitor passes through it. So the app did not need any change.
- Monitoring is installed by hand with `infra/install-monitoring.sh`, not by Jenkins, because it changes rarely.

### 4.16 The `latest` images

After a version passes Verify, Jenkins also publishes it as `latest`. Teammates can then run the app without building it. The cluster never uses `latest`, only the commit ID, so we always know what runs there.

## 5. Known problems

| Problem | Plan |
| --- | --- |
| During an update or rollback, some requests fail for a few seconds at a time, for up to about 40 seconds | Accepted. One copy of each service runs, and new addresses take a moment to spread through Eureka |
| When a service cannot reach Eureka, its log shows the Eureka address including the password | Accepted, the logs are only visible inside the cluster. Do not paste such logs in public |
| Other passwords and keys were committed in the past | Use new values. The old ones stay visible in Git history |
| `eureka-server` and `api-gateway` have no tests | Accepted. They contain almost no code of their own, and the smoke test uses both |
| The ticket purchase page is still there but sends no ticket | Accepted, because we dropped Kafka and the email service |
| The API lets any logged-in user delete any comment, not only their own | An original weakness. The site only shows the button for your own comments |
| The Prometheus history is lost when its pod restarts | Accepted for a demo, it keeps 2 days at most |
| `npm ci` installs old libraries (React tools from 2022) | Accepted for this project. In a real one we would update them |

## 6. Useful commands

Run them from the repository root.

```bash
# Build and run the eureka-server image, then open http://localhost:8761
docker build -f eureka-server/Dockerfile -t cinevision-eureka-server .
docker run --rm -p 8761:8761 -e SPRING_PROFILES_ACTIVE=docker \
  -e SPRING_ZIPKIN_ENABLED=false -e EUREKA_USER=eureka \
  -e EUREKA_PASSWORD=choose-one cinevision-eureka-server

# Run the app on one machine (first copy .env.example to .env and edit it)
docker compose up -d --build
docker compose exec -T postgres psql -U postgres -d cine_vision < db/seed.sql
# Website: http://localhost:3000   API: http://localhost:8081
docker compose down

# Create the VM (needs KVM/libvirt on Linux)
./infra/create-vm.sh

# Install k3s in the VM, then use the cluster from the laptop
./infra/install-k3s.sh
export KUBECONFIG=~/.kube/cinevision.yaml
kubectl get nodes
kubectl get pods -A

# Create the passwords in the cluster (once), and load the sample movies
./infra/create-secrets.sh
kubectl -n cinevision exec -i postgres-0 -- \
  psql -U postgres -d cine_vision < db/seed.sql

# Make a registered user an admin
./infra/make-admin.sh someone@example.com

# Install monitoring, then show the Grafana password (user: admin)
./infra/install-monitoring.sh
kubectl -n monitoring get secret grafana-login -o jsonpath='{.data.admin-password}' | base64 -d

# Start and stop Jenkins, then open http://localhost:8080
docker compose -f jenkins/docker-compose.yml up -d --build
docker compose -f jenkins/docker-compose.yml down

# Connect to the VM, start it, shut it down
ssh -i ~/.ssh/cinevision_vm devops@192.168.122.50
virsh -c qemu:///system start cinevision-k3s
virsh -c qemu:///system shutdown cinevision-k3s
```

## 7. Short glossary

| Word | Meaning |
| --- | --- |
| CI/CD | Testing, building and deploying every change automatically |
| Image / container | A packaged app / a running copy of it |
| Kubernetes, k3s | Runs containers, restarts them and updates them / a light version of Kubernetes |
| Pipeline | The list of steps Jenkins runs for each change |
| Rollback | Going back to the previous working version |
| Secret | A Kubernetes object that holds passwords outside the code |
