package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.CategoriaDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final EventoRepository eventoRepository;

    public CategoriaService(CategoriaRepository categoriaRepository, EventoRepository eventoRepository) {
        this.categoriaRepository = categoriaRepository;
        this.eventoRepository = eventoRepository;
    }

    @Transactional(readOnly = true)
    public List<Categoria> listarTodas() {
        return categoriaRepository.findAllByOrderByNomeAsc();
    }

    @Transactional(readOnly = true)
    public Categoria buscarPorId(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Categoria não encontrada."));
    }

    @Transactional
    public Categoria salvar(CategoriaDTO dto) {
        String nomeNormalizado = dto.getNome().trim();

        Optional<Categoria> existente = categoriaRepository.findByNomeIgnoreCase(nomeNormalizado);
        if (existente.isPresent() && !existente.get().getId().equals(dto.getId())) {
            throw new BusinessException("Já existe uma categoria cadastrada com este nome.");
        }

        Categoria categoria = dto.getId() != null
                ? buscarPorId(dto.getId())
                : new Categoria();

        categoria.setNome(nomeNormalizado);
        return categoriaRepository.save(categoria);
    }

    @Transactional
    public void excluir(Long id) {
        Categoria categoria = buscarPorId(id);
        if (eventoRepository.existsByCategoriaId(id)) {
            throw new BusinessException("Não é possível excluir a categoria pois existem eventos vinculados a ela.");
        }
        categoriaRepository.delete(categoria);
    }
}
