# Garage Bird Backend

## Technology Stack

- Java 17
- Spring Boot
- Spring Data JPA
- PostgreSQL
- Flyway
- Maven
- Java Records for DTOs

## Project Principles

- The project is currently under development.
- No backward compatibility is required.
- Do not implement SMS or notification modules.
- Prefer simple, maintainable solutions.
- Give newly constructed objects and arrays descriptive variable names, such as `User user = new User()` or `byte[] tokenBytes = new byte[32]`. Avoid single-letter names for these variables.
- Avoid unnecessary abstractions and overengineering.
- Preserve database integrity and tenant isolation.

## API Design

- Design APIs around business use cases and aggregates,
  not individual database tables.
- Minimize the number of endpoints.
- Avoid exposing JPA entities directly.
- Reuse DTOs for requests and responses whenever reasonable.
- Do not create separate CreateDTO and UpdateDTO
  unless their business structures are different.
- Use nested records for simple child structures.
- Protect server-managed fields from client modification.
- Validate business state transitions in the service layer.
- Use transactional operations for aggregate updates.

## Layering and file ownership

- Extend the existing controller, aggregate service and repository first. Add a file only for a distinct responsibility that cannot reasonably fit an existing owner.
- Keep HTTP routes and authorization declarations in the controller that owns the resource. Do not introduce a cross-resource controller or service for individual operations such as soft deletion.
- Keep transaction boundaries, eligibility rules and conflict decisions in the owning service. Reuse Preconditions for shared input and batch checks.
- Put all application SQL, JPQL, native queries, JDBC and persistence access in repositories. Controllers, services and aspects must not construct or execute query strings directly. Keep DDL and fixtures in database scripts.
- For soft deletes, lock the garage and visible targets in deterministic order, validate the entire batch, then set only the requested records' deleted_at. Preserve lifecycle states, children, audit history and idempotency keys.
- Extend existing module tests before creating operation-specific test classes.

## Database

- Use PostgreSQL.
- Give every table a database-generated bigint identity primary key named id. Mark it explicitly in the ER diagram and map JPA entity IDs as Long with @Id and GenerationType.IDENTITY.
- Map each entity-backed staff DTO’s own Long id, including nested rows. Never assign caller-supplied primary keys on insert. Keep existing line IDs usable for updates. Preserve public and historical quote contracts, and do not invent IDs for commands, snapshots or aggregate wrappers.
- Manage database schema through Flyway.
- Keep database constraints and foreign keys.
- Breaking schema changes are allowed during development.

## Documentation

- Keep API specifications synchronized with implementation.
- Document all endpoints and their request/response DTOs.
- Remove obsolete DTOs, endpoints and enums after refactoring.

## Git

- Work on a dedicated refactoring branch.
- Do not push or merge without explicit approval.
- Do not overwrite unrelated user changes.