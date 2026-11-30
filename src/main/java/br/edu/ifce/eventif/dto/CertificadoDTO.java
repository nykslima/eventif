package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;

import java.time.LocalDate;
import java.util.List;

public class CertificadoDTO {

    private final String nomeParticipante;
    private final String emailParticipante;
    private final Evento evento;
    private final List<Atividade> atividades;
    private final int cargaHorariaTotal;
    private final LocalDate dataEmissao;

    public CertificadoDTO(String nomeParticipante,
                          String emailParticipante,
                          Evento evento,
                          List<Atividade> atividades,
                          int cargaHorariaTotal,
                          LocalDate dataEmissao) {
        this.nomeParticipante = nomeParticipante;
        this.emailParticipante = emailParticipante;
        this.evento = evento;
        this.atividades = atividades;
        this.cargaHorariaTotal = cargaHorariaTotal;
        this.dataEmissao = dataEmissao;
    }

    public String getNomeParticipante() {
        return nomeParticipante;
    }

    public String getEmailParticipante() {
        return emailParticipante;
    }

    public Evento getEvento() {
        return evento;
    }

    public List<Atividade> getAtividades() {
        return atividades;
    }

    public int getCargaHorariaTotal() {
        return cargaHorariaTotal;
    }

    public LocalDate getDataEmissao() {
        return dataEmissao;
    }
}
