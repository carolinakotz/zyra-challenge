package br.com.zyra.exception;

// lançada no login quando a conta está BLOQUEADO (suspensa pelo admin)
// o TratadorGlobalExceptions traduz esta exceção em HTTP 403
// o UsuarioAtivoFilter usa a mesma mensagem quando a conta bloqueada manda um token
public class ContaBloqueadaException extends RuntimeException {

    public static final String MENSAGEM =
            "Sua conta está bloqueada. Fale com a equipe pelo formulário de contato.";

    public ContaBloqueadaException() {
        super(MENSAGEM);
    }
}
