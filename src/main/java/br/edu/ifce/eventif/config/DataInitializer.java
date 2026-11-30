package br.edu.ifce.eventif.config;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
public class DataInitializer implements CommandLineRunner {

    private final PerfilRepository perfilRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
    private final EventoRepository eventoRepository;
    private final AtividadeRepository atividadeRepository;
    private final InscricaoRepository inscricaoRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(PerfilRepository perfilRepository,
                           UsuarioRepository usuarioRepository,
                           CategoriaRepository categoriaRepository,
                           EventoRepository eventoRepository,
                           AtividadeRepository atividadeRepository,
                           InscricaoRepository inscricaoRepository,
                           PasswordEncoder passwordEncoder) {
        this.perfilRepository = perfilRepository;
        this.usuarioRepository = usuarioRepository;
        this.categoriaRepository = categoriaRepository;
        this.eventoRepository = eventoRepository;
        this.atividadeRepository = atividadeRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (perfilRepository.count() > 0) {
            return;
        }

        Perfil roleParticipante = perfilRepository.save(new Perfil("ROLE_PARTICIPANTE"));
        Perfil roleOrganizador = perfilRepository.save(new Perfil("ROLE_ORGANIZADOR"));
        Perfil roleAdmin = perfilRepository.save(new Perfil("ROLE_ADMIN"));

        Usuario admin = criarUsuario("Administrador EventIF", "admin@eventif.edu.br", "admin123", roleAdmin);
        Usuario organizador1 = criarUsuario("Organizador Principal", "organizador@eventif.edu.br", "org123", roleOrganizador);
        Usuario organizador2 = criarUsuario("Segundo Organizador", "organizador2@eventif.edu.br", "org123", roleOrganizador);
        Usuario participante = criarUsuario("Participante Exemplo", "participante@eventif.edu.br", "part123", roleParticipante);

        Categoria catTecnologia = categoriaRepository.save(new Categoria("Tecnologia"));
        Categoria catCiencia = categoriaRepository.save(new Categoria("Ciência e Inovação"));

        LocalDate hoje = LocalDate.now();

        LocalDate inicioEv1 = hoje.plusDays(15);
        LocalDate fimEv1 = hoje.plusDays(17);
        Evento evento1 = criarEvento(
                "Semana de Engenharia de Software IFCE",
                "Encontro acadêmico com palestras e oficinas práticas sobre arquitetura, Java e desenvolvimento web.",
                "Auditório Central - Campus Fortaleza",
                inicioEv1,
                fimEv1,
                StatusEvento.PUBLICADO,
                catTecnologia,
                organizador1
        );
        criarAtividade(
                "Arquitetura Limpa com Spring Boot",
                TipoAtividade.PALESTRA,
                "Prof. Carlos Eduardo",
                inicioEv1.atTime(9, 0),
                inicioEv1.atTime(11, 0),
                2,
                80,
                evento1
        );
        criarAtividade(
                "Oficina de Testes Automatizados com JUnit 5",
                TipoAtividade.OFICINA,
                "Profa. Ana Beatriz",
                inicioEv1.plusDays(1).atTime(14, 0),
                inicioEv1.plusDays(1).atTime(18, 0),
                4,
                30,
                evento1
        );

        LocalDate inicioEv2 = hoje.plusDays(30);
        LocalDate fimEv2 = hoje.plusDays(32);
        Evento evento2 = criarEvento(
                "Simpósio de Ciência, Dados e Inovação",
                "Debates e minicursos sobre ciência de dados aplicada, pesquisa científica e inovação tecnológica.",
                "Bloco de Inovação - Sala Multiuso",
                inicioEv2,
                fimEv2,
                StatusEvento.PUBLICADO,
                catCiencia,
                organizador2
        );
        criarAtividade(
                "Inteligência Artificial na Educação",
                TipoAtividade.PALESTRA,
                "Prof. Marcos Vinícius",
                inicioEv2.atTime(10, 0),
                inicioEv2.atTime(12, 0),
                2,
                100,
                evento2
        );
        criarAtividade(
                "Minicurso de Análise Exploratória de Dados",
                TipoAtividade.MINICURSO,
                "Profa. Juliana Rocha",
                inicioEv2.plusDays(1).atTime(13, 30),
                inicioEv2.plusDays(1).atTime(17, 30),
                4,
                25,
                evento2
        );

        LocalDate inicioEv3 = hoje.minusDays(20);
        LocalDate fimEv3 = hoje.minusDays(18);
        Evento eventoEncerrado = criarEvento(
                "Jornada de Desenvolvimento Web IFCE",
                "Edição anterior dedicada a fundamentos de programação web, segurança e bancos de dados relacionais.",
                "Auditório de Informática",
                inicioEv3,
                fimEv3,
                StatusEvento.ENCERRADO,
                catTecnologia,
                organizador1
        );
        Atividade atvEncerrada1 = criarAtividade(
                "Boas Práticas em Spring Security",
                TipoAtividade.PALESTRA,
                "Prof. Rafael Mendes",
                inicioEv3.atTime(9, 0),
                inicioEv3.atTime(12, 0),
                3,
                60,
                eventoEncerrado
        );
        criarAtividade(
                "Oficina de Modelagem Relacional com PostgreSQL",
                TipoAtividade.OFICINA,
                "Profa. Fernanda Lima",
                inicioEv3.plusDays(1).atTime(14, 0),
                inicioEv3.plusDays(1).atTime(17, 0),
                3,
                35,
                eventoEncerrado
        );

        Inscricao inscricaoPresente = new Inscricao(participante, atvEncerrada1);
        inscricaoPresente.setDataHora(inicioEv3.minusDays(5).atTime(10, 0));
        inscricaoPresente.setPresente(true);
        inscricaoRepository.save(inscricaoPresente);
    }

    private Usuario criarUsuario(String nome, String email, String senhaPura, Perfil perfil) {
        Usuario usuario = new Usuario(nome, email, passwordEncoder.encode(senhaPura));
        usuario.setAtivo(true);
        usuario.getPerfis().add(perfil);
        return usuarioRepository.save(usuario);
    }

    private Evento criarEvento(String titulo,
                               String descricao,
                               String local,
                               LocalDate dataInicio,
                               LocalDate dataFim,
                               StatusEvento status,
                               Categoria categoria,
                               Usuario organizador) {
        Evento evento = new Evento();
        evento.setTitulo(titulo);
        evento.setDescricao(descricao);
        evento.setLocal(local);
        evento.setDataInicio(dataInicio);
        evento.setDataFim(dataFim);
        evento.setStatus(status);
        evento.setCategoria(categoria);
        evento.setOrganizador(organizador);
        return eventoRepository.save(evento);
    }

    private Atividade criarAtividade(String titulo,
                                     TipoAtividade tipo,
                                     String ministrante,
                                     LocalDateTime inicio,
                                     LocalDateTime fim,
                                     Integer cargaHoraria,
                                     Integer vagas,
                                     Evento evento) {
        Atividade atividade = new Atividade();
        atividade.setTitulo(titulo);
        atividade.setTipo(tipo);
        atividade.setMinistrante(ministrante);
        atividade.setInicio(inicio);
        atividade.setFim(fim);
        atividade.setCargaHoraria(cargaHoraria);
        atividade.setVagas(vagas);
        atividade.setEvento(evento);
        return atividadeRepository.save(atividade);
    }
}
