package br.com.zyra.resource;

import br.com.zyra.bo.ResgateBO;
import br.com.zyra.dto.ResgateEntradaDTO;
import br.com.zyra.dto.ResgateSaidaDTO;
import br.com.zyra.dto.ResgateSimulacaoSaidaDTO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// resgates de pontos do usuário logado: só perfil USUARIO (regra "/conta/**" do SegurancaConfig);
// admin recebe 403 (contas de admin não resgatam pontos)
// nenhuma rota recebe id de usuário: o ResgateBO sempre usa o do token
@RestController
@RequestMapping("/conta/resgates")
public class ResgateResource {

    private final ResgateBO resgateBO;

    public ResgateResource(ResgateBO resgateBO) {
        this.resgateBO = resgateBO;
    }

    // GET /conta/resgates/simulacao?pontos=600 -> 200 com valor em centavos, taxa, total e se o saldo basta
    // não grava nada; fora das regras (mínimo 600, múltiplo de 50, máximo 1.000.000) -> 400
    @GetMapping("/simulacao")
    public ResponseEntity<ResgateSimulacaoSaidaDTO> simular(@RequestParam(required = false) Integer pontos) {
        return ResponseEntity.ok(resgateBO.simular(pontos));
    }

    // POST /conta/resgates com {"pontosConvertidos": 600} -> 201 com o resgate e o código de recarga
    // sem header Location: não existe uma URL de "um resgate"; o usuário vê os seus no GET /conta/resgates
    // fora das regras -> 400; saldo insuficiente -> 409. 5 por hora por IP (LimiteRequisicoesFilter)
    @PostMapping
    public ResponseEntity<ResgateSaidaDTO> resgatar(@RequestBody @Valid ResgateEntradaDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(resgateBO.resgatar(dto));
    }

    // GET /conta/resgates?pagina=0&tamanho=20 -> 200 com o histórico do usuário (mais recentes primeiro)
    @GetMapping
    public ResponseEntity<List<ResgateSaidaDTO>> listar(@RequestParam(required = false) Integer pagina,
                                                        @RequestParam(required = false) Integer tamanho) {
        return ResponseEntity.ok(resgateBO.listarMeus(pagina, tamanho));
    }
}
