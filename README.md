# Audit Logging with JPA Entity Listeners

A Java 17 / Hibernate 6 project that automatically records **who** created, changed or deleted
a record and **when**, using JPA entity listeners and lifecycle callbacks.
The business classes (`Product`, `Customer`) contain no audit code at all.

All files are in ONE flat folder, so it can be uploaded or copied anywhere without a folder tree.

## Requirements
- JDK 17 or newer
- Maven 3.8+ (or open `pom.xml` in IntelliJ / Eclipse / VS Code)

No database installation is needed: the project uses an in-memory H2 database.

## How to run
```
mvn compile exec:java                          # demo: prints the audit trail
mvn compile exec:java -Drun.class=AuditCheck   # self-check: prints PASS / FAIL for every check
```
In an IDE you can also just run `Main.java` or `AuditCheck.java` after importing the Maven project.

## Files
| File | Purpose |
|---|---|
| `AuditableEntity.java` | Base class with `@EntityListeners`; adds createdBy / createdAt / updatedBy / updatedAt |
| `AuditListener.java` | The listener: `@PrePersist`, `@PreUpdate`, `@PreRemove`, `@PostPersist`, `@PostUpdate`, `@PostRemove` |
| `AuditLog.java` | Entity that stores the audit records |
| `AuditAction.java` | Enum: CREATE, UPDATE, DELETE |
| `UserContext.java` | `ThreadLocal` that holds the current user |
| `Product.java`, `Customer.java` | Sample business entities |
| `GenericRepository.java`, `AuditLogRepository.java` | Database access |
| `JpaUtil.java` | Hibernate configuration (tables are created automatically) |
| `Main.java` | Demo |
| `AuditCheck.java` | Verifies that audit rows are written |
| `pom.xml` | Maven build file |

## Requirement checklist
| Requirement | Where |
|---|---|
| Entity with `@EntityListeners` | `AuditableEntity` (a `@MappedSuperclass`); `Product` and `Customer` inherit the listener |
| `@PrePersist`, `@PreUpdate`, `@PreRemove` callbacks | `AuditListener` |
| `AuditLog` entity (entity name, id, action, timestamp, user) | `AuditLog.java` |
| `ThreadLocal` for the current user | `UserContext.java` |
| Hibernate creates the tables, audit rows verified | `hibernate.hbm2ddl.auto=create` in `JpaUtil.java`; checked by `AuditCheck.java` |

## How it works
1. Code sets the user once: `UserContext.setCurrentUser("alice")`.
2. A repository saves / updates / deletes an entity as normal.
3. Hibernate calls the listener automatically:
   - **Pre callbacks** fill `createdBy / createdAt / updatedBy / updatedAt` on the entity.
   - **Post callbacks** insert an `AuditLog` row (the generated ID is only known after the SQL ran).
4. The audit table can be read with `AuditLogRepository`.

### Design notes
- `AuditLog` does not extend `AuditableEntity`, otherwise saving a log row would trigger the listener again.
- The audit row is saved with its own `EntityManager` and transaction, because the JPA specification
  advises against using the active persistence context inside a callback.
  Trade-off: the audit row stays even if the business transaction rolls back afterwards.
- If no user is set, `SYSTEM` is used. Call `UserContext.clear()` when a request/thread finishes.
- To audit a new entity: `extends AuditableEntity`, implement `auditSummary()`, and add it in `JpaUtil`.
