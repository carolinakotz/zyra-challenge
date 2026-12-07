package br.com.zyra.dao;

import br.com.zyra.exception.AcessoDadosException;
import br.com.zyra.model.Realizacao;
import br.com.zyra.model.StatusRealizacao;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// único lugar com SQL da tabela ZYRA2_REALIZACAO
// as datas chegam e saem em UTC; quem calcula "hoje" e "nesta semana" (fuso de São Paulo) é o BO
@Repository
public class RealizacaoDAO {

    // realizações que "contam" para frequência e limite diário: as que ainda podem gerar ou já geraram pontos
    // (recusadas e canceladas não impedem tentar de novo)
    private static final String STATUS_QUE_CONTAM_1 = StatusRealizacao.PENDENTE.name();
    private static final String STATUS_QUE_CONTAM_2 = StatusRealizacao.APROVADA.name();

    private final DataSource dataSource;

    public RealizacaoDAO(DataSource dataSource) {
        // envolve o DataSource do Spring: dentro de um @Transactional, usa a mesma conexão da transação
        this.dataSource = new TransactionAwareDataSourceProxy(dataSource);
    }

    // pega o próximo id da sequence; o BO chama antes de inserir
    public Long proximoId() {
        String sql = "SELECT nextval('ZYRA2_SEQ_REALIZACAO')";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql);
             ResultSet resultado = comando.executeQuery()) {
            resultado.next();
            return resultado.getLong(1);
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao gerar o id da realização.", e);
        }
    }

    // grava a realização; id, pontos, status e datas já vêm preenchidos pelo BO
    public Realizacao inserir(Realizacao realizacao) {
        String sql = "INSERT INTO ZYRA2_REALIZACAO "
                + "(ID_REALIZACAO, ID_USUARIO, ID_MISSAO, PONTOS, STATUS, COMPROVANTE, DATA_ENVIO, DATA_AVALIACAO) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, realizacao.getIdRealizacao());
            comando.setLong(2, realizacao.getIdUsuario());
            comando.setLong(3, realizacao.getIdMissao());
            comando.setInt(4, realizacao.getPontos());
            comando.setString(5, realizacao.getStatus().name());
            if (realizacao.getComprovante() == null) {
                comando.setNull(6, Types.VARCHAR);
            } else {
                comando.setString(6, realizacao.getComprovante());
            }
            comando.setTimestamp(7, Timestamp.valueOf(realizacao.getDataEnvio()));
            if (realizacao.getDataAvaliacao() == null) {
                comando.setNull(8, Types.TIMESTAMP);
            } else {
                comando.setTimestamp(8, Timestamp.valueOf(realizacao.getDataAvaliacao()));
            }
            comando.executeUpdate();
            return realizacao;
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao gravar a realização.", e);
        }
    }

    // true se o usuário já tem uma realização PENDENTE ou APROVADA desta missão
    // inicio e fim nulos: em qualquer data (frequência UNICA); senão, enviada em [inicio, fim)
    public boolean existeNoPeriodo(Long idUsuario, Long idMissao, LocalDateTime inicio, LocalDateTime fim) {
        String sql = "SELECT COUNT(*) FROM ZYRA2_REALIZACAO "
                + "WHERE ID_USUARIO = ? AND ID_MISSAO = ? AND STATUS IN (?, ?)"
                + (inicio == null ? "" : " AND DATA_ENVIO >= ? AND DATA_ENVIO < ?");
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            comando.setLong(2, idMissao);
            comando.setString(3, STATUS_QUE_CONTAM_1);
            comando.setString(4, STATUS_QUE_CONTAM_2);
            if (inicio != null) {
                comando.setTimestamp(5, Timestamp.valueOf(inicio));
                comando.setTimestamp(6, Timestamp.valueOf(fim));
            }
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1) > 0;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao conferir a frequência da missão.", e);
        }
    }

    // soma dos pontos das realizações PENDENTE e APROVADA enviadas em [inicio, fim) (limite diário)
    public int somarPontosNoPeriodo(Long idUsuario, LocalDateTime inicio, LocalDateTime fim) {
        String sql = "SELECT COALESCE(SUM(PONTOS), 0) FROM ZYRA2_REALIZACAO "
                + "WHERE ID_USUARIO = ? AND STATUS IN (?, ?) AND DATA_ENVIO >= ? AND DATA_ENVIO < ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            comando.setString(2, STATUS_QUE_CONTAM_1);
            comando.setString(3, STATUS_QUE_CONTAM_2);
            comando.setTimestamp(4, Timestamp.valueOf(inicio));
            comando.setTimestamp(5, Timestamp.valueOf(fim));
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getInt(1);
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao somar os pontos do dia.", e);
        }
    }

    // pontos "em análise": soma das realizações PENDENTE do usuário (não contam no saldo)
    public int somarPontosPendentes(Long idUsuario) {
        String sql = "SELECT COALESCE(SUM(PONTOS), 0) FROM ZYRA2_REALIZACAO WHERE ID_USUARIO = ? AND STATUS = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            comando.setString(2, StatusRealizacao.PENDENTE.name());
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getInt(1);
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao somar os pontos em análise.", e);
        }
    }

    // uma página das realizações do usuário, das mais recentes para as mais antigas, já com o nome da missão
    // status nulo: todas; senão, só as daquele status
    public List<Realizacao> listarPorUsuario(Long idUsuario, StatusRealizacao status, int pagina, int tamanho) {
        String sql = "SELECT r.ID_REALIZACAO, r.ID_USUARIO, r.ID_MISSAO, m.NOME_MISSAO, r.PONTOS, r.STATUS, "
                + "r.COMPROVANTE, r.MOTIVO_RECUSA, r.DATA_ENVIO, r.DATA_AVALIACAO, r.ID_AVALIADOR "
                + "FROM ZYRA2_REALIZACAO r JOIN ZYRA2_MISSAO m ON m.ID_MISSAO = r.ID_MISSAO "
                + "WHERE r.ID_USUARIO = ?"
                + (status == null ? "" : " AND r.STATUS = ?")
                + " ORDER BY r.DATA_ENVIO DESC, r.ID_REALIZACAO DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            int indice = 1;
            comando.setLong(indice++, idUsuario);
            if (status != null) {
                comando.setString(indice++, status.name());
            }
            // long para a conta não estourar com uma página muito alta
            comando.setLong(indice++, (long) pagina * tamanho);
            comando.setInt(indice, tamanho);
            try (ResultSet resultado = comando.executeQuery()) {
                List<Realizacao> realizacoes = new ArrayList<>();
                while (resultado.next()) {
                    realizacoes.add(converter(resultado));
                }
                return realizacoes;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao listar as realizações.", e);
        }
    }

    // colunas da fila do admin: a realização, o nome da missão e o nome do usuário (nunca o e-mail)
    private static final String SELECT_COM_NOMES = "SELECT r.ID_REALIZACAO, r.ID_USUARIO, r.ID_MISSAO, m.NOME_MISSAO, "
            + "u.NOME AS NOME_USUARIO, r.PONTOS, r.STATUS, r.COMPROVANTE, r.MOTIVO_RECUSA, r.DATA_ENVIO, "
            + "r.DATA_AVALIACAO, r.ID_AVALIADOR "
            + "FROM ZYRA2_REALIZACAO r "
            + "JOIN ZYRA2_MISSAO m ON m.ID_MISSAO = r.ID_MISSAO "
            + "JOIN ZYRA2_USUARIO u ON u.ID_USUARIO = r.ID_USUARIO ";

    // Optional vazio quando o id não existe; já com o nome da missão e do usuário
    public Optional<Realizacao> buscarPorId(Long idRealizacao) {
        String sql = SELECT_COM_NOMES + "WHERE r.ID_REALIZACAO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idRealizacao);
            try (ResultSet resultado = comando.executeQuery()) {
                if (resultado.next()) {
                    return Optional.of(converterComUsuario(resultado));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao buscar a realização.", e);
        }
    }

    // fila do admin: uma página das realizações de um status, das MAIS ANTIGAS para as mais novas
    public List<Realizacao> listarPorStatus(StatusRealizacao status, int pagina, int tamanho) {
        String sql = SELECT_COM_NOMES + "WHERE r.STATUS = ? "
                + "ORDER BY r.DATA_ENVIO, r.ID_REALIZACAO OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, status.name());
            // long para a conta não estourar com uma página muito alta
            comando.setLong(2, (long) pagina * tamanho);
            comando.setInt(3, tamanho);
            try (ResultSet resultado = comando.executeQuery()) {
                List<Realizacao> realizacoes = new ArrayList<>();
                while (resultado.next()) {
                    realizacoes.add(converterComUsuario(resultado));
                }
                return realizacoes;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao listar as realizações.", e);
        }
    }

    // quantas realizações existem com o status (contador da fila do admin)
    public long contarPorStatus(StatusRealizacao status) {
        String sql = "SELECT COUNT(*) FROM ZYRA2_REALIZACAO WHERE STATUS = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, status.name());
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1);
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao contar as realizações.", e);
        }
    }

    // quantas realizações do usuário estão com o status (detalhe do usuário no admin)
    public long contarPorUsuarioEStatus(Long idUsuario, StatusRealizacao status) {
        String sql = "SELECT COUNT(*) FROM ZYRA2_REALIZACAO WHERE ID_USUARIO = ? AND STATUS = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            comando.setString(2, status.name());
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1);
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao contar as realizações do usuário.", e);
        }
    }

    // grava a avaliação do admin (APROVADA ou RECUSADA), mas SÓ se a realização ainda estiver PENDENTE.
    // devolve false quando nada mudou (já avaliada ou inexistente): é a última garantia contra avaliar duas vezes
    public boolean avaliar(Long idRealizacao, StatusRealizacao novoStatus, String motivoRecusa, Long idAvaliador,
                           LocalDateTime dataAvaliacao) {
        String sql = "UPDATE ZYRA2_REALIZACAO SET STATUS = ?, MOTIVO_RECUSA = ?, ID_AVALIADOR = ?, DATA_AVALIACAO = ? "
                + "WHERE ID_REALIZACAO = ? AND STATUS = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, novoStatus.name());
            if (motivoRecusa == null) {
                comando.setNull(2, Types.VARCHAR);
            } else {
                comando.setString(2, motivoRecusa);
            }
            comando.setLong(3, idAvaliador);
            comando.setTimestamp(4, Timestamp.valueOf(dataAvaliacao));
            comando.setLong(5, idRealizacao);
            comando.setString(6, StatusRealizacao.PENDENTE.name());
            return comando.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao avaliar a realização.", e);
        }
    }

    // true se a missão já tem alguma realização (de qualquer status): nesse caso ela não pode ser excluída
    public boolean existePorMissao(Long idMissao) {
        String sql = "SELECT COUNT(*) FROM ZYRA2_REALIZACAO WHERE ID_MISSAO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idMissao);
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1) > 0;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao verificar as realizações da missão.", e);
        }
    }

    // exclusão de conta: as realizações PENDENTE do usuário passam a CANCELADA
    public int cancelarPendentes(Long idUsuario) {
        String sql = "UPDATE ZYRA2_REALIZACAO SET STATUS = ? WHERE ID_USUARIO = ? AND STATUS = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, StatusRealizacao.CANCELADA.name());
            comando.setLong(2, idUsuario);
            comando.setString(3, StatusRealizacao.PENDENTE.name());
            return comando.executeUpdate();
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao cancelar as realizações pendentes.", e);
        }
    }

    // exclusão de conta: apaga os comprovantes de todas as realizações do usuário (podem ter dados pessoais)
    public int apagarComprovantes(Long idUsuario) {
        String sql = "UPDATE ZYRA2_REALIZACAO SET COMPROVANTE = NULL WHERE ID_USUARIO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            return comando.executeUpdate();
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao apagar os comprovantes.", e);
        }
    }

    // transforma a linha atual do ResultSet em um model Realizacao (com o nome da missão do JOIN)
    private Realizacao converter(ResultSet resultado) throws SQLException {
        Realizacao realizacao = new Realizacao();
        realizacao.setIdRealizacao(resultado.getLong("ID_REALIZACAO"));
        realizacao.setIdUsuario(resultado.getLong("ID_USUARIO"));
        realizacao.setIdMissao(resultado.getLong("ID_MISSAO"));
        realizacao.setNomeMissao(resultado.getString("NOME_MISSAO"));
        realizacao.setPontos(resultado.getInt("PONTOS"));
        realizacao.setStatus(StatusRealizacao.valueOf(resultado.getString("STATUS")));
        realizacao.setComprovante(resultado.getString("COMPROVANTE"));
        realizacao.setMotivoRecusa(resultado.getString("MOTIVO_RECUSA"));
        realizacao.setDataEnvio(paraData(resultado.getTimestamp("DATA_ENVIO")));
        realizacao.setDataAvaliacao(paraData(resultado.getTimestamp("DATA_AVALIACAO")));
        long idAvaliador = resultado.getLong("ID_AVALIADOR");
        realizacao.setIdAvaliador(resultado.wasNull() ? null : idAvaliador);
        return realizacao;
    }

    // igual ao converter, mais o nome do usuário (consultas com SELECT_COM_NOMES)
    private Realizacao converterComUsuario(ResultSet resultado) throws SQLException {
        Realizacao realizacao = converter(resultado);
        realizacao.setNomeUsuario(resultado.getString("NOME_USUARIO"));
        return realizacao;
    }

    private LocalDateTime paraData(Timestamp valor) {
        return valor == null ? null : valor.toLocalDateTime();
    }
}
