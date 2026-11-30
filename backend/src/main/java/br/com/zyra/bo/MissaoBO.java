package br.com.zyra.bo;

import br.com.zyra.dao.ConquistaDAO;
import br.com.zyra.dao.MissaoDAO;
import br.com.zyra.dao.RealizacaoDAO;
import br.com.zyra.dto.AtivacaoMissaoEntradaDTO;
import br.com.zyra.dto.ConquistaSaidaDTO;
import br.com.zyra.dto.MissaoEntradaDTO;
import br.com.zyra.dto.MissaoSaidaDTO;
import br.com.zyra.exception.ConflitoException;
import br.com.zyra.exception.RecursoNaoEncontradoException;
import br.com.zyra.exception.RegraNegocioException;
import br.com.zyra.model.Conquista;
import br.com.zyra.model.FrequenciaMissao;
import br.com.zyra.model.Missao;
import br.com.zyra.model.ValidacaoMissao;
import br.com.zyra.seguranca.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// regras de negócio da missão
// recebe e devolve DTO (fala com o resource) e trabalha com model (fala com os DAOs)
@Service
public class MissaoBO {

    // pontos da conquista quando quem chama não informa outro valor
    public static final int PONTOS_PADRAO = 20;

    // faixa de pontos aceita por conquista; o máximo evita inflar pontos (que depois viram saldo)
    // o FormularioMissao do frontend e a constraint ZYRA2_CK_CONQUISTA_PONTOS usam os mesmos valores
    public static final int PONTOS_MINIMO = 1;
    public static final int PONTOS_MAXIMO = 500;

    // paginação do GET /missoes: sem parâmetros, devolve a primeira página com 50 missões
    // tamanhos acima do máximo são reduzidos, para nenhuma chamada puxar a tabela inteira
    public static final int PAGINA_PADRAO = 0;
    public static final int TAMANHO_PADRAO = 50;
    public static final int TAMANHO_MAXIMO = 100;

    private static final int TAMANHO_MINIMO_NOME = 3;

    // valores de uma missão nova quando o cadastro não informa outros
    public static final ValidacaoMissao VALIDACAO_PADRAO = ValidacaoMissao.MANUAL;
    public static final FrequenciaMissao FREQUENCIA_PADRAO = FrequenciaMissao.UNICA;

    private final MissaoDAO missaoDAO;
    private final ConquistaDAO conquistaDAO;
    private final RealizacaoDAO realizacaoDAO;
    private final UsuarioAtual usuarioAtual;

    public MissaoBO(MissaoDAO missaoDAO, ConquistaDAO conquistaDAO, RealizacaoDAO realizacaoDAO,
                    UsuarioAtual usuarioAtual) {
        this.missaoDAO = missaoDAO;
        this.conquistaDAO = conquistaDAO;
        this.realizacaoDAO = realizacaoDAO;
        this.usuarioAtual = usuarioAtual;
    }

    // cadastra a missão com a conquista padrão de 20 pontos
    // @Transactional aqui também: a chamada para o outro cadastrar acontece dentro da própria
    // classe, e o Spring só abre transação quando o método é chamado de fora (pelo resource)
    @Transactional
    public MissaoSaidaDTO cadastrar(MissaoEntradaDTO dto) {
        return cadastrar(dto, PONTOS_PADRAO);
    }

    // cadastra a missão e já cria a conquista vinculada a ela
    // @Transactional: missão e conquista são gravadas juntas; se a conquista falhar,
    // a missão também é desfeita (rollback) e o banco não fica com missão sem conquista
    @Transactional
    public MissaoSaidaDTO cadastrar(MissaoEntradaDTO dto, Integer pontosRecompensa) {
        validar(dto);
        if (pontosRecompensa == null || pontosRecompensa < PONTOS_MINIMO || pontosRecompensa > PONTOS_MAXIMO) {
            throw new RegraNegocioException(
                    "Os pontos da conquista devem estar entre " + PONTOS_MINIMO + " e " + PONTOS_MAXIMO + ".");
        }

        Missao missao = converterParaModel(dto);
        missao.setId(missaoDAO.proximoId());
        // toda missão nova nasce ativa; sem validação ou frequência informadas, valem os padrões
        missao.setAtiva(true);
        missao.setValidacao(dto.validacao() == null ? VALIDACAO_PADRAO : dto.validacao());
        missao.setFrequencia(dto.frequencia() == null ? FREQUENCIA_PADRAO : dto.frequencia());
        missaoDAO.inserir(missao);

        // a missão precisa existir antes da conquista, por causa da FK
        Conquista conquista = new Conquista(conquistaDAO.proximoId(), pontosRecompensa, missao.getId());
        conquistaDAO.inserir(conquista);
        missao.setConquista(conquista);

        return converterParaDTO(missao);
    }

    // só o admin chega aqui (SegurancaConfig); edita também missões desativadas
    public MissaoSaidaDTO atualizar(Long id, MissaoEntradaDTO dto) {
        validar(dto);
        Missao atual = buscarMissao(id);

        Missao missao = converterParaModel(dto);
        missao.setId(id);
        missao.setAtiva(atual.isAtiva());
        // validação ou frequência não informadas mantêm o valor atual (quem chama do jeito antigo não muda nada)
        missao.setValidacao(dto.validacao() == null ? atual.getValidacao() : dto.validacao());
        missao.setFrequencia(dto.frequencia() == null ? atual.getFrequencia() : dto.frequencia());
        if (!missaoDAO.atualizar(missao)) {
            throw new RecursoNaoEncontradoException("Missão não encontrada.");
        }

        missao.setConquista(buscarConquista(id));
        return converterParaDTO(missao);
    }

    // ativa ou desativa a missão (só admin). Missão desativada some do catálogo, mas continua no banco
    public MissaoSaidaDTO alterarAtivacao(Long id, AtivacaoMissaoEntradaDTO dto) {
        if (dto == null || dto.ativa() == null) {
            throw new RegraNegocioException("Informe se a missão fica ativa (true) ou desativada (false).");
        }
        Missao missao = buscarMissao(id);
        missaoDAO.atualizarAtivacao(id, dto.ativa());

        missao.setAtiva(dto.ativa());
        missao.setConquista(buscarConquista(id));
        return converterParaDTO(missao);
    }

    // @Transactional: conquistas e missão são apagadas juntas; se algo falhar no meio,
    // nada é apagado (rollback)
    @Transactional
    public void excluir(Long id) {
        buscarMissao(id);
        // missão com histórico não se apaga (apagaria a origem dos pontos de alguém): só se desativa.
        // a FK da ZYRA2_REALIZACAO também impediria, mas aqui a resposta sai clara (409)
        if (realizacaoDAO.existePorMissao(id)) {
            throw new ConflitoException("Esta missão tem realizações e não pode ser excluída. Desative-a.");
        }

        // primeiro as conquistas, depois a missão: a FK não deixa apagar a missão
        // enquanto houver conquista apontando para ela
        for (Conquista conquista : conquistaDAO.buscarPorMissao(id)) {
            conquistaDAO.excluir(conquista.getIdConquista());
        }
        missaoDAO.excluir(id);
    }

    // rota pública: missão desativada responde 404 para visitante e usuário (como se não existisse);
    // o admin vê qualquer missão, para poder editar e reativar
    public MissaoSaidaDTO buscarPorId(Long id) {
        Missao missao = buscarMissao(id);
        if (!missao.isAtiva() && !usuarioAtual.ehAdmin()) {
            throw new RecursoNaoEncontradoException("Missão não encontrada.");
        }
        missao.setConquista(buscarConquista(id));
        return converterParaDTO(missao);
    }

    // catálogo público (GET /missoes): só missões ativas, para todos os perfis
    public List<MissaoSaidaDTO> listarAtivas(Integer pagina, Integer tamanho) {
        return listar(true, pagina, tamanho);
    }

    // lista do admin (GET /missoes/todas): inclui as desativadas
    public List<MissaoSaidaDTO> listarTodas(Integer pagina, Integer tamanho) {
        return listar(false, pagina, tamanho);
    }

    // lista uma página de missões, cada uma já com a sua conquista (uma consulta só no DAO)
    // pagina e tamanho podem vir nulos: aí valem PAGINA_PADRAO e TAMANHO_PADRAO
    private List<MissaoSaidaDTO> listar(boolean somenteAtivas, Integer pagina, Integer tamanho) {
        int paginaFinal = pagina == null ? PAGINA_PADRAO : pagina;
        int tamanhoFinal = tamanho == null ? TAMANHO_PADRAO : tamanho;

        if (paginaFinal < 0) {
            throw new RegraNegocioException("A página deve ser maior ou igual a zero.");
        }
        if (tamanhoFinal < 1) {
            throw new RegraNegocioException("O tamanho da página deve ser maior que zero.");
        }
        // pedir mais que o máximo não é erro: só recebe o máximo
        tamanhoFinal = Math.min(tamanhoFinal, TAMANHO_MAXIMO);

        return missaoDAO.listar(somenteAtivas, paginaFinal, tamanhoFinal).stream()
                .map(this::converterParaDTO)
                .toList();
    }

    // as regras ficam aqui mesmo com as anotações do DTO, porque o BO
    // pode ser chamado por outro código que não passa pelo @Valid do resource
    private void validar(MissaoEntradaDTO dto) {
        if (dto == null) {
            throw new RegraNegocioException("Os dados da missão são obrigatórios.");
        }
        if (dto.nomeMissao() == null || dto.nomeMissao().trim().length() < TAMANHO_MINIMO_NOME) {
            throw new RegraNegocioException("O nome da missão deve ter pelo menos 3 caracteres.");
        }
        if (dto.requisito() == null || dto.requisito().isBlank()) {
            throw new RegraNegocioException("O requisito da missão é obrigatório.");
        }
    }

    private Missao buscarMissao(Long id) {
        return missaoDAO.buscarPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Missão não encontrada."));
    }

    // o schema permite várias conquistas por missão, mas o contrato JSON tem só uma:
    // usamos a primeira (menor id); null se a missão ainda não tiver conquista
    private Conquista buscarConquista(Long idMissao) {
        List<Conquista> conquistas = conquistaDAO.buscarPorMissao(idMissao);
        return conquistas.isEmpty() ? null : conquistas.get(0);
    }

    // DTO de entrada -> model (só nome e requisito; id, conquista, ativação, validação e frequência
    // são preenchidos pelo BO, porque dependem de ser cadastro ou edição)
    private Missao converterParaModel(MissaoEntradaDTO dto) {
        Missao missao = new Missao();
        missao.setNomeMissao(dto.nomeMissao().trim());
        missao.setRequisito(dto.requisito().trim());
        return missao;
    }

    // model -> DTO de saída (o que vai no JSON)
    private MissaoSaidaDTO converterParaDTO(Missao missao) {
        Conquista conquista = missao.getConquista();
        ConquistaSaidaDTO conquistaDTO = conquista == null
                ? null
                : new ConquistaSaidaDTO(conquista.getIdConquista(), conquista.getPontosRecompensa(), conquista.getIdMissao());
        return new MissaoSaidaDTO(missao.getId(), missao.getNomeMissao(), missao.getRequisito(), conquistaDTO,
                missao.isAtiva(), missao.getValidacao(), missao.getFrequencia());
    }
}
