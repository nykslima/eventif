package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.AtividadePublicaDTO;
import br.edu.ifce.eventif.dto.EventoDetalhesDTO;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class EventoService {

    private final EventoRepository eventoRepository;
    private final AtividadeRepository atividadeRepository;
    private final InscricaoRepository inscricaoRepository;

    public EventoService(EventoRepository eventoRepository,
                         AtividadeRepository atividadeRepository,
                         InscricaoRepository inscricaoRepository) {
        this.eventoRepository = eventoRepository;
        this.atividadeRepository = atividadeRepository;
        this.inscricaoRepository = inscricaoRepository;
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
}
