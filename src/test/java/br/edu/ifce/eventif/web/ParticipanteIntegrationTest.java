package br.edu.ifce.eventif.web;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ParticipanteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private AtividadeRepository atividadeRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private InscricaoRepository inscricaoRepository;

    @Test
    @WithUserDetails("participante@eventif.edu.br")
    void deveRealizarInscricaoValidarConflitoECancelar() throws Exception {
        Evento publicado = eventoRepository.findByStatus(StatusEvento.PUBLICADO).getFirst();
        Atividade atividade = atividadeRepository.findByEventoIdOrderByInicioAsc(publicado.getId()).getFirst();

        mockMvc.perform(post("/participante/atividades/{id}/inscrever", atividade.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/participante/inscricoes"))
                .andExpect(flash().attributeExists("sucesso"));

        Usuario participante = usuarioRepository.findByEmail("participante@eventif.edu.br").orElseThrow();
        Inscricao inscricao = inscricaoRepository.findByUsuarioIdAndAtividadeId(participante.getId(), atividade.getId())
                .orElseThrow();

        mockMvc.perform(post("/participante/atividades/{id}/inscrever", atividade.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/participante/inscricoes"))
                .andExpect(flash().attributeExists("erro"));

        Atividade conflitante = new Atividade();
        conflitante.setTitulo("Atividade Conflitante");
        conflitante.setTipo(TipoAtividade.OFICINA);
        conflitante.setMinistrante("Prof. Conflito");
        conflitante.setInicio(atividade.getInicio().plusMinutes(30));
        conflitante.setFim(atividade.getFim().plusMinutes(30));
        conflitante.setCargaHoraria(2);
        conflitante.setVagas(20);
        conflitante.setEvento(publicado);
        conflitante = atividadeRepository.save(conflitante);

        mockMvc.perform(post("/participante/atividades/{id}/inscrever", conflitante.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/participante/inscricoes"))
                .andExpect(flash().attributeExists("erro"));

        mockMvc.perform(get("/participante/inscricoes"))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/minhas-inscricoes"))
                .andExpect(content().string(containsString(atividade.getTitulo())))
                .andExpect(content().string(containsString("Cancelar Inscrição")))
                .andExpect(content().string(containsString("Emitir Certificado")));

        mockMvc.perform(post("/participante/inscricoes/{id}/cancelar", inscricao.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/participante/inscricoes"))
                .andExpect(flash().attributeExists("sucesso"));

        assertThat(inscricaoRepository.findById(inscricao.getId())).isEmpty();
    }

    @Test
    @WithUserDetails("participante@eventif.edu.br")
    void deveEmitirCertificadoDeEventoEncerradoEBloquearEventoNaoEncerradoECancelamentoAlheio() throws Exception {
        Evento encerrado = eventoRepository.findByStatus(StatusEvento.ENCERRADO).getFirst();
        mockMvc.perform(get("/participante/certificados/evento/{id}", encerrado.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/certificado"))
                .andExpect(content().string(containsString("CERTIFICADO DE PARTICIPAÇÃO")))
                .andExpect(content().string(containsString("Participante Exemplo")))
                .andExpect(content().string(containsString("3 hora(s)")))
                .andExpect(content().string(containsString("window.print()")));

        Evento publicado = eventoRepository.findByStatus(StatusEvento.PUBLICADO).getFirst();
        mockMvc.perform(get("/participante/certificados/evento/{id}", publicado.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/participante/inscricoes"))
                .andExpect(flash().attributeExists("erro"));

        Perfil perfilPart = perfilRepository.findByNome("ROLE_PARTICIPANTE").orElseThrow();
        Usuario outroParticipante = new Usuario("Outro Aluno", "outro.part@eventif.edu.br", "hash");
        outroParticipante.getPerfis().add(perfilPart);
        outroParticipante = usuarioRepository.save(outroParticipante);

        Atividade atividade = atividadeRepository.findByEventoIdOrderByInicioAsc(publicado.getId()).getFirst();
        Inscricao inscricaoAlheia = inscricaoRepository.saveAndFlush(new Inscricao(outroParticipante, atividade));

        mockMvc.perform(post("/participante/inscricoes/{id}/cancelar", inscricaoAlheia.getId()).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/error/403"));
    }
}
