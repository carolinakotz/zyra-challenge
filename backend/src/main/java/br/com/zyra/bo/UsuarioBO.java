package br.com.zyra.bo;

import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.LoginSaidaDTO;
import br.com.zyra.dto.UsuarioEntradaDTO;
import br.com.zyra.exception.ConflitoException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.model.Perfil;
import br.com.zyra.model.StatusConta;
import br.com.zyra.model.Usuario;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

// regras do cadastro de usuários (criar conta pelo site)
@Service
public class UsuarioBO {

    // mesmos limites do UsuarioEntradaDTO e das colunas da ZYRA2_USUARIO
    private static final int NOME_MINIMO = 2;
    private static final int NOME_MAXIMO = 80;
    private static final int EMAIL_MAXIMO = 100;
    private static final int SENHA_MINIMO = 8;
    // o BCrypt só considera os primeiros 72 bytes; acima disso o resto seria ignorado sem aviso
    private static final int SENHA_MAXIMO_BYTES = 72;

    private final UsuarioDAO usuarioDAO;
    private final AutenticacaoBO autenticacaoBO;
    private final PasswordEncoder passwordEncoder;

    public UsuarioBO(UsuarioDAO usuarioDAO, AutenticacaoBO autenticacaoBO, PasswordEncoder passwordEncoder) {
        this.usuarioDAO = usuarioDAO;
        this.autenticacaoBO = autenticacaoBO;
        this.passwordEncoder = passwordEncoder;
    }

    // cria a conta e já devolve o token, para a pessoa entrar logada (mesma resposta do login)
    // o perfil é SEMPRE USUARIO: nunca vem da requisição
    public LoginSaidaDTO cadastrar(UsuarioEntradaDTO dto) {
        validar(dto);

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
