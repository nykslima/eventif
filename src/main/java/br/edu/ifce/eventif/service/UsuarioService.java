package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.CadastroUsuarioDTO;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {

    private static final String ROLE_PARTICIPANTE = "ROLE_PARTICIPANTE";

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
}
