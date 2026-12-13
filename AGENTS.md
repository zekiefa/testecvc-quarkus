# AGENTS.md — API de Reservas (testecvc-quarkus)

## O que é este projeto

API REST em **Quarkus** que vende e gerencia reservas de hotel no modelo **bedbank B2B**
(ADR-005): agências alocam estoque via hold/confirm, o serviço grava a reserva no próprio
domínio (preço, comissão de 11,76%, status) e fatura por mês.

Dois contratos: **v2** (público, `X-Api-Key`, servido de `openapi/service-v2.yaml`) e
**v1** (descontinuado, removido do código). O broker é outro repositório
(`testecvc-broker-quarkus`), na 8081.

## Stack

Java 25 · Quarkus 4.0.1 · Maven 3.10 · PostgreSQL 16 · Flyway · Panache · Jackson 3.

## Comandos

```bash
# Build (sem testes)
mvn clean package -DskipTests

# Testes + cobertura (exige Docker e as portas 8080/8081 LIVRES)
mvn verify

# Só um teste
mvn test -Dtest=NomeDaClasse

# Dev (Postgres via Dev Services)
mvn quarkus:dev -DdebugHost=0.0.0.0
```

> **Portas livres antes do `mvn verify`.** O `WireMockExtensions` sobe WireMock em porta fixa;
> com a API/broker rodando em background o build falha com `Failed to bind to 0.0.0.0:8080`.

Se o JDK não for o 25 do ambiente: `JAVA_HOME=.../jdk25 PATH=$JAVA_HOME/bin:$PATH mvn ...`
(este checkout usa `.tools/jdk25` e `.m2repo` locais).

## Convenções

- **Contrato-first:** `/q/openapi` serve `openapi/service-v2.yaml` (scan desabilitado). Ao mudar
  endpoint, schema ou status, **atualize o YAML** — o `OpenApiContractTest` falha se uma rota sumir.
- **Construtor, não `@Inject` em campo** (Sonar: field injection). Dependências entram pelo construtor.
- **Erros sempre `application/problem+json`** (RFC 7807) com `type`, `status`, `detail` e `traceId`.
  Nunca devolver 500 cru.
- **Multi-tenant por `X-Api-Key`**: o `TenantAuthFilter` preenche o `TenantContext`; o recurso lê
  dali, nunca de query param. Cliente não vê dado de outro cliente (404, não 403).
- **Idempotência:** chave do mesmo dono → replay; chave de outro dono → 409.
- **Jackson 3** rejeita `null` em primitivo — payload incompleto falha em vez de virar `0`.
- Estados da reserva são um grafo (`BookingStatus.allowedTransitions`), não `ifs`. Transição inválida → 409.

## Estrutura

```
src/main/java/br/com/cvc/evaluation/
  agency/      tenant, API key, faturas
  booking/     reserva, repositório, criação (preço + comissão), cancelamento
  broker/      cliente do broker v1/v2 e tradução de falhas
  catalog/     catálogo, cotação, frescor
  inventory/   estoque próprio e reconciliação
  endpoint/    recursos REST (v2)
  web/         filtros (API key, rate limit, traceId), contexto
openapi/service-v2.yaml   contrato público
```

## Qualidade

- `jacoco:check` no `mvn verify` (BUNDLE 0.7). PR só é "pronto" com checks verdes.
- Ao mudar lógica coberta, rodar mutação quando configurada (`-Pmutation`).
- PR: build + testes + Sonar + CodeQL verdes antes de dizer pronto.

## Convenções de commit

`tipo: frase no imperativo` (ex.: `fix: replicar reserva após confirmar o hold`).
Corpo explica o **porquê** e o efeito observável.

---

## Skills deste repositório

O conhecimento de fluxo vive em skills, não neste arquivo:

| Skill | quando carregar |
|---|---|
| `.agents/skills/issue-tracker` | antes de decidir se algo vira tarefa, quem pode fechar e como encerrar a sessão |
| `.agents/skills/beads-task-system` | para os comandos do `bd` (`prime`, `ready`, `create`, `claim`, `close`, dependências) |

Regra prática: **política** → `issue-tracker`; **comando** → `beads-task-system`.
Este `AGENTS.md` cobre o que é do projeto (build, testes, convenções de código).
