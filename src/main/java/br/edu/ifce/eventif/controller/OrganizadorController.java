package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.dto.AtividadeFormDTO;
import br.edu.ifce.eventif.dto.EventoFormDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.security.CustomUserDetails;
import br.edu.ifce.eventif.service.AtividadeService;
import br.edu.ifce.eventif.service.CategoriaService;
import br.edu.ifce.eventif.service.EventoService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/organizador")
public class OrganizadorController {

    private final EventoService eventoService;
    private final AtividadeService atividadeService;
    private final CategoriaService categoriaService;

    public OrganizadorController(EventoService eventoService,
                                 AtividadeService atividadeService,
                                 CategoriaService categoriaService) {
        this.eventoService = eventoService;
        this.atividadeService = atividadeService;
        this.categoriaService = categoriaService;
    }

    @GetMapping("/eventos")
    public String meusEventos(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        model.addAttribute("eventos", eventoService.listarEventosDoOrganizador(userDetails.getId()));
        return "organizador/meus-eventos";
    }

    @GetMapping("/eventos/novo")
    public String novoEventoForm(Model model) {
        model.addAttribute("evento", new EventoFormDTO());
        model.addAttribute("categorias", categoriaService.listarTodas());
        return "organizador/evento-form";
    }

    @PostMapping("/eventos/novo")
    public String criarEvento(@Valid @ModelAttribute("evento") EventoFormDTO dto,
                              BindingResult bindingResult,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("categorias", categoriaService.listarTodas());
            return "organizador/evento-form";
        }

        try {
            eventoService.criarEvento(dto, userDetails.getUsuario());
            redirectAttributes.addFlashAttribute("sucesso", "Evento criado em rascunho com sucesso.");
            return "redirect:/organizador/eventos";
        } catch (BusinessException e) {
            model.addAttribute("erro", e.getMessage());
            model.addAttribute("categorias", categoriaService.listarTodas());
            return "organizador/evento-form";
        }
    }

    @GetMapping("/eventos/{id}/editar")
    public String editarEventoForm(@PathVariable Long id,
                                   @AuthenticationPrincipal CustomUserDetails userDetails,
                                   Model model) {
        Evento evento = eventoService.buscarEventoDoOrganizador(id, userDetails.getUsuario());
        model.addAttribute("evento", EventoFormDTO.fromEntity(evento));
        model.addAttribute("categorias", categoriaService.listarTodas());
        return "organizador/evento-form";
    }

    @PostMapping("/eventos/{id}/editar")
    public String editarEvento(@PathVariable Long id,
                               @Valid @ModelAttribute("evento") EventoFormDTO dto,
                               BindingResult bindingResult,
                               @AuthenticationPrincipal CustomUserDetails userDetails,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        dto.setId(id);
        if (bindingResult.hasErrors()) {
            model.addAttribute("categorias", categoriaService.listarTodas());
            return "organizador/evento-form";
        }

        try {
            eventoService.editarEvento(id, dto, userDetails.getUsuario());
            redirectAttributes.addFlashAttribute("sucesso", "Evento atualizado com sucesso.");
            return "redirect:/organizador/eventos";
        } catch (BusinessException e) {
            model.addAttribute("erro", e.getMessage());
            model.addAttribute("categorias", categoriaService.listarTodas());
            return "organizador/evento-form";
        }
    }

    @PostMapping("/eventos/{id}/excluir")
    public String excluirEvento(@PathVariable Long id,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                RedirectAttributes redirectAttributes) {
        try {
            eventoService.excluirEvento(id, userDetails.getUsuario());
            redirectAttributes.addFlashAttribute("sucesso", "Evento excluído com sucesso.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/organizador/eventos";
    }

    @PostMapping("/eventos/{id}/publicar")
    public String publicarEvento(@PathVariable Long id,
                                 @AuthenticationPrincipal CustomUserDetails userDetails,
                                 RedirectAttributes redirectAttributes) {
        try {
            eventoService.publicarEvento(id, userDetails.getUsuario());
            redirectAttributes.addFlashAttribute("sucesso", "Evento publicado com sucesso.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/organizador/eventos";
    }

    @PostMapping("/eventos/{id}/encerrar")
    public String encerrarEvento(@PathVariable Long id,
                                 @AuthenticationPrincipal CustomUserDetails userDetails,
                                 RedirectAttributes redirectAttributes) {
        try {
            eventoService.encerrarEvento(id, userDetails.getUsuario());
            redirectAttributes.addFlashAttribute("sucesso", "Evento encerrado com sucesso.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/organizador/eventos";
    }

    @GetMapping("/eventos/{eventoId}/atividades")
    public String listarAtividades(@PathVariable Long eventoId,
                                   @RequestParam(required = false) Long editarId,
                                   @AuthenticationPrincipal CustomUserDetails userDetails,
                                   Model model) {
        Evento evento = eventoService.buscarEventoDoOrganizador(eventoId, userDetails.getUsuario());
        model.addAttribute("evento", evento);
        model.addAttribute("atividades", atividadeService.listarAtividadesDoEvento(eventoId, userDetails.getUsuario()));
        model.addAttribute("tipos", TipoAtividade.values());

        if (editarId != null) {
            Atividade atividade = atividadeService.buscarAtividadeDoOrganizador(editarId, userDetails.getUsuario());
            if (!atividade.getEvento().getId().equals(eventoId)) {
                model.addAttribute("erro", "A atividade selecionada não pertence a este evento.");
                model.addAttribute("atividadeForm", new AtividadeFormDTO());
            } else {
                model.addAttribute("atividadeForm", AtividadeFormDTO.fromEntity(atividade));
            }
        } else {
            model.addAttribute("atividadeForm", new AtividadeFormDTO());
        }

        return "organizador/atividades";
    }

    @PostMapping("/eventos/{eventoId}/atividades/salvar")
    public String salvarAtividade(@PathVariable Long eventoId,
                                  @Valid @ModelAttribute("atividadeForm") AtividadeFormDTO dto,
                                  BindingResult bindingResult,
                                  @AuthenticationPrincipal CustomUserDetails userDetails,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            Evento evento = eventoService.buscarEventoDoOrganizador(eventoId, userDetails.getUsuario());
            model.addAttribute("evento", evento);
            model.addAttribute("atividades", atividadeService.listarAtividadesDoEvento(eventoId, userDetails.getUsuario()));
            model.addAttribute("tipos", TipoAtividade.values());
            return "organizador/atividades";
        }

        try {
            boolean edicao = dto.getId() != null;
            if (edicao) {
                atividadeService.editarAtividade(eventoId, dto.getId(), dto, userDetails.getUsuario());
            } else {
                atividadeService.criarAtividade(eventoId, dto, userDetails.getUsuario());
            }
            redirectAttributes.addFlashAttribute("sucesso",
                    edicao ? "Atividade atualizada com sucesso." : "Atividade cadastrada com sucesso.");
            return "redirect:/organizador/eventos/" + eventoId + "/atividades";
        } catch (BusinessException e) {
            Evento evento = eventoService.buscarEventoDoOrganizador(eventoId, userDetails.getUsuario());
            model.addAttribute("evento", evento);
            model.addAttribute("atividades", atividadeService.listarAtividadesDoEvento(eventoId, userDetails.getUsuario()));
            model.addAttribute("tipos", TipoAtividade.values());
            model.addAttribute("erro", e.getMessage());
            return "organizador/atividades";
        }
    }

    @PostMapping("/eventos/{eventoId}/atividades/{atividadeId}/excluir")
    public String excluirAtividade(@PathVariable Long eventoId,
                                   @PathVariable Long atividadeId,
                                   @AuthenticationPrincipal CustomUserDetails userDetails,
                                   RedirectAttributes redirectAttributes) {
        try {
            atividadeService.excluirAtividade(eventoId, atividadeId, userDetails.getUsuario());
            redirectAttributes.addFlashAttribute("sucesso", "Atividade excluída com sucesso.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/organizador/eventos/" + eventoId + "/atividades";
    }

    @GetMapping("/atividades/{atividadeId}/inscritos")
    public String listarInscritos(@PathVariable Long atividadeId,
                                  @AuthenticationPrincipal CustomUserDetails userDetails,
                                  Model model) {
        Atividade atividade = atividadeService.buscarAtividadeDoOrganizador(atividadeId, userDetails.getUsuario());
        model.addAttribute("atividade", atividade);
        model.addAttribute("evento", atividade.getEvento());
        model.addAttribute("inscricoes", atividadeService.listarInscritosDaAtividade(atividadeId, userDetails.getUsuario()));
        return "organizador/inscritos";
    }

    @PostMapping("/atividades/{atividadeId}/presencas")
    public String registrarPresencas(@PathVariable Long atividadeId,
                                     @RequestParam(required = false) List<Long> inscricoesPresentesIds,
                                     @AuthenticationPrincipal CustomUserDetails userDetails,
                                     RedirectAttributes redirectAttributes) {
        atividadeService.registrarPresencas(atividadeId, inscricoesPresentesIds, userDetails.getUsuario());
        redirectAttributes.addFlashAttribute("sucesso", "Lista de presenças salva com sucesso.");
        return "redirect:/organizador/atividades/" + atividadeId + "/inscritos";
    }
}
