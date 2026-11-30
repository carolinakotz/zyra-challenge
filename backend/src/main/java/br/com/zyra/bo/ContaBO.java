package br.com.zyra.bo;

import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.ContaEntradaDTO;
import br.com.zyra.dto.ContaSaidaDTO;
import br.com.zyra.dto.ExclusaoContaEntradaDTO;
import br.com.zyra.dto.SenhaEntradaDTO;
import br.com.zyra.exception.RecursoNaoEncontradoException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.model.Usuario;
import br.com.zyra.seguranca.UsuarioAtual;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

// regras da área do usuário (/conta): ver e alterar os próprios dados, trocar a senha e excluir a conta
// a conta é SEMPRE a do token (UsuarioAtual): nenhum método recebe id de usuário
@Service
public class ContaBO {

    private static final int NOME_MINIMO = 2;
    private static final int NOME_MAXIMO = 80;
    private static final int SENHA_MINIMO = 8;
    // o BCrypt só considera os primeiros 72 bytes
    private static final int SENHA_MAXIMO_BYTES = 72;

    private static final String MENSAGEM_SENHA_INCORRETA = "A senha atual está incorreta.";

    // valores gravados no lugar dos dados pessoais quando a conta é excluída
    private static final String NOME_ANONIMO = "Conta excluída";
    // o domínio é reservado: o UsuarioBO não aceita cadastro com ele (DOMINIO_RESERVADO)
    public static final String DOMINIO_RESERVADO = "@zyra.invalid";
    private static final String EMAIL_ANONIMO = "excluido-%d" + DOMINIO_RESERVADO;
    // não tem o formato de um hash BCrypt, então nenhuma senha digitada confere com ele
    private static final String SENHA_HASH_ANONIMA = "CONTA-EXCLUIDA";

    private final UsuarioDAO usuarioDAO;
    private final UsuarioAtual usuarioAtual;
    private final PasswordEncoder passwordEncoder;

    public ContaBO(UsuarioDAO usuarioDAO, UsuarioAtual usuarioAtual, PasswordEncoder passwordEncoder) {
        this.usuarioDAO = usuarioDAO;
        this.usuarioAtual = usuarioAtual;
        this.passwordEncoder = passwordEncoder;
    }

    public ContaSaidaDTO buscar() {
        return converterParaDTO(buscarUsuarioLogado());
    }

    // só o nome pode ser alterado; o e-mail é o login e não muda por aqui
    public ContaSaidaDTO atualizarNome(ContaEntradaDTO dto) {
        String nome = dto == null || dto.nome() == null ? "" : dto.nome().trim();
        if (nome.length() < NOME_MINIMO || nome.length() > NOME_MAXIMO) {
            throw new RegraNegocioException("O nome deve ter entre 2 e 80 caracteres.");
        }

        Usuario usuario = buscarUsuarioLogado();
        usuarioDAO.atualizarNome(usuario.getIdUsuario(), nome);
        usuario.setNome(nome);
        return converterParaDTO(usuario);
    }

    // exige a senha atual: quem encontra a sessão aberta num computador não consegue trocar a senha
    public void alterarSenha(SenhaEntradaDTO dto) {
        if (dto == null) {
            throw new RegraNegocioException("Informe a senha atual e a nova senha.");
        }
        String novaSenha = dto.novaSenha();
        if (novaSenha == null || novaSenha.length() < SENHA_MINIMO
                || novaSenha.getBytes(StandardCharsets.UTF_8).length > SENHA_MAXIMO_BYTES) {
            throw new RegraNegocioException("A nova senha deve ter entre 8 e 72 caracteres.");
        }

        Usuario usuario = buscarUsuarioLogado();
        conferirSenha(dto.senhaAtual(), usuario);
        usuarioDAO.atualizarSenha(usuario.getIdUsuario(), passwordEncoder.encode(novaSenha));
    }

    // exclusão pela própria pessoa (LGPD): os dados pessoais são trocados por valores anônimos
    // e a conta passa a EXCLUIDO. Depois disso, o token atual recebe 401 (UsuarioAtivoFilter),
    // o login com o e-mail antigo falha e o e-mail fica livre para um cadastro novo
    public void excluir(ExclusaoContaEntradaDTO dto) {
        Usuario usuario = buscarUsuarioLogado();
        conferirSenha(dto == null ? null : dto.senha(), usuario);

        Long id = usuario.getIdUsuario();
        usuarioDAO.anonimizar(id, NOME_ANONIMO, String.format(EMAIL_ANONIMO, id), SENHA_HASH_ANONIMA);
    }

    // senha errada (ou longa demais para ser válida) -> 400
    private void conferirSenha(String senha, Usuario usuario) {
        if (senha == null || senha.getBytes(StandardCharsets.UTF_8).length > SENHA_MAXIMO_BYTES
                || !passwordEncoder.matches(senha, usuario.getSenhaHash())) {
            throw new RegraNegocioException(MENSAGEM_SENHA_INCORRETA);
        }
    }

    // o UsuarioAtivoFilter já garante que a conta do token existe e está ATIVO;
    // a conferência aqui é só uma garantia a mais
    private Usuario buscarUsuarioLogado() {
        return usuarioDAO.buscarPorId(usuarioAtual.idUsuario())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada."));
    }

    private ContaSaidaDTO converterParaDTO(Usuario usuario) {
        return new ContaSaidaDTO(
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getDataCriacao() == null ? null : usuario.getDataCriacao().toLocalDate());
    }
}
