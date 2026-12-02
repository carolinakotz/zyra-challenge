package br.com.zyra.exception;

// lançada pelo VerificadorTokenGoogle quando o token do Google não passa na conferência
// (assinatura, emissor, público, validade) ou chega sem os dados necessários
// o TratadorGlobalExceptions traduz esta exceção em HTTP 401
// a mensagem é sempre a mesma: quem montou um token falso não descobre qual conferência falhou
public class TokenGoogleInvalidoException extends RuntimeException {

    public static final String MENSAGEM = "Não foi possível confirmar sua conta Google. Tente novamente.";

    public TokenGoogleInvalidoException() {
        super(MENSAGEM);
    }
}
