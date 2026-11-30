package br.com.zyra.resource;

import br.com.zyra.bo.UsuarioBO;
import br.com.zyra.dto.LoginSaidaDTO;
import br.com.zyra.dto.UsuarioEntradaDTO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// endpoints de usuários
// POST /usuarios (criar conta) é público no SegurancaConfig e limitado a 3 por hora
// por IP no LimiteRequisicoesFilter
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
}
