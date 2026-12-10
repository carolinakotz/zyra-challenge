package br.com.zyra.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

// libera os frontends listados na variável de ambiente CORS_ORIGENS para chamar esta API pelo navegador
// (ex.: CORS_ORIGENS=https://zyra-web-3d46d17d68ce.herokuapp.com,http://localhost:5173); sem a variável, libera só o
// Vite local em http://localhost:5173. Essa lista não é segredo, por isso pode ter valor padrão.
// roda antes de tudo (HIGHEST_PRECEDENCE) para que até as respostas de erro levem os headers de CORS;
// sem eles o navegador esconderia do frontend o {"message": "..."} do erro
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorsFilter extends OncePerRequestFilter {

    private static final String METODOS_PERMITIDOS = "GET, POST, PUT, DELETE, OPTIONS";
    // Authorization: o frontend manda o token JWT do admin nesse header
    private static final String HEADERS_PERMITIDOS = "Content-Type, Authorization";

    // por quanto tempo (em segundos) o navegador pode guardar a resposta do preflight
    private static final String TEMPO_CACHE_PREFLIGHT = "3600";

    // origens liberadas, já limpas; a comparação com o Origin da requisição é exata
    private final Set<String> origensPermitidas;

    public CorsFilter(@Value("${CORS_ORIGENS:http://localhost:5173}") String corsOrigens) {
        // separa por vírgula, tira espaços e a barra final de cada item
        // (o navegador manda o Origin sem barra: https://app.herokuapp.com) e descarta itens vazios
        this.origensPermitidas = Arrays.stream(corsOrigens.split(","))
                .map(String::trim)
                .map(origem -> origem.replaceAll("/+$", ""))
                .filter(origem -> !origem.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String origem = request.getHeader("Origin");

        // a resposta muda conforme o Origin, então caches intermediários precisam saber disso
        response.addHeader("Vary", "Origin");

        // só devolve os headers de CORS se o Origin estiver na lista; outras origens ficam sem eles
        // e o próprio navegador bloqueia a leitura da resposta.
        // devolve a própria origem da requisição, nunca "*"
        if (origem != null && origensPermitidas.contains(origem)) {
            response.setHeader("Access-Control-Allow-Origin", origem);
            response.setHeader("Access-Control-Allow-Methods", METODOS_PERMITIDOS);
            response.setHeader("Access-Control-Allow-Headers", HEADERS_PERMITIDOS);
            // deixa o JavaScript do frontend ler o header Location (POST) e o X-Total-Count (total das listas)
            response.setHeader("Access-Control-Expose-Headers", "Location, X-Total-Count");
            response.setHeader("Access-Control-Max-Age", TEMPO_CACHE_PREFLIGHT);
        }

        // preflight: o navegador manda um OPTIONS antes do POST/PUT/DELETE perguntando se pode.
        // respondemos aqui mesmo com 200 e os headers acima, sem passar pelos resources
        if (isPreflight(request)) {
            response.setStatus(HttpServletResponse.SC_OK);
            return;
        }

        chain.doFilter(request, response);
    }

    private boolean isPreflight(HttpServletRequest request) {
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                && request.getHeader("Origin") != null
                && request.getHeader("Access-Control-Request-Method") != null;
    }
}
