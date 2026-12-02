package br.com.zyra.bo;

import br.com.zyra.dao.MovimentoPontosDAO;
import br.com.zyra.dao.ResgateDAO;
import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.ResgateAdminSaidaDTO;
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
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

// regras de resgate: converter pontos em saldo de transporte (integração com a RecargaPay simulada)
// o usuário é SEMPRE o do token (UsuarioAtual); valor, taxa e total SEMPRE são calculados aqui,
// nunca vêm da requisição. Dinheiro sempre em centavos inteiros (nada de double)
// também tem a lista e o cancelamento (com estorno) do admin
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
    private static final String MENSAGEM_NAO_ENCONTRADO = "Resgate não encontrado.";
    private static final String MENSAGEM_JA_CANCELADO = "Este resgate já foi cancelado.";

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

    // lista do admin: resgates de todos os usuários, dos mais recentes para os mais antigos; status nulo = todos
    public List<ResgateAdminSaidaDTO> listarTodos(StatusResgate status, Integer pagina, Integer tamanho) {
        int paginaFinal = validarPagina(pagina);
        int tamanhoFinal = validarTamanho(tamanho);
        return resgateDAO.listarTodos(status, paginaFinal, tamanhoFinal).stream()
                .map(this::converterParaAdminDTO)
                .toList();
    }

    // total da lista do admin; vai no header X-Total-Count
    public long contarTodos(StatusResgate status) {
        return resgateDAO.contar(status);
    }

    // cancelamento pelo admin, numa transação: resgate CANCELADO + ESTORNO no extrato, ou nada.
    // o extrato é um livro-razão: o débito continua lá, e o estorno devolve o mesmo total (convertidos + taxa).
    // ordem (mesma da aprovação de realizações):
    //   1. busca o resgate (404)   2. trava o usuário DONO dele   3. lê o resgate de novo, já com a trava
    //   4. já cancelado -> 409     5. UPDATE ... WHERE STATUS = 'CONCLUIDO' (0 linhas -> 409)   6. estorno
    // ler de novo é o que importa: se outro admin (ou um clique duplo) cancelou enquanto esta requisição
    // esperava a trava, aqui ele já aparece cancelado. O índice único (ID_RESGATE, TIPO) do extrato
    // é a última garantia: um segundo estorno do mesmo resgate seria recusado pelo banco
    @Transactional
    public ResgateAdminSaidaDTO cancelar(Long idResgate) {
        Resgate encontrado = resgateDAO.buscarPorId(idResgate)
                .orElseThrow(() -> new RecursoNaoEncontradoException(MENSAGEM_NAO_ENCONTRADO));

        usuarioDAO.travarPorId(encontrado.getIdUsuario());

        Resgate resgate = resgateDAO.buscarPorId(idResgate)
                .orElseThrow(() -> new RecursoNaoEncontradoException(MENSAGEM_NAO_ENCONTRADO));
        if (resgate.getStatus() != StatusResgate.CONCLUIDO) {
            throw new ConflitoException(MENSAGEM_JA_CANCELADO);
        }

        LocalDateTime agoraUtc = LocalDateTime.now(ZoneOffset.UTC);
        Long idAdmin = usuarioAtual.idUsuario();
        if (!resgateDAO.cancelar(idResgate, idAdmin, agoraUtc)) {
            throw new ConflitoException(MENSAGEM_JA_CANCELADO);
        }
        resgate.setStatus(StatusResgate.CANCELADO);
        resgate.setDataCancelamento(agoraUtc);
        resgate.setIdCancelador(idAdmin);

        estornar(resgate, agoraUtc);
        return converterParaAdminDTO(resgate);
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

    // grava o estorno do resgate cancelado: devolve o total que foi debitado (convertidos + taxa)
    private void estornar(Resgate resgate, LocalDateTime dataUtc) {
        MovimentoPontos estorno = new MovimentoPontos();
        estorno.setIdMovimento(movimentoPontosDAO.proximoId());
        estorno.setIdUsuario(resgate.getIdUsuario());
        estorno.setTipo(TipoMovimento.ESTORNO);
        estorno.setPontos(resgate.getPontosTotal());
        estorno.setIdResgate(resgate.getIdResgate());
        // ex.: "Estorno: resgate de R$ 5,52 cancelado"
        estorno.setDescricao(limitar("Estorno: resgate de " + formatarReais(resgate.getValorCentavos())
                + " cancelado", DESCRICAO_MAXIMO));
        estorno.setDataMovimento(dataUtc);
        movimentoPontosDAO.inserir(estorno);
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

    private Instant paraInstant(LocalDateTime dataUtc) {
        return dataUtc == null ? null : dataUtc.toInstant(ZoneOffset.UTC);
    }

    private ResgateSaidaDTO converterParaDTO(Resgate resgate) {
        return new ResgateSaidaDTO(resgate.getIdResgate(), resgate.getPontosConvertidos(), resgate.getPontosTaxa(),
                resgate.getPontosTotal(), resgate.getValorCentavos(), resgate.getCodigoRecarga(), resgate.getStatus(),
                paraInstant(resgate.getDataResgate()));
    }

    private ResgateAdminSaidaDTO converterParaAdminDTO(Resgate resgate) {
        return new ResgateAdminSaidaDTO(resgate.getIdResgate(), resgate.getIdUsuario(), resgate.getNomeUsuario(),
                resgate.getPontosConvertidos(), resgate.getPontosTaxa(), resgate.getPontosTotal(),
                resgate.getValorCentavos(), resgate.getCodigoRecarga(), resgate.getStatus(),
                paraInstant(resgate.getDataResgate()), paraInstant(resgate.getDataCancelamento()));
    }
}
