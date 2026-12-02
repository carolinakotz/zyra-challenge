package br.com.zyra.bo;

import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.LoginEntradaDTO;
import br.com.zyra.dto.LoginGoogleEntradaDTO;
import br.com.zyra.dto.LoginSaidaDTO;
import br.com.zyra.exception.ConflitoException;
import br.com.zyra.exception.ContaBloqueadaException;
import br.com.zyra.exception.CredenciaisInvalidasException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.exception.TokenGoogleInvalidoException;
import br.com.zyra.model.Perfil;
import br.com.zyra.model.StatusConta;
import br.com.zyra.model.Usuario;
import br.com.zyra.seguranca.VerificadorTokenGoogle;
import br.com.zyra.seguranca.VerificadorTokenGoogle.ContaGoogle;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

// regras do login: confere a senha com BCrypt (ou o token do Google) e gera o token JWT do Zyra
@Service
public class AutenticacaoBO {

    // nome do claim do token que guarda o perfil; o SegurancaConfig lê o mesmo nome
    public static final String CLAIM_PERFIL = "perfil";

    // o BCrypt só considera os primeiros 72 bytes da senha
    private static final int SENHA_MAXIMO_BYTES = 72;

    // mesmos limites do cadastro (UsuarioBO) e das colunas da ZYRA2_USUARIO
    private static final int NOME_MINIMO = 2;
    private static final int NOME_MAXIMO = 80;
    private static final int EMAIL_MAXIMO = 100;
    // usado quando a conta Google não informa um nome aproveitável
    private static final String NOME_PADRAO_GOOGLE = "Usuário Zyra";

    private static final String MENSAGEM_EMAIL_NAO_VERIFICADO =
            "O e-mail da sua conta Google ainda não foi verificado. Verifique-o no Google ou crie a conta com e-mail e senha.";
    private static final String MENSAGEM_EMAIL_GOOGLE_INVALIDO =
            "Não foi possível usar o e-mail desta conta Google. Crie a conta com e-mail e senha.";
    private static final String MENSAGEM_ADMIN_GOOGLE = "Contas de administrador entram com e-mail e senha.";
    private static final String MENSAGEM_ACEITE_GOOGLE =
            "Ainda não existe conta para este e-mail. Para criar, aceite os termos de uso e a política de privacidade em \"Criar conta\".";

    private final UsuarioDAO usuarioDAO;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final VerificadorTokenGoogle verificadorTokenGoogle;
    private final Duration validadeToken;

    // hash de uma senha aleatória que ninguém conhece, gerado uma vez ao iniciar.
    // quando o e-mail não existe, comparamos a senha com ele mesmo assim:
    // a resposta demora o mesmo tempo que a de "senha errada" e não revela quais e-mails existem
    private final String hashFalso;

    public AutenticacaoBO(UsuarioDAO usuarioDAO, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
                          VerificadorTokenGoogle verificadorTokenGoogle,
                          @Value("${zyra.jwt.expiracao-minutos}") long expiracaoMinutos) {
        if (expiracaoMinutos < 1) {
            throw new IllegalStateException("JWT_EXPIRACAO_MINUTOS deve ser maior que zero.");
        }
        this.usuarioDAO = usuarioDAO;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.verificadorTokenGoogle = verificadorTokenGoogle;
        this.validadeToken = Duration.ofMinutes(expiracaoMinutos);
        this.hashFalso = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public LoginSaidaDTO fazerLogin(LoginEntradaDTO dto) {
        // as regras ficam aqui mesmo com o @Valid do resource (mesmo motivo do MissaoBO)
        if (dto == null || dto.email() == null || dto.senha() == null) {
            throw new CredenciaisInvalidasException();
        }

        String senha = dto.senha();
        if (senha.getBytes(StandardCharsets.UTF_8).length > SENHA_MAXIMO_BYTES) {
            // senha longa demais nunca é válida; roda o BCrypt mesmo assim para manter o tempo igual
            passwordEncoder.matches("", hashFalso);
            throw new CredenciaisInvalidasException();
        }

        Optional<Usuario> encontrado = usuarioDAO.buscarPorEmail(normalizarEmail(dto.email()));

        // o BCrypt roda nos dois casos: com o hash real ou com o hash falso.
        // conta criada pelo Google não tem senha (hash nulo): o map devolve vazio e o hash falso
        // é usado, então ela responde igual a "senha errada" (só entra pelo botão do Google)
        String hash = encontrado.map(Usuario::getSenhaHash).orElse(hashFalso);
        boolean senhaConfere = passwordEncoder.matches(senha, hash);

        if (encontrado.isEmpty() || !senhaConfere) {
            throw new CredenciaisInvalidasException();
        }

        // o estado da conta só é conferido depois da senha: assim, quem não sabe a senha
        // não descobre que a conta existe nem que está bloqueada
        Usuario usuario = encontrado.get();
        if (usuario.getStatus() == StatusConta.BLOQUEADO) {
            throw new ContaBloqueadaException();
        }
        // conta excluída responde igual a login errado (os dados já foram anonimizados)
        if (usuario.getStatus() == StatusConta.EXCLUIDO) {
            throw new CredenciaisInvalidasException();
        }

        return gerarToken(usuario);
    }

    // login (ou criação de conta) com o Google (AB-32 e AB-33):
    //   1. confere o token do Google (assinatura, emissor, público, validade) -> senão 401
    //   2. exige email_verified = true: sem isso, alguém poderia criar uma conta Google com o e-mail
    //      de outra pessoa e tomar a conta dela no Zyra -> senão 400
    //   3. procura a conta pelo GOOGLE_SUB (o id da conta Google, que não muda);
    //   4. senão, procura pelo e-mail e liga a conta Google a ela;
    //   5. senão, cria uma conta USUARIO sem senha (exige o aceite dos termos).
    // conta bloqueada -> 403; conta de admin -> 400 (admin entra só com e-mail e senha)
    public LoginSaidaDTO entrarComGoogle(LoginGoogleEntradaDTO dto) {
        ContaGoogle contaGoogle = verificadorTokenGoogle.verificar(dto == null ? null : dto.credencial());
        if (!contaGoogle.emailVerificado()) {
            throw new RegraNegocioException(MENSAGEM_EMAIL_NAO_VERIFICADO);
        }
        String email = normalizarEmail(contaGoogle.email());
        if (email.length() > EMAIL_MAXIMO || email.endsWith(ContaBO.DOMINIO_RESERVADO)) {
            throw new RegraNegocioException(MENSAGEM_EMAIL_GOOGLE_INVALIDO);
        }

        // 3. já entrou pelo Google antes
        Optional<Usuario> porGoogle = usuarioDAO.buscarPorGoogleSub(contaGoogle.sub());
        if (porGoogle.isPresent()) {
            Usuario usuario = porGoogle.get();
            conferirAcessoGoogle(usuario);
            return gerarToken(usuario);
        }

        // 4. já tem conta com este e-mail (criada com senha): liga a conta Google a ela, sem duplicar
        Optional<Usuario> porEmail = usuarioDAO.buscarPorEmail(email);
        if (porEmail.isPresent()) {
            Usuario usuario = porEmail.get();
            conferirAcessoGoogle(usuario);
            // a conta já está ligada a outra conta Google (ex.: a pessoa trocou de conta Google
            // com o mesmo e-mail): não troca, para ninguém "roubar" o vínculo
            if (usuario.getGoogleSub() != null) {
                throw new ConflitoException("Este e-mail já está vinculado a outra conta Google.");
            }
            if (!usuarioDAO.vincularGoogle(usuario.getIdUsuario(), contaGoogle.sub())) {
                // outra requisição ligou uma conta Google a esta conta ao mesmo tempo
                throw new ConflitoException("Este e-mail já está vinculado a outra conta Google.");
            }
            usuario.setGoogleSub(contaGoogle.sub());
            return gerarToken(usuario);
        }

        // 5. primeira vez: cria a conta, como no cadastro, mas sem senha
        if (!Boolean.TRUE.equals(dto.aceiteTermos())) {
            throw new RegraNegocioException(MENSAGEM_ACEITE_GOOGLE);
        }
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(usuarioDAO.proximoId());
        usuario.setNome(nomeDaContaGoogle(contaGoogle.nome()));
        usuario.setEmail(email);
        usuario.setGoogleSub(contaGoogle.sub());
        usuario.setPerfil(Perfil.USUARIO);
        usuario.setStatus(StatusConta.ATIVO);
        usuario.setDataAceiteTermos(LocalDateTime.now());
        // dois primeiros acessos ao mesmo tempo: o UNIQUE (e-mail ou GOOGLE_SUB) recusa o segundo (409)
        usuarioDAO.inserir(usuario);
        return gerarToken(usuario);
    }

    // mesmas regras de estado do login com senha, mais a de admin
    private void conferirAcessoGoogle(Usuario usuario) {
        if (usuario.getPerfil() == Perfil.ADMIN) {
            throw new RegraNegocioException(MENSAGEM_ADMIN_GOOGLE);
        }
        if (usuario.getStatus() == StatusConta.BLOQUEADO) {
            throw new ContaBloqueadaException();
        }
        // não deveria acontecer (a exclusão apaga o GOOGLE_SUB e troca o e-mail), mas por garantia
        if (usuario.getStatus() == StatusConta.EXCLUIDO) {
            throw new TokenGoogleInvalidoException();
        }
    }

    // nome que o Google informa, cortado em 80 caracteres; vazio ou curto demais vira um nome padrão
    // (a pessoa pode trocar depois em "Meu perfil")
    private String nomeDaContaGoogle(String nomeGoogle) {
        String nome = nomeGoogle == null ? "" : nomeGoogle.trim();
        if (nome.length() > NOME_MAXIMO) {
            nome = nome.substring(0, NOME_MAXIMO).trim();
        }
        return nome.length() < NOME_MINIMO ? NOME_PADRAO_GOOGLE : nome;
    }

    // e-mail sempre sem espaços nas pontas e em minúsculas: Admin@X.com e admin@x.com são o mesmo usuário
    // público porque o CriarAdminInicialRunner grava o e-mail com a mesma regra
    public static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    // token assinado com HS256: id do usuário no "sub", perfil e validade.
    // o conteúdo do JWT é legível por qualquer um (só não pode ser alterado),
    // por isso não leva e-mail nem nenhum outro dado pessoal
    // público porque o UsuarioBO devolve o token logo depois do cadastro
    public LoginSaidaDTO gerarToken(Usuario usuario) {
        Instant agora = Instant.now();
        Instant expiraEm = agora.plus(validadeToken);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(usuario.getIdUsuario()))
                .claim(CLAIM_PERFIL, usuario.getPerfil().name())
                .issuedAt(agora)
                .expiresAt(expiraEm)
                .build();
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = jwtEncoder.encode(JwtEncoderParameters.from(cabecalho, claims)).getTokenValue();
        return new LoginSaidaDTO(token, usuario.getPerfil().name(), expiraEm);
    }
}
