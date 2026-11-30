# Regras do Projeto EventIF
- Sempre leia `docs/SPEC.md` antes de criar ou alterar código.
- Stack fixa: Java 21, Spring Boot 3.x, Thymeleaf (SSR), Spring Data JPA, Spring Security 6, PostgreSQL.
- Nunca coloque regras de negócio ou chamadas de Repository dentro de Controllers.
- Toda validação de propriedade (Organizador/Participante) deve ocorrer na camada Service no servidor.
- Use sempre `java.time` (`LocalDate`, `LocalDateTime`) e Bootstrap 5 via CDN.
