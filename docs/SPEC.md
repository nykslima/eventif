# Especificação Técnica — EventIF (Spring Boot 3 + Thymeleaf)

## 1. Restrições Arquiteturais Obrigatórias
- Stack: Java 21, Spring Boot 3.x, Spring MVC + Thymeleaf (SSR puro, proibido React/SPA), Spring Data JPA (Hibernate), Spring Security 6, PostgreSQL (H2 apenas em testes), Bootstrap 5 via CDN.
- Arquitetura estrita em camadas: Controller -> Service -> Repository. Controllers NÃO contêm regras de negócio nem acessam Repositories diretamente.
- Código limpo, idiomático e fácil de explicar em arguição oral (evitar abstrações desnecessárias).
- Todas as datas usam `java.time` (`LocalDate` para Evento, `LocalDateTime` para Atividade e Inscricao).
- Mensagens de feedback ao usuário via `RedirectAttributes` (flash attributes: `sucesso` e `erro`).

## 2. Modelo de Domínio (6 Entidades + 2 Enums)
Enums com `@Enumerated(EnumType.STRING)`:
- `StatusEvento`: `RASCUNHO`, `PUBLICADO`, `ENCERRADO`
- `TipoAtividade`: `PALESTRA`, `MINICURSO`, `OFICINA`

Entidades JPA:
1. `Usuario`: `id`, `nome`, `email` (unique), `senha` (BCrypt), `ativo` (boolean, default true). `@ManyToMany(fetch = FetchType.EAGER)` com `Perfil` (tabela `usuario_perfil`).
2. `Perfil`: `id`, `nome` (unique: `ROLE_PARTICIPANTE`, `ROLE_ORGANIZADOR`, `ROLE_ADMIN`). `@ManyToMany(mappedBy = "perfis")` com `Usuario`.
3. `Categoria`: `id`, `nome` (unique). `@OneToMany(mappedBy = "categoria")` com `Evento`.
4. `Evento`: `id`, `titulo`, `descricao`, `local`, `dataInicio` (`LocalDate`), `dataFim` (`LocalDate`), `status` (`StatusEvento`, default `RASCUNHO`). `@ManyToOne Categoria`, `@ManyToOne Usuario` (organizador), `@OneToMany(mappedBy = "evento", cascade = CascadeType.ALL)` `Atividade`.
5. `Atividade`: `id`, `titulo`, `tipo` (`TipoAtividade`), `ministrante`, `inicio` (`LocalDateTime`), `fim` (`LocalDateTime`), `cargaHoraria` (`Integer`, em horas, > 0), `vagas` (`Integer`, > 0). `@ManyToOne Evento`, `@OneToMany(mappedBy = "atividade")` `Inscricao`.
6. `Inscricao`: `id`, `dataHora` (`LocalDateTime`), `presente` (`boolean`, default false). `@ManyToOne Usuario`, `@ManyToOne Atividade`. Constraint única de banco: `@UniqueConstraint(columnNames = {"usuario_id", "atividade_id"})`.
- Certificado NÃO é entidade: é uma view gerada dinamicamente para eventos `ENCERRADO` a partir das inscrições com presença (`presente = true`).

## 3. Segurança (Spring Security 6)
- `SecurityFilterChain` + `BCryptPasswordEncoder` + `UserDetailsService` buscando por `email`.
- Login customizado em `/login` (`usernameParameter("email")`), logout via POST em `/logout`.
- Regras por URL:
  - Público (`permitAll`): `/`, `/eventos/**`, `/cadastro`, `/login`, `/css/**`, `/js/**`, `/error`
  - `/participante/**`: `hasRole("PARTICIPANTE")`
  - `/organizador/**`: `hasRole("ORGANIZADOR")`
  - `/admin/**`: `hasRole("ADMIN")`
  - Qualquer outra rota: `authenticated()`
- Proteção por dono do recurso (NO SERVIDOR):
  - Organizador só pode editar/excluir/publicar/encerrar eventos, gerenciar atividades e registrar presença se `evento.getOrganizador().getId().equals(usuarioLogado.getId())`. Caso contrário, lançar `org.springframework.security.access.AccessDeniedException` (deve retornar HTTP 403 com página `error/403.html`).
  - Participante só vê e cancela as próprias inscrições e gera os próprios certificados. O usuário SEMPRE vem do `Authentication` da sessão, NUNCA de parâmetro do formulário/URL.
- Menus condicionais no layout usando `sec:authorize="hasRole(...)"`, `isAnonymous()`, `isAuthenticated()`.

## 4. Requisitos Funcionais e Mapa de Rotas
### Público
- `GET /` — Lista eventos `PUBLICADO`, paginada (`Page<Evento>`), com filtro opcional `?categoriaId=` (RF09, RT02).
- `GET /eventos/{id}` — Detalhes do evento, lista de atividades e cálculo de vagas restantes (`vagas - totalInscritos`) (RF10).
- `GET/POST /cadastro` — Cria usuário com `ROLE_PARTICIPANTE` (RF01).
- `GET /login` — Formulário próprio de login (RF02).

### Participante (`/participante/**`)
- `POST /participante/atividades/{atividadeId}/inscrever` — Realiza inscrição (RF11).
- `POST /participante/inscricoes/{inscricaoId}/cancelar` — Cancela inscrição própria (RF12).
- `GET /participante/inscricoes` — Lista "Minhas inscrições" indicando status do evento, presença e botão de certificado quando elegível (RF13).
- `GET /participante/certificados/evento/{eventoId}` — Página imprimível (`@media print` + botão `window.print()`) com nome do participante, dados do evento, lista de atividades com presença e soma da carga horária total (RF14).

### Organizador (`/organizador/**`)
- `GET /organizador/eventos` — Lista apenas eventos do organizador logado (RF05).
- `GET/POST /organizador/eventos/novo` e `GET/POST /organizador/eventos/{id}/editar` e `POST /organizador/eventos/{id}/excluir` — CRUD de eventos próprios; evento nasce em `RASCUNHO` (RF05).
- `POST /organizador/eventos/{id}/publicar` e `POST /organizador/eventos/{id}/encerrar` — Transições de status (RF06).
- `GET /organizador/eventos/{eventoId}/atividades` + criar/editar/excluir atividade do próprio evento (RF07).
- `GET /organizador/atividades/{atividadeId}/inscritos` e `POST /organizador/atividades/{atividadeId}/presencas` — Lista inscritos com checkboxes e salva presenças em lote (RF08).

### Admin (`/admin/**`)
- `GET /admin/categorias` + criar/editar/excluir categoria (RF03).
- `GET /admin/usuarios` + `POST /admin/usuarios/{id}/toggle-organizador` — Concede ou retira `ROLE_ORGANIZADOR` do usuário (RF04).

## 5. Regras de Negócio (Camada Service — lançar `BusinessException` com mensagem clara)
- **RN01**: Email de usuário único.
- **RN02**: Evento: `dataFim >= dataInicio`. Atividade: `fim > inicio` e ambos dentro do intervalo `[evento.dataInicio, evento.dataFim]`.
- **RN03**: Inscrição permitida somente em atividade de evento com status `PUBLICADO`.
- **RN04**: Participante não pode se inscrever duas vezes na mesma atividade.
- **RN05**: Bloquear inscrição quando vagas restantes == 0.
- **RN06**: Cancelamento permitido somente se `LocalDateTime.now().isBefore(atividade.getInicio())`.
- **RN07**: Certificado só pode ser acessado se o evento estiver `ENCERRADO` e o participante possuir `presente == true` em pelo menos 1 atividade daquele evento.

## 6. Extras Obrigatórios para Este Projeto (Teto +1,0 ponto)
- **EX02**: Impedir inscrição em atividades com horários sobrepostos para o mesmo participante (`nova.inicio < existente.fim && nova.fim > existente.inicio`).
- **EX04**: Testes unitários com JUnit 5 + Mockito na camada `service` validando pelo menos 5 regras de negócio (RN02, RN04, RN05, RN06, RN07 e EX02).

## 7. Carga Inicial de Dados (`DataInitializer` idempotente)
Executar na subida (`CommandLineRunner`) apenas se o banco estiver vazio:
- Perfis: `ROLE_PARTICIPANTE`, `ROLE_ORGANIZADOR`, `ROLE_ADMIN`.
- Usuários (senha com BCrypt):
  - Admin: `admin@eventif.edu.br` / `admin123` (`ROLE_ADMIN`)
  - Organizador 1: `organizador@eventif.edu.br` / `org123` (`ROLE_ORGANIZADOR`)
  - Organizador 2: `organizador2@eventif.edu.br` / `org123` (`ROLE_ORGANIZADOR`) — essencial para testar HTTP 403 trocando ID na URL
  - Participante: `participante@eventif.edu.br` / `part123` (`ROLE_PARTICIPANTE`)
- 2 Categorias: `Tecnologia` e `Ciência e Inovação`.
- 2 Eventos `PUBLICADO` com atividades futuras (pertencentes a Organizador 1 e Organizador 2) + 1 Evento `ENCERRADO` com 2 atividades e 1 inscrição com `presente = true` para `participante@eventif.edu.br` (para demonstração imediata do certificado).
