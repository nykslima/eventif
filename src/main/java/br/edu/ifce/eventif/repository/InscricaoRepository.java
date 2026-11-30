package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Inscricao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InscricaoRepository extends JpaRepository<Inscricao, Long> {

    long countByAtividadeId(Long atividadeId);

    boolean existsByUsuarioIdAndAtividadeId(Long usuarioId, Long atividadeId);

    Optional<Inscricao> findByUsuarioIdAndAtividadeId(Long usuarioId, Long atividadeId);

    List<Inscricao> findByUsuarioId(Long usuarioId);

    List<Inscricao> findByUsuarioIdOrderByDataHoraDesc(Long usuarioId);

    List<Inscricao> findByAtividadeIdOrderByUsuarioNomeAsc(Long atividadeId);

    List<Inscricao> findByAtividadeEventoId(Long eventoId);

    List<Inscricao> findByUsuarioIdAndAtividadeEventoId(Long usuarioId, Long eventoId);

    List<Inscricao> findByUsuarioIdAndAtividadeEventoIdAndPresenteTrue(Long usuarioId, Long eventoId);

    boolean existsByUsuarioIdAndAtividadeEventoIdAndPresenteTrue(Long usuarioId, Long eventoId);

    @Query("""
            SELECT COUNT(i) > 0
            FROM Inscricao i
            WHERE i.usuario.id = :usuarioId
              AND i.atividade.inicio < :fim
              AND i.atividade.fim > :inicio
            """)
    boolean existsConflitoHorario(@Param("usuarioId") Long usuarioId,
                                  @Param("inicio") LocalDateTime inicio,
                                  @Param("fim") LocalDateTime fim);
}
