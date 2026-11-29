# Armadilhas, Bugs & Débito Técnico — OpenBudget

Levantado na análise do commit `7335fc5`. Ao corrigir um item, **remova-o daqui** (mantenha a skill fiel ao código).

## 🔴 Segurança / integridade

| # | Onde | Problema | Correção sugerida |
|---|---|---|---|
| S2 | `AuthService.buildAcessCookie` | `secure(false)` | parametrizar por profile/env |

## 🟠 Bugs funcionais

| # | Onde | Problema |
|---|---|---|
| B3 | `Transaction.type` sem `@Enumerated(EnumType.STRING)` | gravado como ORDINAL (inconsistente com `recurrences.type`). Mudar exige migrar dados existentes |
| B7 | `createRecurrence` | lista `recurrence.getTransactions()` em memória não recebe as transações geradas → resposta do POST pode vir com `transactions: []` |
| B8 | `CategoryService.findByUser` | lança `RuntimeException("Category not found")` em vez de `EntityNotFoundException` |
| B9 | `UserService.createUser` | e-mail duplicado → `RuntimeException` (sem 409) |
| B10 | Recorrência | sem job `@Scheduled`; `nextExecutionDate` calculado mas nunca usado |

## 🟡 Débito técnico / estilo

- Imports mortos: `org.springframework.cglib.core.Local` (RecurrenceService, RecurrenceResponseDTO), `java.lang.reflect.Array`/`BCryptPasswordEncoder` em `SecurityConfig`, `Pattern` em `LoginRequestDTO`, etc.
- `show-sql=true` em `application.properties` não é propriedade válida (correto: `spring.jpa.show-sql=true`).
- `refresh-token-expiration` configurado mas não implementado.
- `UserController` usa `@Autowired` em campo (resto do projeto usa construtor).
- `;` soltos após métodos (`RecurrenceController.getRecurrence`).
- `LoginResponseDTO` não é usado (token vai no cookie).
- Mappers dependem de `CategoryService` (lookup em banco dentro do mapper) — acoplamento; mantenha o padrão por consistência ou refatore tudo junto.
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
