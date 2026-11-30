package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.CadastroUsuarioDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import br.edu.ifce.eventif.security.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UsuarioService {

    private static final String ROLE_PARTICIPANTE = "ROLE_PARTICIPANTE";
    private static final String ROLE_ORGANIZADOR = "ROLE_ORGANIZADOR";
    private static final String ROLE_ADMIN = "ROLE_ADMIN";

    private final UsuarioRepository usuarioRepository;
    private final PerfilRepository perfilRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          PerfilRepository perfilRepository,
                          PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.perfilRepository = perfilRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Usuario cadastrarParticipante(CadastroUsuarioDTO dto) {
        String email = dto.getEmail().trim().toLowerCase();
        String nome = dto.getNome().trim();

        if (usuarioRepository.existsByEmail(email)) {
            throw new BusinessException("Já existe um usuário cadastrado com este e-mail.");
        }

        Perfil perfilParticipante = perfilRepository.findByNome(ROLE_PARTICIPANTE)
                .orElseThrow(() -> new BusinessException("Perfil padrão de participante não encontrado."));

        Usuario usuario = new Usuario(nome, email, passwordEncoder.encode(dto.getSenha()));
        usuario.setAtivo(true);
        usuario.getPerfis().add(perfilParticipante);

        return usuarioRepository.save(usuario);
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorEmail(String email) {
        String emailNormalizado = email == null ? "" : email.trim().toLowerCase();
        return usuarioRepository.findByEmail(emailNormalizado)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado."));
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarTodos() {
        return usuarioRepository.findAllByOrderByNomeAsc();
    }

    @Transactional
    public boolean alternarPerfilOrganizador(Long usuarioId) {
        Long usuarioLogadoId = null;
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null) {
            if (authentication.getPrincipal() instanceof CustomUserDetails userDetails) {
                usuarioLogadoId = userDetails.getId();
            } else if (authentication.getName() != null) {
                usuarioLogadoId = usuarioRepository.findByEmail(authentication.getName().trim().toLowerCase())
                        .map(Usuario::getId)
                        .orElse(null);
            }
        }
        return alternarPerfilOrganizador(usuarioId, usuarioLogadoId);
    }

    @Transactional
    public boolean alternarPerfilOrganizador(Long usuarioId, Long usuarioLogadoId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado."));

        if (usuarioLogadoId != null && usuarioLogadoId.equals(usuario.getId())) {
            throw new BusinessException("Não é permitido alterar o próprio perfil.");
        }

        Perfil perfilOrganizador = perfilRepository.findByNome(ROLE_ORGANIZADOR)
                .orElseThrow(() -> new BusinessException("Perfil de organizador não encontrado."));

        boolean possuiOrganizador = usuario.getPerfis().stream()
                .anyMatch(perfil -> ROLE_ORGANIZADOR.equals(perfil.getNome()));

        boolean concedido;
        if (possuiOrganizador) {
            usuario.getPerfis().removeIf(perfil -> ROLE_ORGANIZADOR.equals(perfil.getNome()));
            if (usuario.getPerfis().isEmpty()) {
                Perfil perfilParticipante = perfilRepository.findByNome(ROLE_PARTICIPANTE)
                        .orElseThrow(() -> new BusinessException("Perfil padrão de participante não encontrado."));
                usuario.getPerfis().add(perfilParticipante);
            }
            concedido = false;
        } else {
            usuario.getPerfis().add(perfilOrganizador);
            concedido = true;
        }

        long adminsAtivos = usuarioRepository.findAll().stream()
                .filter(u -> u.isAtivo() && u.getPerfis().stream().anyMatch(p -> ROLE_ADMIN.equals(p.getNome())))
                .count();
        if (adminsAtivos == 0) {
            throw new BusinessException("O sistema não pode ficar sem administrador.");
        }

        usuarioRepository.save(usuario);
        return concedido;
    }
}
