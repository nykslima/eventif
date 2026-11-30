package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.dto.CategoriaDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.service.CategoriaService;
import br.edu.ifce.eventif.service.UsuarioService;
import jakarta.validation.Valid;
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

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final CategoriaService categoriaService;
    private final UsuarioService usuarioService;

    public AdminController(CategoriaService categoriaService, UsuarioService usuarioService) {
        this.categoriaService = categoriaService;
        this.usuarioService = usuarioService;
    }

    @GetMapping("/categorias")
    public String listarCategorias(@RequestParam(required = false) Long editarId,
                                   Model model,
                                   RedirectAttributes redirectAttributes) {
        model.addAttribute("categorias", categoriaService.listarTodas());

        if (editarId != null) {
            try {
                Categoria categoria = categoriaService.buscarPorId(editarId);
                model.addAttribute("categoria", new CategoriaDTO(categoria.getId(), categoria.getNome()));
            } catch (BusinessException e) {
                redirectAttributes.addFlashAttribute("erro", e.getMessage());
                return "redirect:/admin/categorias";
            }
        } else {
            model.addAttribute("categoria", new CategoriaDTO());
        }

        return "admin/categorias";
    }

    @PostMapping("/categorias/salvar")
    public String salvarCategoria(@Valid @ModelAttribute("categoria") CategoriaDTO dto,
                                  BindingResult bindingResult,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("categorias", categoriaService.listarTodas());
            return "admin/categorias";
        }

        try {
            boolean edicao = dto.getId() != null;
            categoriaService.salvar(dto);
            redirectAttributes.addFlashAttribute("sucesso",
                    edicao ? "Categoria atualizada com sucesso." : "Categoria cadastrada com sucesso.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/admin/categorias";
    }

    @PostMapping("/categorias/{id}/excluir")
    public String excluirCategoria(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            categoriaService.excluir(id);
            redirectAttributes.addFlashAttribute("sucesso", "Categoria excluída com sucesso.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/admin/categorias";
    }

    @GetMapping("/usuarios")
    public String listarUsuarios(Model model) {
        model.addAttribute("usuarios", usuarioService.listarTodos());
        return "admin/usuarios";
    }

    @PostMapping("/usuarios/{id}/toggle-organizador")
    public String alternarOrganizador(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            boolean concedido = usuarioService.alternarPerfilOrganizador(id);
            redirectAttributes.addFlashAttribute("sucesso",
                    concedido ? "Perfil de organizador concedido com sucesso."
                            : "Perfil de organizador revogado com sucesso.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/admin/usuarios";
    }
}
