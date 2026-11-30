package br.com.zyra.bo;

import br.com.zyra.dao.ConquistaDAO;
import br.com.zyra.dao.MissaoDAO;
import br.com.zyra.dao.MovimentoPontosDAO;
import br.com.zyra.dao.RealizacaoDAO;
import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.MovimentoSaidaDTO;
import br.com.zyra.dto.RealizacaoAdminSaidaDTO;
import br.com.zyra.dto.RealizacaoEntradaDTO;
import br.com.zyra.dto.RealizacaoSaidaDTO;
import br.com.zyra.dto.RecusaEntradaDTO;
import br.com.zyra.exception.ConflitoException;
import br.com.zyra.exception.RecursoNaoEncontradoException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.model.Conquista;
import br.com.zyra.model.FrequenciaMissao;
import br.com.zyra.model.Missao;
import br.com.zyra.model.MovimentoPontos;
import br.com.zyra.model.Realizacao;
import br.com.zyra.model.StatusRealizacao;
import br.com.zyra.model.TipoMovimento;
import br.com.zyra.model.ValidacaoMissao;
import br.com.zyra.seguranca.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

// regras de realizar missões e do extrato de pontos
// o usuário é SEMPRE o do token (UsuarioAtual); os pontos SEMPRE vêm da missão, nunca da requisição
@Service
public class RealizacaoBO {

    // máximo de pontos que um usuário pode enviar por dia (realizações pendentes + aprovadas)
    // contar as pendentes impede enviar dezenas de missões manuais de uma vez esperando que algumas passem
    public static final int LIMITE_DIARIO_PONTOS = 1000;

    // comprovante de missão manual
    private static final int COMPROVANTE_MINIMO = 10;
    private static final int COMPROVANTE_MAXIMO = 300;

    // motivo da recusa (admin)
    private static final int MOTIVO_MINIMO = 5;
    private static final int MOTIVO_MAXIMO = 300;

    // status mostrado na fila do admin quando nenhum é informado
    public static final StatusRealizacao STATUS_FILA_PADRAO = StatusRealizacao.PENDENTE;

    // tamanho da coluna DESCRICAO do extrato
    private static final int DESCRICAO_MAXIMO = 120;

    // "hoje" e "nesta semana" seguem o horário de São Paulo, não o do servidor
    private static final ZoneId FUSO_SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    private static final String MENSAGEM_JA_AVALIADA = "Esta realização já foi avaliada.";

    // paginação das listas da conta e da fila do admin
    private static final int PAGINA_PADRAO = 0;
    private static final int TAMANHO_PADRAO = 20;
    private static final int TAMANHO_MAXIMO = 100;

    private final RealizacaoDAO realizacaoDAO;
    private final MovimentoPontosDAO movimentoPontosDAO;
    private final MissaoDAO missaoDAO;
    private final ConquistaDAO conquistaDAO;
    private final UsuarioDAO usuarioDAO;
    private final UsuarioAtual usuarioAtual;

    public RealizacaoBO(RealizacaoDAO realizacaoDAO, MovimentoPontosDAO movimentoPontosDAO, MissaoDAO missaoDAO,
                        ConquistaDAO conquistaDAO, UsuarioDAO usuarioDAO, UsuarioAtual usuarioAtual) {
        this.realizacaoDAO = realizacaoDAO;
        this.movimentoPontosDAO = movimentoPontosDAO;
        this.missaoDAO = missaoDAO;
        this.conquistaDAO = conquistaDAO;
        this.usuarioDAO = usuarioDAO;
        this.usuarioAtual = usuarioAtual;
    }

    // concluir uma missão. Tudo numa transação: ou grava realização + crédito, ou nada.
    // ordem das conferências (o perfil USUARIO já foi conferido no SegurancaConfig):
    //   1. trava a linha do usuário   2. missão ativa   3. comprovante (missão manual)
    //   4. frequência                 5. limite diário  6. copia os pontos da missão   7. grava
    // a trava vem ANTES das conferências 4 e 5: duas requisições ao mesmo tempo do mesmo usuário
    // passam a acontecer uma depois da outra, e a segunda já enxerga o que a primeira gravou
    @Transactional
    public RealizacaoSaidaDTO realizar(Long idMissao, RealizacaoEntradaDTO dto) {
        Long idUsuario = usuarioAtual.idUsuario();

        // 1. trava (dura até o fim da transação)
        if (!usuarioDAO.travarPorId(idUsuario)) {
            throw new RecursoNaoEncontradoException("Conta não encontrada.");
        }

        // 2. missão existe e está ativa (desativada responde como inexistente)
        Missao missao = missaoDAO.buscarPorId(idMissao)
                .filter(Missao::isAtiva)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Missão não encontrada."));

        // 3. comprovante: obrigatório na manual; ignorado na automática
        String comprovante = conferirComprovante(missao, dto == null ? null : dto.comprovante());

        // datas em UTC (como são gravadas) e o dia de hoje em São Paulo
        Instant agora = Instant.now();
        LocalDateTime agoraUtc = LocalDateTime.ofInstant(agora, ZoneOffset.UTC);
        LocalDate hoje = agora.atZone(FUSO_SAO_PAULO).toLocalDate();

        // 4. frequência
        conferirFrequencia(idUsuario, missao, hoje);

        // 6 (antes do 5, porque o limite precisa dos pontos desta missão). Pontos COPIADOS da missão agora:
        // se o admin mudar a pontuação depois, esta realização mantém o valor de hoje
        int pontos = pontosDaMissao(idMissao);

        // 5. limite diário (pendentes + aprovadas enviadas hoje + esta)
        int pontosHoje = realizacaoDAO.somarPontosNoPeriodo(idUsuario, inicioDoDia(hoje), inicioDoDia(hoje.plusDays(1)));
        if (pontosHoje + pontos > LIMITE_DIARIO_PONTOS) {
            throw new ConflitoException("Você atingiu o limite de pontos de hoje. Tente novamente amanhã.");
        }

        // 7. grava
        boolean automatica = missao.getValidacao() == ValidacaoMissao.AUTOMATICA;
        Realizacao realizacao = new Realizacao();
        realizacao.setIdRealizacao(realizacaoDAO.proximoId());
        realizacao.setIdUsuario(idUsuario);
        realizacao.setIdMissao(idMissao);
        realizacao.setNomeMissao(missao.getNomeMissao());
        realizacao.setPontos(pontos);
        realizacao.setComprovante(comprovante);
        realizacao.setDataEnvio(agoraUtc);
        // automática: aprovada na hora (avaliação = envio, sem avaliador); manual: espera a equipe
        realizacao.setStatus(automatica ? StatusRealizacao.APROVADA : StatusRealizacao.PENDENTE);
        realizacao.setDataAvaliacao(automatica ? agoraUtc : null);
        realizacaoDAO.inserir(realizacao);

        if (automatica) {
            creditar(realizacao, agoraUtc);
        }

        return converterParaDTO(realizacao);
    }

    // realizações do usuário do token, das mais recentes para as mais antigas; status nulo = todas
    public List<RealizacaoSaidaDTO> listarMinhas(StatusRealizacao status, Integer pagina, Integer tamanho) {
        int paginaFinal = validarPagina(pagina);
        int tamanhoFinal = validarTamanho(tamanho);
        return realizacaoDAO.listarPorUsuario(usuarioAtual.idUsuario(), status, paginaFinal, tamanhoFinal).stream()
                .map(this::converterParaDTO)
                .toList();
    }

    // extrato do usuário do token, dos movimentos mais recentes para os mais antigos
    public List<MovimentoSaidaDTO> buscarExtrato(Integer pagina, Integer tamanho) {
        int paginaFinal = validarPagina(pagina);
        int tamanhoFinal = validarTamanho(tamanho);
        return movimentoPontosDAO.listarPorUsuario(usuarioAtual.idUsuario(), paginaFinal, tamanhoFinal).stream()
                .map(movimento -> new MovimentoSaidaDTO(movimento.getIdMovimento(), movimento.getTipo(),
                        movimento.getPontos(), movimento.getDescricao(), paraInstant(movimento.getDataMovimento())))
                .toList();
    }

    // fila do admin: realizações de um status (padrão PENDENTE), das mais antigas para as mais novas
    public List<RealizacaoAdminSaidaDTO> listarParaAvaliacao(StatusRealizacao status, Integer pagina, Integer tamanho) {
        int paginaFinal = validarPagina(pagina);
        int tamanhoFinal = validarTamanho(tamanho);
        StatusRealizacao statusFinal = status == null ? STATUS_FILA_PADRAO : status;
        return realizacaoDAO.listarPorStatus(statusFinal, paginaFinal, tamanhoFinal).stream()
                .map(this::converterParaAdminDTO)
                .toList();
    }

    // total de realizações do status (o contador da fila); vai no header X-Total-Count
    public long contarParaAvaliacao(StatusRealizacao status) {
        return realizacaoDAO.contarPorStatus(status == null ? STATUS_FILA_PADRAO : status);
    }

    // aprovação pelo admin, numa transação: realização APROVADA + crédito no extrato, ou nada.
    // o limite diário NÃO é conferido aqui: ele já foi conferido no envio (a pendente já contava nele)
    @Transactional
    public RealizacaoAdminSaidaDTO aprovar(Long idRealizacao) {
        Realizacao realizacao = travarPendente(idRealizacao);

        LocalDateTime agoraUtc = LocalDateTime.now(ZoneOffset.UTC);
        if (!realizacaoDAO.avaliar(idRealizacao, StatusRealizacao.APROVADA, null, usuarioAtual.idUsuario(), agoraUtc)) {
            throw new ConflitoException(MENSAGEM_JA_AVALIADA);
        }
        realizacao.setStatus(StatusRealizacao.APROVADA);
        realizacao.setDataAvaliacao(agoraUtc);

        // o UNIQUE do ID_REALIZACAO no extrato é a última garantia: um segundo crédito seria recusado pelo banco
        creditar(realizacao, agoraUtc);
        return converterParaAdminDTO(realizacao);
    }

    // recusa pelo admin: realização RECUSADA com o motivo, sem crédito
    @Transactional
    public RealizacaoAdminSaidaDTO recusar(Long idRealizacao, RecusaEntradaDTO dto) {
        String motivo = dto == null || dto.motivo() == null ? "" : dto.motivo().trim();
        if (motivo.length() < MOTIVO_MINIMO || motivo.length() > MOTIVO_MAXIMO) {
            throw new RegraNegocioException("O motivo da recusa deve ter entre 5 e 300 caracteres.");
        }

        Realizacao realizacao = travarPendente(idRealizacao);

        LocalDateTime agoraUtc = LocalDateTime.now(ZoneOffset.UTC);
        if (!realizacaoDAO.avaliar(idRealizacao, StatusRealizacao.RECUSADA, motivo, usuarioAtual.idUsuario(), agoraUtc)) {
            throw new ConflitoException(MENSAGEM_JA_AVALIADA);
        }
        realizacao.setStatus(StatusRealizacao.RECUSADA);
        realizacao.setMotivoRecusa(motivo);
        realizacao.setDataAvaliacao(agoraUtc);
        return converterParaAdminDTO(realizacao);
    }

    // busca a realização, trava o usuário DONO dela e lê a realização de novo, já com a trava.
    // ler de novo é o que importa: se outro admin (ou um clique duplo) avaliou enquanto esta requisição
    // esperava a trava, aqui ela já aparece avaliada e a resposta é 409
    private Realizacao travarPendente(Long idRealizacao) {
        Realizacao encontrada = realizacaoDAO.buscarPorId(idRealizacao)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Realização não encontrada."));

        usuarioDAO.travarPorId(encontrada.getIdUsuario());

        Realizacao realizacao = realizacaoDAO.buscarPorId(idRealizacao)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Realização não encontrada."));
        if (realizacao.getStatus() != StatusRealizacao.PENDENTE) {
            throw new ConflitoException(MENSAGEM_JA_AVALIADA);
        }
        return realizacao;
    }

    // grava o crédito da realização aprovada no extrato
    // o UNIQUE do ID_REALIZACAO no banco garante que a mesma realização nunca credita duas vezes
    private void creditar(Realizacao realizacao, LocalDateTime dataUtc) {
        MovimentoPontos credito = new MovimentoPontos();
        credito.setIdMovimento(movimentoPontosDAO.proximoId());
        credito.setIdUsuario(realizacao.getIdUsuario());
        credito.setTipo(TipoMovimento.CREDITO);
        credito.setPontos(realizacao.getPontos());
        credito.setIdRealizacao(realizacao.getIdRealizacao());
        credito.setDescricao(limitar("Missão: " + realizacao.getNomeMissao(), DESCRICAO_MAXIMO));
        credito.setDataMovimento(dataUtc);
        movimentoPontosDAO.inserir(credito);
    }

    private String conferirComprovante(Missao missao, String comprovanteRecebido) {
        if (missao.getValidacao() == ValidacaoMissao.AUTOMATICA) {
            return null;
        }
        String comprovante = comprovanteRecebido == null ? "" : comprovanteRecebido.trim();
        if (comprovante.isEmpty()) {
            throw new RegraNegocioException("Descreva como você realizou a missão.");
        }
        if (comprovante.length() < COMPROVANTE_MINIMO || comprovante.length() > COMPROVANTE_MAXIMO) {
            throw new RegraNegocioException("O comprovante deve ter entre 10 e 300 caracteres.");
        }
        return comprovante;
    }

    // UNICA: nunca realizada; DIARIA: não realizada hoje; SEMANAL: não realizada nesta semana (segunda a domingo)
    // contam só realizações PENDENTE e APROVADA: recusada ou cancelada não impede tentar de novo
    private void conferirFrequencia(Long idUsuario, Missao missao, LocalDate hoje) {
        FrequenciaMissao frequencia = missao.getFrequencia();
        boolean jaRealizada;
        String mensagem;
        switch (frequencia) {
            case DIARIA -> {
                jaRealizada = realizacaoDAO.existeNoPeriodo(idUsuario, missao.getId(),
                        inicioDoDia(hoje), inicioDoDia(hoje.plusDays(1)));
                mensagem = "Você já realizou esta missão hoje.";
            }
            case SEMANAL -> {
                LocalDate segunda = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                jaRealizada = realizacaoDAO.existeNoPeriodo(idUsuario, missao.getId(),
                        inicioDoDia(segunda), inicioDoDia(segunda.plusWeeks(1)));
                mensagem = "Você já realizou esta missão nesta semana.";
            }
            default -> {
                jaRealizada = realizacaoDAO.existeNoPeriodo(idUsuario, missao.getId(), null, null);
                mensagem = "Você já realizou esta missão.";
            }
        }
        if (jaRealizada) {
            throw new ConflitoException(mensagem);
        }
    }

    // pontos da conquista da missão (a primeira, mesma regra do MissaoBO)
    private int pontosDaMissao(Long idMissao) {
        List<Conquista> conquistas = conquistaDAO.buscarPorMissao(idMissao);
        if (conquistas.isEmpty()) {
            throw new RegraNegocioException("Esta missão ainda não tem pontos definidos.");
        }
        return conquistas.get(0).getPontosRecompensa();
    }

    // meia-noite do dia em São Paulo, convertida para UTC (como as datas são gravadas)
    private LocalDateTime inicioDoDia(LocalDate dia) {
        return LocalDateTime.ofInstant(dia.atStartOfDay(FUSO_SAO_PAULO).toInstant(), ZoneOffset.UTC);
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

    private RealizacaoAdminSaidaDTO converterParaAdminDTO(Realizacao realizacao) {
        return new RealizacaoAdminSaidaDTO(realizacao.getIdRealizacao(), realizacao.getIdMissao(),
                realizacao.getNomeMissao(), realizacao.getNomeUsuario(), realizacao.getPontos(),
                realizacao.getStatus(), realizacao.getComprovante(), realizacao.getMotivoRecusa(),
                paraInstant(realizacao.getDataEnvio()), paraInstant(realizacao.getDataAvaliacao()));
    }

    private RealizacaoSaidaDTO converterParaDTO(Realizacao realizacao) {
        return new RealizacaoSaidaDTO(realizacao.getIdRealizacao(), realizacao.getIdMissao(),
                realizacao.getNomeMissao(), realizacao.getPontos(), realizacao.getStatus(),
                realizacao.getComprovante(), realizacao.getMotivoRecusa(),
                paraInstant(realizacao.getDataEnvio()), paraInstant(realizacao.getDataAvaliacao()));
    }
}
