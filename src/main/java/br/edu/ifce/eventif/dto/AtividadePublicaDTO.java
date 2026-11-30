package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Atividade;

public class AtividadePublicaDTO {

    private final Atividade atividade;
    private final long totalInscritos;
    private final int vagasRestantes;
    private final boolean inscrito;

    public AtividadePublicaDTO(Atividade atividade, long totalInscritos, int vagasRestantes, boolean inscrito) {
        this.atividade = atividade;
        this.totalInscritos = totalInscritos;
        this.vagasRestantes = vagasRestantes;
        this.inscrito = inscrito;
    }

    public Atividade getAtividade() {
        return atividade;
    }

    public long getTotalInscritos() {
        return totalInscritos;
    }

    public int getVagasRestantes() {
        return vagasRestantes;
    }

    public boolean isInscrito() {
        return inscrito;
    }

    public boolean isEsgotada() {
        return vagasRestantes <= 0;
    }
}
