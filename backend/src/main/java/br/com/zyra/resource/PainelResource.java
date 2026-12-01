package br.com.zyra.resource;

import br.com.zyra.bo.PainelBO;
import br.com.zyra.dto.PainelSaidaDTO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// contadores do painel do admin: só ADMIN ("/painel" no SegurancaConfig)
@RestController
public class PainelResource {

    private final PainelBO painelBO;

    public PainelResource(PainelBO painelBO) {
        this.painelBO = painelBO;
    }

    // GET /painel -> 200 com realizações pendentes, usuários ativos, resgates do mês e contatos da semana
    @GetMapping("/painel")
    public ResponseEntity<PainelSaidaDTO> buscar() {
        return ResponseEntity.ok(painelBO.buscarContadores());
    }
}
