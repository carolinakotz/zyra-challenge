package br.com.zyra.exception;

// lançada quando um serviço externo (ex.: o Google) não responde ou responde com erro
// o TratadorGlobalExceptions traduz esta exceção em HTTP 503
// a mensagem vai para o usuário; o detalhe técnico (a causa) vai só para o log do servidor
public class ServicoIndisponivelException extends RuntimeException {

    public ServicoIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
