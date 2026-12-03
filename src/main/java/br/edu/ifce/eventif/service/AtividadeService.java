package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.AtividadeFormDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AtividadeService {

    private final AtividadeRepository atividadeRepository;
    private final InscricaoRepository inscricaoRepository;
    private final EventoService eventoService;

    public AtividadeService(AtividadeRepository atividadeRepository,
                            InscricaoRepository inscricaoRepository,
                            EventoService eventoService) {
        this.atividadeRepository = atividadeRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.eventoService = eventoService;
    }

    @Transactional(readOnly = true)
    public List<Atividade> listarAtividadesDoEvento(Long eventoId, Usuario organizadorLogado) {
        eventoService.buscarEventoDoOrganizador(eventoId, organizadorLogado);
        return atividadeRepository.findByEventoIdOrderByInicioAsc(eventoId);
    }

    @Transactional(readOnly = true)
    public Atividade buscarAtividadeDoOrganizador(Long atividadeId, Usuario organizadorLogado) {
        Atividade atividade = atividadeRepository.findById(atividadeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Atividade não encontrada."));
        eventoService.validarPropriedadeEvento(atividade.getEvento(), organizadorLogado);
        return atividade;
    }

    @Transactional(readOnly = true)
    public Atividade buscarAtividadeDoEventoDoOrganizador(Long eventoId, Long atividadeId, Usuario organizadorLogado) {
        Atividade atividade = buscarAtividadeDoOrganizador(atividadeId, organizadorLogado);
        if (!atividade.getEvento().getId().equals(eventoId)) {
            throw new BusinessException("A atividade selecionada não pertence a este evento.");
        }
        return atividade;
    }

    @Transactional
    public Atividade criarAtividade(Long eventoId, AtividadeFormDTO dto, Usuario organizadorLogado) {
        Evento evento = eventoService.buscarEventoDoOrganizador(eventoId, organizadorLogado);
        validarHorariosAtividade(dto.getInicio(), dto.getFim(), evento);

        Atividade atividade = new Atividade();
        aplicarDados(atividade, dto);
        atividade.setEvento(evento);
        return atividadeRepository.save(atividade);
    }

    @Transactional
    public Atividade editarAtividade(Long eventoId, Long atividadeId, AtividadeFormDTO dto, Usuario organizadorLogado) {
        eventoService.buscarEventoDoOrganizador(eventoId, organizadorLogado);
        Atividade atividade = buscarAtividadeDoOrganizador(atividadeId, organizadorLogado);
        if (!atividade.getEvento().getId().equals(eventoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Atividade não pertence ao evento informado.");
        }
        validarHorariosAtividade(dto.getInicio(), dto.getFim(), atividade.getEvento());

        long totalInscritos = inscricaoRepository.countByAtividadeId(atividade.getId());
        if (dto.getVagas() < totalInscritos) {
            throw new BusinessException("O número de vagas não pode ser menor que o total de participantes já inscritos (" + totalInscritos + ").");
        }

        aplicarDados(atividade, dto);
        return atividadeRepository.save(atividade);
    }

    @Transactional
    public void excluirAtividade(Long eventoId, Long atividadeId, Usuario organizadorLogado) {
        eventoService.buscarEventoDoOrganizador(eventoId, organizadorLogado);
        Atividade atividade = buscarAtividadeDoOrganizador(atividadeId, organizadorLogado);
        if (!atividade.getEvento().getId().equals(eventoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Atividade não pertence ao evento informado.");
        }
        if (inscricaoRepository.countByAtividadeId(atividade.getId()) > 0) {
            throw new BusinessException("Não é possível excluir a atividade pois já existem inscrições registradas.");
        }
        atividadeRepository.delete(atividade);
    }

    @Transactional(readOnly = true)
    public List<Inscricao> listarInscritosDaAtividade(Long atividadeId, Usuario organizadorLogado) {
        buscarAtividadeDoOrganizador(atividadeId, organizadorLogado);
        return inscricaoRepository.findByAtividadeIdOrderByUsuarioNomeAsc(atividadeId);
    }

    @Transactional
    public void registrarPresencas(Long atividadeId, List<Long> inscricoesPresentesIds, Usuario organizadorLogado) {
        buscarAtividadeDoOrganizador(atividadeId, organizadorLogado);
        List<Inscricao> inscricoes = inscricaoRepository.findByAtividadeIdOrderByUsuarioNomeAsc(atividadeId);
        Set<Long> presentesSet = inscricoesPresentesIds == null
                ? Collections.emptySet()
                : new HashSet<>(inscricoesPresentesIds);

        for (Inscricao inscricao : inscricoes) {
            inscricao.setPresente(presentesSet.contains(inscricao.getId()));
        }
        inscricaoRepository.saveAll(inscricoes);
    }

    private void validarHorariosAtividade(LocalDateTime inicio, LocalDateTime fim, Evento evento) {
        if (inicio == null || fim == null || !fim.isAfter(inicio)) {
            throw new BusinessException("O horário de término da atividade deve ser posterior ao horário de início.");
        }
        LocalDateTime inicioEvento = evento.getDataInicio().atStartOfDay();
        LocalDateTime fimEvento = evento.getDataFim().atTime(23, 59, 59);
        if (inicio.isBefore(inicioEvento) || fim.isAfter(fimEvento)) {
            throw new BusinessException("Os horários da atividade devem estar dentro do período do evento.");
        }
    }

    private void aplicarDados(Atividade atividade, AtividadeFormDTO dto) {
        atividade.setTitulo(dto.getTitulo().trim());
        atividade.setTipo(dto.getTipo());
        atividade.setMinistrante(dto.getMinistrante().trim());
        atividade.setInicio(dto.getInicio());
        atividade.setFim(dto.getFim());
        atividade.setCargaHoraria(dto.getCargaHoraria());
        atividade.setVagas(dto.getVagas());
    }
}
