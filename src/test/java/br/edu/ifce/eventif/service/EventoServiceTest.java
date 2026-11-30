package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.AtividadeFormDTO;
import br.edu.ifce.eventif.dto.EventoFormDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventoServiceTest {

    @Mock
    private EventoRepository eventoRepository;

    @Mock
    private AtividadeRepository atividadeRepository;

    @Mock
    private InscricaoRepository inscricaoRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @InjectMocks
    private EventoService eventoService;

    @InjectMocks
    private AtividadeService atividadeService;

    @Test
    void deveCriarEventoEmRascunhoQuandoPeriodoValido() {
        Usuario organizador = criarUsuario(1L, "org@eventif.edu.br");
        Categoria categoria = new Categoria("Tecnologia");
        categoria.setId(10L);

        EventoFormDTO dto = new EventoFormDTO();
        dto.setTitulo("Semana Acadêmica");
        dto.setDescricao("Descrição");
        dto.setLocal("Campus");
        dto.setDataInicio(LocalDate.of(2026, 12, 10));
        dto.setDataFim(LocalDate.of(2026, 12, 12));
        dto.setCategoriaId(10L);

        when(categoriaRepository.findById(10L)).thenReturn(Optional.of(categoria));
        when(eventoRepository.save(any(Evento.class))).thenAnswer(inv -> inv.getArgument(0));

        Evento salvo = eventoService.criarEvento(dto, organizador);

        assertThat(salvo.getStatus()).isEqualTo(StatusEvento.RASCUNHO);
        assertThat(salvo.getOrganizador()).isEqualTo(organizador);
        assertThat(salvo.getCategoria()).isEqualTo(categoria);
    }

    @Test
    void deveRejeitarEventoQuandoDataFimAnteriorADataInicioRN02() {
        Usuario organizador = criarUsuario(1L, "org@eventif.edu.br");

        EventoFormDTO dto = new EventoFormDTO();
        dto.setTitulo("Evento Inválido");
        dto.setDescricao("Descrição");
        dto.setLocal("Campus");
        dto.setDataInicio(LocalDate.of(2026, 12, 15));
        dto.setDataFim(LocalDate.of(2026, 12, 14));
        dto.setCategoriaId(10L);

        assertThrows(BusinessException.class, () -> eventoService.criarEvento(dto, organizador));
        verify(eventoRepository, never()).save(any());
    }

    @Test
    void deveRejeitarAtividadeQuandoFimNaoPosteriorAoInicioOuForaDoEventoRN02() {
        Usuario organizador = criarUsuario(1L, "org@eventif.edu.br");
        Evento evento = criarEvento(100L, organizador, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12));

        EventoService eventoServiceReal = new EventoService(
                eventoRepository, atividadeRepository, inscricaoRepository, categoriaRepository);
        AtividadeService service = new AtividadeService(atividadeRepository, inscricaoRepository, eventoServiceReal);

        when(eventoRepository.findById(100L)).thenReturn(Optional.of(evento));

        AtividadeFormDTO horarioInvertido = criarAtividadeDTO(
                LocalDateTime.of(2026, 12, 10, 14, 0),
                LocalDateTime.of(2026, 12, 10, 14, 0)
        );
        assertThrows(BusinessException.class, () -> service.criarAtividade(100L, horarioInvertido, organizador));

        AtividadeFormDTO foraDoPeriodo = criarAtividadeDTO(
                LocalDateTime.of(2026, 12, 13, 9, 0),
                LocalDateTime.of(2026, 12, 13, 11, 0)
        );
        assertThrows(BusinessException.class, () -> service.criarAtividade(100L, foraDoPeriodo, organizador));

        AtividadeFormDTO valida = criarAtividadeDTO(
                LocalDateTime.of(2026, 12, 10, 9, 0),
                LocalDateTime.of(2026, 12, 10, 11, 0)
        );
        when(atividadeRepository.save(any(Atividade.class))).thenAnswer(inv -> inv.getArgument(0));

        Atividade criada = service.criarAtividade(100L, valida, organizador);
        assertThat(criada.getEvento()).isEqualTo(evento);
    }

    @Test
    void deveLancarAccessDeniedQuandoOutroOrganizadorTentarAlterarEventoRS05() {
        Usuario dono = criarUsuario(1L, "org1@eventif.edu.br");
        Usuario invasor = criarUsuario(2L, "org2@eventif.edu.br");
        Evento evento = criarEvento(100L, dono, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12));

        assertThrows(AccessDeniedException.class, () -> eventoService.validarPropriedadeEvento(evento, invasor));
    }

    @Test
    void deveImpedirPublicarEventoSemAtividadesRF06() {
        Usuario dono = criarUsuario(1L, "org1@eventif.edu.br");
        Evento evento = criarEvento(100L, dono, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12));
        evento.setStatus(StatusEvento.RASCUNHO);

        when(eventoRepository.findById(100L)).thenReturn(Optional.of(evento));
        when(atividadeRepository.findByEventoId(100L)).thenReturn(Collections.emptyList());

        assertThrows(BusinessException.class, () -> eventoService.publicarEvento(100L, dono));
    }

    private Usuario criarUsuario(Long id, String email) {
        Usuario u = new Usuario("Usuário " + id, email, "hash");
        u.setId(id);
        return u;
    }

    private Evento criarEvento(Long id, Usuario organizador, LocalDate inicio, LocalDate fim) {
        Evento e = new Evento();
        e.setId(id);
        e.setTitulo("Evento Teste");
        e.setDescricao("Descrição");
        e.setLocal("Campus");
        e.setDataInicio(inicio);
        e.setDataFim(fim);
        e.setOrganizador(organizador);
        return e;
    }

    private AtividadeFormDTO criarAtividadeDTO(LocalDateTime inicio, LocalDateTime fim) {
        AtividadeFormDTO dto = new AtividadeFormDTO();
        dto.setTitulo("Palestra");
        dto.setTipo(TipoAtividade.PALESTRA);
        dto.setMinistrante("Prof. Teste");
        dto.setInicio(inicio);
        dto.setFim(fim);
        dto.setCargaHoraria(2);
        dto.setVagas(30);
        return dto;
    }
}
