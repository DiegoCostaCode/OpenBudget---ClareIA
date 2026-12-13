---
name: openbudget-architecture
description: >-
  Guia de arquitetura, padrões de código, features, modelo de banco e armadilhas
  conhecidas do backend OpenBudget (ClareIA) — Spring Boot 4 / Java 21 / PostgreSQL / Flyway / JWT em cookie / Brevo / Bucket4j.
  Use esta skill SEMPRE antes de criar, alterar, revisar ou depurar qualquer código neste
  repositório (entidades, endpoints, services, DTOs, mappers, segurança, e-mail, rate limit, recorrências,
  projeção de saldo), ou quando o usuário perguntar como o projeto funciona.
---

# OpenBudget — Arquitetura & Padrões

Backend REST de finanças pessoais: usuário cadastra **categorias**, **transações**
(receita/despesa), **recorrências** (geram transações futuras automaticamente), acompanha
**fechamentos mensais de poupança** e consulta uma **projeção diária de saldo** (com reset mensal,
período customizado e indicador *Safe-to-Spend*), além de **recuperação de senha em 3 etapas**,
**lockout de login** e **rate limiting global**.
Frontend esperado: Angular em `CORS_ALLOWED_ORIGINS` (padrão `http://localhost:4200`).

## Stack

| Item | Valor |
|---|---|
| Linguagem | Java 21 (toolchain Gradle) |
| Framework | Spring Boot **4.0.6** (Spring Framework 7, Jackson 3, Jakarta EE) |
| Build | Gradle wrapper (`gradlew` / `gradlew.bat`) |
| Persistência | Spring Data JPA + Hibernate (`ddl-auto=validate`), PostgreSQL, **Flyway** (`public`, `app_auth`, `finance`, `V1`–`V7`) |
| Segurança | Spring Security stateless + JWT (`com.auth0:java-jwt`, HMAC256) em **cookie HttpOnly `acessToken`** + **Refresh Token rotativo (`refreshToken`)** com `rememberMe` e logout server-side (`RefreshTokenService`) + lockout (`LoginAttemptService`) + reset OTP (`PasswordResetService`) + verificação de e-mail OTP & hard gate 403 (`EmailVerificationService` + `EmailVerificationFilter`) |
| Rate Limiting | **Bucket4j** (`8.23.0`) + **Caffeine** (`RateLimitFilter` após `JwtAuthenticationFilter`) |
| E-mail | Camada agnóstica orientada a templates (`EmailSender` + `EmailTemplate` + `params`): `LogEmailSender` (padrão) e `BrevoEmailSender` (API HTTP v3) |
| Validação | Jakarta Bean Validation nos DTOs (`record`) |
| Docs API | springdoc-openapi 3.0.2 → `/swagger-ui/index.html`, `/v3/api-docs` |
| Boilerplate | Lombok |
| Deploy | `Dockerfile` multi-stage (temurin 21 jdk → jre), porta 8080, `server.forward-headers-strategy=framework` |

Pacote raiz: `br.com.diegocosta.openbudget` em `src/main/java/br/com/diegocosta/openbudget/`.
`@ConfigurationPropertiesScan` está habilitado em `OpenbudgetApplication`.

## Estrutura Modular (fluxo de uma requisição)

```text
EmailVerificationFilter ◄── RateLimitFilter ◄── JwtAuthenticationFilter ◄── Request
           │
           ▼
    Controller ──► Service ──► Repository (JpaRepository<Entity, UUID>)
    │            │  ├──► AuthService.getAutheticatedUser()  (usuário logado)
    │            │  ├──► EmailSender (EmailTemplate + params → Log | Brevo)
    │            │  └──► Mapper (IBaseMapper<E, REQ, RES>)  DTO ⇄ Entity
    └── recebe RequestDTO (@Valid) / devolve ResponseEntity<ResponseDTO>
```

| Pacote | Responsabilidade | Convenção |
|---|---|---|
| `auth/` | `config/` (Security, JWT, EmailVerificationFilter, PasswordEncoder, UserDetailsService), `controller/`, `service/` (`AuthService`, `UserService`, `LoginAttemptService`, `RefreshTokenService`, `PasswordResetService`, `EmailVerificationService`), `model/` (`User`, `RefreshToken`, `PasswordResetToken`, `PasswordHistory`, `EmailVerificationToken`), `repositories/`, `dto/`, `mapper/` | Schema `app_auth` |
| `finance/` | `controller/`, `service/` (`CategoryService`, `TransactionService`, `RecurrenceService`, `SavingsService`), `model/` + `enums/`, `repositories/`, `dto/`, `mapper/` | Schema `finance` |
| `common/` | `controller/HealthController`, `model/BaseEntity`, `interfaces/IBaseMapper`, `exception/` (`GlobalExceptionHandler` + `ErrorResponse` + exceções de domínio), `mail/` (`EmailSender`, `EmailTemplate`, `EmailMessage`, `MailProperties`, `LogEmailSender`, `BrevoEmailSender`), `ratelimit/` (`RateLimitFilter`, `RateLimitService`, `RateLimitProperties`, `RateLimitTier`) | Infra compartilhada |

## Regras de ouro (siga sempre)

1. **Multi-tenant por usuário**: toda leitura/escrita de recursos de usuário é escopada ao usuário logado.
   Obtenha via `authService.getAutheticatedUser()` e use queries `findBy...AndUser_Id(..., user.getId())`.
   Nunca use `findById` puro para recursos de usuário.
2. **Alterações de banco SEMPRE via Flyway**: `ddl-auto=validate` está ativo. Toda nova tabela/coluna/índice
   exige uma nova migration em `src/main/resources/db/migration/V<N>__<descricao>.sql` no schema correto (`app_auth` ou `finance`).
3. **Toda entidade estende `BaseEntity`** (UUID gerado, `created_at`, `updated_at` automáticos).
   Tabelas em snake_case com `@Table(name = "...", schema = "...")`, `@Column(name = "...")` explícito,
   relação com usuário via `@ManyToOne(fetch = LAZY, optional = false) @JoinColumn(name = "user_id")`.
4. **Enums** com `@Enumerated(EnumType.STRING)` (ver exceção legada em `Transaction.type`).
5. **Dinheiro = `BigDecimal`**, datas de negócio = `LocalDate`, auditoria/timestamps = `LocalDateTime`.
6. **DTOs são `record`** com anotações `@Schema` (OpenAPI) e mensagens de validação em inglês (`@NotNull(message = "...")`).
7. **Controllers** retornam `ResponseEntity`: `201 CREATED` em POST de criação (`new ResponseEntity<>(dto, HttpStatus.CREATED)`),
   `ResponseEntity.ok(...)` no resto. Rotas usam **barra final** (`@PostMapping("/")`) → URL real é `/category/`, `/auth/forgot-password/`.
8. **Injeção**: construtor via Lombok. Use `@RequiredArgsConstructor` (obrigatório se a classe tiver campo `@Value`
   não-final); `@AllArgsConstructor` aparece em classes sem `@Value`. Não adicione novo `@Autowired` em campo.
9. **Categoria é referenciada por NOME** (string) nos RequestDTOs, resolvida por `CategoryService.findOrCreateByUser` / `findByUser`
   (fallback `"Outros"`).
10. **Erros centralizados**: lance exceções semânticas (`EntityNotFoundException` → 404, `ResourceAlreadyExistsException` → 409,
    `InvalidRefreshTokenException` → 401, `InvalidResetCodeException` / `InvalidVerificationCodeException` / `IllegalArgumentException` → 400, `TooManyRequestsException` → 429 + `Retry-After`,
    `EmailDeliveryException` → 503) tratadas no `GlobalExceptionHandler` devolvendo `ErrorResponse`.
11. **E-mails sempre por template hospedado no provedor**: nunca coloque HTML/texto de e-mail em services.
    Adicione um novo valor em `EmailTemplate`, mapeie `app.mail.templates.<chave>` no `application.properties` / `.env.example`
    e dispare `new EmailMessage(toEmail, toName, EmailTemplate.XXX, Map.of(...))`.
12. **Identificadores, mensagens e logs em inglês**; commits e comentários de infra em **PT-BR**.
13. **Typos legados são contrato** — NÃO "corrija" sem migrar tudo junto: `acessToken` (cookie),
    `api.sercurity.token.issuer`, `acess-token-expiration`, `getAutheticatedUser()`,
    colunas `last_occurence`, `ocurrences`, `e_mail`.

## Receita: nova feature/recurso CRUD

1. `src/main/resources/db/migration/V<N>__<descricao>.sql` — DDL no schema `finance` ou `app_auth`.
2. `model/<Entidade>.java` — `@Entity @Table(name="<plural_snake>", schema="...") @Getter @Setter extends BaseEntity`, FK `user_id`.
3. `repositories/<Entidade>Repository.java` — `JpaRepository<Entidade, UUID>` + `findByIdAndUser_Id`, `findByUser_Id`.
4. `dto/<recurso>/<Entidade>RequestDTO.java` e `...ResponseDTO.java` (records, `@Schema`, validações).
5. `mapper/<Entidade>Mapper.java` — `@Component implements IBaseMapper<...>`; trate relações opcionais com `null`-check.
6. `service/<Entidade>Service.java` — sempre pega usuário via `AuthService`, seta `entity.setUser(user)` no create.
   `@Transactional` quando houver múltiplas escritas.
7. `controller/<Entidade>Controller.java` — `@RequestMapping("/<recurso>")`, `@Valid @RequestBody`, anotações `@Operation` / `@ApiResponses`.
8. Rota pública? Adicionar em `SecurityConfig.securityFilterChain` (`permitAll`) e revisar faixa em `RateLimitFilter.resolveTier`.
9. Verificar: `.\gradlew.bat compileJava compileTestJava` + testes unitários e conferir no Swagger.
   Cuidado com dependência circular de beans (ver referência de armadilhas).

## Comandos

```powershell
# variáveis obrigatórias (sem elas o contexto não sobe)
$env:dbUrl="jdbc:postgresql://localhost:5432/openbudget"; $env:dbUser="postgres"; $env:dbPassword="..."
$env:JWT_SECRET="..."; $env:JWT_ISSUER="openbudget"

# opcionais de e-mail (padrão MAIL_PROVIDER=log)
$env:MAIL_PROVIDER="brevo"; $env:MAIL_API_KEY="xkeysib-..."; $env:MAIL_TEMPLATE_PASSWORD_RESET="1"

.\gradlew.bat bootRun               # rodar aplicação
.\gradlew.bat compileJava compileTestJava  # checagem rápida
# testes unitários (sem depender de PostgreSQL local)
.\gradlew.bat test --tests "br.com.diegocosta.openbudget.auth.*" --tests "br.com.diegocosta.openbudget.common.*" --tests "br.com.diegocosta.openbudget.finance.*"
.\gradlew.bat test                  # suite completa (inclui contextLoads com DB)
docker build -t openbudget .        # imagem multi-stage
```

## Convenção de commits

`[feat] - descrição em português` · `[fix] - ...` · `[test] - ...` · `[chore] - ...` · `[docs] - ...` (branch única `master`).

## Referências (leia sob demanda)

- [references/database.md](references/database.md) — Flyway (`V1`–`V7`), schemas `app_auth`/`finance`, tabelas, colunas, ER, enums e repositórios.
- [references/features-and-api.md](references/features-and-api.md) — endpoints, JWT/cookie, lockout, recuperação de senha em 3 etapas, camada de e-mail (Brevo), rate limit (Bucket4j), recorrências e projeção de saldo.
- [references/known-issues.md](references/known-issues.md) — bugs, débitos técnicos e armadilhas. **Consulte antes de mexer em auth, CORS, rate limit, recorrência, projeção ou categoria.**
