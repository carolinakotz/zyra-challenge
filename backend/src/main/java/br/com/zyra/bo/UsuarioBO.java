package br.com.zyra.bo;

import br.com.zyra.dao.MovimentoPontosDAO;
import br.com.zyra.dao.RealizacaoDAO;
import br.com.zyra.dao.ResgateDAO;
import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.LoginSaidaDTO;
import br.com.zyra.dto.StatusContaEntradaDTO;
import br.com.zyra.dto.UsuarioAdminSaidaDTO;
import br.com.zyra.dto.UsuarioDetalheSaidaDTO;
import br.com.zyra.dto.UsuarioEntradaDTO;
import br.com.zyra.exception.ConflitoException;
import br.com.zyra.exception.RecursoNaoEncontradoException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.integracao.RecaptchaCliente;
import br.com.zyra.model.Perfil;
import br.com.zyra.model.StatusConta;
import br.com.zyra.model.StatusRealizacao;
import br.com.zyra.model.Usuario;
import br.com.zyra.seguranca.UsuarioAtual;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

// regras do cadastro de usuários (criar conta pelo site) e da gestão de usuários pelo admin
// (lista, detalhe, bloquear e desbloquear). A gestão só enxerga contas de perfil USUARIO
@Service
public class UsuarioBO {

    // mesmos limites do UsuarioEntradaDTO e das colunas da ZYRA2_USUARIO
    private static final int NOME_MINIMO = 2;
    private static final int NOME_MAXIMO = 80;
    private static final int EMAIL_MAXIMO = 100;
    private static final int SENHA_MINIMO = 8;
    // o BCrypt só considera os primeiros 72 bytes; acima disso o resto seria ignorado sem aviso
    private static final int SENHA_MAXIMO_BYTES = 72;

    // busca do admin (nome ou e-mail)
    private static final int BUSCA_MAXIMO = 100;

    private static final String MENSAGEM_NAO_ENCONTRADO = "Usuário não encontrado.";
    private static final String MENSAGEM_CONTA_EXCLUIDA = "Esta conta foi excluída e não pode ser alterada.";

    // paginação da lista do admin
    private static final int PAGINA_PADRAO = 0;
    private static final int TAMANHO_PADRAO = 20;
    private static final int TAMANHO_MAXIMO = 100;

    private final UsuarioDAO usuarioDAO;
    private final MovimentoPontosDAO movimentoPontosDAO;
    private final RealizacaoDAO realizacaoDAO;
    private final ResgateDAO resgateDAO;
    private final AutenticacaoBO autenticacaoBO;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioAtual usuarioAtual;
    private final RecaptchaCliente recaptchaCliente;

    public UsuarioBO(UsuarioDAO usuarioDAO, MovimentoPontosDAO movimentoPontosDAO, RealizacaoDAO realizacaoDAO,
                     ResgateDAO resgateDAO, AutenticacaoBO autenticacaoBO, PasswordEncoder passwordEncoder,
                     UsuarioAtual usuarioAtual, RecaptchaCliente recaptchaCliente) {
        this.usuarioDAO = usuarioDAO;
        this.movimentoPontosDAO = movimentoPontosDAO;
        this.realizacaoDAO = realizacaoDAO;
        this.resgateDAO = resgateDAO;
        this.autenticacaoBO = autenticacaoBO;
        this.passwordEncoder = passwordEncoder;
        this.usuarioAtual = usuarioAtual;
        this.recaptchaCliente = recaptchaCliente;
    }

    // cria a conta e já devolve o token, para a pessoa entrar logada (mesma resposta do login)
    // o perfil é SEMPRE USUARIO: nunca vem da requisição
    // o CAPTCHA é confirmado antes de conferir o e-mail: um robô não consegue testar
    // quais e-mails já têm conta (resposta 409) sem passar pela caixa "Não sou um robô"
    public LoginSaidaDTO cadastrar(UsuarioEntradaDTO dto) {
        validar(dto);
        recaptchaCliente.confirmar(dto.tokenCaptcha());

        String email = AutenticacaoBO.normalizarEmail(dto.email());
        // domínio usado nos e-mails das contas excluídas: se alguém cadastrasse
        // "excluido-5@zyra.invalid", a exclusão da conta 5 esbarraria no UNIQUE do e-mail
        if (email.endsWith(ContaBO.DOMINIO_RESERVADO)) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        if (usuarioDAO.existePorEmail(email)) {
            throw new ConflitoException(UsuarioDAO.MENSAGEM_EMAIL_CADASTRADO);
        }

        Usuario usuario = new Usuario();
        usuario.setIdUsuario(usuarioDAO.proximoId());
        usuario.setNome(dto.nome().trim());
        usuario.setEmail(email);
        usuario.setSenhaHash(passwordEncoder.encode(dto.senha()));
        usuario.setPerfil(Perfil.USUARIO);
        usuario.setStatus(StatusConta.ATIVO);
        usuario.setDataAceiteTermos(LocalDateTime.now());
        // se outro cadastro com o mesmo e-mail entrar entre a conferência acima e este INSERT,
        // o UNIQUE do banco recusa e o DAO lança a mesma ConflitoException
        usuarioDAO.inserir(usuario);

        return autenticacaoBO.gerarToken(usuario);
    }

    // lista do admin: contas de USUARIO, dos cadastros mais novos para os mais antigos
    // busca vazia = todas; senão procura no nome ou no e-mail (sem diferenciar maiúsculas)
    public List<UsuarioAdminSaidaDTO> listar(String busca, Integer pagina, Integer tamanho) {
        int paginaFinal = validarPagina(pagina);
        int tamanhoFinal = validarTamanho(tamanho);
        return usuarioDAO.listarUsuarios(prepararBusca(busca), paginaFinal, tamanhoFinal).stream()
                .map(usuario -> new UsuarioAdminSaidaDTO(usuario.getIdUsuario(), usuario.getNome(),
                        usuario.getEmail(), usuario.getStatus(), dataCadastro(usuario)))
                .toList();
    }

    // total da busca do admin; vai no header X-Total-Count
    public long contar(String busca) {
        return usuarioDAO.contarUsuarios(prepararBusca(busca));
    }

    // detalhe de uma conta de USUARIO com o resumo (saldo, realizações aprovadas, resgates concluídos)
    // id inexistente ou de um admin -> 404
    public UsuarioDetalheSaidaDTO detalhar(Long idUsuario) {
        return converterParaDetalhe(buscarUsuario(idUsuario));
    }

    // bloquear (BLOQUEADO) ou desbloquear (ATIVO) uma conta, pelo admin
    // o bloqueio vale na próxima requisição da pessoa: o UsuarioAtivoFilter confere o estado em todas
    //   a própria conta ou uma conta de admin -> 400; conta excluída -> 409; mesmo estado -> 200 sem mudar nada
    public UsuarioDetalheSaidaDTO alterarStatus(Long idUsuario, StatusContaEntradaDTO dto) {
        StatusConta novoStatus = dto == null ? null : dto.status();
        if (novoStatus == null) {
            throw new RegraNegocioException("Informe o novo estado da conta.");
        }
        // EXCLUIDO só pela própria pessoa (POST /conta/exclusao), porque exige anonimizar os dados
        if (novoStatus == StatusConta.EXCLUIDO) {
            throw new RegraNegocioException("O estado da conta deve ser ATIVO ou BLOQUEADO.");
        }
        if (idUsuario != null && idUsuario.equals(usuarioAtual.idUsuario())) {
            throw new RegraNegocioException("Você não pode alterar o estado da sua própria conta.");
        }

        Usuario usuario = usuarioDAO.buscarPorId(idUsuario)
                .orElseThrow(() -> new RecursoNaoEncontradoException(MENSAGEM_NAO_ENCONTRADO));
        if (usuario.getPerfil() == Perfil.ADMIN) {
            throw new RegraNegocioException("Contas de administrador não podem ser bloqueadas.");
        }
        if (usuario.getStatus() == StatusConta.EXCLUIDO) {
            throw new ConflitoException(MENSAGEM_CONTA_EXCLUIDA);
        }

        if (usuario.getStatus() != novoStatus) {
            // o WHERE do DAO repete as regras: se a pessoa excluiu a conta entre a leitura e aqui, nada muda
            if (!usuarioDAO.atualizarStatus(idUsuario, novoStatus)) {
                throw new ConflitoException(MENSAGEM_CONTA_EXCLUIDA);
            }
            usuario.setStatus(novoStatus);
        }
        return converterParaDetalhe(usuario);
    }

    // conta de USUARIO pelo id; admin responde como inexistente (a gestão não mostra admins)
    private Usuario buscarUsuario(Long idUsuario) {
        return usuarioDAO.buscarPorId(idUsuario)
                .filter(usuario -> usuario.getPerfil() == Perfil.USUARIO)
                .orElseThrow(() -> new RecursoNaoEncontradoException(MENSAGEM_NAO_ENCONTRADO));
    }

    private UsuarioDetalheSaidaDTO converterParaDetalhe(Usuario usuario) {
        Long id = usuario.getIdUsuario();
        return new UsuarioDetalheSaidaDTO(id, usuario.getNome(), usuario.getEmail(), usuario.getStatus(),
                dataCadastro(usuario), movimentoPontosDAO.calcularSaldo(id),
                realizacaoDAO.contarPorUsuarioEStatus(id, StatusRealizacao.APROVADA),
                resgateDAO.contarConcluidosPorUsuario(id));
    }

    private LocalDate dataCadastro(Usuario usuario) {
        return usuario.getDataCriacao() == null ? null : usuario.getDataCriacao().toLocalDate();
    }

    // busca em branco = sem filtro (null). Senão: minúsculas e com \, % e _ escapados,
    // para que a pessoa procure exatamente o que digitou (o DAO usa ESCAPE '\')
    private String prepararBusca(String busca) {
        if (busca == null || busca.isBlank()) {
            return null;
        }
        String texto = busca.trim();
        if (texto.length() > BUSCA_MAXIMO) {
            throw new RegraNegocioException("A busca deve ter no máximo 100 caracteres.");
        }
        return texto.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private int validarPagina(Integer pagina) {
        int paginaFinal = pagina == null ? PAGINA_PADRAO : pagina;
        if (paginaFinal < 0) {
            throw new RegraNegocioException("A página deve ser maior ou igual a zero.");
        }
        return paginaFinal;
    }

    // pedir mais que o máximo não é erro: só recebe o máximo
    private int validarTamanho(Integer tamanho) {
        int tamanhoFinal = tamanho == null ? TAMANHO_PADRAO : tamanho;
        if (tamanhoFinal < 1) {
            throw new RegraNegocioException("O tamanho da página deve ser maior que zero.");
        }
        return Math.min(tamanhoFinal, TAMANHO_MAXIMO);
    }

    // as regras ficam aqui mesmo com as anotações do DTO (mesmo motivo do MissaoBO)
    private void validar(UsuarioEntradaDTO dto) {
        if (dto == null) {
            throw new RegraNegocioException("Os dados do cadastro são obrigatórios.");
        }
        String nome = dto.nome() == null ? "" : dto.nome().trim();
        if (nome.length() < NOME_MINIMO || nome.length() > NOME_MAXIMO) {
            throw new RegraNegocioException("O nome deve ter entre 2 e 80 caracteres.");
        }
        if (dto.email() == null || dto.email().isBlank() || !dto.email().contains("@")
                || dto.email().trim().length() > EMAIL_MAXIMO) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        String senha = dto.senha();
        if (senha == null || senha.length() < SENHA_MINIMO
                || senha.getBytes(StandardCharsets.UTF_8).length > SENHA_MAXIMO_BYTES) {
            throw new RegraNegocioException("A senha deve ter entre 8 e 72 caracteres.");
        }
        if (!Boolean.TRUE.equals(dto.aceiteTermos())) {
            throw new RegraNegocioException("É preciso aceitar os termos de uso e a política de privacidade.");
        }
    }
}
