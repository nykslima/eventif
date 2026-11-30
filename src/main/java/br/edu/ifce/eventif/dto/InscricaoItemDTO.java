package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Inscricao;

public class InscricaoItemDTO {

    private final Inscricao inscricao;
    private final boolean podeCancelar;
    private final boolean certificadoDisponivel;

    public InscricaoItemDTO(Inscricao inscricao, boolean podeCancelar, boolean certificadoDisponivel) {
        this.inscricao = inscricao;
        this.podeCancelar = podeCancelar;
        this.certificadoDisponivel = certificadoDisponivel;
    }

    public Inscricao getInscricao() {
        return inscricao;
    }

    public boolean isPodeCancelar() {
        return podeCancelar;
    }

    public boolean isCertificadoDisponivel() {
        return certificadoDisponivel;
    }
}
