---
name: openbudget-architecture
description: >-
  Guia de arquitetura, padrões de código, features, modelo de banco e armadilhas
  conhecidas do backend OpenBudget (ClareIA) — Spring Boot 4 / Java 21 / PostgreSQL / JWT em cookie.
  Use esta skill SEMPRE antes de criar, alterar, revisar ou depurar qualquer código neste
  repositório (entidades, endpoints, services, DTOs, mappers, segurança, recorrências,
  projeção de saldo), ou quando o usuário perguntar como o projeto funciona.
---

# OpenBudget — Arquitetura & Padrões

Backend REST de finanças pessoais: usuário cadastra **categorias**, **transações**
(receita/despesa), **recorrências** (geram transações futuras automaticamente) e
consulta uma **projeção diária de saldo** (janela de 12 meses).
Frontend esperado: Angular em `http://localhost:4200` (CORS liberado só pra ele).

## Stack

| Item | Valor |
|---|---|
| Linguagem | Java 21 (toolchain Gradle) |
| Framework | Spring Boot **4.0.6** (Spring Framework 7, Jackson 3, Jakarta EE) |
| Build | Gradle wrapper (`gradlew` / `gradlew.bat`) |
| Persistência | Spring Data JPA + Hibernate, PostgreSQL, `ddl-auto=update` (**sem Flyway/Liquibase**) |
| Segurança | Spring Security stateless + JWT (`com.auth0:java-jwt`, HMAC256) em **cookie HttpOnly `acessToken`** |
| Validação | Jakarta Bean Validation nos DTOs (`record`) |
| Docs API | springdoc-openapi → `/swagger-ui/index.html`, `/v3/api-docs` |
| Boilerplate | Lombok |
| Deploy | `Dockerfile` multi-stage (temurin 21 jdk → jre), porta 8080, `JAVA_OPTS` opcional |

Pacote raiz: `br.com.diegocosta.openbudget` em `src/main/java/br/com/diegocosta/openbudget/`.

## Camadas (fluxo de uma requisição)

```
Controller ──► Service ──► Repository (JpaRepository<Entity, UUID>)
    │            │  └──► AuthService.getAutheticatedUser()  (usuário logado)
    │            └──► Mapper (IBaseMapper<E, REQ, RES>)  DTO ⇄ Entity
    └── recebe RequestDTO (@Valid) / devolve ResponseEntity<ResponseDTO>
```

| Pacote | Responsabilidade | Convenção |
|---|---|---|
| `config/` | Security, JWT, PasswordEncoder (BCrypt), UserDetailsService | — |
| `controller/` | REST. `@RestController` + `@RequestMapping("/<recurso-singular>")` | Sem regra de negócio; delega ao service |
| `service/` | Regra de negócio + escopo por usuário | `@Service`, nome `<Entidade>Service` |
| `repositories/` | Spring Data derived queries | `<Entidade>Repository` (exceção: `RecurrencesRepository`) |
| `model/` | Entidades JPA, estendem `BaseEntity` | `model/enums/`, `model/base/` |
| `dto/<recurso>/` | `record`s `<Entidade>RequestDTO` / `<Entidade>ResponseDTO` | Projeção em `dto/transaction/projection/` |
| `mapper/` | `@Component` implementando `IBaseMapper` (mapeamento **manual**, sem MapStruct) | `toEntity(req)` / `toDTO(entity)` |
| `interfaces/` | `IBaseMapper<E, REQ, RES>` | Prefixo `I` |
| `exception/` | `GlobalExceptionHandler` (**vazio** hoje) | — |

## Regras de ouro (siga sempre)

1. **Multi-tenant por usuário**: toda leitura/escrita é escopada ao usuário logado.
   Obtenha via `authService.getAutheticatedUser()` e use queries `findBy...AndUser_Id(..., user.getId())`.
   Nunca use `findById` puro para recursos de usuário.
2. **Toda entidade estende `BaseEntity`** (UUID gerado, `created_at`, `updated_at` automáticos).
   Tabelas em snake_case, `@Column(name = "...")` explícito, relação com usuário via
   `@ManyToOne(fetch = LAZY, optional = false) @JoinColumn(name = "user_id")`.
3. **Enums** com `@Enumerated(EnumType.STRING)` (ver exceção legada em `Transaction.type`).
4. **Dinheiro = `BigDecimal`**, datas de negócio = `LocalDate`, auditoria = `LocalDateTime`.
5. **DTOs são `record`** com mensagens de validação em inglês (`@NotNull(message = "...")`).
6. **Controllers** retornam `ResponseEntity`: `201 CREATED` em POST (`new ResponseEntity<>(dto, HttpStatus.CREATED)`),
   `ResponseEntity.ok(...)` no resto. Rotas usam **barra final** (`@PostMapping("/")`) → URL real é `/category/`.
7. **Injeção**: construtor via Lombok. Use `@RequiredArgsConstructor` (obrigatório se a classe tiver campo `@Value`
   não-final); `@AllArgsConstructor` aparece em classes sem `@Value`. Não adicione novo `@Autowired` em campo.
8. **Categoria é referenciada por NOME** (string) nos RequestDTOs, resolvida por `CategoryService.findByUser(name)`
   — inclusive dentro dos mappers.
9. **Erros**: services lançam `EntityNotFoundException` (not found) ou `RuntimeException`. Alguns controllers
   fazem try/catch → 404. Prefira centralizar novos tratamentos em `GlobalExceptionHandler`.
10. **Identificadores, mensagens e logs em inglês**; commits e comentários de infra em **PT-BR**.
11. **Typos legados são contrato** — NÃO "corrija" sem migrar tudo junto: `acessToken` (cookie),
    `api.sercurity.token.issuer`, `acess-token-expiration`, `getAutheticatedUser()`,
    colunas `last_occurence`, `ocurrences`, `e_mail`.

## Receita: nova feature/recurso CRUD

1. `model/<Entidade>.java` — `@Entity @Table(name="<plural_snake>") @Getter @Setter extends BaseEntity`, FK `user_id`.
2. `repositories/<Entidade>Repository.java` — `JpaRepository<Entidade, UUID>` + `findByIdAndUser_Id`, `findByUser_Id`.
3. `dto/<recurso>/<Entidade>RequestDTO.java` e `...ResponseDTO.java` (records, validações).
4. `mapper/<Entidade>Mapper.java` — `@Component implements IBaseMapper<...>`; trate relações opcionais com `null`-check.
5. `service/<Entidade>Service.java` — sempre pega usuário via `AuthService`, seta `entity.setUser(user)` no create.
   `@Transactional` quando houver múltiplas escritas.
6. `controller/<Entidade>Controller.java` — `@RequestMapping("/<recurso>")`, `@Valid @RequestBody`.
7. Rota pública? Adicionar em `SecurityConfig.securityFilterChain` (`permitAll`). Caso contrário já exige auth.
8. Verificar: `./gradlew compileJava` (Windows: `.\gradlew.bat compileJava`) e testar via Swagger.
   Cuidado com dependência circular de beans (ver referência de armadilhas).

## Comandos

```powershell
# variáveis obrigatórias (sem elas o contexto não sobe)
$env:dbUrl="jdbc:postgresql://localhost:5432/openbudget"; $env:dbUser="postgres"; $env:dbPassword="..."
$env:JWT_SECRET="..."; $env:JWT_ISSUER="openbudget"
.\gradlew.bat bootRun        # rodar
.\gradlew.bat compileJava    # checagem rápida
.\gradlew.bat test           # só existe contextLoads (precisa de DB)
docker build -t openbudget . # imagem
```

## Convenção de commits

`[feat] - descrição em português` · `[fix] - ...` (branch única `master`).

## Referências (leia sob demanda)

- [references/database.md](references/database.md) — tabelas, colunas, relacionamentos, ER, enums, config de datasource.
- [references/features-and-api.md](references/features-and-api.md) — endpoints, autenticação JWT/cookie, recorrências e algoritmo de projeção.
- [references/known-issues.md](references/known-issues.md) — bugs, débitos técnicos e armadilhas. **Consulte antes de mexer em auth, recorrência, projeção ou categoria.**
