# barbatech.company — Git History from Commits

Mini-API Spring Boot 3.5.5 (Java 24, WAR) que consulta a API do GitHub, conta commits por autor e estima horas de trabalho por sessões (gap/min/max). Exporta CSV e XLSX e expõe documentação via Swagger UI.

## Requisitos
- JDK 24
- Maven 3.9+
- Token GitHub (PAT) com permissão de leitura de repositórios

## Configuração
Defina `GITHUB_TOKEN` no ambiente ou em `application.yml`:
