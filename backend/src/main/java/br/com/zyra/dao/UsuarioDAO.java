package br.com.zyra.dao;

import br.com.zyra.exception.AcessoDadosException;
import br.com.zyra.exception.ConflitoException;
import br.com.zyra.model.Perfil;
import br.com.zyra.model.StatusConta;
import br.com.zyra.model.Usuario;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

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

// único lugar com SQL da tabela ZYRA2_USUARIO
// o e-mail chega aqui já em minúsculas (quem normaliza é o BO / o runner)
@Repository
public class UsuarioDAO {

    // mensagem do 409 de e-mail repetido; o UsuarioBO usa a mesma
    public static final String MENSAGEM_EMAIL_CADASTRADO = "Este e-mail já está cadastrado.";

    // mensagem do 409 de conta Google já ligada a outra conta do Zyra; o AutenticacaoBO usa a mesma
    public static final String MENSAGEM_GOOGLE_VINCULADO = "Esta conta Google já está vinculada a outra conta do Zyra.";

    // nome da restrição única do GOOGLE_SUB (db/postgres/schema.sql); aparece na mensagem do erro 23505.
    // o PostgreSQL guarda os nomes sem aspas em minúsculas, por isso a comparação ignora maiúsculas
    private static final String RESTRICAO_GOOGLE_SUB = "zyra2_uk_usuario_google_sub";

    // SQLSTATE 23505 = unique_violation (valor repetido numa restrição única)
    private static final String SQLSTATE_VALOR_DUPLICADO = "23505";

    // colunas lidas para montar o model Usuario
    private static final String COLUNAS = "ID_USUARIO, NOME, EMAIL, SENHA_HASH, GOOGLE_SUB, PERFIL, STATUS, "
            + "DATA_CRIACAO, DATA_ACEITE_TERMOS, DATA_ATUALIZACAO";

    private final DataSource dataSource;

    public UsuarioDAO(DataSource dataSource) {
        // envolve o DataSource do Spring (não substitui o bean): dentro de um método @Transactional,
        // todas as chamadas recebem a mesma conexão e o close() só a devolve no fim da transação.
        // fora de uma transação, funciona como antes (uma conexão por chamada, com autocommit)
        this.dataSource = new TransactionAwareDataSourceProxy(dataSource);
    }

    // pega o próximo id da sequence; quem chama faz isso antes de inserir
    public Long proximoId() {
        String sql = "SELECT nextval('ZYRA2_SEQ_USUARIO')";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql);
             ResultSet resultado = comando.executeQuery()) {
            resultado.next();
            return resultado.getLong(1);
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao gerar o id do usuário.", e);
        }
    }

    // grava o usuário; o id já deve vir preenchido e a senha já deve vir como hash BCrypt
    // (senha nula = conta criada pelo Google, que vem com o googleSub preenchido)
    // DATA_CRIACAO fica com o padrão do banco (CURRENT_TIMESTAMP)
    // e-mail repetido: o UNIQUE do banco recusa e vira ConflitoException (409). Isso cobre também
    // dois cadastros com o mesmo e-mail chegando ao mesmo tempo, que passariam pela conferência do BO
    public Usuario inserir(Usuario usuario) {
        String sql = "INSERT INTO ZYRA2_USUARIO "
                + "(ID_USUARIO, NOME, EMAIL, SENHA_HASH, GOOGLE_SUB, PERFIL, STATUS, DATA_ACEITE_TERMOS) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, usuario.getIdUsuario());
            comando.setString(2, usuario.getNome());
            comando.setString(3, usuario.getEmail());
            // setString com null grava NULL no Oracle
            comando.setString(4, usuario.getSenhaHash());
            comando.setString(5, usuario.getGoogleSub());
            comando.setString(6, usuario.getPerfil().name());
            comando.setString(7, usuario.getStatus().name());
            if (usuario.getDataAceiteTermos() == null) {
                comando.setNull(8, Types.TIMESTAMP);
            } else {
                comando.setTimestamp(8, Timestamp.valueOf(usuario.getDataAceiteTermos()));
            }
            comando.executeUpdate();
            return usuario;
        } catch (SQLException e) {
            // 23505 = valor repetido numa restrição única. Além da PK (que vem da sequence),
            // as restrições únicas da tabela são a do e-mail e a do GOOGLE_SUB
            if (SQLSTATE_VALOR_DUPLICADO.equals(e.getSQLState())) {
                throw new ConflitoException(ehGoogleSubRepetido(e) ? MENSAGEM_GOOGLE_VINCULADO : MENSAGEM_EMAIL_CADASTRADO);
            }
            throw new AcessoDadosException("Erro ao cadastrar o usuário.", e);
        }
    }

    // liga a conta Google a uma conta que ainda não tem nenhuma (login com Google de quem já tinha senha)
    // o "GOOGLE_SUB IS NULL" no WHERE impede trocar uma conta Google por outra.
    // false indica que nada mudou (id inexistente ou conta já ligada a uma conta Google)
    public boolean vincularGoogle(Long idUsuario, String googleSub) {
        String sql = "UPDATE ZYRA2_USUARIO SET GOOGLE_SUB = ?, DATA_ATUALIZACAO = CURRENT_TIMESTAMP "
                + "WHERE ID_USUARIO = ? AND GOOGLE_SUB IS NULL";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, googleSub);
            comando.setLong(2, idUsuario);
            return comando.executeUpdate() > 0;
        } catch (SQLException e) {
            // a mesma conta Google ligada a outra conta do Zyra ao mesmo tempo: o UNIQUE recusa
            if (SQLSTATE_VALOR_DUPLICADO.equals(e.getSQLState())) {
                throw new ConflitoException(MENSAGEM_GOOGLE_VINCULADO);
            }
            throw new AcessoDadosException("Erro ao vincular a conta Google.", e);
        }
    }

    // Optional vazio quando nenhuma conta está ligada a esta conta Google
    public Optional<Usuario> buscarPorGoogleSub(String googleSub) {
        String sql = "SELECT " + COLUNAS + " FROM ZYRA2_USUARIO WHERE GOOGLE_SUB = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, googleSub);
            try (ResultSet resultado = comando.executeQuery()) {
                if (resultado.next()) {
                    return Optional.of(converter(resultado));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao buscar o usuário.", e);
        }
    }

    // o erro 23505 traz o nome da restrição que recusou o valor
    // (ex.: '... violates unique constraint "zyra2_uk_usuario_google_sub"')
    private boolean ehGoogleSubRepetido(SQLException e) {
        return e.getMessage() != null && e.getMessage().toLowerCase().contains(RESTRICAO_GOOGLE_SUB);
    }

    // Optional vazio quando o e-mail não está cadastrado
    public Optional<Usuario> buscarPorEmail(String email) {
        String sql = "SELECT " + COLUNAS + " FROM ZYRA2_USUARIO WHERE EMAIL = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, email);
            try (ResultSet resultado = comando.executeQuery()) {
                if (resultado.next()) {
                    return Optional.of(converter(resultado));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao buscar o usuário.", e);
        }
    }

    // Optional vazio quando o id não existe
    public Optional<Usuario> buscarPorId(Long idUsuario) {
        String sql = "SELECT " + COLUNAS + " FROM ZYRA2_USUARIO WHERE ID_USUARIO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            try (ResultSet resultado = comando.executeQuery()) {
                if (resultado.next()) {
                    return Optional.of(converter(resultado));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao buscar o usuário.", e);
        }
    }

    // troca o nome e marca a data da alteração; false indica que o id não existe
    public boolean atualizarNome(Long idUsuario, String nome) {
        String sql = "UPDATE ZYRA2_USUARIO SET NOME = ?, DATA_ATUALIZACAO = CURRENT_TIMESTAMP WHERE ID_USUARIO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, nome);
            comando.setLong(2, idUsuario);
            return comando.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao atualizar o nome do usuário.", e);
        }
    }

    // troca a senha (já como hash BCrypt) e marca a data da alteração; false indica que o id não existe
    public boolean atualizarSenha(Long idUsuario, String senhaHash) {
        String sql = "UPDATE ZYRA2_USUARIO SET SENHA_HASH = ?, DATA_ATUALIZACAO = CURRENT_TIMESTAMP WHERE ID_USUARIO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, senhaHash);
            comando.setLong(2, idUsuario);
            return comando.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao atualizar a senha do usuário.", e);
        }
    }

    // exclusão da conta pela própria pessoa: troca os dados pessoais pelos valores anônimos
    // que o BO informa e marca a conta como EXCLUIDO. A linha continua existindo (sem identificar
    // ninguém) para manter o histórico do programa. false indica que o id não existe
    // o GOOGLE_SUB é apagado: a conta Google fica livre, e entrar com ela de novo cria uma conta nova
    public boolean anonimizar(Long idUsuario, String nome, String email, String senhaHash) {
        String sql = "UPDATE ZYRA2_USUARIO SET NOME = ?, EMAIL = ?, SENHA_HASH = ?, GOOGLE_SUB = NULL, STATUS = ?, "
                + "DATA_ATUALIZACAO = CURRENT_TIMESTAMP WHERE ID_USUARIO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, nome);
            comando.setString(2, email);
            comando.setString(3, senhaHash);
            comando.setString(4, StatusConta.EXCLUIDO.name());
            comando.setLong(5, idUsuario);
            return comando.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao excluir a conta.", e);
        }
    }

    // true se o e-mail já está cadastrado (o BO confere antes de gastar tempo com o BCrypt)
    public boolean existePorEmail(String email) {
        String sql = "SELECT COUNT(*) FROM ZYRA2_USUARIO WHERE EMAIL = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, email);
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1) > 0;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao verificar o e-mail do usuário.", e);
        }
    }

    // estado da conta pelo id (usado pelo UsuarioAtivoFilter em toda requisição com token)
    // Optional vazio quando o usuário não existe
    public Optional<StatusConta> buscarStatusPorId(Long idUsuario) {
        String sql = "SELECT STATUS FROM ZYRA2_USUARIO WHERE ID_USUARIO = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            try (ResultSet resultado = comando.executeQuery()) {
                if (resultado.next()) {
                    return Optional.of(StatusConta.valueOf(resultado.getString("STATUS")));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao buscar o estado da conta.", e);
        }
    }

    // true se já existe pelo menos um usuário com perfil ADMIN (usado pelo CriarAdminInicialRunner)
    public boolean existeAdmin() {
        String sql = "SELECT COUNT(*) FROM ZYRA2_USUARIO WHERE PERFIL = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, Perfil.ADMIN.name());
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1) > 0;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao verificar se existe admin.", e);
        }
    }

    // lista do admin: uma página das contas de USUARIO (admins não aparecem), dos cadastros mais novos
    // para os mais antigos. busca nula = todas; senão procura no nome ou no e-mail, sem diferenciar
    // maiúsculas de minúsculas. O BO já manda a busca em minúsculas e com %, _ e \ escapados
    public List<Usuario> listarUsuarios(String busca, int pagina, int tamanho) {
        String sql = "SELECT " + COLUNAS + " FROM ZYRA2_USUARIO WHERE PERFIL = ? " + filtroBusca(busca)
                + "ORDER BY DATA_CRIACAO DESC, ID_USUARIO DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            int indice = preencherFiltro(comando, busca);
            // long para a conta não estourar com uma página muito alta
            comando.setLong(indice++, (long) pagina * tamanho);
            comando.setInt(indice, tamanho);
            try (ResultSet resultado = comando.executeQuery()) {
                List<Usuario> usuarios = new ArrayList<>();
                while (resultado.next()) {
                    usuarios.add(converter(resultado));
                }
                return usuarios;
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao listar os usuários.", e);
        }
    }

    // total da busca do admin (mesmo filtro do listarUsuarios); vai no header X-Total-Count
    public long contarUsuarios(String busca) {
        String sql = "SELECT COUNT(*) FROM ZYRA2_USUARIO WHERE PERFIL = ? " + filtroBusca(busca);
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            preencherFiltro(comando, busca);
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1);
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao contar os usuários.", e);
        }
    }

    // quantas contas existem com o perfil e o estado (contador do painel do admin)
    public long contarPorPerfilEStatus(Perfil perfil, StatusConta status) {
        String sql = "SELECT COUNT(*) FROM ZYRA2_USUARIO WHERE PERFIL = ? AND STATUS = ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, perfil.name());
            comando.setString(2, status.name());
            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1);
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao contar os usuários.", e);
        }
    }

    // bloqueio e desbloqueio pelo admin. Só muda contas de USUARIO que não foram excluídas:
    // o WHERE é a última garantia (admin e conta EXCLUIDO nunca mudam por aqui).
    // false indica que nada mudou
    public boolean atualizarStatus(Long idUsuario, StatusConta status) {
        String sql = "UPDATE ZYRA2_USUARIO SET STATUS = ?, DATA_ATUALIZACAO = CURRENT_TIMESTAMP "
                + "WHERE ID_USUARIO = ? AND PERFIL = ? AND STATUS <> ?";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, status.name());
            comando.setLong(2, idUsuario);
            comando.setString(3, Perfil.USUARIO.name());
            comando.setString(4, StatusConta.EXCLUIDO.name());
            return comando.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao alterar o estado da conta.", e);
        }
    }

    // trecho do WHERE da busca do admin. Só o texto fixo entra no SQL: o valor buscado vai como parâmetro
    // ESCAPE '\': o BO escapa %, _ e \, para que sejam procurados como texto comum
    private String filtroBusca(String busca) {
        return busca == null ? "" : "AND (LOWER(NOME) LIKE ? ESCAPE '\\' OR EMAIL LIKE ? ESCAPE '\\') ";
    }

    // preenche o perfil e, se houver busca, os dois parâmetros do LIKE; devolve o próximo índice livre
    private int preencherFiltro(PreparedStatement comando, String busca) throws SQLException {
        int indice = 1;
        comando.setString(indice++, Perfil.USUARIO.name());
        if (busca != null) {
            String padrao = "%" + busca + "%";
            comando.setString(indice++, padrao);
            comando.setString(indice++, padrao);
        }
        return indice;
    }

    // trava a linha do usuário até o fim da transação (commit ou rollback).
    // toda operação que mexe em pontos ou realizações de um usuário começa por aqui:
    // duas requisições simultâneas do mesmo usuário passam a acontecer uma depois da outra.
    // MANDATORY: só pode ser chamado dentro de um método @Transactional; fora dele, a trava
    // seria solta logo em seguida (autocommit), então o Spring lança erro em vez de falhar em silêncio.
    // devolve false quando o usuário não existe (quem decide o que fazer é o BO)
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean travarPorId(Long idUsuario) {
        String sql = "SELECT ID_USUARIO FROM ZYRA2_USUARIO WHERE ID_USUARIO = ? FOR UPDATE";
        try (Connection conexao = dataSource.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, idUsuario);
            try (ResultSet resultado = comando.executeQuery()) {
                return resultado.next();
            }
        } catch (SQLException e) {
            throw new AcessoDadosException("Erro ao travar o usuário.", e);
        }
    }

    // transforma a linha atual do ResultSet em um model Usuario
    private Usuario converter(ResultSet resultado) throws SQLException {
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(resultado.getLong("ID_USUARIO"));
        usuario.setNome(resultado.getString("NOME"));
        usuario.setEmail(resultado.getString("EMAIL"));
        usuario.setSenhaHash(resultado.getString("SENHA_HASH"));
        usuario.setGoogleSub(resultado.getString("GOOGLE_SUB"));
        usuario.setPerfil(Perfil.valueOf(resultado.getString("PERFIL")));
        usuario.setStatus(StatusConta.valueOf(resultado.getString("STATUS")));
        usuario.setDataCriacao(paraData(resultado.getTimestamp("DATA_CRIACAO")));
        usuario.setDataAceiteTermos(paraData(resultado.getTimestamp("DATA_ACEITE_TERMOS")));
        usuario.setDataAtualizacao(paraData(resultado.getTimestamp("DATA_ATUALIZACAO")));
        return usuario;
    }

    private LocalDateTime paraData(Timestamp valor) {
        return valor == null ? null : valor.toLocalDateTime();
    }
}
