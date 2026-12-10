# ---------- BACKEND (Spring Boot) ----------
resource "heroku_app" "api" {
  name   = "zyra-api"
  region = "us"
  stack  = "heroku-24"

  buildpacks = ["heroku/java"]

  # variáveis que não são segredo (aparecem no plan)
  config_vars = {
    GOOGLE_CLIENT_ID = var.google_client_id
    # URL do front, sem "/" no final (o CORS compara a origem exata).
    # fica fixa aqui para não criar um ciclo (o front já depende da URL da API)
    CORS_ORIGENS = "https://zyra-web-3d46d17d68ce.herokuapp.com"
  }

  # segredos (escondidos no plan)
  sensitive_config_vars = {
    JWT_SECRET       = var.jwt_secret
    RECAPTCHA_SECRET = var.recaptcha_secret
  }

  # DATABASE_URL NÃO entra aqui: quem cria é o add-on do Postgres

  # trava: recriar o app mudaria a URL e quebraria o OAuth e o reCAPTCHA
  lifecycle {
    prevent_destroy = true
  }
}

# ---------- BANCO (Heroku Postgres) ----------
resource "heroku_addon" "database" {
  app_id = heroku_app.api.id
  plan   = "heroku-postgresql:essential-0"

  # trava de segurança: o Terraform se recusa a apagar o banco
  lifecycle {
    prevent_destroy = true
  }
}

# ---------- FRONTEND (React + Vite) ----------
resource "heroku_app" "web" {
  name   = "zyra-web"
  region = "us"
  stack  = "heroku-24"

  buildpacks = ["heroku/nodejs"]

  config_vars = {
    # a URL da API vem do próprio recurso da API: sem copiar e colar.
    # trimsuffix tira a "/" final que o Heroku coloca no web_url.
    VITE_API_URL            = trimsuffix(heroku_app.api.web_url, "/")
    VITE_GOOGLE_CLIENT_ID   = var.google_client_id
    VITE_RECAPTCHA_SITE_KEY = var.recaptcha_site_key
  }

  # mesma trava do app da API
  lifecycle {
    prevent_destroy = true
  }
}

# ---------- DYNOS ----------
# "Eco" com E maiúsculo: é assim que o Heroku devolve (visto no código gerado do Passo 6)
resource "heroku_formation" "api_web" {
  app_id   = heroku_app.api.id
  type     = "web"
  quantity = 1
  size     = "Eco"
}

resource "heroku_formation" "web_web" {
  app_id   = heroku_app.web.id
  type     = "web"
  quantity = 1
  size     = "Eco"
}
