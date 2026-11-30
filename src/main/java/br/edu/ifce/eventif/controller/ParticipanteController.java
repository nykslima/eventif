package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.dto.CertificadoDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.security.CustomUserDetails;
import br.edu.ifce.eventif.service.InscricaoService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/participante")
public class ParticipanteController {

    private final InscricaoService inscricaoService;

    public ParticipanteController(InscricaoService inscricaoService) {
        this.inscricaoService = inscricaoService;
    }

    @PostMapping("/atividades/{atividadeId}/inscrever")
    public String inscrever(@PathVariable Long atividadeId,
                            @AuthenticationPrincipal CustomUserDetails userDetails,
                            RedirectAttributes redirectAttributes) {
        try {
            inscricaoService.inscrever(atividadeId, userDetails.getUsuario());
            redirectAttributes.addFlashAttribute("sucesso", "Inscrição realizada com sucesso!");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/participante/inscricoes";
    }

    @PostMapping("/inscricoes/{inscricaoId}/cancelar")
    public String cancelarInscricao(@PathVariable Long inscricaoId,
                                    @AuthenticationPrincipal CustomUserDetails userDetails,
                                    RedirectAttributes redirectAttributes) {
        try {
            inscricaoService.cancelarInscricao(inscricaoId, userDetails.getUsuario());
            redirectAttributes.addFlashAttribute("sucesso", "Inscrição cancelada com sucesso.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/participante/inscricoes";
    }

    @GetMapping("/inscricoes")
    public String minhasInscricoes(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        model.addAttribute("inscricoes", inscricaoService.listarMinhasInscricoes(userDetails.getUsuario()));
        return "participante/minhas-inscricoes";
    }

    @GetMapping("/certificados/evento/{eventoId}")
    public String emitirCertificado(@PathVariable Long eventoId,
                                    @AuthenticationPrincipal CustomUserDetails userDetails,
                                    Model model,
                                    RedirectAttributes redirectAttributes) {
        try {
            CertificadoDTO certificado = inscricaoService.gerarDadosCertificado(eventoId, userDetails.getUsuario());
            model.addAttribute("certificado", certificado);
            return "participante/certificado";
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
            return "redirect:/participante/inscricoes";
        }
    }
}
