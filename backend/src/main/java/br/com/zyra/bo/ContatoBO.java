package br.com.zyra.bo;

import br.com.zyra.dao.ContatoDAO;
import br.com.zyra.dto.ContatoEntradaDTO;
import br.com.zyra.dto.ContatoSaidaDTO;
import br.com.zyra.exception.RecursoNaoEncontradoException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.integracao.RecaptchaCliente;
import br.com.zyra.model.Contato;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;

import static br.com.zyra.bo.MissaoBO.PAGINA_PADRAO;
import static br.com.zyra.bo.MissaoBO.TAMANHO_MAXIMO;
import static br.com.zyra.bo.MissaoBO.TAMANHO_PADRAO;
import static br.com.zyra.dto.ContatoEntradaDTO.EMAIL_MAXIMO;
import static br.com.zyra.dto.ContatoEntradaDTO.MENSAGEM_MAXIMO;
import static br.com.zyra.dto.ContatoEntradaDTO.MENSAGEM_MINIMO;
import static br.com.zyra.dto.ContatoEntradaDTO.NOME_MAXIMO;
import static br.com.zyra.dto.ContatoEntradaDTO.NOME_MINIMO;
import static br.com.zyra.dto.ContatoEntradaDTO.REGEX_EMAIL;
import static br.com.zyra.dto.ContatoEntradaDTO.REGEX_NOME;
import static br.com.zyra.dto.ContatoEntradaDTO.REGEX_TELEFONE;
import static br.com.zyra.dto.ContatoEntradaDTO.SOBRENOME_MAXIMO;
import static br.com.zyra.dto.ContatoEntradaDTO.SOBRENOME_MINIMO;

// regras de negócio das mensagens de contato
@Service
public class ContatoBO {

    // sem limite mínimo (o e-mail só tem máximo)
    private static final int SEM_MINIMO = 0;

    private final ContatoDAO contatoDAO;
    private final RecaptchaCliente recaptchaCliente;

    public ContatoBO(ContatoDAO contatoDAO, RecaptchaCliente recaptchaCliente) {
        this.contatoDAO = contatoDAO;
        this.recaptchaCliente = recaptchaCliente;
    }

    // mesma mensagem do erro genérico do formulário: quem fez o robô não descobre
    // que foi barrado pelo campo isca
    private static final String MENSAGEM_ENVIO_RECUSADO = "Não foi possível enviar sua mensagem. Tente novamente.";

    private static final String MENSAGEM_NAO_ENCONTRADO = "Contato não encontrado.";

    // confere o campo isca, valida, confirma o CAPTCHA com o Google, tira os espaços das pontas e grava
    // o CAPTCHA vem depois da validação: dados inválidos são recusados sem gastar uma consulta ao Google
    public ContatoSaidaDTO cadastrar(ContatoEntradaDTO dto) {
        recusarSeForRobo(dto);
        validar(dto);
        recaptchaCliente.confirmar(dto.tokenCaptcha());

        Contato contato = converterParaModel(dto);
        contato.setIdContato(contatoDAO.proximoId());
        // grava sempre em UTC, independente do fuso do servidor (o Heroku roda em UTC)
        contato.setDataEnvio(LocalDateTime.now(ZoneOffset.UTC));
        contatoDAO.inserir(contato);

        return converterParaDTO(contato);
    }

    // lista uma página de mensagens (da mais recente para a mais antiga)
    // mesma paginação do GET /missoes (decisão D9): sem parâmetros, página 0 com 50 itens;
    // tamanho acima do máximo é reduzido, para nenhuma chamada puxar a tabela inteira
    public List<ContatoSaidaDTO> listar(Integer pagina, Integer tamanho) {
        int paginaFinal = pagina == null ? PAGINA_PADRAO : pagina;
        int tamanhoFinal = tamanho == null ? TAMANHO_PADRAO : tamanho;

        if (paginaFinal < 0) {
            throw new RegraNegocioException("A página deve ser maior ou igual a zero.");
        }
        if (tamanhoFinal < 1) {
            throw new RegraNegocioException("O tamanho da página deve ser maior que zero.");
        }
        tamanhoFinal = Math.min(tamanhoFinal, TAMANHO_MAXIMO);

        return contatoDAO.listar(paginaFinal, tamanhoFinal).stream()
                .map(this::converterParaDTO)
                .toList();
    }

    public ContatoSaidaDTO buscarPorId(Long id) {
        Contato contato = contatoDAO.buscarPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(MENSAGEM_NAO_ENCONTRADO));
        return converterParaDTO(contato);
    }

    public void excluir(Long id) {
        if (!contatoDAO.excluir(id)) {
            throw new RecursoNaoEncontradoException(MENSAGEM_NAO_ENCONTRADO);
        }
    }

    // o campo "site" fica escondido de pessoas no formulário; se chegou preenchido,
    // quem enviou foi um robô que preenche todos os campos que encontra. Nada é gravado.
    private void recusarSeForRobo(ContatoEntradaDTO dto) {
        if (dto != null && dto.site() != null && !ContatoEntradaDTO.removerEspacos(dto.site()).isEmpty()) {
            throw new RegraNegocioException(MENSAGEM_ENVIO_RECUSADO);
        }
    }

    // as regras ficam aqui mesmo com as anotações do DTO, porque o BO
    // pode ser chamado por outro código que não passa pelo @Valid do resource
    // mesmas regras, mensagens e ordem do DTO: obrigatórios, depois tamanhos, depois formatos
    private void validar(ContatoEntradaDTO dto) {
        if (dto == null) {
            throw new RegraNegocioException("Os dados do contato são obrigatórios.");
        }

        exigir(dto.nome(), "Informe seu nome.");
        exigir(dto.sobrenome(), "Informe seu sobrenome.");
        exigir(dto.email(), "Informe seu e-mail.");
        exigir(dto.mensagem(), "Escreva sua mensagem.");

        validarTamanho(dto.nome(), NOME_MINIMO, NOME_MAXIMO);
        validarTamanho(dto.sobrenome(), SOBRENOME_MINIMO, SOBRENOME_MAXIMO);
        validarTamanho(dto.email(), SEM_MINIMO, EMAIL_MAXIMO);
        validarTamanho(dto.mensagem(), MENSAGEM_MINIMO, MENSAGEM_MAXIMO);

        validarFormato(dto.nome(), REGEX_NOME, "Use apenas letras, espaço, hífen ou apóstrofo.");
        validarFormato(dto.sobrenome(), REGEX_NOME, "Use apenas letras, espaço, hífen ou apóstrofo.");
        validarFormato(dto.email(), REGEX_EMAIL, "Informe um e-mail válido.");
        // telefone é opcional (decisão D7): só confere o formato quando vier preenchido
        if (dto.telefone() != null) {
            validarFormato(dto.telefone(), REGEX_TELEFONE, "Use o formato (11) 91234-5678.");
        }
    }

    private void exigir(String valor, String mensagem) {
        if (valor == null || valor.isBlank()) {
            throw new RegraNegocioException(mensagem);
        }
    }

    private void validarTamanho(String valor, int minimo, int maximo) {
        if (valor.length() < minimo) {
            throw new RegraNegocioException("Use pelo menos " + minimo + " caracteres.");
        }
        if (valor.length() > maximo) {
            throw new RegraNegocioException("Use no máximo " + maximo + " caracteres.");
        }
    }

    private void validarFormato(String valor, String regex, String mensagem) {
        if (!Pattern.matches(regex, valor)) {
            throw new RegraNegocioException(mensagem);
        }
    }

    // DTO de entrada -> model (sem id e sem data; quem preenche é o cadastrar)
    // o construtor do DTO já tira os espaços; repetir aqui garante a regra mesmo se isso mudar
    private Contato converterParaModel(ContatoEntradaDTO dto) {
        Contato contato = new Contato();
        contato.setNome(ContatoEntradaDTO.removerEspacos(dto.nome()));
        contato.setSobrenome(ContatoEntradaDTO.removerEspacos(dto.sobrenome()));
        contato.setEmail(ContatoEntradaDTO.removerEspacos(dto.email()));
        contato.setTelefone(ContatoEntradaDTO.removerEspacos(dto.telefone()));
        contato.setMensagem(ContatoEntradaDTO.removerEspacos(dto.mensagem()));
        return contato;
    }

    // model -> DTO de saída (o que vai no JSON)
    // a data gravada está em UTC; vira Instant para o JSON levar o fuso ("...Z")
    private ContatoSaidaDTO converterParaDTO(Contato contato) {
        Instant dataEnvio = contato.getDataEnvio() == null ? null : contato.getDataEnvio().toInstant(ZoneOffset.UTC);
        return new ContatoSaidaDTO(contato.getIdContato(), contato.getNome(), contato.getSobrenome(),
                contato.getEmail(), contato.getTelefone(), contato.getMensagem(), dataEnvio);
    }
}
