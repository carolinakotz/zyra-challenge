package br.com.zyra.dao;

import br.com.zyra.exception.AcessoDadosException;
import br.com.zyra.model.Resgate;
import br.com.zyra.model.StatusResgate;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

// único lugar com SQL da tabela ZYRA2_RESGATE
// as datas chegam e saem em UTC; os valores (taxa, total, centavos) já vêm calculados pelo ResgateBO
@Repository
public class ResgateDAO {

    private static final String COLUNAS = "ID_RESGATE, ID_USUARIO, PONTOS_CONVERTIDOS, PONTOS_TAXA, PONTOS_TOTAL, "
            + "VALOR_CENTAVOS, CODIGO_RECARGA, STATUS, DATA_RESGATE, DATA_CANCELAMENTO, ID_CANCELADOR";

    private final DataSource dataSource;

    public ResgateDAO(DataSource dataSource) {
        // envolve o DataSource do Spring: dentro de um @Transactional, usa a mesma conexão da transação
        this.dataSource = new TransactionAwareDataSourceProxy(dataSource);
    }

    // pega o próximo id da sequence; o BO chama antes de inserir
    public Long proximoId() {
        String sql = "SELECT ZYRA2_SEQ_RESGATE.NEXTVAL FROM DUAL";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql);
             ResultSet resultado = comando.executeQuery()) {
            resultado.next();
            return resultado.getLong(1);
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao gerar o id do resgate.", e);
        }
    }

    // grava o resgate; tudo já vem preenchido pelo BO (data em UTC)
    // o UNIQUE do código e os CHECKs do banco são a última garantia
    public Resgate inserir(Resgate resgate) {
        String sql = "INSERT INTO ZYRA2_RESGATE "
                + "(ID_RESGATE, ID_USUARIO, PONTOS_CONVERTIDOS, PONTOS_TAXA, PONTOS_TOTAL, VALOR_CENTAVOS, "
                + "CODIGO_RECARGA, STATUS, DATA_RESGATE) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, resgate.getIdResgate());
            comando.setLong(2, resgate.getIdUsuario());
            comando.setInt(3, resgate.getPontosConvertidos());
            comando.setInt(4, resgate.getPontosTaxa());
            comando.setInt(5, resgate.getPontosTotal());
            comando.setInt(6, resgate.getValorCentavos());
            comando.setString(7, resgate.getCodigoRecarga());
            comando.setString(8, resgate.getStatus().name());
            comando.setTimestamp(9, Timestamp.valueOf(resgate.getDataResgate()));
            comando.executeUpdate();
            return resgate;
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao gravar o resgate.", e);
        }
    }

    // true se algum resgate já usa este código (o BO sorteia outro)
    public boolean existeCodigo(String codigo) {
        String sql = "SELECT 1 FROM ZYRA2_RESGATE WHERE CODIGO_RECARGA = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, codigo);
            try (ResultSet resultado = comando.executeQuery()) {
                return resultado.next();
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao conferir o código de recarga.", e);
        }
    }

    // uma página do histórico do usuário, dos resgates mais recentes para os mais antigos
    public List<Resgate> listarPorUsuario(Long idUsuario, int pagina, int tamanho) {
        String sql = "SELECT " + COLUNAS + " FROM ZYRA2_RESGATE WHERE ID_USUARIO = ? "
                + "ORDER BY DATA_RESGATE DESC, ID_RESGATE DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            // long para a conta não estourar com uma página muito alta
            comando.setLong(2, (long) pagina * tamanho);
            comando.setInt(3, tamanho);
            try (ResultSet resultado = comando.executeQuery()) {
                List<Resgate> resgates = new ArrayList<>();
                while (resultado.next()) {
                    resgates.add(converter(resultado));
                }
                return resgates;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao listar os resgates.", e);
        }
    }

    // transforma a linha atual do ResultSet em um model Resgate
    private Resgate converter(ResultSet resultado) throws SQLException {
        Resgate resgate = new Resgate();
        resgate.setIdResgate(resultado.getLong("ID_RESGATE"));
        resgate.setIdUsuario(resultado.getLong("ID_USUARIO"));
        resgate.setPontosConvertidos(resultado.getInt("PONTOS_CONVERTIDOS"));
        resgate.setPontosTaxa(resultado.getInt("PONTOS_TAXA"));
        resgate.setPontosTotal(resultado.getInt("PONTOS_TOTAL"));
        resgate.setValorCentavos(resultado.getInt("VALOR_CENTAVOS"));
        resgate.setCodigoRecarga(resultado.getString("CODIGO_RECARGA"));
        resgate.setStatus(StatusResgate.valueOf(resultado.getString("STATUS")));
        Timestamp data = resultado.getTimestamp("DATA_RESGATE");
        resgate.setDataResgate(data == null ? null : data.toLocalDateTime());
        Timestamp cancelamento = resultado.getTimestamp("DATA_CANCELAMENTO");
        resgate.setDataCancelamento(cancelamento == null ? null : cancelamento.toLocalDateTime());
        long idCancelador = resultado.getLong("ID_CANCELADOR");
        resgate.setIdCancelador(resultado.wasNull() ? null : idCancelador);
        return resgate;
    }
}
