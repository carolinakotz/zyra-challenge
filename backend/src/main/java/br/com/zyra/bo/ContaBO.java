package br.com.zyra.bo;

import br.com.zyra.dao.MovimentoPontosDAO;
import br.com.zyra.dao.RealizacaoDAO;
import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.ContaEntradaDTO;
import br.com.zyra.dto.ContaSaidaDTO;
import br.com.zyra.dto.ExclusaoContaEntradaDTO;
import br.com.zyra.dto.SenhaEntradaDTO;
import br.com.zyra.exception.RecursoNaoEncontradoException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.exception.TokenGoogleInvalidoException;
import br.com.zyra.model.Usuario;
import br.com.zyra.seguranca.UsuarioAtual;
import br.com.zyra.seguranca.VerificadorTokenGoogle;
import br.com.zyra.seguranca.VerificadorTokenGoogle.ContaGoogle;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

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
    private static final String MENSAGEM_SEM_SENHA = "Sua conta entra pelo Google e não tem senha.";
    private static final String MENSAGEM_CONFIRMAR_GOOGLE =
            "Confirme a exclusão com a mesma conta Google que você usa para entrar no Zyra.";

    // a confirmação pelo Google precisa ser recente: um token antigo (válido por até 1 hora)
    // não serve para excluir a conta
    private static final Duration CONFIRMACAO_GOOGLE_VALIDADE = Duration.ofMinutes(5);

    // valores gravados no lugar dos dados pessoais quando a conta é excluída
    private static final String NOME_ANONIMO = "Conta excluída";
    // o domínio é reservado: o UsuarioBO não aceita cadastro com ele (DOMINIO_RESERVADO)
    public static final String DOMINIO_RESERVADO = "@zyra.invalid";
    private static final String EMAIL_ANONIMO = "excluido-%d" + DOMINIO_RESERVADO;
    // não tem o formato de um hash BCrypt, então nenhuma senha digitada confere com ele
    private static final String SENHA_HASH_ANONIMA = "CONTA-EXCLUIDA";

    private final UsuarioDAO usuarioDAO;
    private final RealizacaoDAO realizacaoDAO;
    private final MovimentoPontosDAO movimentoPontosDAO;
    private final UsuarioAtual usuarioAtual;
    private final PasswordEncoder passwordEncoder;
    private final VerificadorTokenGoogle verificadorTokenGoogle;

    public ContaBO(UsuarioDAO usuarioDAO, RealizacaoDAO realizacaoDAO, MovimentoPontosDAO movimentoPontosDAO,
                   UsuarioAtual usuarioAtual, PasswordEncoder passwordEncoder,
                   VerificadorTokenGoogle verificadorTokenGoogle) {
        this.usuarioDAO = usuarioDAO;
        this.realizacaoDAO = realizacaoDAO;
        this.movimentoPontosDAO = movimentoPontosDAO;
        this.usuarioAtual = usuarioAtual;
        this.passwordEncoder = passwordEncoder;
        this.verificadorTokenGoogle = verificadorTokenGoogle;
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
    // conta criada pelo Google não tem senha atual, então não troca senha por aqui (400)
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
        if (usuario.getSenhaHash() == null) {
            throw new RegraNegocioException(MENSAGEM_SEM_SENHA);
        }
        conferirSenha(dto.senhaAtual(), usuario);
        usuarioDAO.atualizarSenha(usuario.getIdUsuario(), passwordEncoder.encode(novaSenha));
    }

    // exclusão pela própria pessoa (LGPD), numa transação só (grava em duas tabelas):
    //   trava o usuário -> confere a senha (ou, em conta sem senha, a conta Google) -> cancela as realizações pendentes -> apaga todos os
    //   comprovantes (podem ter dados pessoais) -> troca os dados pessoais por valores anônimos (EXCLUIDO)
    // o extrato não muda: continua existindo, ligado a uma conta que não identifica mais ninguém.
    // depois disso, o token atual recebe 401 (UsuarioAtivoFilter), o login com o e-mail antigo falha
    // e o e-mail fica livre para um cadastro novo
    @Transactional
    public void excluir(ExclusaoContaEntradaDTO dto) {
        Long id = usuarioAtual.idUsuario();
        // mexe nas realizações do usuário: trava a linha dele, como toda operação com pontos e realizações
        if (!usuarioDAO.travarPorId(id)) {
            throw new RecursoNaoEncontradoException("Conta não encontrada.");
        }
        Usuario usuario = buscarUsuarioLogado();
        if (usuario.getSenhaHash() == null) {
            conferirContaGoogle(dto == null ? null : dto.credencialGoogle(), usuario);
        } else {
            String senha = dto == null ? null : dto.senha();
            if (senha == null || senha.isBlank()) {
                throw new RegraNegocioException("Informe a sua senha para confirmar.");
            }
            conferirSenha(senha, usuario);
        }

        realizacaoDAO.cancelarPendentes(id);
        realizacaoDAO.apagarComprovantes(id);
        usuarioDAO.anonimizar(id, NOME_ANONIMO, String.format(EMAIL_ANONIMO, id), SENHA_HASH_ANONIMA);
    }

    // senha errada (ou longa demais para ser válida) -> 400
    private void conferirSenha(String senha, Usuario usuario) {
        if (senha == null || usuario.getSenhaHash() == null
                || senha.getBytes(StandardCharsets.UTF_8).length > SENHA_MAXIMO_BYTES
                || !passwordEncoder.matches(senha, usuario.getSenhaHash())) {
            throw new RegraNegocioException(MENSAGEM_SENHA_INCORRETA);
        }
    }

    // conta sem senha: a confirmação é um token novo do botão do Google, da MESMA conta Google ligada
    // à conta do Zyra, gerado há no máximo 5 minutos. Assim, quem encontra a sessão aberta não exclui
    // a conta sem entrar também na conta Google da pessoa.
    // qualquer falha vira 400 (e não 401): um 401 faria o frontend encerrar a sessão
    // Google fora do ar continua 503 (ServicoIndisponivelException)
    private void conferirContaGoogle(String credencial, Usuario usuario) {
        ContaGoogle contaGoogle;
        try {
            contaGoogle = verificadorTokenGoogle.verificar(credencial);
        } catch (TokenGoogleInvalidoException e) {
            throw new RegraNegocioException(MENSAGEM_CONFIRMAR_GOOGLE);
        }
        Instant limite = Instant.now().minus(CONFIRMACAO_GOOGLE_VALIDADE);
        if (!contaGoogle.sub().equals(usuario.getGoogleSub())
                || contaGoogle.emitidoEm() == null || contaGoogle.emitidoEm().isBefore(limite)) {
            throw new RegraNegocioException(MENSAGEM_CONFIRMAR_GOOGLE);
        }
    }

    // o UsuarioAtivoFilter já garante que a conta do token existe e está ATIVO;
    // a conferência aqui é só uma garantia a mais
    private Usuario buscarUsuarioLogado() {
        return usuarioDAO.buscarPorId(usuarioAtual.idUsuario())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada."));
    }

    // saldo e pontos em análise são sempre calculados aqui, a partir do banco (nunca vêm do front)
    private ContaSaidaDTO converterParaDTO(Usuario usuario) {
        Long id = usuario.getIdUsuario();
        return new ContaSaidaDTO(
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getDataCriacao() == null ? null : usuario.getDataCriacao().toLocalDate(),
                movimentoPontosDAO.calcularSaldo(id),
                realizacaoDAO.somarPontosPendentes(id),
                usuario.getSenhaHash() != null);
    }
}
