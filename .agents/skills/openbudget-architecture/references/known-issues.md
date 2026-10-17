# Armadilhas, Bugs & Débito Técnico — OpenBudget

Levantado na análise do commit `7335fc5`. Ao corrigir um item, **remova-o daqui** (mantenha a skill fiel ao código).

## 🔴 Segurança / integridade

| # | Onde | Problema | Correção sugerida |
|---|---|---|---|
| S1 | `TransactionService.createTransaction` / `updateTransaction` | `recurrencesRepository.findById(...)` **sem escopo de usuário** → dá pra vincular transação à recorrência de outro usuário | `findByIdAndUser_Id(id, user.getId())` |
| S2 | `AuthService.buildAcessCookie` | `secure(false)` | parametrizar por profile/env |
| S3 | `GlobalExceptionHandler` vazio | `RuntimeException` vira erro genérico; como `/error` não está em `permitAll`, erros podem chegar como **401/403** em vez de 400/404/409 | implementar handlers (`MethodArgumentNotValidException`, `EntityNotFoundException`, `RuntimeException`) e/ou liberar `/error` |
| S4 | `User.getUsername()` | retorna `""` em vez do e-mail | `return email;` |

## 🟠 Bugs funcionais

| # | Onde | Problema |
|---|---|---|
| B2 | `Category.name` `unique = true` | unicidade **global**: dois usuários não podem ter categoria com mesmo nome. Deveria ser `@UniqueConstraint(columnNames = {"name","user_id"})` |
| B3 | `Transaction.type` sem `@Enumerated(EnumType.STRING)` | gravado como ORDINAL (inconsistente com `recurrences.type`). Mudar exige migrar dados existentes |
| B4 | `TransactionService.getUserCurrentBalance` | chama `...TransactionDateBetween(user, null, now)` — `null` em `Between` não funciona como "sem limite" |
| B5 | `generateProjection` | saldo zera a cada mês; saldo inicial descartado (ver features-and-api.md). Confirmar com o dono se é intencional antes de "corrigir" |
| B6 | `TransactionController.updateTransaction` | `@Valid` está no `@PathVariable`, não no `@RequestBody` → body do PUT **não é validado** |
| B7 | `createRecurrence` | lista `recurrence.getTransactions()` em memória não recebe as transações geradas → resposta do POST pode vir com `transactions: []` |
| B8 | `CategoryService.findByUser` | lança `RuntimeException("Category not found")` em vez de `EntityNotFoundException` |
| B9 | `UserService.createUser` | e-mail duplicado → `RuntimeException` (sem 409) |
| B10 | Recorrência | sem job `@Scheduled`; `nextExecutionDate` calculado mas nunca usado |

## 🟡 Débito técnico / estilo

- `TransactionRepository.id(UUID)` — método derivado acidental; remover.
- Imports mortos: `org.springframework.cglib.core.Local` (RecurrenceService, RecurrenceResponseDTO), `java.lang.reflect.Array`/`BCryptPasswordEncoder` em `SecurityConfig`, `Pattern` em `LoginRequestDTO`, etc.
- `show-sql=true` em `application.properties` não é propriedade válida (correto: `spring.jpa.show-sql=true`).
- `refresh-token-expiration` configurado mas não implementado.
- `UserController` usa `@Autowired` em campo (resto do projeto usa construtor).
- `TransactionService.java` tem todo o conteúdo indentado com 4 espaços extras.
- `;` soltos após métodos (`RecurrenceController.getRecurrence`, `TransactionService.sumTransactions`).
- `LoginResponseDTO` não é usado (token vai no cookie).
- `RecurrenceResponseDTO` não expõe `frequency` nem `occurrences`.
- Mappers dependem de `CategoryService` (lookup em banco dentro do mapper) — acoplamento; mantenha o padrão por consistência ou refatore tudo junto.
- Testes: apenas `contextLoads` (exige banco real). Sem testes unitários/integração; sem Testcontainers.
- `README.md` praticamente vazio.

## ⚠️ Armadilhas ao editar

- **Dependência circular de beans**: grafo atual
  `RecurrenceService → TransactionService → CategoryService → AuthService` e
  `RecurrenceMapper → TransactionMapper → CategoryService`.
  **Nunca** faça `TransactionService`/`CategoryService`/`AuthService` depender de `RecurrenceService`/`RecurrenceMapper`
  (Spring Boot proíbe ciclos por padrão → app não sobe).
- **`@AllArgsConstructor` + campo `@Value`** = o campo entra no construtor e quebra a injeção. Use `@RequiredArgsConstructor`.
- **Typos são contrato** (cookie `acessToken`, chave `api.sercurity.token.issuer`, colunas `last_occurence`/`ocurrences`).
  Renomear coluna com `ddl-auto=update` cria coluna nova e deixa a antiga `NOT NULL` órfã → inserts falham.
- **Barra final nas rotas**: ao criar endpoint siga `@PostMapping("/")`; ao liberar rota em `SecurityConfig`, use o path exato.
- **Switch exaustivo de `TransactionFrequency`** em `Recurrence.getEndDate`, `Recurrence.advanceNextExecutionDate`,
  `RecurrenceService.generateTransactions` — adicionar valor exige atualizar os três.
- `AuthService.getAutheticatedUser()` faz cast direto do principal; chamar fora de request autenticado → `ClassCastException`/NPE.
