package br.com.zyra.resource;

import br.com.zyra.bo.AutenticacaoBO;
import br.com.zyra.dto.LoginEntradaDTO;
import br.com.zyra.dto.LoginGoogleEntradaDTO;
import br.com.zyra.dto.LoginSaidaDTO;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// endpoints de login; públicos no SegurancaConfig. Limites por IP no LimiteRequisicoesFilter:
// login com senha, 5 a cada 15 minutos; login com Google, 10 a cada 15 minutos
@RestController
@RequestMapping("/autenticacao")
public class AutenticacaoResource {

    private final AutenticacaoBO autenticacaoBO;

    public AutenticacaoResource(AutenticacaoBO autenticacaoBO) {
        this.autenticacaoBO = autenticacaoBO;
    }

    // POST /autenticacao/login -> 200 com token, perfil e expiraEm
    // e-mail ou senha errados -> 401 "E-mail ou senha inválidos." (TratadorGlobalExceptions)
    @PostMapping("/login")
    public ResponseEntity<LoginSaidaDTO> fazerLogin(@RequestBody @Valid LoginEntradaDTO dto) {
        return ResponseEntity.ok(autenticacaoBO.fazerLogin(dto));
    }

    // POST /autenticacao/google -> 200 com o mesmo LoginSaidaDTO do login com senha
    // (entra, liga a conta Google a uma conta existente ou cria a conta)
    // token do Google inválido -> 401; e-mail não verificado ou sem aceite dos termos -> 400;
    // conta bloqueada -> 403; Google fora do ar -> 503
    @PostMapping("/google")
    public ResponseEntity<LoginSaidaDTO> entrarComGoogle(@RequestBody @Valid LoginGoogleEntradaDTO dto) {
        return ResponseEntity.ok(autenticacaoBO.entrarComGoogle(dto));
    }
}
