package br.edu.ifce.eventif.web;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrganizadorIntegrationTest {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private AtividadeRepository atividadeRepository;

    @Autowired
    private InscricaoRepository inscricaoRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    @WithUserDetails("organizador@eventif.edu.br")
    void deveGerenciarCicloCompletoDeEventoEAtividadesEPresencas() throws Exception {
        mockMvc.perform(get("/organizador/eventos"))
                .andExpect(status().isOk())
                .andExpect(view().name("organizador/meus-eventos"))
                .andExpect(content().string(containsString("Semana de Engenharia de Software IFCE")))
                .andExpect(content().string(not(containsString("Simpósio de Ciência, Dados e Inovação"))));

        Categoria tech = categoriaRepository.findByNome("Tecnologia").orElseThrow();
        LocalDate inicio = LocalDate.now().plusDays(40);
        LocalDate fim = inicio.plusDays(2);

        mockMvc.perform(post("/organizador/eventos/novo")
                        .with(csrf())
                        .param("titulo", "Workshop Inválido")
                        .param("descricao", "Teste")
                        .param("local", "Campus")
                        .param("dataInicio", fim.toString())
                        .param("dataFim", inicio.toString())
                        .param("categoriaId", tech.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("organizador/evento-form"))
                .andExpect(model().attributeExists("erro"));

        mockMvc.perform(post("/organizador/eventos/novo")
                        .with(csrf())
                        .param("titulo", "Workshop Spring")
                        .param("descricao", "Evento prático de Spring Boot")
                        .param("local", "Laboratório 1")
                        .param("dataInicio", inicio.toString())
                        .param("dataFim", fim.toString())
                        .param("categoriaId", tech.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attributeExists("sucesso"));

        Evento criado = eventoRepository.findAll().stream()
                .filter(e -> "Workshop Spring".equals(e.getTitulo()))
                .findFirst()
                .orElseThrow();
        assertThat(criado.getStatus()).isEqualTo(StatusEvento.RASCUNHO);

        mockMvc.perform(post("/organizador/eventos/{id}/publicar", criado.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attributeExists("erro"));

        mockMvc.perform(post("/organizador/eventos/{eventoId}/atividades/salvar", criado.getId())
                        .with(csrf())
                        .param("titulo", "Atividade Fora do Período")
                        .param("tipo", "PALESTRA")
                        .param("ministrante", "Prof. Teste")
                        .param("inicio", inicio.minusDays(1).atTime(9, 0).format(DATE_TIME_FMT))
                        .param("fim", inicio.minusDays(1).atTime(11, 0).format(DATE_TIME_FMT))
                        .param("cargaHoraria", "2")
                        .param("vagas", "20"))
                .andExpect(status().isOk())
                .andExpect(view().name("organizador/atividades"))
                .andExpect(model().attributeExists("erro"));

        mockMvc.perform(post("/organizador/eventos/{eventoId}/atividades/salvar", criado.getId())
                        .with(csrf())
                        .param("titulo", "Palestra de Abertura")
                        .param("tipo", "PALESTRA")
                        .param("ministrante", "Prof. Lucas")
                        .param("inicio", inicio.atTime(9, 0).format(DATE_TIME_FMT))
                        .param("fim", inicio.atTime(11, 0).format(DATE_TIME_FMT))
                        .param("cargaHoraria", "2")
                        .param("vagas", "40"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizador/eventos/" + criado.getId() + "/atividades"))
                .andExpect(flash().attributeExists("sucesso"));

        Atividade atividade = atividadeRepository.findByEventoId(criado.getId()).getFirst();

        mockMvc.perform(post("/organizador/eventos/{id}/publicar", criado.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(eventoRepository.findById(criado.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusEvento.PUBLICADO);

        Usuario participante = usuarioRepository.findByEmail("participante@eventif.edu.br").orElseThrow();
        Inscricao inscricao = inscricaoRepository.saveAndFlush(new Inscricao(participante, atividade));

        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", atividade.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("organizador/inscritos"))
                .andExpect(content().string(containsString("participante@eventif.edu.br")));

        mockMvc.perform(post("/organizador/atividades/{id}/presencas", atividade.getId())
                        .with(csrf())
                        .param("inscricoesPresentesIds", inscricao.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizador/atividades/" + atividade.getId() + "/inscritos"))
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(inscricaoRepository.findById(inscricao.getId()).orElseThrow().isPresente()).isTrue();

        mockMvc.perform(post("/organizador/atividades/{id}/presencas", atividade.getId())
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(inscricaoRepository.findById(inscricao.getId()).orElseThrow().isPresente()).isFalse();

        mockMvc.perform(post("/organizador/eventos/{id}/excluir", criado.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        mockMvc.perform(post("/organizador/eventos/{id}/encerrar", criado.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(eventoRepository.findById(criado.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusEvento.ENCERRADO);
    }

    @Test
    @WithUserDetails("organizador@eventif.edu.br")
    void deveBloquearCom403AcessoAEventoOuAtividadeDeOutroOrganizador() throws Exception {
        Usuario outroOrg = usuarioRepository.findByEmail("organizador2@eventif.edu.br").orElseThrow();
        Evento eventoAlheio = eventoRepository.findByOrganizadorIdOrderByDataInicioDesc(outroOrg.getId()).getFirst();
        Atividade atividadeAlheia = atividadeRepository.findByEventoId(eventoAlheio.getId()).getFirst();

        mockMvc.perform(get("/organizador/eventos/{id}/editar", eventoAlheio.getId()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("403 - Acesso Negado")));

        mockMvc.perform(post("/organizador/eventos/{id}/excluir", eventoAlheio.getId()).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("403 - Acesso Negado")));

        mockMvc.perform(post("/organizador/eventos/{id}/encerrar", eventoAlheio.getId()).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("403 - Acesso Negado")));

        mockMvc.perform(get("/organizador/eventos/{id}/atividades", eventoAlheio.getId()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("403 - Acesso Negado")));

        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", atividadeAlheia.getId()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("403 - Acesso Negado")));

        mockMvc.perform(post("/organizador/atividades/{id}/presencas", atividadeAlheia.getId()).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("403 - Acesso Negado")));

        Usuario proprioOrg = usuarioRepository.findByEmail("organizador@eventif.edu.br").orElseThrow();
        Evento eventoProprio = eventoRepository.findByOrganizadorIdOrderByDataInicioDesc(proprioOrg.getId()).getFirst();
        Atividade atividadePropria = atividadeRepository.findByEventoId(eventoProprio.getId()).getFirst();

        mockMvc.perform(post("/organizador/eventos/{eventoId}/atividades/{atividadeId}/excluir",
                        eventoAlheio.getId(), atividadePropria.getId()).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("403 - Acesso Negado")));
    }

    @Test
    @WithUserDetails("organizador@eventif.edu.br")
    void deveExcluirEventoComAtividadeSemInscricoesPorCascata() throws Exception {
        Categoria tech = categoriaRepository.findByNome("Tecnologia").orElseThrow();
        LocalDate inicio = LocalDate.now().plusDays(50);
        LocalDate fim = inicio.plusDays(1);

        mockMvc.perform(post("/organizador/eventos/novo")
                        .with(csrf())
                        .param("titulo", "Evento Descartável")
                        .param("descricao", "Evento para exclusão")
                        .param("local", "Campus")
                        .param("dataInicio", inicio.toString())
                        .param("dataFim", fim.toString())
                        .param("categoriaId", tech.getId().toString()))
                .andExpect(status().is3xxRedirection());

        Evento evento = eventoRepository.findAll().stream()
                .filter(e -> "Evento Descartável".equals(e.getTitulo()))
                .findFirst()
                .orElseThrow();

        mockMvc.perform(post("/organizador/eventos/{eventoId}/atividades/salvar", evento.getId())
                        .with(csrf())
                        .param("titulo", "Atividade Sem Inscritos")
                        .param("tipo", "PALESTRA")
                        .param("ministrante", "Prof. Teste")
                        .param("inicio", inicio.atTime(9, 0).format(DATE_TIME_FMT))
                        .param("fim", inicio.atTime(10, 0).format(DATE_TIME_FMT))
                        .param("cargaHoraria", "1")
                        .param("vagas", "20"))
                .andExpect(status().is3xxRedirection());

        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/organizador/eventos/{id}/excluir", evento.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attributeExists("sucesso"));

        assertThat(eventoRepository.findById(evento.getId())).isEmpty();
    }
}
