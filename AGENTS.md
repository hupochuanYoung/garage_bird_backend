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

## Database

- Use PostgreSQL.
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