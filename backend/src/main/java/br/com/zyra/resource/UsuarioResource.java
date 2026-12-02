package br.com.zyra.resource;

import br.com.zyra.bo.UsuarioBO;
import br.com.zyra.dto.LoginSaidaDTO;
import br.com.zyra.dto.StatusContaEntradaDTO;
import br.com.zyra.dto.UsuarioAdminSaidaDTO;
import br.com.zyra.dto.UsuarioDetalheSaidaDTO;
import br.com.zyra.dto.UsuarioEntradaDTO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// endpoints de usuários
// POST /usuarios (criar conta) é público no SegurancaConfig e limitado a 3 por hora
// por IP no LimiteRequisicoesFilter
// GET /usuarios, GET /usuarios/{id} e PUT /usuarios/{id}/status: só admin (gestão de usuários).
// só mostram contas de perfil USUARIO, com os dados mínimos (nunca senha nem perfil)
@RestController
@RequestMapping("/usuarios")
public class UsuarioResource {

    private final UsuarioBO usuarioBO;

    public UsuarioResource(UsuarioBO usuarioBO) {
        this.usuarioBO = usuarioBO;
    }

    // POST /usuarios -> 201 com token, perfil e expiraEm (a pessoa já entra logada)
    // sem header Location: a conta é lida pelo próprio usuário em /conta, nunca por um id na URL
    // e-mail já cadastrado -> 409; dados inválidos -> 400
    @PostMapping
    public ResponseEntity<LoginSaidaDTO> cadastrar(@RequestBody @Valid UsuarioEntradaDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioBO.cadastrar(dto));
    }

    // GET /usuarios?busca=maria&pagina=0&tamanho=20 -> 200 com a lista (cadastros mais novos primeiro), só admin
    // busca opcional, no nome ou no e-mail; o total da busca vai no header X-Total-Count
    @GetMapping
    public ResponseEntity<List<UsuarioAdminSaidaDTO>> listar(@RequestParam(required = false) String busca,
                                                             @RequestParam(required = false) Integer pagina,
                                                             @RequestParam(required = false) Integer tamanho) {
        List<UsuarioAdminSaidaDTO> usuarios = usuarioBO.listar(busca, pagina, tamanho);
        return ResponseEntity.ok()
                .header(RealizacaoResource.HEADER_TOTAL, String.valueOf(usuarioBO.contar(busca)))
                .body(usuarios);
    }

    // GET /usuarios/{id} -> 200 com os dados da lista mais saldo e totais, só admin
    // inexistente ou conta de admin -> 404
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioDetalheSaidaDTO> detalhar(@PathVariable Long id) {
        return ResponseEntity.ok(usuarioBO.detalhar(id));
    }

    // PUT /usuarios/{id}/status com {"status": "BLOQUEADO"} ou {"status": "ATIVO"} -> 200 com o detalhe, só admin
    // a própria conta, conta de admin ou status EXCLUIDO -> 400; inexistente -> 404; conta excluída -> 409
    @PutMapping("/{id}/status")
    public ResponseEntity<UsuarioDetalheSaidaDTO> alterarStatus(@PathVariable Long id,
                                                                @RequestBody @Valid StatusContaEntradaDTO dto) {
        return ResponseEntity.ok(usuarioBO.alterarStatus(id, dto));
    }
}
