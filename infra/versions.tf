terraform {
  required_version = ">= 1.5" # 1.5+ é necessário para os blocos "import"

  required_providers {
    heroku = {
      source  = "heroku/heroku" # de onde baixar: registry.terraform.io/heroku/heroku
      version = "~> 5.4"        # aceita 5.4, 5.5... mas não 6.0 (que pode quebrar)
    }
  }
}

# o bloco fica vazio porque o token vem da variável de ambiente HEROKU_API_KEY (Passo 1)
provider "heroku" {}
