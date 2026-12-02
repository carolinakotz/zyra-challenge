package br.com.zyra.resource;

import br.com.zyra.bo.ResgateBO;
import br.com.zyra.dto.ResgateAdminSaidaDTO;
import br.com.zyra.model.StatusResgate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// resgates de todos os usuários: só ADMIN ("/resgates" e "/resgates/**" no SegurancaConfig)
// separado do ResgateResource, que fica preso a /conta/resgates (resgates do próprio usuário)
@RestController
@RequestMapping("/resgates")
public class ResgateAdminResource {

    private final ResgateBO resgateBO;

    public ResgateAdminResource(ResgateBO resgateBO) {
        this.resgateBO = resgateBO;
    }

    // GET /resgates?status=CONCLUIDO&pagina=0&tamanho=20 -> 200 (mais recentes primeiro)
    // status opcional (sem ele, todos); o total do filtro vai no header X-Total-Count
    @GetMapping
    public ResponseEntity<List<ResgateAdminSaidaDTO>> listar(@RequestParam(required = false) StatusResgate status,
                                                             @RequestParam(required = false) Integer pagina,
                                                             @RequestParam(required = false) Integer tamanho) {
        List<ResgateAdminSaidaDTO> resgates = resgateBO.listarTodos(status, pagina, tamanho);
        return ResponseEntity.ok()
                .header(RealizacaoResource.HEADER_TOTAL, String.valueOf(resgateBO.contarTodos(status)))
                .body(resgates);
    }

    // PUT /resgates/{id}/cancelamento -> 200 com o resgate CANCELADO (pontos devolvidos como estorno)
    // sem corpo; inexistente -> 404; já cancelado -> 409
    @PutMapping("/{id}/cancelamento")
    public ResponseEntity<ResgateAdminSaidaDTO> cancelar(@PathVariable Long id) {
        return ResponseEntity.ok(resgateBO.cancelar(id));
    }
}
