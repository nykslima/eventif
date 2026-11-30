package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.dto.EventoDetalhesDTO;
import br.edu.ifce.eventif.security.CustomUserDetails;
import br.edu.ifce.eventif.service.CategoriaService;
import br.edu.ifce.eventif.service.EventoService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PublicController {

    private final EventoService eventoService;
    private final CategoriaService categoriaService;

    public PublicController(EventoService eventoService, CategoriaService categoriaService) {
        this.eventoService = eventoService;
        this.categoriaService = categoriaService;
    }

    @GetMapping("/")
    public String index(@RequestParam(required = false) Long categoriaId,
                        @PageableDefault(size = 6, sort = "dataInicio", direction = Sort.Direction.ASC) Pageable pageable,
                        Model model) {
        model.addAttribute("paginaEventos", eventoService.listarEventosPublicados(categoriaId, pageable));
        model.addAttribute("categorias", categoriaService.listarTodas());
        model.addAttribute("categoriaSelecionada", categoriaId);
        return "publico/index";
    }

    @GetMapping("/eventos/{id}")
    public String detalhesEvento(@PathVariable Long id,
                                 Authentication authentication,
                                 Model model) {
        Long participanteId = null;
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof CustomUserDetails userDetails
                && authentication.getAuthorities().stream()
                .anyMatch(auth -> "ROLE_PARTICIPANTE".equals(auth.getAuthority()))) {
            participanteId = userDetails.getId();
        }

        EventoDetalhesDTO detalhes = eventoService.buscarDetalhesPublicos(id, participanteId);
        model.addAttribute("detalhes", detalhes);
        model.addAttribute("evento", detalhes.getEvento());
        model.addAttribute("atividades", detalhes.getAtividades());
        return "publico/evento-detalhes";
    }
}
