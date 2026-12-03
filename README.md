# EventIF — Sistema de Gestão de Eventos Acadêmicos

Sistema web server-side (SSR) para divulgação, gerenciamento de eventos acadêmicos, inscrição em atividades, controle de presença e emissão de certificados no âmbito do IFCE.

---

## Integrantes e Vídeo Explicativo

- **Integrantes da equipe:**
  - _[Preencher com o nome completo dos integrantes]_
- **Vídeo explicativo:** _[Preencher com o link do vídeo]_

---

## Tecnologias Utilizadas

- **Java 21**
- **Spring Boot 3.5.0** (Spring Web / Spring MVC)
- **Spring Security 6** (autenticação por e-mail/senha com BCrypt e autorização por perfis)
- **Thymeleaf** (`thymeleaf-extras-springsecurity6`)
- **Spring Data JPA (Hibernate)**
- **Bean Validation (Jakarta Validation)**
- **Bootstrap 5.3** e **Bootstrap Icons** (via CDN)
- **PostgreSQL 16** (produção/desenvolvimento) e **H2 Database** (testes automatizados)
- **JUnit 5 + Mockito + Spring MockMvc** (testes unitários e de integração)
- **Docker** e **Docker Compose**

---

## Pré-requisitos

### Opção A — Execução com Docker (recomendada)
- Docker Engine 24+ / Docker Desktop
- Docker Compose v2+ (`docker compose`)

### Opção B — Execução local sem Docker
- JDK 21
- Maven Wrapper (`./mvnw` incluso no projeto)
- PostgreSQL 16 em execução na porta `5432`

---

## Como Executar o Projeto

### 1. Subindo com Docker Compose

Na raiz do projeto, execute:

```bash
docker compose up --build
```

A aplicação estará disponível em:

- **URL:** `http://localhost:8080`

Para encerrar os containers e remover os volumes (resetar o banco de dados):

```bash
docker compose down -v
```

### 2. Execução Manual sem Docker

1. Crie o banco de dados no PostgreSQL:
   ```sql
   CREATE DATABASE eventif;
   CREATE USER eventif WITH PASSWORD 'eventif123';
   GRANT ALL PRIVILEGES ON DATABASE eventif TO eventif;
   ```
2. Inicie a aplicação utilizando o Maven Wrapper:
   ```bash
   ./mvnw spring-boot:run
   ```
3. Acesse `http://localhost:8080`.

---

## Variáveis de Ambiente

| Variável | Descrição | Valor Padrão |
|---|---|---|
| `POSTGRES_DB` | Nome do banco de dados PostgreSQL | `eventif` |
| `POSTGRES_USER` | Usuário do banco de dados | `eventif` |
| `POSTGRES_PASSWORD` | Senha do banco de dados | `eventif123` |
| `SPRING_DATASOURCE_URL` | URL JDBC de conexão ao PostgreSQL | `jdbc:postgresql://localhost:5432/eventif` (no Docker: `jdbc:postgresql://db:5432/eventif`) |
| `SPRING_DATASOURCE_USERNAME` | Usuário JDBC usado pela aplicação | `eventif` |
| `SPRING_DATASOURCE_PASSWORD` | Senha JDBC usada pela aplicação | `eventif123` |
| `SPRING_PROFILES_ACTIVE` | Profile ativo no Spring Boot | Padrão (`default`); no Docker usa `docker` |

---

## Usuários de Teste Pré-cadastrados

Na primeira inicialização (quando o banco está vazio), a classe `DataInitializer` cria automaticamente os perfis, categorias, eventos de demonstração e os seguintes usuários:

| Perfil | E-mail | Senha | Descrição |
|---|---|---|---|
| Administrador (`ROLE_ADMIN`) | `admin@eventif.edu.br` | `admin123` | Gerencia categorias e concede/revoga perfil de organizador |
| Organizador 1 (`ROLE_ORGANIZADOR`) | `organizador@eventif.edu.br` | `org123` | Possui 1 evento `PUBLICADO` futuro e 1 evento `ENCERRADO` |
| Organizador 2 (`ROLE_ORGANIZADOR`) | `organizador2@eventif.edu.br` | `org123` | Possui 1 evento `PUBLICADO` futuro (útil para validar proteção HTTP 403 entre organizadores) |
| Participante (`ROLE_PARTICIPANTE`) | `participante@eventif.edu.br` | `part123` | Possui 1 inscrição com presença confirmada no evento encerrado (pronto para emissão de certificado) |

---

## Arquitetura e Estrutura de Pacotes

O projeto segue arquitetura estrita em camadas (`Controller -> Service -> Repository`), mantendo os Controllers livres de regras de negócio e sem acesso direto a repositórios:

```text
br.edu.ifce.eventif
├── config        # Configurações de segurança (SecurityConfig) e carga inicial idempotente (DataInitializer)
├── controller    # Controllers Spring MVC (PublicController, AuthController, ParticipanteController, OrganizadorController, AdminController, ErrorPageController)
├── dto           # Objetos de transferência e validação de formulários e detalhes públicos/certificado
├── exception     # Exceção de domínio (BusinessException) e tratamento global (@ControllerAdvice em GlobalExceptionHandler)
├── model         # 6 Entidades JPA (Usuario, Perfil, Categoria, Evento, Atividade, Inscricao) e 2 Enums (StatusEvento, TipoAtividade)
├── repository    # Interfaces Spring Data JPA com consultas derivadas, paginadas e auxiliares
├── security      # CustomUserDetails e CustomUserDetailsService (autenticação por e-mail)
└── service       # Regras de negócio, validações de propriedade no servidor e geração de dados de certificado
```

> **Observação:** `Certificado` não é uma entidade persistida; ele é gerado dinamicamente em `InscricaoService` a partir de eventos com status `ENCERRADO` e inscrições com `presente = true`, exibido em página formatada para impressão (`@media print`).

---

## Funcionalidades Extras e Testes Automatizados

### Extras Implementados
- **EX02 — Bloqueio de conflito de horários:** impede a inscrição de um participante em atividades cujos horários se sobreponham (`nova.inicio < existente.fim && nova.fim > existente.inicio`).
- **EX04 — Testes unitários com JUnit 5 e Mockito:** cobertura da camada `service` (`EventoServiceTest` e `InscricaoServiceTest`) validando as regras `RN02`, `RN03`, `RN04`, `RN05`, `RN06`, `RN07`, `RS05`, `RS06` e `EX02`, além de testes de persistência (`@DataJpaTest`) e integração web (`MockMvc`).

### Status da Entrega (O que foi implementado / pendências)
- **Requisitos obrigatórios:** todos os 14 requisitos funcionais (`RF01`–`RF14`), 7 regras de negócio (`RN01`–`RN07`), 7 requisitos de segurança (`RS01`–`RS07`), requisitos de interface (`RI01`–`RI03`) e requisitos técnicos (`RT01`–`RT05`) estão implementados e testados.
- **Extras opcionais:** implementados `EX02` e `EX04` (atingindo o teto de `+1,0` ponto). Os extras `EX01` (lista de espera) e `EX03` (geração direta de PDF binário no servidor) não foram adotados; a emissão de certificado utiliza página imprimível via `@media print` / `window.print()` conforme `RF14`.
- **Antes da submissão final:** preencher os nomes dos integrantes e o link do vídeo explicativo na seção inicial deste arquivo.

### Executando os Testes

Os testes utilizam banco H2 em memória (`profile = test`), sem necessidade de PostgreSQL ativo:

```bash
./mvnw test
```
