package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@ActiveProfiles("test")
class DomainPersistenceTest {

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private AtividadeRepository atividadeRepository;

    @Autowired
    private InscricaoRepository inscricaoRepository;

    @Test
    void devePersistirValoresPadraoERelacionamentos() {
        Perfil perfil = perfilRepository.save(new Perfil("ROLE_ORGANIZADOR"));
        Usuario organizador = new Usuario("Organizador", "org@eventif.edu.br", "hash");
        organizador.getPerfis().add(perfil);
        organizador = usuarioRepository.saveAndFlush(organizador);

        assertThat(organizador.isAtivo()).isTrue();
        assertThat(usuarioRepository.findByEmail("org@eventif.edu.br"))
                .isPresent()
                .get()
                .satisfies(u -> assertThat(u.getPerfis()).extracting(Perfil::getNome).containsExactly("ROLE_ORGANIZADOR"));

        Categoria categoria = categoriaRepository.save(new Categoria("Tecnologia"));

        Evento evento = new Evento();
        evento.setTitulo("Semana de Tecnologia");
        evento.setDescricao("Evento acadêmico");
        evento.setLocal("Auditório Central");
        evento.setDataInicio(LocalDate.of(2026, 12, 10));
        evento.setDataFim(LocalDate.of(2026, 12, 12));
        evento.setCategoria(categoria);
        evento.setOrganizador(organizador);

        assertThat(evento.getStatus()).isEqualTo(StatusEvento.RASCUNHO);

        Atividade atividade = new Atividade();
        atividade.setTitulo("Spring Boot na Prática");
        atividade.setTipo(TipoAtividade.MINICURSO);
        atividade.setMinistrante("Prof. Silva");
        atividade.setInicio(LocalDateTime.of(2026, 12, 10, 14, 0));
        atividade.setFim(LocalDateTime.of(2026, 12, 10, 18, 0));
        atividade.setCargaHoraria(4);
        atividade.setVagas(30);
        atividade.setEvento(evento);
        evento.getAtividades().add(atividade);

        evento = eventoRepository.saveAndFlush(evento);

        assertThat(evento.getId()).isNotNull();
        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId())).hasSize(1);

        Usuario participante = usuarioRepository.save(new Usuario("Participante", "part@eventif.edu.br", "hash"));
        Inscricao inscricao = inscricaoRepository.saveAndFlush(new Inscricao(participante, evento.getAtividades().getFirst()));

        assertThat(inscricao.isPresente()).isFalse();
        assertThat(inscricao.getDataHora()).isNotNull();
    }

    @Test
    void deveImpedirInscricaoDuplicadaPorConstraintUnica() {
        Usuario usuario = usuarioRepository.save(new Usuario("Maria", "maria@eventif.edu.br", "hash"));
        Categoria categoria = categoriaRepository.save(new Categoria("Ciência"));
        Evento evento = criarEvento("Simpósio", StatusEvento.PUBLICADO, categoria, usuario, LocalDate.of(2026, 12, 1));
        Atividade atividade = criarAtividade("Palestra Abertura", evento,
                LocalDateTime.of(2026, 12, 1, 9, 0),
                LocalDateTime.of(2026, 12, 1, 11, 0));

        inscricaoRepository.saveAndFlush(new Inscricao(usuario, atividade));

        assertThrows(DataIntegrityViolationException.class, () ->
                inscricaoRepository.saveAndFlush(new Inscricao(usuario, atividade))
        );
    }

    @Test
    void deveExecutarConsultasPaginadasEAuxiliares() {
        Usuario org1 = usuarioRepository.save(new Usuario("Org 1", "org1@eventif.edu.br", "hash"));
        Usuario org2 = usuarioRepository.save(new Usuario("Org 2", "org2@eventif.edu.br", "hash"));
        Usuario part = usuarioRepository.save(new Usuario("Aluno", "aluno@eventif.edu.br", "hash"));

        Categoria tech = categoriaRepository.save(new Categoria("Tecnologia"));
        Categoria ciencia = categoriaRepository.save(new Categoria("Ciência e Inovação"));

        Evento ev1 = criarEvento("Evento Tech 1", StatusEvento.PUBLICADO, tech, org1, LocalDate.of(2026, 12, 5));
        Evento ev2 = criarEvento("Evento Tech 2", StatusEvento.PUBLICADO, tech, org1, LocalDate.of(2026, 12, 15));
        criarEvento("Evento Ciência", StatusEvento.PUBLICADO, ciencia, org2, LocalDate.of(2026, 12, 20));
        criarEvento("Evento Rascunho", StatusEvento.RASCUNHO, tech, org1, LocalDate.of(2026, 12, 25));

        Page<Evento> publicados = eventoRepository.findByStatus(StatusEvento.PUBLICADO, PageRequest.of(0, 2));
        assertThat(publicados.getTotalElements()).isEqualTo(3);
        assertThat(publicados.getContent()).hasSize(2);

        Page<Evento> publicadosTech = eventoRepository.findByStatusAndCategoriaId(
                StatusEvento.PUBLICADO, tech.getId(), PageRequest.of(0, 10));
        assertThat(publicadosTech.getTotalElements()).isEqualTo(2);

        List<Evento> eventosOrg1 = eventoRepository.findByOrganizadorIdOrderByDataInicioDesc(org1.getId());
        assertThat(eventosOrg1).extracting(Evento::getTitulo)
                .containsExactly("Evento Rascunho", "Evento Tech 2", "Evento Tech 1");

        Atividade atv1 = criarAtividade("Oficina Java", ev1,
                LocalDateTime.of(2026, 12, 5, 10, 0),
                LocalDateTime.of(2026, 12, 5, 12, 0));
        criarAtividade("Oficina Spring", ev2,
                LocalDateTime.of(2026, 12, 15, 10, 0),
                LocalDateTime.of(2026, 12, 15, 12, 0));

        Inscricao inscricao = new Inscricao(part, atv1);
        inscricao.setPresente(true);
        inscricaoRepository.saveAndFlush(inscricao);

        assertThat(inscricaoRepository.countByAtividadeId(atv1.getId())).isEqualTo(1L);
        assertThat(inscricaoRepository.existsByUsuarioIdAndAtividadeId(part.getId(), atv1.getId())).isTrue();
        assertThat(inscricaoRepository.existsByUsuarioIdAndAtividadeEventoIdAndPresenteTrue(part.getId(), ev1.getId())).isTrue();
        assertThat(inscricaoRepository.findByUsuarioIdAndAtividadeEventoIdAndPresenteTrue(part.getId(), ev1.getId())).hasSize(1);

        assertThat(inscricaoRepository.existsConflitoHorario(
                part.getId(),
                LocalDateTime.of(2026, 12, 5, 11, 0),
                LocalDateTime.of(2026, 12, 5, 13, 0)
        )).isTrue();

        assertThat(inscricaoRepository.existsConflitoHorario(
                part.getId(),
                LocalDateTime.of(2026, 12, 5, 12, 0),
                LocalDateTime.of(2026, 12, 5, 14, 0)
        )).isFalse();
    }

    private Evento criarEvento(String titulo, StatusEvento status, Categoria categoria, Usuario organizador, LocalDate data) {
        Evento evento = new Evento();
        evento.setTitulo(titulo);
        evento.setDescricao("Descrição de " + titulo);
        evento.setLocal("Campus IFCE");
        evento.setDataInicio(data);
        evento.setDataFim(data.plusDays(1));
        evento.setStatus(status);
        evento.setCategoria(categoria);
        evento.setOrganizador(organizador);
        return eventoRepository.save(evento);
    }

    private Atividade criarAtividade(String titulo, Evento evento, LocalDateTime inicio, LocalDateTime fim) {
        Atividade atividade = new Atividade();
        atividade.setTitulo(titulo);
        atividade.setTipo(TipoAtividade.OFICINA);
        atividade.setMinistrante("Docente IFCE");
        atividade.setInicio(inicio);
        atividade.setFim(fim);
        atividade.setCargaHoraria(2);
        atividade.setVagas(20);
        atividade.setEvento(evento);
        return atividadeRepository.save(atividade);
    }
}
