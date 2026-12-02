package br.com.zyra.seguranca;

import br.com.zyra.exception.ServicoIndisponivelException;
import br.com.zyra.exception.TokenGoogleInvalidoException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Set;

// confere o "ID token" que o botão "Entrar com Google" entrega ao frontend, seguindo a
// documentação oficial do Google Identity Services ("Verify the Google ID token on your server side"):
//   1. assinatura RS256 com as chaves públicas do Google (formato JWK);
//   2. emissor ("iss") igual a accounts.google.com ou https://accounts.google.com;
//   3. público ("aud") igual ao client id do Zyra (GOOGLE_CLIENT_ID);
//   4. validade ("exp") ainda não vencida.
// sem essas quatro conferências, qualquer pessoa conseguiria montar um token falso (AB-32).
//
// NÃO é um @Bean do tipo JwtDecoder: o Spring Security usa o único JwtDecoder do app para ler o
// token do próprio Zyra (HS256). Por isso o decodificador do Google fica guardado só aqui dentro.
@Component
public class VerificadorTokenGoogle {

    // endereço oficial das chaves públicas do Google. O Google troca as chaves de tempos em tempos;
    // o decodificador guarda as chaves em memória e busca de novo quando aparece uma que não conhece
    private static final String URL_CHAVES_GOOGLE = "https://www.googleapis.com/oauth2/v3/certs";

    private static final Set<String> EMISSORES_GOOGLE = Set.of("accounts.google.com", "https://accounts.google.com");

    // dados da conta Google que o Zyra usa
    // sub: id da conta Google (não muda nunca; é por ele que a conta é encontrada)
    // emailVerificado: o Google confirmou que a pessoa é dona do e-mail
    // emitidoEm: quando o Google gerou o token (a exclusão da conta exige um token recente)
    public record ContaGoogle(String sub, String email, boolean emailVerificado, String nome, Instant emitidoEm) {
    }

    private final NimbusJwtDecoder decodificador;

    // GOOGLE_CLIENT_ID não é segredo (vai também no frontend), mas fica em variável de ambiente
    // para não ficar no código. Sem ela, o Spring nem chega aqui: falha ao resolver ${GOOGLE_CLIENT_ID}
    public VerificadorTokenGoogle(@Value("${zyra.google.client-id}") String clientId) {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalStateException("GOOGLE_CLIENT_ID precisa estar definida.");
        }
        String clientIdLimpo = clientId.trim();

        // o RestTemplate padrão deste construtor já tem tempo limite de conexão e de leitura
        this.decodificador = NimbusJwtDecoder.withJwkSetUri(URL_CHAVES_GOOGLE)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        this.decodificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                // exp (e nbf, se vier), com a tolerância padrão de 60 segundos de diferença de relógio
                new JwtTimestampValidator(),
                new JwtClaimValidator<Object>(JwtClaimNames.ISS,
                        emissor -> emissor != null && EMISSORES_GOOGLE.contains(emissor.toString())),
                // "aud" precisa conter o client id do Zyra: token gerado para outro site é recusado
                new JwtAudienceValidator(clientIdLimpo)));
    }

    // token falso, vencido, de outro site ou sem os dados necessários -> TokenGoogleInvalidoException (401)
    // Google fora do ar (não deu para buscar as chaves) -> ServicoIndisponivelException (503)
    public ContaGoogle verificar(String credencial) {
        if (credencial == null || credencial.isBlank()) {
            throw new TokenGoogleInvalidoException();
        }

        Jwt token;
        try {
            token = decodificador.decode(credencial.trim());
        } catch (BadJwtException e) {
            // assinatura, formato, emissor, público ou validade: o motivo não vai para a resposta
            throw new TokenGoogleInvalidoException();
        } catch (JwtException e) {
            throw new ServicoIndisponivelException(
                    "Não foi possível falar com o Google agora. Tente novamente em alguns minutos.", e);
        }

        String sub = token.getSubject();
        String email = token.getClaimAsString("email");
        if (sub == null || sub.isBlank() || email == null || email.isBlank()) {
            throw new TokenGoogleInvalidoException();
        }

        return new ContaGoogle(sub, email, emailVerificado(token), token.getClaimAsString("name"),
                token.getIssuedAt());
    }

    // o Google manda email_verified como booleano; aceita também o texto "true" por garantia.
    // qualquer outra coisa (ausente, false) conta como não verificado
    private boolean emailVerificado(Jwt token) {
        Object valor = token.getClaims().get("email_verified");
        return Boolean.TRUE.equals(valor) || "true".equals(valor);
    }
}
