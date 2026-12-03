# E-Bank Microservices App

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6DB33F?logo=springboot&logoColor=white) ![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2026.0.0-6DB33F?logo=spring&logoColor=white) ![Spring AI](https://img.shields.io/badge/Spring%20AI-2.1.0-6DB33F?logo=spring&logoColor=white) ![Maven](https://img.shields.io/badge/Maven-wrapper-C71A36?logo=apachemaven&logoColor=white)
![Spring Cloud Gateway](https://img.shields.io/badge/Spring%20Cloud%20Gateway-WebFlux-6DB33F?logo=spring&logoColor=white) ![Eureka](https://img.shields.io/badge/Eureka-Netflix-6DB33F?logo=netflix&logoColor=white) ![OpenFeign](https://img.shields.io/badge/OpenFeign-client-6DB33F?logo=spring&logoColor=white) ![Resilience4j](https://img.shields.io/badge/Resilience4j-circuit%20breaker-0A66C2?logo=java&logoColor=white) ![MCP](https://img.shields.io/badge/MCP-streamable%20HTTP-1F2937?logo=modelcontextprotocol&logoColor=white)
![Ollama](https://img.shields.io/badge/Ollama-llama3.2-000000?logo=ollama&logoColor=white) ![H2](https://img.shields.io/badge/H2-in--memory-1E5AA8) ![Lombok](https://img.shields.io/badge/Lombok-annotations-BC4521?logo=java&logoColor=white) ![Telegram Bots](https://img.shields.io/badge/Telegram%20Bots-6.9.7.1-26A5E4?logo=telegram&logoColor=white) ![Node.js](https://img.shields.io/badge/Node.js-22.12%2B-5FA04E?logo=nodedotjs&logoColor=white)
![Angular](https://img.shields.io/badge/Angular-22.3-DD0031?logo=angular&logoColor=white) ![TypeScript](https://img.shields.io/badge/TypeScript-6.0-3178C6?logo=typescript&logoColor=white) ![RxJS](https://img.shields.io/badge/RxJS-7.8-B7178C?logo=reactivex&logoColor=white) ![Bootstrap](https://img.shields.io/badge/Bootstrap-5.3.9-7952B3?logo=bootstrap&logoColor=white) ![ngx-markdown](https://img.shields.io/badge/ngx--markdown-22.1.1-000000?logo=markdown&logoColor=white)

A banking application built with a **Spring Cloud microservices architecture**, a **Spring AI conversational agent** (Ollama + MCP tools), and an **Angular** front-end.

This project was built as a lab (TP) for the *Distributed Systems & AI Agents* course. It shows service discovery, API gateway routing (static and dynamic), inter-service communication with fault tolerance, and an LLM agent that calls the microservices through the Model Context Protocol (MCP).

---

## Architecture

```mermaid
flowchart TB
    UI["angular-front<br/>Angular 22 · :4200"]
    TG["Telegram user<br/>(optional)"]
    GW["gateway-service<br/>Spring Cloud Gateway · :9999"]
    DS["discovery-service<br/>Eureka Server · :8761"]
    CS["customer-service<br/>H2 · :8056"]
    ES["ebank-service<br/>H2 · :8057"]
    BOT["ebank-chatbot<br/>Spring AI · :8058"]
    OL["Ollama<br/>llama3.2 · :11434"]

    UI -- "HTTP REST (CORS)" --> GW
    GW -- "lb://customer-service" --> CS
    GW -- "lb://ebank-service" --> ES
    GW -- "lb://ebank-chatbot" --> BOT
    GW -. "fetch registry" .-> DS
    CS -. register .-> DS
    ES -. register .-> DS
    BOT -. register .-> DS
    ES -- "OpenFeign + Circuit Breaker" --> CS
    BOT -- "MCP (streamable HTTP)" --> CS
    BOT -- "MCP (streamable HTTP)" --> ES
    BOT -- ChatClient --> OL
    TG -- "long polling" --> BOT
```

| Module | Port | Description |
|---|---|---|
| `discovery-service` | 8761 | Eureka server, the registry of service instances |
| `gateway-service` | 9999 | Single entry point: routing to the services, global CORS |
| `customer-service` | 8056 | Customers (REST API + MCP tools), H2 in-memory database |
| `ebank-service` | 8057 | Bank accounts (REST API + MCP tools), calls `customer-service` with OpenFeign |
| `ebank-chatbot` | 8058 | AI agent: Ollama, chat memory, streaming, MCP client, optional Telegram bot |
| `angular-front` | 4200 | Web UI: accounts list and chat with the agent (Markdown rendering) |

## Tech stack

- **Java 21**, **Spring Boot 4.2.0**
- **Spring Cloud 2026.0.0**: Gateway Server WebFlux, Netflix Eureka, OpenFeign, Circuit Breaker (Resilience4j)
- **Spring AI 2.1.0**: Ollama chat model, MCP server and client, `MessageChatMemoryAdvisor`
- **Spring Data JPA** with **H2** (one database per service)
- **Angular 22** (standalone components, signals), Bootstrap 5, Bootstrap Icons, ngx-markdown
- **Ollama** running `llama3.2` locally

## Components

### customer-service
Manages `Customer` entities (`id`, `name`, `email`). Three sample customers are created at startup.

| Method | Endpoint | Description |
|---|---|---|
| GET | `/customers` | List all customers |
| GET | `/customers/{id}` | Get a customer by id |
| POST | `/customers` | Create a customer |

The service methods are also annotated with `@McpTool`, so they are exposed as tools on the `/mcp` endpoint for the AI agent.

### ebank-service
Manages `BankAccount` entities (`id`, `createdAt`, `balance`, `type`, `customerId`). Fifteen random accounts are created at startup.

| Method | Endpoint | Description |
|---|---|---|
| GET | `/accounts` | List all accounts |
| GET | `/accounts/{id}` | Get an account, enriched with its customer |
| POST | `/accounts` | Create an account |

The customer data comes from `customer-service` through an **OpenFeign** client (`@FeignClient(name = "customer-service")`), resolved by Eureka. A **Resilience4j circuit breaker** returns a fallback customer ("Not available") when `customer-service` is down. The H2 console is enabled.

### discovery-service
A Eureka server (`@EnableEurekaServer`). Every other service registers under its `spring.application.name`. Dashboard: http://localhost:8761

### gateway-service
The single entry point of the back-end. It supports two routing modes.

**Static routing:** routes are declared by hand with fixed addresses. This config is kept, commented out, in `application.yaml`:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: r1
              uri: http://localhost:8056
              predicates:
                - Path=/customers/**
            - id: r2
              uri: http://localhost:8057
              predicates:
                - Path=/accounts/**
```

**Dynamic routing (active):** routes are generated from the Eureka registry by a `DiscoveryClientRouteDefinitionLocator` bean:

```java
@Bean
DiscoveryClientRouteDefinitionLocator routes(ReactiveDiscoveryClient rdc, DiscoveryLocatorProperties dp) {
    return new DiscoveryClientRouteDefinitionLocator(rdc, dp);
}
```

```properties
spring.cloud.discovery.enabled=true
spring.cloud.gateway.server.webflux.discovery.locator.lower-case-service-id=true
```

For each registered service, the gateway creates a route `Path=/<service-name>/**` that strips the prefix and forwards to `lb://<SERVICE-NAME>`. For example, `GET /ebank-service/accounts` is forwarded to `GET /accounts` on an instance of `ebank-service`. `lower-case-service-id=true` makes the URLs lowercase, because Eureka stores service names in uppercase.

| | Static | Dynamic |
|---|---|---|
| Route source | Written by hand | Generated from Eureka |
| Target | Fixed URL (`http://localhost:8057`) | Logical name (`lb://EBANK-SERVICE`) |
| Public URL | `/accounts/**` | `/ebank-service/accounts` |
| New service | Edit the config and restart | Available as soon as it registers |
| Load balancing | No | Yes (client-side) |
| Needs Eureka | No | Yes |

**CORS** is configured once for the whole app at the gateway:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          globalcors:
            cors-configurations:
              '[/**]':
                allowedOrigins: "*"
                allowedMethods: "*"
                allowedHeaders: "*"
```

> The CORS settings allow everything, which is fine for local development. In production, restrict `allowedOrigins` to the front-end's domain.

### ebank-chatbot
An AI agent built with Spring AI:

- **Model:** `llama3.2` served by a local Ollama instance.
- **System prompt:** the agent answers questions about customers and bank accounts, and replies "JE NE SAIS PAS" when it has no context.
- **Chat memory:** `MessageChatMemoryAdvisor`, keyed by a conversation id (`default` for the web UI, the chat id for Telegram).
- **Tools via MCP:** the agent connects to `http://localhost:8056/mcp` and `http://localhost:8057/mcp`, discovers the `@McpTool` methods, and lets the model call them.
- **Endpoints:** `GET /chat?query=...` returns the full answer, and `GET /chatStream?query=...` streams it as a `Flux<String>`.
- **Telegram bot (optional):** long-polling bot that supports text and photos. It is disabled by default.

### angular-front
- `/accounts`: table of bank accounts loaded from `http://localhost:9999/ebank-service/accounts`.
- `/bot`: chat with the agent. It reads the streamed answer (`observe: 'events'`, `reportProgress: true`) and renders it as Markdown with **ngx-markdown**.
- A `LoadingService` (signal) and an HTTP interceptor show a spinner during requests.

## Prerequisites

- JDK 21
- Maven (or the included `mvnw` wrapper)
- Node.js 22.12+ and npm
- [Ollama](https://ollama.com) with the model pulled: `ollama pull llama3.2`

## Getting started

Start the components in this order, each in its own terminal:

```bash
# 1. Ollama (if it is not already running as a service)
ollama serve

# 2. Discovery
cd discovery-service && ./mvnw spring-boot:run

# 3. Business services
cd customer-service && ./mvnw spring-boot:run
cd ebank-service && ./mvnw spring-boot:run

# 4. Chatbot (needs both MCP servers to be up)
cd ebank-chatbot && ./mvnw spring-boot:run

# 5. Gateway
cd gateway-service && ./mvnw spring-boot:run

# 6. Front-end
cd angular-front && npm install && npm start
```

Then open http://localhost:4200.

### Enabling the Telegram bot (optional)

The bot token is **never** stored in the repository. Provide it through environment variables before starting `ebank-chatbot`:

```bash
export TELEGRAM_ENABLED=true
export TELEGRAM_TOKEN=<your-bot-token>
```

## Useful URLs

| URL | Expected result |
|---|---|
| http://localhost:8761 | Eureka dashboard with the registered services |
| http://localhost:9999/customer-service/customers | Customers through the gateway |
| http://localhost:9999/ebank-service/accounts | Accounts through the gateway |
| http://localhost:9999/ebank-service/accounts/{id} | One account with its customer (Feign) |
| http://localhost:9999/ebank-chatbot/chat?query=Hello | Agent answer |
| http://localhost:9999/ebank-chatbot/chatStream?query=Hello | Streamed agent answer |
| http://localhost:4200/accounts, http://localhost:4200/bot | Angular UI |

## Project structure

```
ebank-ms-app/
├── discovery-service/   # Eureka server
├── gateway-service/     # Spring Cloud Gateway (static + dynamic routing, CORS)
├── customer-service/    # Customers REST API + MCP server
├── ebank-service/       # Accounts REST API + MCP server + OpenFeign client
├── ebank-chatbot/       # Spring AI agent (Ollama, memory, MCP client, Telegram)
└── angular-front/       # Angular UI
```

## Limitations and next steps

- H2 in-memory databases: data is lost on restart.
- No authentication yet (a natural next step is Keycloak with OAuth2/JWT at the gateway).
- All web users share the `default` chat conversation.
- MCP server URLs are hard-coded in the chatbot instead of going through discovery.
- No Spring Cloud Config Server yet (`spring.cloud.config.enabled=false`).

## Author

Zoubeir Aouchar
