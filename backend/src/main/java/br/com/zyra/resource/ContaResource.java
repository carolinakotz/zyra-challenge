package br.com.zyra.resource;

import br.com.zyra.bo.ContaBO;
import br.com.zyra.dto.ContaEntradaDTO;
import br.com.zyra.dto.ContaSaidaDTO;
import br.com.zyra.dto.ExclusaoContaEntradaDTO;
import br.com.zyra.dto.SenhaEntradaDTO;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// área do usuário logado: só perfil USUARIO (SegurancaConfig); admin recebe 403
// nenhuma rota recebe id: a conta é sempre a do token (o ContaBO usa o UsuarioAtual)
@RestController
@RequestMapping("/conta")
public class ContaResource {

    private final ContaBO contaBO;

    public ContaResource(ContaBO contaBO) {
        this.contaBO = contaBO;
    }

    // GET /conta -> 200 com nome, e-mail e data de cadastro
    @GetMapping
    public ResponseEntity<ContaSaidaDTO> buscar() {
        return ResponseEntity.ok(contaBO.buscar());
    }

    // PUT /conta -> 200 com os dados atualizados (só o nome muda)
    @PutMapping
    public ResponseEntity<ContaSaidaDTO> atualizar(@RequestBody @Valid ContaEntradaDTO dto) {
        return ResponseEntity.ok(contaBO.atualizarNome(dto));
    }

    // PUT /conta/senha -> 204; senha atual errada -> 400
    // limitado a 5 tentativas a cada 15 minutos por IP (LimiteRequisicoesFilter)
    @PutMapping("/senha")
    public ResponseEntity<Void> alterarSenha(@RequestBody @Valid SenhaEntradaDTO dto) {
        contaBO.alterarSenha(dto);
        return ResponseEntity.noContent().build();
    }

    // POST /conta/exclusao -> 204; senha errada -> 400
    // POST (e não DELETE) porque precisa de corpo com a senha
    // limitado a 5 tentativas a cada 15 minutos por IP (LimiteRequisicoesFilter)
    @PostMapping("/exclusao")
    public ResponseEntity<Void> excluir(@RequestBody @Valid ExclusaoContaEntradaDTO dto) {
        contaBO.excluir(dto);
        return ResponseEntity.noContent().build();
    }
}
