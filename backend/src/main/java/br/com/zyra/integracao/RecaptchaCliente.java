package br.com.zyra.integracao;

import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.exception.ServicoIndisponivelException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;

// confirma com o Google o código que a caixa "Não sou um robô" (reCAPTCHA v2) entrega ao frontend.
// sem esta confirmação no backend, o CAPTCHA não protege nada: um robô mandaria qualquer texto.
//
// segue a documentação oficial ("Verifying the user's response"):
//   POST https://www.google.com/recaptcha/api/siteverify com "secret" e "response" (formulário)
//   -> JSON com "success": true ou false.
// o código vale por 2 minutos e só pode ser conferido uma vez.
//
// falha fechada: se o Google não responder, o envio é recusado (503), nunca aprovado no escuro
@Component
public class RecaptchaCliente {

    public static final String MENSAGEM_CAPTCHA = "Confirme que você não é um robô.";

    private static final String URL_VERIFICACAO = "https://www.google.com/recaptcha/api/siteverify";

    // tempo limite curto: o formulário não pode ficar travado esperando o Google
    private static final Duration TEMPO_CONEXAO = Duration.ofSeconds(3);
    private static final Duration TEMPO_LEITURA = Duration.ofSeconds(5);

    // o código do reCAPTCHA tem por volta de 2.000 caracteres; acima disso não é um código válido
    private static final int TOKEN_MAXIMO = 4096;

    private final RestClient restClient;
    private final String segredo;

    // RECAPTCHA_SECRET é segredo: vem só da variável de ambiente, SEM valor padrão.
    // sem ela, o Spring nem chega aqui (falha ao resolver ${RECAPTCHA_SECRET}).
    // a mensagem de erro nunca mostra o valor
    public RecaptchaCliente(@Value("${zyra.recaptcha.segredo}") String segredo) {
        if (segredo == null || segredo.isBlank()) {
            throw new IllegalStateException("RECAPTCHA_SECRET precisa estar definida.");
        }
        this.segredo = segredo.trim();

        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(TEMPO_CONEXAO);
        fabrica.setReadTimeout(TEMPO_LEITURA);
        this.restClient = RestClient.builder().requestFactory(fabrica).build();
    }

    // código ausente, inválido, vencido ou já usado -> 400 "Confirme que você não é um robô."
    // Google fora do ar -> 503
    public void confirmar(String tokenCaptcha) {
        if (tokenCaptcha == null || tokenCaptcha.isBlank() || tokenCaptcha.length() > TOKEN_MAXIMO) {
            throw new RegraNegocioException(MENSAGEM_CAPTCHA);
        }

        MultiValueMap<String, String> formulario = new LinkedMultiValueMap<>();
        formulario.add("secret", segredo);
        formulario.add("response", tokenCaptcha.trim());
        // o IP de quem enviou ("remoteip") é opcional e não é mandado: é dado pessoal

        Map<?, ?> resposta;
        try {
            resposta = restClient.post()
                    .uri(URL_VERIFICACAO)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formulario)
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException(
                    "Não foi possível confirmar o CAPTCHA agora. Tente novamente em alguns minutos.", e);
        }

        if (resposta == null || !Boolean.TRUE.equals(resposta.get("success"))) {
            // os motivos ("error-codes") não vão para a resposta: quem fez o robô não aprende com eles
            throw new RegraNegocioException(MENSAGEM_CAPTCHA);
        }
    }
}
