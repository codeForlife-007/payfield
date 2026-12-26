# Payfield on local Kubernetes

This setup runs the web app, API, PostgreSQL, Redis, Kafka, Prometheus and Grafana in the payfield namespace. It is intended for local development. AWS deployment requires a separate environment and hosting decisions.

## Prerequisites

Enable Kubernetes in Docker Desktop and wait for it to start. Confirm the intended local context with `kubectl config current-context`. The cluster must be able to use images built in Docker Desktop.

## Build and deploy

Run from the repository root in PowerShell.

```powershell
docker build -t payfield-api:local ./backend
docker build -t payfield-web:local ./frontend
kubectl apply -f k8s/namespace.yaml
kubectl -n payfield create secret generic payfield-runtime --from-env-file=.env
kubectl apply -k k8s
kubectl -n payfield get pods,svc,pvc
```

The existing local .env supplies DB_PASSWORD and optional PAYFIELD_ADMIN_EMAIL and PAYFIELD_ADMIN_PASSWORD. Keep it out of Git. If the runtime secret already exists, update it using the Kubernetes tooling for your environment. The database volume retains its original password after initialization.

## Open the application

Run each port-forward in a separate terminal.

```powershell
kubectl -n payfield port-forward svc/web 18088:80
kubectl -n payfield port-forward svc/prometheus 19090:9090
kubectl -n payfield port-forward svc/grafana 13000:3000
```

Open http://localhost:18088, http://localhost:19090 and http://localhost:13000 respectively. These ports avoid the default Compose ports.

## Inspect and update

```powershell
kubectl -n payfield get pods
kubectl -n payfield describe pod <pod-name>
kubectl -n payfield logs deployment/api
```

To restart a deployment using its configured image, run `kubectl -n payfield rollout restart deployment/api` or `deployment/web`. Apply manifest changes with `kubectl apply -k k8s`.

The files in k8s/config are copies of the observability configuration. Update them when changing the corresponding files under observability, then reapply Kustomize. PostgreSQL and Kafka use persistent volume claims. Grafana and Prometheus data are ephemeral in this local setup.

## Rolling update test

The API Deployment uses RollingUpdate with maxSurge 1 and maxUnavailable 0. Kubernetes starts a replacement and waits for readiness before removing the old Pod. This requires spare cluster capacity and a working readiness probe.

From the repository root, apply the manifest and watch the rollout.

~~~powershell
kubectl apply -k k8s
kubectl -n payfield rollout status deployment/api
kubectl -n payfield get pods -l app=api -w
~~~

In another terminal, trigger a restart of the configured image to observe replacement. Stop watching with Ctrl+C when complete.

~~~powershell
kubectl -n payfield rollout restart deployment/api
kubectl -n payfield rollout status deployment/api
~~~

A restart tests Pod replacement. To test a new release, use a separately built, versioned image and update the Deployment image reference in the manifest.