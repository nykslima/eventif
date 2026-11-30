package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.CertificadoDTO;
import br.edu.ifce.eventif.dto.InscricaoItemDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class InscricaoService {

    private static final String MSG_CERTIFICADO_INDISPONIVEL =
            "Certificado indisponível: evento não encerrado ou sem presença confirmada.";

    private final InscricaoRepository inscricaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final EventoRepository eventoRepository;

    public InscricaoService(InscricaoRepository inscricaoRepository,
                            AtividadeRepository atividadeRepository,
                            EventoRepository eventoRepository) {
        this.inscricaoRepository = inscricaoRepository;
        this.atividadeRepository = atividadeRepository;
        this.eventoRepository = eventoRepository;
    }

    @Transactional
    public Inscricao inscrever(Long atividadeId, Usuario participanteLogado) {
        Atividade atividade = atividadeRepository.findById(atividadeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Atividade não encontrada."));

        if (atividade.getEvento().getStatus() != StatusEvento.PUBLICADO) {
            throw new BusinessException("Inscrições só são permitidas para eventos publicados.");
        }

        if (inscricaoRepository.existsByUsuarioIdAndAtividadeId(participanteLogado.getId(), atividadeId)) {
            throw new BusinessException("Você já está inscrito nesta atividade.");
        }

        long totalInscritos = inscricaoRepository.countByAtividadeId(atividadeId);
        if (totalInscritos >= atividade.getVagas()) {
            throw new BusinessException("Não há mais vagas disponíveis para esta atividade.");
        }

        List<Inscricao> inscricoesExistentes = inscricaoRepository.findByUsuarioId(participanteLogado.getId());
        boolean possuiConflito = inscricoesExistentes.stream()
                .map(Inscricao::getAtividade)
                .anyMatch(existente -> atividade.getInicio().isBefore(existente.getFim())
                        && atividade.getFim().isAfter(existente.getInicio()));
        if (possuiConflito) {
            throw new BusinessException("Conflito de horário com outra atividade em que você já está inscrito.");
        }

        Inscricao inscricao = new Inscricao(participanteLogado, atividade);
        inscricao.setDataHora(LocalDateTime.now());
        inscricao.setPresente(false);
        return inscricaoRepository.save(inscricao);
    }

    @Transactional
    public void cancelarInscricao(Long inscricaoId, Usuario participanteLogado) {
        Inscricao inscricao = inscricaoRepository.findById(inscricaoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inscrição não encontrada."));

        if (participanteLogado == null
                || inscricao.getUsuario() == null
                || !inscricao.getUsuario().getId().equals(participanteLogado.getId())) {
            throw new AccessDeniedException("Você não tem permissão para cancelar esta inscrição.");
        }

        if (!LocalDateTime.now().isBefore(inscricao.getAtividade().getInicio())) {
            throw new BusinessException("O cancelamento só é permitido antes do início da atividade.");
        }

        inscricaoRepository.delete(inscricao);
    }

    @Transactional(readOnly = true)
    public List<InscricaoItemDTO> listarMinhasInscricoes(Usuario participanteLogado) {
        LocalDateTime agora = LocalDateTime.now();
        return inscricaoRepository.findByUsuarioIdOrderByDataHoraDesc(participanteLogado.getId())
                .stream()
                .map(inscricao -> {
                    boolean podeCancelar = agora.isBefore(inscricao.getAtividade().getInicio());
                    boolean certificadoDisponivel =
                            inscricao.getAtividade().getEvento().getStatus() == StatusEvento.ENCERRADO
                                    && inscricao.isPresente();
                    return new InscricaoItemDTO(inscricao, podeCancelar, certificadoDisponivel);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public CertificadoDTO gerarDadosCertificado(Long eventoId, Usuario participanteLogado) {
        Evento evento = eventoRepository.findById(eventoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento não encontrado."));

        if (evento.getStatus() != StatusEvento.ENCERRADO) {
            throw new BusinessException(MSG_CERTIFICADO_INDISPONIVEL);
        }

        List<Inscricao> inscricoesComPresenca = inscricaoRepository
                .findByUsuarioIdAndAtividadeEventoIdAndPresenteTrue(participanteLogado.getId(), eventoId);

        if (inscricoesComPresenca.isEmpty()) {
            throw new BusinessException(MSG_CERTIFICADO_INDISPONIVEL);
        }

        List<Atividade> atividades = inscricoesComPresenca.stream()
                .map(Inscricao::getAtividade)
                .sorted(Comparator.comparing(Atividade::getInicio))
                .toList();

        int cargaHorariaTotal = atividades.stream()
                .mapToInt(Atividade::getCargaHoraria)
                .sum();

        return new CertificadoDTO(
                participanteLogado.getNome(),
                participanteLogado.getEmail(),
                evento,
                atividades,
                cargaHorariaTotal,
                LocalDate.now()
        );
    }
}
