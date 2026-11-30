package br.com.zyra.dao;

import br.com.zyra.exception.AcessoDadosException;
import br.com.zyra.model.MovimentoPontos;
import br.com.zyra.model.TipoMovimento;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

// único lugar com SQL da tabela ZYRA2_MOVIMENTO_PONTOS (o extrato)
// livro-razão: este DAO só INSERE e LÊ. Não existe método de alterar nem de apagar movimentos,
// de propósito: correções viram novos movimentos (estorno)
@Repository
public class MovimentoPontosDAO {

    private final DataSource dataSource;

    public MovimentoPontosDAO(DataSource dataSource) {
        // envolve o DataSource do Spring: dentro de um @Transactional, usa a mesma conexão da transação
        this.dataSource = new TransactionAwareDataSourceProxy(dataSource);
    }

    // pega o próximo id da sequence; o BO chama antes de inserir
    public Long proximoId() {
        String sql = "SELECT ZYRA2_SEQ_MOVIMENTO.NEXTVAL FROM DUAL";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql);
             ResultSet resultado = comando.executeQuery()) {
            resultado.next();
            return resultado.getLong(1);
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao gerar o id do movimento.", e);
        }
    }

    // grava um movimento; tudo já vem preenchido pelo BO (data em UTC)
    // o UNIQUE do banco impede dois créditos para a mesma realização
    public MovimentoPontos inserir(MovimentoPontos movimento) {
        String sql = "INSERT INTO ZYRA2_MOVIMENTO_PONTOS "
                + "(ID_MOVIMENTO, ID_USUARIO, TIPO, PONTOS, ID_REALIZACAO, ID_RESGATE, DESCRICAO, DATA_MOVIMENTO) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, movimento.getIdMovimento());
            comando.setLong(2, movimento.getIdUsuario());
            comando.setString(3, movimento.getTipo().name());
            comando.setInt(4, movimento.getPontos());
            if (movimento.getIdRealizacao() == null) {
                comando.setNull(5, Types.NUMERIC);
            } else {
                comando.setLong(5, movimento.getIdRealizacao());
            }
            if (movimento.getIdResgate() == null) {
                comando.setNull(6, Types.NUMERIC);
            } else {
                comando.setLong(6, movimento.getIdResgate());
            }
            comando.setString(7, movimento.getDescricao());
            comando.setTimestamp(8, Timestamp.valueOf(movimento.getDataMovimento()));
            comando.executeUpdate();
            return movimento;
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao gravar o movimento de pontos.", e);
        }
    }

    // saldo = soma dos CREDITO e ESTORNO menos a soma dos DEBITO (não existe coluna de saldo)
    public int calcularSaldo(Long idUsuario) {
        String sql = "SELECT NVL(SUM(CASE WHEN TIPO = ? THEN -PONTOS ELSE PONTOS END), 0) "
                + "FROM ZYRA2_MOVIMENTO_PONTOS WHERE ID_USUARIO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, TipoMovimento.DEBITO.name());
            comando.setLong(2, idUsuario);
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getInt(1);
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao calcular o saldo.", e);
        }
    }

    // uma página do extrato do usuário, dos movimentos mais recentes para os mais antigos
    public List<MovimentoPontos> listarPorUsuario(Long idUsuario, int pagina, int tamanho) {
        String sql = "SELECT ID_MOVIMENTO, ID_USUARIO, TIPO, PONTOS, ID_REALIZACAO, ID_RESGATE, DESCRICAO, DATA_MOVIMENTO "
                + "FROM ZYRA2_MOVIMENTO_PONTOS WHERE ID_USUARIO = ? "
                + "ORDER BY DATA_MOVIMENTO DESC, ID_MOVIMENTO DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            // long para a conta não estourar com uma página muito alta
            comando.setLong(2, (long) pagina * tamanho);
            comando.setInt(3, tamanho);
            try (ResultSet resultado = comando.executeQuery()) {
                List<MovimentoPontos> movimentos = new ArrayList<>();
                while (resultado.next()) {
                    movimentos.add(converter(resultado));
                }
                return movimentos;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao listar o extrato.", e);
        }
    }

    // transforma a linha atual do ResultSet em um model MovimentoPontos
    private MovimentoPontos converter(ResultSet resultado) throws SQLException {
        MovimentoPontos movimento = new MovimentoPontos();
        movimento.setIdMovimento(resultado.getLong("ID_MOVIMENTO"));
        movimento.setIdUsuario(resultado.getLong("ID_USUARIO"));
        movimento.setTipo(TipoMovimento.valueOf(resultado.getString("TIPO")));
        movimento.setPontos(resultado.getInt("PONTOS"));
        long idRealizacao = resultado.getLong("ID_REALIZACAO");
        movimento.setIdRealizacao(resultado.wasNull() ? null : idRealizacao);
        long idResgate = resultado.getLong("ID_RESGATE");
        movimento.setIdResgate(resultado.wasNull() ? null : idResgate);
        movimento.setDescricao(resultado.getString("DESCRICAO"));
        Timestamp data = resultado.getTimestamp("DATA_MOVIMENTO");
        movimento.setDataMovimento(data == null ? null : data.toLocalDateTime());
        return movimento;
    }
}
