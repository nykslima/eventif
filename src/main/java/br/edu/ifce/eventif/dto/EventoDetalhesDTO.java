package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Evento;

import java.util.List;

public class EventoDetalhesDTO {

    private final Evento evento;
    private final List<AtividadePublicaDTO> atividades;

    public EventoDetalhesDTO(Evento evento, List<AtividadePublicaDTO> atividades) {
        this.evento = evento;
        this.atividades = atividades;
    }

    public Evento getEvento() {
        return evento;
    }

    public List<AtividadePublicaDTO> getAtividades() {
        return atividades;
    }
}
