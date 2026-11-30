package br.com.zyra.resource;

import br.com.zyra.bo.RealizacaoBO;
import br.com.zyra.dto.RealizacaoAdminSaidaDTO;
import br.com.zyra.dto.RealizacaoEntradaDTO;
import br.com.zyra.dto.RealizacaoSaidaDTO;
import br.com.zyra.dto.RecusaEntradaDTO;
import br.com.zyra.model.StatusRealizacao;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// realizações de missões
// - concluir uma missão: só USUARIO (admin recebe 403); 30 por hora por IP
// - fila, aprovação e recusa: só ADMIN
// as listas do próprio usuário ficam no ContaResource (/conta/realizacoes e /conta/extrato)
@RestController
public class RealizacaoResource {

    // total de itens do filtro (a lista em si continua sendo um array simples, como as outras da API)
    public static final String HEADER_TOTAL = "X-Total-Count";

    private final RealizacaoBO realizacaoBO;

    public RealizacaoResource(RealizacaoBO realizacaoBO) {
        this.realizacaoBO = realizacaoBO;
    }

    // POST /missoes/{idMissao}/realizacoes com {"comprovante": "..."} (o corpo pode ser {} na missão automática)
    // -> 201 com a realização: APROVADA (automática, pontos já no extrato) ou PENDENTE (manual)
    // sem header Location: não existe uma URL de "uma realização"; o usuário vê as suas em /conta/realizacoes
    // missão inativa/inexistente -> 404; já realizada ou limite diário -> 409; comprovante faltando -> 400
    @PostMapping("/missoes/{idMissao}/realizacoes")
    public ResponseEntity<RealizacaoSaidaDTO> realizar(@PathVariable Long idMissao,
                                                       @RequestBody(required = false) @Valid RealizacaoEntradaDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(realizacaoBO.realizar(idMissao, dto));
    }

    // GET /realizacoes?status=PENDENTE&pagina=0&tamanho=20 -> 200 com a fila (mais antigas primeiro), só admin
    // status opcional (padrão PENDENTE); o total do filtro vai no header X-Total-Count
    @GetMapping("/realizacoes")
    public ResponseEntity<List<RealizacaoAdminSaidaDTO>> listar(@RequestParam(required = false) StatusRealizacao status,
                                                                @RequestParam(required = false) Integer pagina,
                                                                @RequestParam(required = false) Integer tamanho) {
        List<RealizacaoAdminSaidaDTO> realizacoes = realizacaoBO.listarParaAvaliacao(status, pagina, tamanho);
        return ResponseEntity.ok()
                .header(HEADER_TOTAL, String.valueOf(realizacaoBO.contarParaAvaliacao(status)))
                .body(realizacoes);
    }

    // PUT /realizacoes/{id}/aprovacao -> 200 com a realização APROVADA (pontos creditados), só admin
    // inexistente -> 404; já avaliada -> 409
    @PutMapping("/realizacoes/{id}/aprovacao")
    public ResponseEntity<RealizacaoAdminSaidaDTO> aprovar(@PathVariable Long id) {
        return ResponseEntity.ok(realizacaoBO.aprovar(id));
    }

    // PUT /realizacoes/{id}/recusa com {"motivo": "..."} -> 200 com a realização RECUSADA, só admin
    // motivo fora de 5 a 300 caracteres -> 400; inexistente -> 404; já avaliada -> 409
    @PutMapping("/realizacoes/{id}/recusa")
    public ResponseEntity<RealizacaoAdminSaidaDTO> recusar(@PathVariable Long id,
                                                           @RequestBody @Valid RecusaEntradaDTO dto) {
        return ResponseEntity.ok(realizacaoBO.recusar(id, dto));
    }
}
