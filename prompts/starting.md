### **Java Spring Boot** (mini-API pessoal de commits e horas estimadas)

> Objetivo: construir **uma mini-API Spring Boot 3.5.5 (Java, Maven, WAR, Java 24)** que consulta a API do GitHub, **conta commits por autor** e **estima horas de trabalho** a partir de sessões derivadas do espaçamento entre commits. Deve **exibir um resumo** e **exportar planilha** (CSV/XLSX) organizada e clara.

---

#### 1) Ambiente e metadados do projeto

* **Build**: Maven
* **Spring Boot**: 3.5.5
* **Java**: 24
* **Packaging**: WAR
* **Group**: `com.githisotry`
* **Artifact/Name**: `barbatech.company`
* **Description**: `Git History form Commits`
* **Package base**: `com.githisotry.barbatech.company`
* **Módulos/Dependências (pom.xml)**:

    * `spring-boot-starter-web`
    * `spring-boot-starter-validation`
    * `spring-boot-starter-actuator`
    * `springdoc-openapi-starter-webmvc-ui` (Swagger UI)
    * `spring-boot-starter-cache` + `caffeine` (cache opcional)
    * `org.apache.commons:commons-csv`
    * `org.apache.poi:poi-ooxml` (XLSX)
    * `com.fasterxml.jackson.datatype:jackson-datatype-jsr310`
    * Testes: `spring-boot-starter-test` (JUnit 5)

> Ajuste o plugin do Maven para `java.version=24`. Não use Lombok (a menos que eu peça), priorize **records** e construtores explícitos.

---

#### 2) Integração com GitHub

* **Autenticação**: via token pessoal (`Authorization: Bearer ...`), lido de `GITHUB_TOKEN` (env) ou `application.yml`.
* **Escopos de listagem**:

    * `me`: `/user/repos?affiliation=owner,collaborator,organization_member&visibility=all`
    * `org`: `/orgs/{org}/repos?type=all`
    * `user`: `/users/{username}/repos?type=all`
    * Também aceitar **lista explícita** `owner/repo` para pular a descoberta.
* **Commits por repositório**:

    * `GET /repos/{owner}/{repo}/commits?author={loginOuEmail}&since={iso}&until={iso}&per_page=100&page=N`
    * **Paginação pelo header `Link`** (seguir até não haver `rel="next"`).
    * Campo data: `commit.author.date` (ISO8601).
    * **Ignorar merges** quando `parents.length > 1` (flag configurável).

**Requisitos de robustez**:

* Requisições via `WebClient` (Reactor) ou `RestTemplate` + `HttpClient` com **retry/backoff exponencial** para 429/5xx.
* **ETag/If-None-Match** e **Cache** (Caffeine) opcionais para repos já consultados dentro da mesma janela.
* **Rate limit aware**: se o header `X-RateLimit-Remaining` estiver baixo, reduzir cadência/esperar.

---

#### 3) Regras de negócio — **Horas estimadas**

* **Heurística por sessões** (configurável por properties e query string):

    * `gapMinutes` (padrão **90**): commits com diferença ≤ gap pertencem à mesma sessão.
    * `minSessionMinutes` (padrão **15**): duração mínima para não subestimar sessões com 1 commit.
    * `maxSessionHours` (opcional, ex. **8**): teto por sessão para evitar superestimação.
* **Duração da sessão**: `últimoCommit - primeiroCommit`, depois aplica mínimo/teto.
* **Quebra por dia**: se a sessão cruzar a meia-noite, dividir internamente (para relatórios diários) — manter também o total consolidado por autor.
* **Chaves de autor**:

    * Priorizar `login` do GitHub; se ausente, usar `email` normalizado.
    * Opcional: **alias de e-mails** (lista de e-mails equivalentes para o mesmo autor) via config.

---

#### 4) Modelagem (pacote `domain`)

* `CommitRecord` (record): `repo`, `sha`, `authorKey`, `authorLogin`, `authorName`, `authorEmail`, `authorDate` (OffsetDateTime), `isMerge`, `messageShort`.
* `WorkSession` (record): `authorKey`, `start`, `end`, `durationHours` (double), `commitsInSession` (int).
* `AuthorSummary` (record): `authorKey`, `firstCommit`, `lastCommit`, `totalCommits`, `totalSessions`, `estimatedHours`, `activeDays`, `avgHoursPerActiveDay`.
* `AuthorDaily` (record): `authorKey`, `date` (LocalDate), `hours` (double), `sessions` (int).

---

#### 5) Configuração (pacote `config`)

* `application.yml`:

  ```yaml
  app:
    github:
      token: ${GITHUB_TOKEN:}
      defaultScope: me   # me|org|user
      org: ""            # opcional
      user: ""           # opcional
      excludeMerges: true
      gapMinutes: 90
      minSessionMinutes: 15
      maxSessionHours: 8
  management:
    endpoints.web.exposure.include: health,info,metrics
  ```
* `@ConfigurationProperties("app.github")` para mapear as configs.

---

#### 6) Serviços (pacote `service`)

* `GitHubClient`:

    * Métodos: `listRepos(scope, org, user, explicitRepos)`, `listCommits(repo, author, since, until, excludeMerges)`.
    * Paginação robusta, parse do header `Link`, retries com backoff e tratamento de 403/429/5xx.
* `SessionEngine`:

    * Recebe commits ordenados por `authorKey, authorDate`.
    * Gera `WorkSession` respeitando `gap/min/max`.
    * Produz `AuthorSummary` e `AuthorDaily`.
* `ExportService`:

    * `toCsvCommits(...)`, `toCsvSessions(...)`, `toCsvSummary(...)` (Commons CSV).
    * `toXlsxSummary(...)` (Apache POI), aba 1: resumo; aba 2: diário; aba 3: commits.

---

#### 7) Endpoints REST (pacote `api`)

**OpenAPI/Swagger** disponível em `/swagger-ui.html`.

1. **Resumo geral**

    * `GET /v1/summary`
    * **Query**:

        * `author` (login ou e-mail; opcional: se omitido, trazer **todos** agregados por autor)
        * `since`, `until` (ISO, opcionais)
        * `scope` (`me|org|user`), `org`, `user`, `repos` (CSV `owner/repo,owner2/repo2`)
        * `excludeMerges` (bool), `gapMinutes`, `minSessionMinutes`, `maxSessionHours`
    * **Resposta**:

      ```json
      {
        "period": {"since": "...", "until": "..."},
        "config": {"gapMinutes":90,"minSessionMinutes":15,"maxSessionHours":8,"excludeMerges":true},
        "authors": [
          {
            "authorKey":"login:barba",
            "firstCommit":"2025-01-03T10:12:00Z",
            "lastCommit":"2025-08-29T22:40:12Z",
            "totalCommits":254,
            "totalSessions":81,
            "estimatedHours":312.5,
            "activeDays":94,
            "avgHoursPerActiveDay":3.32
          }
        ]
      }
      ```

2. **Detalhe por autor (inclui diário e sessões)**

    * `GET /v1/author/{authorKey}`
    * Mesmos filtros de período/escopo.
    * **Resposta**: `summary` + lista `daily[]` (data, horas, sessões) + (opcional) `sessions[]`.

3. **Exportações**

    * `GET /v1/export/summary.csv`
    * `GET /v1/export/summary.xlsx`
    * (opcional) `GET /v1/export/commits.csv`, `GET /v1/export/sessions.csv`
    * Aceitam os **mesmos filtros** (para reproduzir o conjunto consultado).

4. **Health/Info**

    * `GET /actuator/health`, `GET /actuator/info`.

**Validação**: usar `@Validated` + `@Min/@Max/@Pattern` nos parâmetros (e.g., `gapMinutes ∈ [5, 300]`).

---

#### 8) Segurança e observabilidade

* **Token do GitHub** nunca vazar em logs.
* Configurar **CORS** liberando apenas origens locais (uso pessoal).
* Métricas via **Micrometer/Prometheus** (opcional).
* Logs estruturados (JSON) para `GitHubClient` (inicio/fim, paginação, retries, limites).

---

#### 9) Qualidade e testes

* **Unitários** para `SessionEngine` cobrindo:

    * Sessões com 1 commit (aplica mínimo).
    * Quebra por meia-noite.
    * `gapMinutes` diferentes.
    * `maxSessionHours` aplicado.
* **Integração** para `GitHubClient` com **WireMock** (mocks de `/repos` e `/commits` + paginação por `Link`).
* **Contrato**: validar OpenAPI com Springdoc (endpoint deve refletir os parâmetros).

---

#### 10) UX de uso (exemplos)

* **Resumo geral (todos autores)**:

  ```
  GET /v1/summary?since=2025-01-01T00:00:00Z&until=2025-08-30T23:59:59Z&gapMinutes=90&minSessionMinutes=15&maxSessionHours=8&excludeMerges=true
  ```
* **Apenas um autor**:

  ```
  GET /v1/summary?author=barba&since=2025-06-01&until=2025-06-30
  ```
* **Export XLSX**:

  ```
  GET /v1/export/summary.xlsx?author=barba&since=2025-01-01
  ```

---

#### 11) Regras de apresentação na planilha

* **XLSX**:

    * **Aba “Resumo por Autor”**: colunas
      `authorKey | firstCommit | lastCommit | totalCommits | totalSessions | estimatedHours | activeDays | avgHoursPerActiveDay`
    * **Aba “Diário”**:
      `authorKey | date | hours | sessions`
    * **Aba “Commits”** (opcional):
      `repo | sha | authorKey | authorLogin | authorName | authorEmail | authorDate | messageShort | isMerge`
    * Congelar primeira linha, autofit de colunas, número com 2 casas decimais.

---

#### 12) Critérios de aceite

* API sobe com as configurações informadas (Maven, Java 24, Boot 3.5.5, WAR).
* Endpoints entregam **números idênticos** para o mesmo filtro quando comparar CSV ↔ JSON.
* Heurística configurável por **query** e por **application.yml**.
* Paginação da API do GitHub funcional (validada em testes com `Link`).
* Exportações CSV/XLSX baixam em ≤ 10s para 5k commits consolidados.
* Documentação em `/swagger-ui.html` com todos os parâmetros e exemplos.

---

#### 13) Estrutura sugerida (pacotes)

```
com.githisotry.barbatech.company
 ├─ api        # controllers / DTOs de request/response
 ├─ config     # properties, beans utilitários
 ├─ domain     # records de negócio (CommitRecord, WorkSession, AuthorSummary, AuthorDaily)
 ├─ service    # GitHubClient, SessionEngine, ExportService
 └─ util       # helpers de paginação, parsing de Link, Date/Time
```

---

#### 14) Observações finais

* **Timezone**: trabalhar internamente em UTC (`OffsetDateTime`) e converter apenas na camada de apresentação, se solicitado via parâmetro (`tz=America/Sao_Paulo`).
* **Autores com múltiplos e-mails**: permitir parâmetro `authorAlias=email1,email2,...` para somar.
* **Performance**: paralelizar coleta por repositório com `CompletableFuture`/`@Async`, rate-limit consciente.
* **Segurança simples**: sem autenticação própria (uso pessoal), mas com profile `prod` habilitar somente leitura e CORS restrito.

> Entregue o código funcional com **README** (setup, variáveis, exemplos de cURL), **OpenAPI** publicado e **testes** para a engine de sessões e paginação do GitHub.
