package br.edu.ifce.eventif.security;

import br.edu.ifce.eventif.config.DataInitializer;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityAndAuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataInitializer dataInitializer;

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

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void deveCarregarDadosIniciaisDeFormaIdempotente() {
        assertThat(perfilRepository.count()).isEqualTo(3);
        assertThat(usuarioRepository.count()).isEqualTo(4);
        assertThat(categoriaRepository.count()).isEqualTo(2);
        assertThat(eventoRepository.count()).isEqualTo(3);
        assertThat(atividadeRepository.count()).isEqualTo(6);
        assertThat(inscricaoRepository.count()).isEqualTo(1);

        List<Evento> publicados = eventoRepository.findByStatus(StatusEvento.PUBLICADO);
        assertThat(publicados).hasSize(2);
        assertThat(publicados)
                .extracting(e -> e.getOrganizador().getEmail())
                .containsExactlyInAnyOrder("organizador@eventif.edu.br", "organizador2@eventif.edu.br");
        assertThat(publicados).allSatisfy(e -> assertThat(e.getDataInicio()).isAfter(LocalDate.now()));

        List<Evento> encerrados = eventoRepository.findByStatus(StatusEvento.ENCERRADO);
        assertThat(encerrados).hasSize(1);
        Evento encerrado = encerrados.getFirst();
        assertThat(encerrado.getDataFim()).isBefore(LocalDate.now());
        assertThat(atividadeRepository.findByEventoId(encerrado.getId())).hasSize(2);

        Usuario participante = usuarioRepository.findByEmail("participante@eventif.edu.br").orElseThrow();
        assertThat(passwordEncoder.matches("part123", participante.getSenha())).isTrue();

        List<Inscricao> presencas = inscricaoRepository
                .findByUsuarioIdAndAtividadeEventoIdAndPresenteTrue(participante.getId(), encerrado.getId());
        assertThat(presencas).hasSize(1);

        dataInitializer.run();
        assertThat(perfilRepository.count()).isEqualTo(3);
        assertThat(usuarioRepository.count()).isEqualTo(4);
        assertThat(eventoRepository.count()).isEqualTo(3);
    }

    @Test
    void devePermitirAcessoPublicoALoginCadastroECss() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/login"))
                .andExpect(content().string(containsString("Acessar o EventIF")));

        mockMvc.perform(get("/cadastro"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/cadastro"))
                .andExpect(content().string(containsString("Criar Conta de Participante")));

        mockMvc.perform(get("/css/style.css"))
                .andExpect(status().isOk());
    }

    @Test
    void deveRedirecionarRotasProtegidasParaLoginQuandoNaoAutenticado() throws Exception {
        mockMvc.perform(get("/participante/inscricoes"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get("/organizador/eventos"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get("/admin/categorias"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser(username = "participante@eventif.edu.br", roles = "PARTICIPANTE")
    void participanteDeveReceber403EmRotasDeOrganizadorEAdmin() throws Exception {
        mockMvc.perform(get("/organizador/eventos"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/error/403"));

        mockMvc.perform(get("/admin/categorias"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/error/403"));
    }

    @Test
    @WithMockUser(username = "organizador@eventif.edu.br", roles = "ORGANIZADOR")
    void organizadorDeveReceber403EmRotasDeAdminEParticipante() throws Exception {
        mockMvc.perform(get("/admin/categorias"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/error/403"));

        mockMvc.perform(get("/participante/inscricoes"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/error/403"));
    }

    @Test
    void deveValidarCadastroDeParticipanteERegraDeEmailUnico() throws Exception {
        mockMvc.perform(post("/cadastro")
                        .with(csrf())
                        .param("nome", "")
                        .param("email", "invalido")
                        .param("senha", "123"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/cadastro"))
                .andExpect(model().attributeHasFieldErrors("cadastro", "nome", "email", "senha"));

        mockMvc.perform(post("/cadastro")
                        .with(csrf())
                        .param("nome", "Outro Usuário")
                        .param("email", "participante@eventif.edu.br")
                        .param("senha", "segredo123"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/cadastro"))
                .andExpect(model().attributeHasFieldErrors("cadastro", "email"));

        mockMvc.perform(post("/cadastro")
                        .with(csrf())
                        .param("nome", "Novo Aluno")
                        .param("email", "Novo.Aluno@eventif.edu.br")
                        .param("senha", "senha123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attributeExists("sucesso"));

        Usuario criado = usuarioRepository.findByEmail("novo.aluno@eventif.edu.br").orElseThrow();
        assertThat(criado.isAtivo()).isTrue();
        assertThat(passwordEncoder.matches("senha123", criado.getSenha())).isTrue();
        assertThat(criado.getPerfis()).extracting(Perfil::getNome).containsExactly("ROLE_PARTICIPANTE");
    }

    @Test
    void deveAutenticarComEmailESenhaERedirecionarErrosELogout() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "participante@eventif.edu.br")
                        .param("senha", "part123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "participante@eventif.edu.br")
                        .param("senha", "errada"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

        Usuario participante = usuarioRepository.findByEmail("participante@eventif.edu.br").orElseThrow();
        participante.setAtivo(false);
        usuarioRepository.saveAndFlush(participante);

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "participante@eventif.edu.br")
                        .param("senha", "part123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

        mockMvc.perform(post("/logout").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void deveRenderizarPaginasDeErro403E404() throws Exception {
        mockMvc.perform(get("/error/403"))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("403 - Acesso Negado")));

        mockMvc.perform(post("/error/403").with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"));

        mockMvc.perform(get("/error/404"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"))
                .andExpect(content().string(containsString("404 - Recurso Não Encontrado")));
    }
}
