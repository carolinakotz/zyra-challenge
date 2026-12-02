package br.com.zyra.resource;

import br.com.zyra.bo.ContaBO;
import br.com.zyra.bo.RealizacaoBO;
import br.com.zyra.dto.ContaEntradaDTO;
import br.com.zyra.dto.ContaSaidaDTO;
import br.com.zyra.dto.ExclusaoContaEntradaDTO;
import br.com.zyra.dto.MovimentoSaidaDTO;
import br.com.zyra.dto.RealizacaoSaidaDTO;
import br.com.zyra.dto.SenhaEntradaDTO;
import br.com.zyra.model.StatusRealizacao;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// área do usuário logado: só perfil USUARIO (SegurancaConfig); admin recebe 403
// nenhuma rota recebe id: a conta é sempre a do token (o ContaBO usa o UsuarioAtual)
@RestController
@RequestMapping("/conta")
public class ContaResource {

    private final ContaBO contaBO;
    private final RealizacaoBO realizacaoBO;

    public ContaResource(ContaBO contaBO, RealizacaoBO realizacaoBO) {
        this.contaBO = contaBO;
        this.realizacaoBO = realizacaoBO;
    }

    // GET /conta -> 200 com nome, e-mail, data de cadastro, saldo e pontos em análise
    @GetMapping
    public ResponseEntity<ContaSaidaDTO> buscar() {
        return ResponseEntity.ok(contaBO.buscar());
    }

    // PUT /conta -> 200 com os dados atualizados (só o nome muda)
    @PutMapping
    public ResponseEntity<ContaSaidaDTO> atualizar(@RequestBody @Valid ContaEntradaDTO dto) {
        return ResponseEntity.ok(contaBO.atualizarNome(dto));
    }

    // GET /conta/realizacoes?status=PENDENTE&pagina=0&tamanho=20 -> 200 com as realizações do usuário do token
    // status opcional (PENDENTE, APROVADA, RECUSADA, CANCELADA); valor inválido -> 400
    @GetMapping("/realizacoes")
    public ResponseEntity<List<RealizacaoSaidaDTO>> listarRealizacoes(
            @RequestParam(required = false) StatusRealizacao status,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        return ResponseEntity.ok(realizacaoBO.listarMinhas(status, pagina, tamanho));
    }

    // GET /conta/extrato?pagina=0&tamanho=20 -> 200 com os movimentos do usuário do token (mais recentes primeiro)
    @GetMapping("/extrato")
    public ResponseEntity<List<MovimentoSaidaDTO>> buscarExtrato(@RequestParam(required = false) Integer pagina,
                                                                 @RequestParam(required = false) Integer tamanho) {
        return ResponseEntity.ok(realizacaoBO.buscarExtrato(pagina, tamanho));
    }

    // PUT /conta/senha -> 204; senha atual errada ou conta sem senha (criada pelo Google) -> 400
    // limitado a 5 tentativas a cada 15 minutos por IP (LimiteRequisicoesFilter)
    @PutMapping("/senha")
    public ResponseEntity<Void> alterarSenha(@RequestBody @Valid SenhaEntradaDTO dto) {
        contaBO.alterarSenha(dto);
        return ResponseEntity.noContent().build();
    }

    // POST /conta/exclusao -> 204; senha errada (ou, em conta sem senha, confirmação do Google inválida) -> 400
    // POST (e não DELETE) porque precisa de corpo com a senha ou com o token do Google
    // limitado a 5 tentativas a cada 15 minutos por IP (LimiteRequisicoesFilter)
    @PostMapping("/exclusao")
    public ResponseEntity<Void> excluir(@RequestBody @Valid ExclusaoContaEntradaDTO dto) {
        contaBO.excluir(dto);
        return ResponseEntity.noContent().build();
    }
}
