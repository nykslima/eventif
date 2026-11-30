package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.CertificadoDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InscricaoServiceTest {

    @Mock
    private InscricaoRepository inscricaoRepository;

    @Mock
    private AtividadeRepository atividadeRepository;

    @Mock
    private EventoRepository eventoRepository;

    @InjectMocks
    private InscricaoService inscricaoService;

    @Test
    void deveInscreverComSucessoQuandoTodasRegrasAtendidas() {
        Usuario participante = criarUsuario(1L, "aluno@eventif.edu.br");
        Evento evento = criarEvento(10L, StatusEvento.PUBLICADO);
        Atividade nova = criarAtividade(20L, evento,
                LocalDateTime.now().plusDays(5).withHour(14).withMinute(0),
                LocalDateTime.now().plusDays(5).withHour(16).withMinute(0),
                4, 30);

        Atividade existenteAdjacente = criarAtividade(21L, evento,
                nova.getInicio().minusHours(2),
                nova.getInicio(),
                2, 30);

        when(atividadeRepository.findById(20L)).thenReturn(Optional.of(nova));
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(1L, 20L)).thenReturn(false);
        when(inscricaoRepository.countByAtividadeId(20L)).thenReturn(5L);
        when(inscricaoRepository.findByUsuarioId(1L)).thenReturn(List.of(new Inscricao(participante, existenteAdjacente)));
        when(inscricaoRepository.save(any(Inscricao.class))).thenAnswer(inv -> inv.getArgument(0));

        Inscricao salva = inscricaoService.inscrever(20L, participante);

        assertThat(salva.isPresente()).isFalse();
        assertThat(salva.getDataHora()).isNotNull();
        assertThat(salva.getAtividade()).isEqualTo(nova);
    }

    @Test
    void deveBloquearInscricaoQuandoEventoNaoPublicadoRN03() {
        Usuario participante = criarUsuario(1L, "aluno@eventif.edu.br");

        Evento rascunho = criarEvento(10L, StatusEvento.RASCUNHO);
        Atividade atvRascunho = criarAtividade(20L, rascunho, LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(5).plusHours(2), 2, 10);
        when(atividadeRepository.findById(20L)).thenReturn(Optional.of(atvRascunho));
        assertThrows(BusinessException.class, () -> inscricaoService.inscrever(20L, participante));

        Evento encerrado = criarEvento(11L, StatusEvento.ENCERRADO);
        Atividade atvEncerrada = criarAtividade(21L, encerrado, LocalDateTime.now().minusDays(5), LocalDateTime.now().minusDays(5).plusHours(2), 2, 10);
        when(atividadeRepository.findById(21L)).thenReturn(Optional.of(atvEncerrada));
        assertThrows(BusinessException.class, () -> inscricaoService.inscrever(21L, participante));

        verify(inscricaoRepository, never()).save(any());
    }

    @Test
    void deveBloquearInscricaoDuplicadaRN04() {
        Usuario participante = criarUsuario(1L, "aluno@eventif.edu.br");
        Evento evento = criarEvento(10L, StatusEvento.PUBLICADO);
        Atividade atividade = criarAtividade(20L, evento, LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(5).plusHours(2), 2, 10);

        when(atividadeRepository.findById(20L)).thenReturn(Optional.of(atividade));
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(1L, 20L)).thenReturn(true);

        assertThrows(BusinessException.class, () -> inscricaoService.inscrever(20L, participante));
        verify(inscricaoRepository, never()).save(any());
    }

    @Test
    void deveBloquearInscricaoComVagasEsgotadasRN05() {
        Usuario participante = criarUsuario(1L, "aluno@eventif.edu.br");
        Evento evento = criarEvento(10L, StatusEvento.PUBLICADO);
        Atividade atividade = criarAtividade(20L, evento, LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(5).plusHours(2), 2, 10);

        when(atividadeRepository.findById(20L)).thenReturn(Optional.of(atividade));
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(1L, 20L)).thenReturn(false);
        when(inscricaoRepository.countByAtividadeId(20L)).thenReturn(10L);

        assertThrows(BusinessException.class, () -> inscricaoService.inscrever(20L, participante));
        verify(inscricaoRepository, never()).save(any());
    }

    @Test
    void deveBloquearInscricaoComHorariosSobrepostosEX02() {
        Usuario participante = criarUsuario(1L, "aluno@eventif.edu.br");
        Evento evento = criarEvento(10L, StatusEvento.PUBLICADO);

        LocalDateTime base = LocalDateTime.now().plusDays(5).withHour(14).withMinute(0);
        Atividade existente = criarAtividade(21L, evento, base, base.plusHours(2), 2, 20);
        Atividade sobreposta = criarAtividade(20L, evento, base.plusHours(1), base.plusHours(3), 2, 20);

        when(atividadeRepository.findById(20L)).thenReturn(Optional.of(sobreposta));
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(1L, 20L)).thenReturn(false);
        when(inscricaoRepository.countByAtividadeId(20L)).thenReturn(0L);
        when(inscricaoRepository.findByUsuarioId(1L)).thenReturn(List.of(new Inscricao(participante, existente)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> inscricaoService.inscrever(20L, participante));
        assertThat(ex.getMessage()).contains("Conflito de horário");
        verify(inscricaoRepository, never()).save(any());
    }

    @Test
    void devePermitirCancelarAntesDoInicioEBloquearAposInicioRN06ERS06() {
        Usuario dono = criarUsuario(1L, "aluno@eventif.edu.br");
        Usuario outro = criarUsuario(2L, "outro@eventif.edu.br");
        Evento evento = criarEvento(10L, StatusEvento.PUBLICADO);

        Atividade futura = criarAtividade(20L, evento, LocalDateTime.now().plusDays(2), LocalDateTime.now().plusDays(2).plusHours(2), 2, 20);
        Inscricao inscricaoFutura = new Inscricao(dono, futura);
        inscricaoFutura.setId(100L);

        when(inscricaoRepository.findById(100L)).thenReturn(Optional.of(inscricaoFutura));
        assertThrows(AccessDeniedException.class, () -> inscricaoService.cancelarInscricao(100L, outro));

        inscricaoService.cancelarInscricao(100L, dono);
        verify(inscricaoRepository).delete(inscricaoFutura);

        Atividade passada = criarAtividade(21L, evento, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1), 2, 20);
        Inscricao inscricaoPassada = new Inscricao(dono, passada);
        inscricaoPassada.setId(101L);

        when(inscricaoRepository.findById(101L)).thenReturn(Optional.of(inscricaoPassada));
        assertThrows(BusinessException.class, () -> inscricaoService.cancelarInscricao(101L, dono));
        verify(inscricaoRepository, never()).delete(inscricaoPassada);
    }

    @Test
    void deveValidarRegrasDeCertificadoESomarCargaHorariaRN07() {
        Usuario participante = criarUsuario(1L, "aluno@eventif.edu.br");

        Evento publicado = criarEvento(10L, StatusEvento.PUBLICADO);
        when(eventoRepository.findById(10L)).thenReturn(Optional.of(publicado));
        assertThrows(BusinessException.class, () -> inscricaoService.gerarDadosCertificado(10L, participante));

        Evento encerrado = criarEvento(11L, StatusEvento.ENCERRADO);
        when(eventoRepository.findById(11L)).thenReturn(Optional.of(encerrado));
        when(inscricaoRepository.findByUsuarioIdAndAtividadeEventoIdAndPresenteTrue(1L, 11L))
                .thenReturn(Collections.emptyList());
        assertThrows(BusinessException.class, () -> inscricaoService.gerarDadosCertificado(11L, participante));

        Atividade atv1 = criarAtividade(30L, encerrado, LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(10).plusHours(2), 2, 30);
        Atividade atv2 = criarAtividade(31L, encerrado, LocalDateTime.now().minusDays(9), LocalDateTime.now().minusDays(9).plusHours(4), 4, 30);
        Inscricao i1 = new Inscricao(participante, atv1);
        i1.setPresente(true);
        Inscricao i2 = new Inscricao(participante, atv2);
        i2.setPresente(true);

        when(inscricaoRepository.findByUsuarioIdAndAtividadeEventoIdAndPresenteTrue(1L, 11L))
                .thenReturn(List.of(i2, i1));

        CertificadoDTO cert = inscricaoService.gerarDadosCertificado(11L, participante);
        assertThat(cert.getNomeParticipante()).isEqualTo(participante.getNome());
        assertThat(cert.getCargaHorariaTotal()).isEqualTo(6);
        assertThat(cert.getAtividades()).containsExactly(atv1, atv2);
    }

    private Usuario criarUsuario(Long id, String email) {
        Usuario u = new Usuario("Participante " + id, email, "hash");
        u.setId(id);
        return u;
    }

    private Evento criarEvento(Long id, StatusEvento status) {
        Evento e = new Evento();
        e.setId(id);
        e.setTitulo("Evento " + id);
        e.setLocal("Campus");
        e.setDataInicio(LocalDate.now().plusDays(1));
        e.setDataFim(LocalDate.now().plusDays(10));
        e.setStatus(status);
        return e;
    }

    private Atividade criarAtividade(Long id, Evento evento, LocalDateTime inicio, LocalDateTime fim, int ch, int vagas) {
        Atividade a = new Atividade();
        a.setId(id);
        a.setTitulo("Atividade " + id);
        a.setTipo(TipoAtividade.PALESTRA);
        a.setMinistrante("Prof. Teste");
        a.setInicio(inicio);
        a.setFim(fim);
        a.setCargaHoraria(ch);
        a.setVagas(vagas);
        a.setEvento(evento);
        return a;
    }
}
