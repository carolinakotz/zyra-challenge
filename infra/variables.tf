# sensitive = true faz o Terraform esconder o valor no plan/apply (aparece "(sensitive value)")

variable "jwt_secret" {
  description = "Chave que assina os tokens JWT (mínimo 32 caracteres)"
  type        = string
  sensitive   = true

  # validation: o Terraform recusa rodar se a regra não for cumprida
  validation {
    condition     = length(var.jwt_secret) >= 32
    error_message = "JWT_SECRET precisa ter pelo menos 32 caracteres (o backend recusa subir com menos)."
  }
}

variable "recaptcha_secret" {
  description = "Chave secreta (legada) do reCAPTCHA"
  type        = string
  sensitive   = true
}

# os dois abaixo NÃO são segredos: vão para o navegador de qualquer visitante
variable "google_client_id" {
  description = "Client ID do 'Entrar com Google' (termina em .apps.googleusercontent.com)"
  type        = string
}

variable "recaptcha_site_key" {
  description = "Chave PÚBLICA do reCAPTCHA (usada pelo front)"
  type        = string
}
