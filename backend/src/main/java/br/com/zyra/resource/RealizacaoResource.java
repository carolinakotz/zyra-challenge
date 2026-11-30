package br.com.zyra.resource;

import br.com.zyra.bo.RealizacaoBO;
import br.com.zyra.dto.RealizacaoEntradaDTO;
import br.com.zyra.dto.RealizacaoSaidaDTO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// concluir missões: só perfil USUARIO (SegurancaConfig); admin recebe 403
// limitado a 30 por hora por IP (LimiteRequisicoesFilter)
// as listas do próprio usuário ficam no ContaResource (/conta/realizacoes e /conta/extrato)
@RestController
@RequestMapping("/missoes/{idMissao}/realizacoes")
public class RealizacaoResource {

    private final RealizacaoBO realizacaoBO;

    public RealizacaoResource(RealizacaoBO realizacaoBO) {
        this.realizacaoBO = realizacaoBO;
    }

    // POST /missoes/{idMissao}/realizacoes com {"comprovante": "..."} (o corpo pode ser {} na missão automática)
    // -> 201 com a realização: APROVADA (automática, pontos já no extrato) ou PENDENTE (manual)
    // sem header Location: não existe uma URL de "uma realização"; o usuário vê as suas em /conta/realizacoes
    // missão inativa/inexistente -> 404; já realizada ou limite diário -> 409; comprovante faltando -> 400
    @PostMapping
    public ResponseEntity<RealizacaoSaidaDTO> realizar(@PathVariable Long idMissao,
                                                       @RequestBody(required = false) @Valid RealizacaoEntradaDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(realizacaoBO.realizar(idMissao, dto));
    }
}
