package br.com.zyra.bo;

import br.com.zyra.dao.MovimentoPontosDAO;
import br.com.zyra.dao.ResgateDAO;
import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.ResgateEntradaDTO;
import br.com.zyra.dto.ResgateSaidaDTO;
import br.com.zyra.dto.ResgateSimulacaoSaidaDTO;
import br.com.zyra.exception.ConflitoException;
import br.com.zyra.exception.RecursoNaoEncontradoException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.model.MovimentoPontos;
import br.com.zyra.model.Resgate;
import br.com.zyra.model.StatusResgate;
import br.com.zyra.model.TipoMovimento;
import br.com.zyra.seguranca.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

// regras de resgate: converter pontos em saldo de transporte (integração com a RecargaPay simulada)
// o usuário é SEMPRE o do token (UsuarioAtual); valor, taxa e total SEMPRE são calculados aqui,
// nunca vêm da requisição. Dinheiro sempre em centavos inteiros (nada de double)
@Service
public class ResgateBO {

    // conversão: cada bloco de 50 pontos vale 46 centavos (50 pontos = R$ 0,46)
    public static final int PONTOS_POR_BLOCO = 50;
    public static final int CENTAVOS_POR_BLOCO = 46;

    // taxa: 15% dos pontos convertidos, arredondada para cima, cobrada em pontos
    public static final int TAXA_PERCENTUAL = 15;

    // resgate mínimo (o CHECK do banco repete este valor como última garantia)
    public static final int PONTOS_MINIMO = 600;
    // teto de segurança: impede que convertidos + taxa estourem o int com um valor absurdo.
    // com o limite diário de 1.000 pontos, nenhum usuário chega perto disso
    public static final int PONTOS_MAXIMO = 1_000_000;

    private static final String MENSAGEM_FORA_DAS_REGRAS =
            "O resgate deve ser de no mínimo 600 pontos, em múltiplos de 50.";
    private static final String MENSAGEM_ACIMA_DO_MAXIMO = "O resgate deve ser de no máximo 1.000.000 pontos.";
    private static final String MENSAGEM_SALDO_INSUFICIENTE = "Saldo de pontos insuficiente para este resgate.";

    // código simulado no formato ZYRA-XXXX-XXXX
    // sem 0/O, 1/I/L: letras e números fáceis de confundir ao ler ou digitar
    private static final String ALFABETO_CODIGO = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    private static final int TAMANHO_BLOCO_CODIGO = 4;
    // com 31^8 combinações, repetir é raríssimo; ainda assim confere e sorteia de novo
    private static final int TENTATIVAS_CODIGO = 5;

    // tamanho da coluna DESCRICAO do extrato
    private static final int DESCRICAO_MAXIMO = 120;

    // paginação do histórico
    private static final int PAGINA_PADRAO = 0;
    private static final int TAMANHO_PADRAO = 20;
    private static final int TAMANHO_MAXIMO = 100;

    private static final Locale PT_BR = Locale.of("pt", "BR");

    // SecureRandom: o código não pode ser adivinhado a partir de outros códigos
    private final SecureRandom aleatorio = new SecureRandom();

    private final ResgateDAO resgateDAO;
    private final MovimentoPontosDAO movimentoPontosDAO;
    private final UsuarioDAO usuarioDAO;
    private final UsuarioAtual usuarioAtual;

    public ResgateBO(ResgateDAO resgateDAO, MovimentoPontosDAO movimentoPontosDAO, UsuarioDAO usuarioDAO,
                     UsuarioAtual usuarioAtual) {
        this.resgateDAO = resgateDAO;
        this.movimentoPontosDAO = movimentoPontosDAO;
        this.usuarioDAO = usuarioDAO;
        this.usuarioAtual = usuarioAtual;
    }

    // só calcula: não trava nem grava nada. O saldo é o do momento; no resgate ele é conferido de novo
    public ResgateSimulacaoSaidaDTO simular(Integer pontos) {
        Calculo calculo = calcular(pontos);
        int saldo = movimentoPontosDAO.calcularSaldo(usuarioAtual.idUsuario());
        return new ResgateSimulacaoSaidaDTO(calculo.pontosConvertidos(), calculo.pontosTaxa(),
                calculo.pontosTotal(), calculo.valorCentavos(), saldo, saldo >= calculo.pontosTotal());
    }

    // resgate, numa transação: ou grava resgate + débito no extrato, ou nada.
    // ordem (o perfil USUARIO já foi conferido no SegurancaConfig):
    //   1. trava a linha do usuário   2. mínimo, múltiplo e máximo (400)   3. saldo (409)
    //   4. gera o código              5. grava o resgate e o débito
    // a trava vem ANTES do saldo: dois resgates ao mesmo tempo passam a acontecer um depois do outro,
    // e o segundo já enxerga o débito do primeiro (não dá para gastar o mesmo saldo duas vezes)
    @Transactional
    public ResgateSaidaDTO resgatar(ResgateEntradaDTO dto) {
        Long idUsuario = usuarioAtual.idUsuario();

        // 1. trava (dura até o fim da transação)
        if (!usuarioDAO.travarPorId(idUsuario)) {
            throw new RecursoNaoEncontradoException("Conta não encontrada.");
        }

        // 2. regras do valor (os números saem daqui, nunca do corpo da requisição)
        Calculo calculo = calcular(dto == null ? null : dto.pontosConvertidos());

        // 3. saldo lido já com a trava
        if (movimentoPontosDAO.calcularSaldo(idUsuario) < calculo.pontosTotal()) {
            throw new ConflitoException(MENSAGEM_SALDO_INSUFICIENTE);
        }

        // 4. código de recarga
        String codigo = gerarCodigoUnico();

        // 5. grava o resgate (concluído na hora: a integração é simulada) e o débito do total
        LocalDateTime agoraUtc = LocalDateTime.now(ZoneOffset.UTC);
        Resgate resgate = new Resgate();
        resgate.setIdResgate(resgateDAO.proximoId());
        resgate.setIdUsuario(idUsuario);
        resgate.setPontosConvertidos(calculo.pontosConvertidos());
        resgate.setPontosTaxa(calculo.pontosTaxa());
        resgate.setPontosTotal(calculo.pontosTotal());
        resgate.setValorCentavos(calculo.valorCentavos());
        resgate.setCodigoRecarga(codigo);
        resgate.setStatus(StatusResgate.CONCLUIDO);
        resgate.setDataResgate(agoraUtc);
        resgateDAO.inserir(resgate);

        debitar(resgate);
        return converterParaDTO(resgate);
    }

    // histórico do usuário do token, dos resgates mais recentes para os mais antigos
    public List<ResgateSaidaDTO> listarMeus(Integer pagina, Integer tamanho) {
        int paginaFinal = validarPagina(pagina);
        int tamanhoFinal = validarTamanho(tamanho);
        return resgateDAO.listarPorUsuario(usuarioAtual.idUsuario(), paginaFinal, tamanhoFinal).stream()
                .map(this::converterParaDTO)
                .toList();
    }

    // resultado das contas de um resgate (tudo em inteiros)
    private record Calculo(int pontosConvertidos, int pontosTaxa, int pontosTotal, int valorCentavos) {
    }

    // fórmulas (P = pontos convertidos):
    //   valorCentavos = (P / 50) * 46            -> divisão exata, porque P é múltiplo de 50
    //   pontosTaxa    = teto(P * 15 / 100)       -> Math.ceilDiv em long, sem passar por double
    //   pontosTotal   = P + pontosTaxa
    // ex.: 600 -> R$ 5,52 (552), taxa 90, total 690; 650 -> R$ 5,98 (598), taxa 98 (97,5), total 748
    private Calculo calcular(Integer pontos) {
        if (pontos == null) {
            throw new RegraNegocioException("Informe quantos pontos você quer converter.");
        }
        if (pontos < PONTOS_MINIMO || pontos % PONTOS_POR_BLOCO != 0) {
            throw new RegraNegocioException(MENSAGEM_FORA_DAS_REGRAS);
        }
        if (pontos > PONTOS_MAXIMO) {
            throw new RegraNegocioException(MENSAGEM_ACIMA_DO_MAXIMO);
        }
        int valorCentavos = (pontos / PONTOS_POR_BLOCO) * CENTAVOS_POR_BLOCO;
        int pontosTaxa = (int) Math.ceilDiv((long) pontos * TAXA_PERCENTUAL, 100L);
        return new Calculo(pontos, pontosTaxa, pontos + pontosTaxa, valorCentavos);
    }

    // grava o débito do resgate no extrato (sai o total: convertidos + taxa)
    // o índice único (ID_RESGATE, TIPO) do extrato garante um único débito por resgate
    private void debitar(Resgate resgate) {
        MovimentoPontos debito = new MovimentoPontos();
        debito.setIdMovimento(movimentoPontosDAO.proximoId());
        debito.setIdUsuario(resgate.getIdUsuario());
        debito.setTipo(TipoMovimento.DEBITO);
        debito.setPontos(resgate.getPontosTotal());
        debito.setIdResgate(resgate.getIdResgate());
        // ex.: "Resgate: R$ 5,52 (600 pts + 90 pts de taxa)"
        String descricao = "Resgate: " + formatarReais(resgate.getValorCentavos()) + " ("
                + resgate.getPontosConvertidos() + " pts + " + resgate.getPontosTaxa() + " pts de taxa)";
        debito.setDescricao(limitar(descricao, DESCRICAO_MAXIMO));
        debito.setDataMovimento(resgate.getDataResgate());
        movimentoPontosDAO.inserir(debito);
    }

    // sorteia códigos até achar um que nenhum resgate usa (o UNIQUE do banco é a última garantia)
    private String gerarCodigoUnico() {
        for (int tentativa = 0; tentativa < TENTATIVAS_CODIGO; tentativa++) {
            String codigo = "ZYRA-" + sortearBloco() + "-" + sortearBloco();
            if (!resgateDAO.existeCodigo(codigo)) {
                return codigo;
            }
        }
        throw new ConflitoException("Não foi possível gerar o código de recarga. Tente novamente.");
    }

    private String sortearBloco() {
        StringBuilder bloco = new StringBuilder(TAMANHO_BLOCO_CODIGO);
        for (int i = 0; i < TAMANHO_BLOCO_CODIGO; i++) {
            bloco.append(ALFABETO_CODIGO.charAt(aleatorio.nextInt(ALFABETO_CODIGO.length())));
        }
        return bloco.toString();
    }

    // 552 -> "R$ 5,52"; 123456 -> "R$ 1.234,56" (só contas com inteiros)
    private String formatarReais(int centavos) {
        return String.format(PT_BR, "R$ %,d,%02d", centavos / 100, centavos % 100);
    }

    private int validarPagina(Integer pagina) {
        int paginaFinal = pagina == null ? PAGINA_PADRAO : pagina;
        if (paginaFinal < 0) {
            throw new RegraNegocioException("A página deve ser maior ou igual a zero.");
        }
        return paginaFinal;
    }

    // pedir mais que o máximo não é erro: só recebe o máximo
    private int validarTamanho(Integer tamanho) {
        int tamanhoFinal = tamanho == null ? TAMANHO_PADRAO : tamanho;
        if (tamanhoFinal < 1) {
            throw new RegraNegocioException("O tamanho da página deve ser maior que zero.");
        }
        return Math.min(tamanhoFinal, TAMANHO_MAXIMO);
    }

    private String limitar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }

    private ResgateSaidaDTO converterParaDTO(Resgate resgate) {
        return new ResgateSaidaDTO(resgate.getIdResgate(), resgate.getPontosConvertidos(), resgate.getPontosTaxa(),
                resgate.getPontosTotal(), resgate.getValorCentavos(), resgate.getCodigoRecarga(), resgate.getStatus(),
                resgate.getDataResgate() == null ? null : resgate.getDataResgate().toInstant(ZoneOffset.UTC));
    }
}
