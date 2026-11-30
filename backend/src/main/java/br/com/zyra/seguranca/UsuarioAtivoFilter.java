package br.com.zyra.seguranca;

import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.exception.AcessoDadosException;
import br.com.zyra.exception.ContaBloqueadaException;
import br.com.zyra.model.StatusConta;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

// confere o estado da conta em TODA requisição que chega com token válido.
// o token vale 60 minutos e a API não guarda sessão: sem esta conferência, uma conta bloqueada
// continuaria usando o sistema até o token vencer.
//   BLOQUEADO            -> 403 "Sua conta está bloqueada..."
//   EXCLUIDO ou não existe -> 401 "Faça login para continuar."
//   sem token            -> segue (a rota pública ou as regras de perfil decidem)
//
// posição na cadeia do Spring Security (montada no SegurancaConfig):
//   leitura do JWT (BearerTokenAuthenticationFilter) -> ESTE FILTRO -> regras de perfil
// NÃO é @Component de propósito: o Spring Boot registraria o filtro também fora da segurança,
// rodando antes de o token ser lido
public class UsuarioAtivoFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(UsuarioAtivoFilter.class);

    private final UsuarioDAO usuarioDAO;

    public UsuarioAtivoFilter(UsuarioDAO usuarioDAO) {
        this.usuarioDAO = usuarioDAO;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();

        // sem token (visitante): nada a conferir aqui
        if (autenticacao == null || !(autenticacao.getPrincipal() instanceof Jwt token)) {
            chain.doFilter(request, response);
            return;
        }

        Long idUsuario;
        try {
            idUsuario = Long.valueOf(token.getSubject());
        } catch (NumberFormatException | NullPointerException e) {
            negarComLogin(response);
            return;
        }

        Optional<StatusConta> status;
        try {
            status = usuarioDAO.buscarStatusPorId(idUsuario);
        } catch (AcessoDadosException e) {
            // erro aqui não passa pelo TratadorGlobalExceptions (ainda não chegou ao resource)
            log.error(e.getMessage(), e);
            SegurancaConfig.responderErro(response, HttpStatus.INTERNAL_SERVER_ERROR,
                    SegurancaConfig.MENSAGEM_500);
            return;
        }

        if (status.isEmpty() || status.get() == StatusConta.EXCLUIDO) {
            negarComLogin(response);
            return;
        }
        if (status.get() == StatusConta.BLOQUEADO) {
            SegurancaConfig.responderErro(response, HttpStatus.FORBIDDEN, ContaBloqueadaException.MENSAGEM);
            return;
        }

        chain.doFilter(request, response);
    }

    // conta excluída ou inexistente: responde como token inválido
    private void negarComLogin(HttpServletResponse response) throws IOException {
        SecurityContextHolder.clearContext();
        SegurancaConfig.responderErro(response, HttpStatus.UNAUTHORIZED, SegurancaConfig.MENSAGEM_401);
    }
}
