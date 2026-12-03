# Zero Trust Pizza Store

This repository contains a distributed Pizza Store application using Kubernetes, [Dapr](https://dapr.io) and [Spring Boot](https://spring.io/projects/spring-boot) that showcases how Dapr can be used to implement and enforce zero trust development capabilities.

To read about the application architecture and for complete instructions on how to deploy it on Kubernetes, see [Conductor Pizza Store](https://github.com/diagrid-labs/conductor-pizza-store). This repository will just discuss the zero trust layer that is implemented on top of the application.

This repository accompanies the [Diagrid Dapr Zero Trust blog](https://thenewstack.io/zero-trust-security-for-distributed-applications-with-dapr-open-source/) and was presented at [AppDeveloperCon Europe 2024](https://youtu.be/3BCIGU3EiGE?feature=shared).

## Prerequisites

- [Docker Desktop](https://www.docker.com/products/docker-desktop/), [kind](https://kind.sigs.k8s.io/), and [helm](https://helm.sh/docs/intro/install/) — to run a local Kubernetes cluster (same setup as [Conductor Pizza Store](https://github.com/diagrid-labs/conductor-pizza-store)).
- Java 21 and [Maven](https://maven.apache.org/) (or the `./mvnw` wrapper in each service folder) — if you want to build the services from source. Check with `java -version`.
- The [Dapr CLI](https://docs.dapr.io/getting-started/install-dapr-cli/) 1.19 and Docker, if you want to run a service on your machine (see [Run a service locally](#run-a-service-locally)):

    ```bash
    dapr uninstall --all
    dapr init --runtime-version 1.19.2
    dapr --version
    ```

    The Kubernetes manifests use the Dapr sidecar that your cluster's Dapr installation provides, so install Dapr 1.19.2 on the cluster as well.
- A REST client such as the [VS Code REST Client](https://marketplace.visualstudio.com/items?itemName=humao.rest-client) for testing the zero trust scenarios in [test.rest](./test.rest).

## Set-up Instructions

1. Follow the instructions to deploy the Pizza Store System on Kubernetes as described [here](https://github.com/diagrid-labs/conductor-pizza-store?tab=readme-ov-file#installation).

1. Instead of the Kubernetes manifests located in Conductor Pizza Store `k8s` [folder](https://github.com/diagrid-labs/conductor-pizza-store/tree/main/k8s), apply the manifests located in `k8s` folder.

    ```bash
    kubectl apply -f k8s/
    ```

1. To avoid dealing with Ingresses you can access the Pizza Store application by using kubectl port-forward, run to access the application on port 8080:

    ```bash
    kubectl port-forward svc/pizza-store 8080:80
    ```

1. Similarly, port-forward the Dapr HTTP ports of the pizza, delivery and kitchen pods to access them locally as follows:

    ```bash
    kubectl port-forward pizza-store-deployment-<POD_ID> 3500:3500
    kubectl port-forward pizza-delivery-deployment-<POD_ID> 3501:3500
    kubectl port-forward pizza-kitchen-deployment-<POD_ID> 3502:3500
    ```

1. Stream the application and Dapr sidecar logs of Pizza Store and Kitchen Service:

    ```bash
    kubectl logs -l app=pizza-store-service -f
    kubectl logs -l app=pizza-store-service -f -c daprd

    kubectl logs -l app=pizza-kitchen-service -f
    kubectl logs -l app=pizza-kitchen-service -f -c daprd
    ```

1. Use your browser to navigate to http://localhost:8080 and you should see the Pizza Store UI. Test a few orders in the system., watching their logs accordingly.

1. Use the [VS Code REST Client](https://marketplace.visualstudio.com/items?itemName=humao.rest-client) or another HTTP Client to test the zero trust scenarios desribed [here](./test.rest).

## Run a service locally

Each service starts with Testcontainers, which runs the Dapr sidecar (`daprio/daprd:1.19.2`) with an in-memory state store and pub/sub component. Docker needs to be running. Start one service at a time, because they all listen on port 8080:

```bash
cd pizza-store   # or pizza-kitchen, pizza-delivery
./mvnw spring-boot:test-run
```

The Pizza Store UI is then available at http://localhost:8080. The Kubernetes access control policies do not apply in this mode.

To run the tests of a service use `./mvnw verify` in its folder.

## Inspect the apps with the Dapr Dev Dashboard

The [Dapr Dev Dashboard](https://github.com/diagridio/dev-dashboard) is a local dev tool that shows the Dapr apps running on your machine. Use it while a service runs locally (see the previous section) to look at its sidecar, components and subscriptions.

Install it on macOS or Linux:

```sh
curl -sSL https://raw.githubusercontent.com/diagridio/dev-dashboard/main/scripts/install.sh | sh
```

Or on Windows (PowerShell):

```powershell
iwr -useb https://raw.githubusercontent.com/diagridio/dev-dashboard/main/scripts/install.ps1 | iex
```

Start it while the app is running:

```sh
diagrid-dev-dashboard
```

It opens your browser at `http://localhost:9090`. If another process already uses port 9090, start it on another port with `diagrid-dev-dashboard --port <port>`.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/diagridio/dev-dashboard/main/docs/images/applications-dark.png">
  <img alt="Dapr Dev Dashboard: applications" src="https://raw.githubusercontent.com/diagridio/dev-dashboard/main/docs/images/applications-light.png">
</picture>

Read more about additional Dapr Security features to add to your distributed apps [here](https://docs.dapr.io/concepts/security-concept/).

## Project structure

- `pizza-store/` — Spring Boot front-end / back-end service for placing orders.
- `pizza-kitchen/` — Spring Boot service that prepares orders.
- `pizza-delivery/` — Spring Boot service that delivers orders.
- `k8s/` — Kubernetes manifests with the zero-trust Dapr configuration applied.
- `scripts/` — Helper scripts for the demo.
- `test.rest` — REST requests that exercise the zero-trust scenarios.
- `run.sh` — Convenience script to drive the demo.
- `.tours/` — VS Code Tour walkthroughs.
- `local.md` — Notes for running locally.

---

Join the [Dapr Discord](https://diagrid.ws/dapr-discord) for Q&A and chat with other community members!
