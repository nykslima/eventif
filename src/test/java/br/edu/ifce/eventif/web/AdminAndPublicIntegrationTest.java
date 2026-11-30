package br.edu.ifce.eventif.web;

import br.edu.ifce.eventif.dto.AtividadePublicaDTO;
import br.edu.ifce.eventif.dto.EventoDetalhesDTO;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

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
class AdminAndPublicIntegrationTest {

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

    @Test
    @WithMockUser(username = "admin@eventif.edu.br", roles = "ADMIN")
    void deveGerenciarCategoriasNoModuloAdmin() throws Exception {
        mockMvc.perform(get("/admin/categorias"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/categorias"))
                .andExpect(content().string(containsString("Tecnologia")));

        mockMvc.perform(post("/admin/categorias/salvar")
                        .with(csrf())
                        .param("nome", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/categorias"))
                .andExpect(model().attributeHasFieldErrors("categoria", "nome"));

        mockMvc.perform(post("/admin/categorias/salvar")
                        .with(csrf())
                        .param("nome", "Extensão Universitária"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attributeExists("sucesso"));

        Categoria criada = categoriaRepository.findByNome("Extensão Universitária").orElseThrow();

        mockMvc.perform(post("/admin/categorias/salvar")
                        .with(csrf())
                        .param("id", criada.getId().toString())
                        .param("nome", "Extensão e Cultura"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attributeExists("sucesso"));

        assertThat(categoriaRepository.findById(criada.getId()).orElseThrow().getNome())
                .isEqualTo("Extensão e Cultura");

        mockMvc.perform(post("/admin/categorias/salvar")
                        .with(csrf())
                        .param("nome", "tecnologia"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attributeExists("erro"));

        Categoria tecnologia = categoriaRepository.findByNome("Tecnologia").orElseThrow();
        mockMvc.perform(post("/admin/categorias/{id}/excluir", tecnologia.getId())
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attributeExists("erro"));

        assertThat(categoriaRepository.findById(tecnologia.getId())).isPresent();

        mockMvc.perform(post("/admin/categorias/{id}/excluir", criada.getId())
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attributeExists("sucesso"));

        assertThat(categoriaRepository.findById(criada.getId())).isEmpty();
    }

    @Test
    @WithUserDetails("admin@eventif.edu.br")
    void deveListarUsuariosEAlternarPerfilOrganizador() throws Exception {
        mockMvc.perform(get("/admin/usuarios"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/usuarios"))
                .andExpect(content().string(containsString("participante@eventif.edu.br")))
                .andExpect(content().string(containsString("Conta atual")));

        Usuario participante = usuarioRepository.findByEmail("participante@eventif.edu.br").orElseThrow();
        Usuario admin = usuarioRepository.findByEmail("admin@eventif.edu.br").orElseThrow();

        mockMvc.perform(post("/admin/usuarios/{id}/toggle-organizador", participante.getId())
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attributeExists("sucesso"));

        assertThat(usuarioRepository.findById(participante.getId()).orElseThrow().getPerfis())
                .extracting(Perfil::getNome)
                .contains("ROLE_PARTICIPANTE", "ROLE_ORGANIZADOR");

        mockMvc.perform(post("/admin/usuarios/{id}/toggle-organizador", participante.getId())
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attributeExists("sucesso"));

        assertThat(usuarioRepository.findById(participante.getId()).orElseThrow().getPerfis())
                .extracting(Perfil::getNome)
                .containsExactly("ROLE_PARTICIPANTE");

        mockMvc.perform(post("/admin/usuarios/{id}/toggle-organizador", admin.getId())
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attributeExists("erro"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void deveListarEventosPublicadosPaginadosEFiltradosPorCategoria() throws Exception {
        Categoria tecnologia = categoriaRepository.findByNome("Tecnologia").orElseThrow();
        Usuario organizador = usuarioRepository.findByEmail("organizador@eventif.edu.br").orElseThrow();

        Evento rascunho = new Evento();
        rascunho.setTitulo("Evento Rascunho Oculto");
        rascunho.setDescricao("Não deve aparecer na vitrine");
        rascunho.setLocal("Campus");
        rascunho.setDataInicio(LocalDate.now().plusDays(10));
        rascunho.setDataFim(LocalDate.now().plusDays(11));
        rascunho.setStatus(StatusEvento.RASCUNHO);
        rascunho.setCategoria(tecnologia);
        rascunho.setOrganizador(organizador);
        eventoRepository.save(rascunho);

        MvcResult result = mockMvc.perform(get("/").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(view().name("publico/index"))
                .andExpect(content().string(not(containsString("Evento Rascunho Oculto"))))
                .andExpect(content().string(not(containsString("Jornada de Desenvolvimento Web IFCE"))))
                .andReturn();

        Page<Evento> pagina = (Page<Evento>) result.getModelAndView().getModel().get("paginaEventos");
        assertThat(pagina.getTotalElements()).isEqualTo(2);
        assertThat(pagina.getTotalPages()).isEqualTo(2);
        assertThat(pagina.getContent()).hasSize(1);

        MvcResult filtrado = mockMvc.perform(get("/").param("categoriaId", tecnologia.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("publico/index"))
                .andExpect(content().string(containsString("Semana de Engenharia de Software IFCE")))
                .andExpect(content().string(not(containsString("Simpósio de Ciência, Dados e Inovação"))))
                .andReturn();

        Page<Evento> paginaFiltrada = (Page<Evento>) filtrado.getModelAndView().getModel().get("paginaEventos");
        assertThat(paginaFiltrada.getTotalElements()).isEqualTo(1);
    }

    @Test
    @WithUserDetails("participante@eventif.edu.br")
    void deveExibirDetalhesComVagasRestantesEStatusDeInscricao() throws Exception {
        Evento publicado = eventoRepository.findByStatus(StatusEvento.PUBLICADO).getFirst();
        Atividade primeiraAtividade = atividadeRepository.findByEventoIdOrderByInicioAsc(publicado.getId()).getFirst();
        Usuario participante = usuarioRepository.findByEmail("participante@eventif.edu.br").orElseThrow();
        inscricaoRepository.saveAndFlush(new Inscricao(participante, primeiraAtividade));

        MvcResult result = mockMvc.perform(get("/eventos/{id}", publicado.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("publico/evento-detalhes"))
                .andExpect(content().string(containsString(publicado.getTitulo())))
                .andExpect(content().string(containsString("Já inscrito")))
                .andReturn();

        EventoDetalhesDTO detalhes = (EventoDetalhesDTO) result.getModelAndView().getModel().get("detalhes");
        AtividadePublicaDTO dtoPrimeira = detalhes.getAtividades().getFirst();
        assertThat(dtoPrimeira.isInscrito()).isTrue();
        assertThat(dtoPrimeira.getTotalInscritos()).isEqualTo(1);
        assertThat(dtoPrimeira.getVagasRestantes()).isEqualTo(primeiraAtividade.getVagas() - 1);

        Evento encerrado = eventoRepository.findByStatus(StatusEvento.ENCERRADO).getFirst();
        mockMvc.perform(get("/eventos/{id}", encerrado.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("publico/evento-detalhes"))
                .andExpect(content().string(containsString("Evento encerrado")));

        Categoria tecnologia = categoriaRepository.findByNome("Tecnologia").orElseThrow();
        Usuario organizador = usuarioRepository.findByEmail("organizador@eventif.edu.br").orElseThrow();
        Evento rascunho = new Evento();
        rascunho.setTitulo("Evento Privado Rascunho");
        rascunho.setDescricao("Rascunho");
        rascunho.setLocal("Campus");
        rascunho.setDataInicio(LocalDate.now().plusDays(5));
        rascunho.setDataFim(LocalDate.now().plusDays(6));
        rascunho.setStatus(StatusEvento.RASCUNHO);
        rascunho.setCategoria(tecnologia);
        rascunho.setOrganizador(organizador);
        rascunho = eventoRepository.save(rascunho);

        mockMvc.perform(get("/eventos/{id}", rascunho.getId()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/eventos/{id}", 999999L))
                .andExpect(status().isNotFound());
    }
}
