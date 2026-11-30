package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.AtividadePublicaDTO;
import br.edu.ifce.eventif.dto.EventoDetalhesDTO;
import br.edu.ifce.eventif.dto.EventoFormDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class EventoService {

    private final EventoRepository eventoRepository;
    private final AtividadeRepository atividadeRepository;
    private final InscricaoRepository inscricaoRepository;
    private final CategoriaRepository categoriaRepository;

    public EventoService(EventoRepository eventoRepository,
                         AtividadeRepository atividadeRepository,
                         InscricaoRepository inscricaoRepository,
                         CategoriaRepository categoriaRepository) {
        this.eventoRepository = eventoRepository;
        this.atividadeRepository = atividadeRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    @Transactional(readOnly = true)
    public Page<Evento> listarEventosPublicados(Long categoriaId, Pageable pageable) {
        if (categoriaId != null) {
            return eventoRepository.findByStatusAndCategoriaId(StatusEvento.PUBLICADO, categoriaId, pageable);
        }
        return eventoRepository.findByStatus(StatusEvento.PUBLICADO, pageable);
    }

    @Transactional(readOnly = true)
    public EventoDetalhesDTO buscarDetalhesPublicos(Long eventoId, Long participanteId) {
        Evento evento = eventoRepository.findById(eventoId)
                .filter(e -> e.getStatus() != StatusEvento.RASCUNHO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento não encontrado."));

        List<Atividade> atividades = atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId());
        List<AtividadePublicaDTO> atividadesPublicas = atividades.stream()
                .map(atividade -> {
                    long totalInscritos = inscricaoRepository.countByAtividadeId(atividade.getId());
                    int vagasRestantes = Math.max(0, atividade.getVagas() - (int) totalInscritos);
                    boolean inscrito = participanteId != null
                            && inscricaoRepository.existsByUsuarioIdAndAtividadeId(participanteId, atividade.getId());
                    return new AtividadePublicaDTO(atividade, totalInscritos, vagasRestantes, inscrito);
                })
                .toList();

        return new EventoDetalhesDTO(evento, atividadesPublicas);
    }

    public void validarPropriedadeEvento(Evento evento, Usuario organizadorLogado) {
        if (organizadorLogado == null
                || evento.getOrganizador() == null
                || !evento.getOrganizador().getId().equals(organizadorLogado.getId())) {
            throw new AccessDeniedException("Você não tem permissão para acessar ou alterar este evento.");
        }
    }

    @Transactional(readOnly = true)
    public Evento buscarEventoDoOrganizador(Long eventoId, Usuario organizadorLogado) {
        Evento evento = eventoRepository.findById(eventoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento não encontrado."));
        validarPropriedadeEvento(evento, organizadorLogado);
        return evento;
    }

    @Transactional(readOnly = true)
    public List<Evento> listarEventosDoOrganizador(Long organizadorId) {
        return eventoRepository.findByOrganizadorIdOrderByDataInicioDesc(organizadorId);
    }

    @Transactional
    public Evento criarEvento(EventoFormDTO dto, Usuario organizadorLogado) {
        validarPeriodoEvento(dto.getDataInicio(), dto.getDataFim());
        Categoria categoria = buscarCategoria(dto.getCategoriaId());

        Evento evento = new Evento();
        aplicarDados(evento, dto, categoria);
        evento.setStatus(StatusEvento.RASCUNHO);
        evento.setOrganizador(organizadorLogado);
        return eventoRepository.save(evento);
    }

    @Transactional
    public Evento editarEvento(Long eventoId, EventoFormDTO dto, Usuario organizadorLogado) {
        Evento evento = buscarEventoDoOrganizador(eventoId, organizadorLogado);
        validarPeriodoEvento(dto.getDataInicio(), dto.getDataFim());

        LocalDateTime inicioPermitido = dto.getDataInicio().atStartOfDay();
        LocalDateTime fimPermitido = dto.getDataFim().atTime(23, 59, 59);
        List<Atividade> atividades = atividadeRepository.findByEventoId(evento.getId());
        boolean algumaForaDoPeriodo = atividades.stream().anyMatch(atv ->
                atv.getInicio().isBefore(inicioPermitido) || atv.getFim().isAfter(fimPermitido));
        if (algumaForaDoPeriodo) {
            throw new BusinessException("As novas datas do evento não comportam todas as atividades já cadastradas.");
        }

        Categoria categoria = buscarCategoria(dto.getCategoriaId());
        aplicarDados(evento, dto, categoria);
        return eventoRepository.save(evento);
    }

    @Transactional
    public void excluirEvento(Long eventoId, Usuario organizadorLogado) {
        Evento evento = buscarEventoDoOrganizador(eventoId, organizadorLogado);
        if (!inscricaoRepository.findByAtividadeEventoId(evento.getId()).isEmpty()) {
            throw new BusinessException("Não é possível excluir o evento pois já existem inscrições realizadas em suas atividades.");
        }
        eventoRepository.delete(evento);
    }

    @Transactional
    public Evento publicarEvento(Long eventoId, Usuario organizadorLogado) {
        Evento evento = buscarEventoDoOrganizador(eventoId, organizadorLogado);
        if (evento.getStatus() != StatusEvento.RASCUNHO) {
            throw new BusinessException("Somente eventos em rascunho podem ser publicados.");
        }
        if (atividadeRepository.findByEventoId(evento.getId()).isEmpty()) {
            throw new BusinessException("Cadastre ao menos uma atividade antes de publicar o evento.");
        }
        evento.setStatus(StatusEvento.PUBLICADO);
        return eventoRepository.save(evento);
    }

    @Transactional
    public Evento encerrarEvento(Long eventoId, Usuario organizadorLogado) {
        Evento evento = buscarEventoDoOrganizador(eventoId, organizadorLogado);
        if (evento.getStatus() != StatusEvento.PUBLICADO) {
            throw new BusinessException("Somente eventos publicados podem ser encerrados.");
        }
        evento.setStatus(StatusEvento.ENCERRADO);
        return eventoRepository.save(evento);
    }

    private void validarPeriodoEvento(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio == null || dataFim == null || dataFim.isBefore(dataInicio)) {
            throw new BusinessException("A data de fim do evento não pode ser anterior à data de início.");
        }
    }

    private Categoria buscarCategoria(Long categoriaId) {
        return categoriaRepository.findById(categoriaId)
                .orElseThrow(() -> new BusinessException("Categoria informada não encontrada."));
    }

    private void aplicarDados(Evento evento, EventoFormDTO dto, Categoria categoria) {
        evento.setTitulo(dto.getTitulo().trim());
        evento.setDescricao(dto.getDescricao().trim());
        evento.setLocal(dto.getLocal().trim());
        evento.setDataInicio(dto.getDataInicio());
        evento.setDataFim(dto.getDataFim());
        evento.setCategoria(categoria);
    }
}
