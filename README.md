# Camunda BPM Hello World

[![Maven Build](https://github.com/dboeckli/workflow-hello-world/actions/workflows/maven-build.yml/badge.svg)](https://github.com/dboeckli/workflow-hello-world/actions/workflows/maven-build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-hello-world&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-hello-world)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-hello-world&metric=coverage)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-hello-world)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-hello-world&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-hello-world)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-hello-world&metric=reliability_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-hello-world)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-hello-world&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-hello-world)

Camunda BPM **7.24** Hello World application (Java 25): a Spring Boot app that embeds the Camunda BPM
engine. Under the context path `/bpm` it serves the Camunda webapp, a REST API and the actuator
endpoints, authenticates users against LDAP (local OpenLDAP or Active Directory), calls the
downstream `apifirst-server-jpa` service from the BPMN process, and is deployed to Kubernetes with
Helm.

## Architecture Overview

```mermaid
graph LR
    Client(["💻 Client / Browser"])

    subgraph App ["workflow-hello-world"]
        BPM["Camunda BPM Webapp + REST API + Actuator\n:8081 · /bpm · NodePort 30081"]
    end

    subgraph Dependencies ["Dependencies"]
        LDAP[("OpenLDAP\nworkflow-hello-world-ldap\n:389 · NodePort 30389")]
        LDAPUI["LDAP Browser (ldap-ui)\n:5000 · NodePort 30500"]
        APIFIRST["apifirst-server-jpa\n:8082 · NodePort 30082"]
    end

    H2[("H2\nIn-Memory")]

    Client <-->|"HTTP"| BPM
    Client <-->|"LDAP browse"| LDAPUI
    BPM -->|"LDAP authentication"| LDAP
    LDAPUI -->|"LDAP"| LDAP
    BPM <-->|"REST (CustomerApi)"| APIFIRST
    BPM <--> H2
```

## BPMN Process

The executable process definition `hello-world-process` ("Hello World Process") is embedded in the
application: [`src/main/resources/process.bpmn`](src/main/resources/process.bpmn). The rendered
diagram is exported with [bpmn.io](https://bpmn.io) to
[`docs/process-diagram.svg`](docs/process-diagram.svg); open the `.bpmn`
in the [Camunda Modeler](https://camunda.com/download/modeler/) to view or edit it. At runtime the
diagram is also shown in the Camunda webapp (Cockpit).

![Hello World Process](docs/process-diagram.svg)

Flow: `Receive Input Message` → `Activity Validate Input` → `Service-For-Script` → `External Task`
(topic `sayHelloTopic`) → `Say hello to admin` (user task) → `Service-For-Delegate` → end, with a
boundary error event attached to the delegate.

## Prerequisites

|   Requirement   |                   Version / Note                    |
|-----------------|-----------------------------------------------------|
| Java            | 25                                                  |
| Maven Wrapper   | included (`./mvnw`)                                 |
| Camunda BPM     | 7.24 (embedded, `camunda-bpm-spring-boot-starter`)  |
| Spring Boot     | 3.5.16                                              |
| Docker          | for `compose.yaml` (OpenLDAP + apifirst-server-jpa) |
| Kubernetes/Helm | optional (deployment)                               |

**Camunda 7 version pin:** 7.24 is the last Camunda 7 Community Edition release published to Maven
Central. The upstream [camunda-bpm-platform](https://github.com/camunda/camunda-bpm-platform)
repository is archived and Camunda 7 CE is End of Life. Because 7.24 is built against Spring Framework
6 / Spring Boot 3.x (`camunda-engine-spring-6`), the project stays on the Spring Boot 3.5 line —
Spring Boot 4 is not supported (also enforced by the Renovate rule "Stay on Spring Boot 3.x"). The
Camunda artifacts are mirrored to Repsy (`https://repo.repsy.io/mvn/user08694146/maven-dboeckli`),
see `<repositories>` in `pom.xml`.

7.24.0 is the last artifact that could be obtained; it was uploaded to Repsy manually with a script
from the local Maven repository, because newer 7.24.x patch releases (with Spring Boot 4 `-4` artifacts)
are not publicly available.

A sibling project takes a different route: it uses
[CIB seven](https://github.com/cibseven/cibseven), an actively maintained fork of Camunda 7.24
(coordinates `org.cibseven.bpm`), which supports Spring Boot 4. This repository deliberately stays on
the original Camunda 7.24 artifacts and the Spring Boot 3.5 line.

The `local` profile uses `compose.yaml`; Spring Boot Docker Compose starts the services
automatically when the app boots.

## Profiles

|         Profile          |    Database    |       LDAP       |                Notes                |
|--------------------------|----------------|------------------|-------------------------------------|
| `local`                  | H2 (in-memory) | local OpenLDAP   | default; Docker Compose auto-start  |
| `local_active_directory` | H2 (in-memory) | Active Directory | requires `src/main/conf/local.conf` |
| `ci`                     | PostgreSQL     | LDAP             | requires `src/main/conf/ci.conf`    |
| `ci_active_directory`    | PostgreSQL     | Active Directory | requires `src/main/conf/ci.conf`    |

The run configurations in `.run/` read their secrets from `src/main/conf/`: rename
`changeme-local.conf` to `local.conf` and `changeme-ci.conf` to `ci.conf`, then fill in the passwords
(`local.conf` needs `ldap.password`; `ci.conf` needs `camunda.db.password` and `ldap.password`).

## Build & Test

```bash
./mvnw clean verify          # full build: format check, unit + integration tests, Helm lint/template
./mvnw clean install         # verify + build local Docker image + package Helm chart
./mvnw test                  # unit tests only (*Test)
./mvnw test -Dtest=ActuatorInfoTest              # single test class
./mvnw test -Dtest=ActuatorInfoTest#methodName   # single test method
./mvnw spring-boot:run       # start locally on port 8081 (context path /bpm)
./mvnw spotless:apply        # auto-fix pom/markdown/json/yaml/shell formatting
./mvnw spring-javaformat:apply                   # auto-fix Java code style
```

> Formatting is enforced at build time. Run both `spotless:apply` and `spring-javaformat:apply`
> before committing if the build fails at the `validate` phase.

## Sandbox (local dev environment)

The sandbox is provisioned by the opencode-sandbox-kit and runs as a Docker container. It mounts this
repo, starts the agent, and connects the IntelliJ, Kubernetes and Docker MCP servers.

Start a new sandbox:

```powershell
sbx run docker.io/domboeckli/sbx-opencode:latest `
    --skills=off `
    --static-mcp idea,k8s,docker `
    . `
    "C:\development\maven-repo:ro"
```

## Running Locally

Start the application with `./mvnw spring-boot:run` or the `Application` run configuration in
IntelliJ (profile `local`, main class `ch.bpm.workflow.example.Application`). Spring Boot Docker
Compose auto-starts `compose.yaml` (OpenLDAP + ldap-ui + apifirst-server-jpa) on startup.

### Endpoints

|    Resource    |                      Local                      |               Kubernetes (NodePort)                |
|----------------|-------------------------------------------------|----------------------------------------------------|
| Camunda Webapp | http://localhost:8081/bpm/camunda/app/welcome   | http://\<node-ip\>:30081/bpm/camunda/app/welcome   |
| REST API       | http://localhost:8081/bpm/restapi               | http://\<node-ip\>:30081/bpm/restapi               |
| Actuator       | http://localhost:8081/bpm/actuator              | http://\<node-ip\>:30081/bpm/actuator              |
| Swagger UI     | http://localhost:8081/bpm/swagger-ui/index.html | http://\<node-ip\>:30081/bpm/swagger-ui/index.html |
| OpenAPI JSON   | http://localhost:8081/bpm/swagger/v3/api-docs   | http://\<node-ip\>:30081/bpm/swagger/v3/api-docs   |
| H2 Console     | http://localhost:8081/bpm/h2-console            | http://\<node-ip\>:30081/bpm/h2-console            |
| LDAP Browser   | http://localhost:5000                           | http://\<node-ip\>:30500                           |

H2 connection URL for the console: `jdbc:h2:mem:workflow-hello-world`.

The REST API exposes `ping`, `camunda` and `workflow` resources, e.g.:

- http://localhost:8081/bpm/restapi/ping
- http://localhost:8081/bpm/restapi/camunda
- http://localhost:8081/bpm/restapi/workflow

### LDAP Browser (dev)

`dnknth/ldap-ui` runs as part of the dev `compose.yaml`:

- URL: http://localhost:5000
- Login (user id = LDAP uid):
  - Admin — userid: `camunda-admin`, password: `camunda-admin-password`
  - User — userid: `user01`, password: `user01-password`

### IntelliJ HTTP Client

The `httprequest/` folder contains IntelliJ HTTP request files for manual testing:

|      File       |                Coverage                |
|-----------------|----------------------------------------|
| `rest.http`     | REST API (`ping`/`camunda`/`workflow`) |
| `camunda.http`  | Camunda engine REST API                |
| `actuator.http` | Actuator/health endpoints              |
| `apifirst.http` | apifirst-server-jpa endpoints          |

Requests include W3C trace context via `httprequest/scripts/traceparent.js` (`traceparent` and
`baggage: testBaggage=workflow-hello-world` headers) so the tracing setup can be exercised manually.
Environments (`host`, `context`, credentials) are configured in `httprequest/http-client.env.json`.

## Kubernetes (Helm)

Deployment is Helm-only and goes into the **`workflow-hello-world`** namespace.

After `./mvnw clean install`, the packaged charts are placed in `target/helm/repo/`
(`workflow-hello-world-chart-*.tgz` and the local subchart `workflow-hello-world-ldap-chart-*.tgz`).

```powershell
cd target/helm/repo

$file = Get-ChildItem -Filter workflow-hello-world-chart-*.tgz | Select-Object -First 1
tar -xvf $file.Name

$APPLICATION_NAME = Get-ChildItem -Directory |
  Where-Object { $_.LastWriteTime -ge $file.LastWriteTime } |
  Select-Object -ExpandProperty Name
helm upgrade --install $APPLICATION_NAME ./$APPLICATION_NAME `
  --namespace workflow-hello-world --create-namespace `
  --wait --timeout 8m --debug --render-subchart-notes
```

> The local subchart sets `fullnameOverride`, so the LDAP service name is
> `workflow-hello-world-ldap` independent of the release name.

### Helm Operations

```powershell
# List pods
kubectl get pods -n workflow-hello-world

# Logs (replace $POD with a pod name from the command above)
kubectl logs $POD -n workflow-hello-world --all-containers

# Describe a pod (e.g. workflow-hello-world, workflow-hello-world-ldap,
# workflow-hello-world-apifirst-server-jpa)
kubectl describe pod $POD_NAME -n workflow-hello-world

# Show endpoints
kubectl get endpoints -n workflow-hello-world

# Helm status / test / uninstall
helm status workflow-hello-world --namespace workflow-hello-world
helm test   workflow-hello-world --namespace workflow-hello-world --logs
helm uninstall workflow-hello-world --namespace workflow-hello-world

# Remove all resources in the namespace
kubectl delete all --all -n workflow-hello-world
```

### Debugging in Kubernetes

Spawn a temporary BusyBox shell for in-cluster diagnostics:

```powershell
kubectl run busybox-test --rm -it `
  --image=busybox:1.38.0 `
  --namespace=workflow-hello-world `
  --command -- sh
```

Use the actuator endpoint to verify the application is healthy via NodePort **30081**.

## Credits

Many thanks to **John Thompson** ([@springframeworkguru](https://github.com/springframeworkguru), [springframework.guru](https://springframework.guru))
for his excellent Spring Framework / Spring Boot courses on Udemy.
